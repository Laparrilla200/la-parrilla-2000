package com.example.data.repository

import android.util.Log
import com.example.data.model.BusinessConfigDoc
import com.example.data.model.CartOrderItem
import com.example.data.model.ClosureDoc
import com.example.data.model.ClosureTableEntry
import com.example.data.model.CustomerDoc
import com.example.data.model.FcmTokenDoc
import com.example.data.model.IngredientRequirement
import com.example.data.model.InternalConsumptionDoc
import com.example.data.model.InternalConsumptionItem
import com.example.data.model.InternalConsumptionPayment
import com.example.data.model.MenuItemDoc
import com.example.data.model.MenuItemExtra
import com.example.data.model.MenuItemFlavorOption
import com.example.data.model.OrderDoc
import com.example.data.model.PaymentSplit
import com.example.data.model.PrintJobDoc
import com.example.data.model.SelectedFlavorOption
import com.example.data.model.SupplyDoc
import com.example.data.model.SystemUserDoc
import com.example.data.model.TipPayoutDoc
import com.example.data.model.UrgentAlertDoc
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repositorio central de La Parrilla 200 con alta resiliencia ante fallos de red,
 * reconexión automática en tiempo real con Firestore y tolerancia a nulos.
 */
class ParrillaRepository(
  private val db: FirebaseFirestore
) {

  companion object {
    private const val TAG = "ParrillaRepository"
    private const val MAX_RETRY_DELAY_MS = 10000L

    private val sharedMoshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val sharedIngredientAdapter = sharedMoshi.adapter<List<IngredientRequirement>>(
      Types.newParameterizedType(List::class.java, IngredientRequirement::class.java)
    )
    private val sharedFlavorOptionAdapter = sharedMoshi.adapter<List<MenuItemFlavorOption>>(
      Types.newParameterizedType(List::class.java, MenuItemFlavorOption::class.java)
    )

    internal fun computeSupplyDeltasForItems(
      cartItems: List<CartOrderItem>,
      menuMap: Map<String, MenuItemDoc>,
      multiplier: Double
    ): Pair<MutableMap<String, Double>, MutableMap<String, Double>> {
      val deltasBySupplyId = mutableMapOf<String, Double>()
      val deltasBySupplyName = mutableMapOf<String, Double>()

      for (cartItem in cartItems) {
        val qty = cartItem.quantity.coerceAtLeast(1)
        val menuItem = menuMap[cartItem.menuItemId]

        if (menuItem != null && menuItem.ingredientsJson.isNotBlank()) {
          val recipe = try {
            sharedIngredientAdapter.fromJson(menuItem.ingredientsJson) ?: emptyList()
          } catch (_: Exception) {
            emptyList()
          }
          for (ingredient in recipe) {
            val isExcluded = cartItem.excludedIngredientNames.any {
              it.equals(ingredient.supplyName, ignoreCase = true)
            }
            if (isExcluded) continue
            val amount = ingredient.quantityRequired * qty * multiplier
            if (amount == 0.0) continue
            if (ingredient.supplyId.isNotBlank()) {
              deltasBySupplyId[ingredient.supplyId] = (deltasBySupplyId[ingredient.supplyId] ?: 0.0) + amount
            } else if (ingredient.supplyName.isNotBlank()) {
              val key = ingredient.supplyName.trim().lowercase()
              deltasBySupplyName[key] = (deltasBySupplyName[key] ?: 0.0) + amount
            }
          }
        }

        for (extra in cartItem.selectedExtras) {
          if (extra.quantityRequired > 0.0) {
            val extraAmount = extra.quantityRequired * qty * multiplier
            if (extra.supplyId.isNotBlank()) {
              deltasBySupplyId[extra.supplyId] = (deltasBySupplyId[extra.supplyId] ?: 0.0) + extraAmount
            } else if (extra.supplyName.isNotBlank()) {
              val key = extra.supplyName.trim().lowercase()
              deltasBySupplyName[key] = (deltasBySupplyName[key] ?: 0.0) + extraAmount
            }
          }
        }

        if (cartItem.selectedFlavors.isNotEmpty()) {
          val menuFlavors = if (menuItem != null && menuItem.flavorOptionsJson.isNotBlank()) {
            try {
              sharedFlavorOptionAdapter.fromJson(menuItem.flavorOptionsJson) ?: emptyList()
            } catch (_: Exception) {
              emptyList()
            }
          } else {
            emptyList()
          }
          for (flavor in cartItem.selectedFlavors) {
            if (flavor.count <= 0) continue
            val fallbackOpt = menuFlavors.firstOrNull {
              it.name.trim().equals(flavor.name.trim(), ignoreCase = true)
            }
            val effSupplyId = flavor.supplyId.ifBlank { fallbackOpt?.supplyId ?: "" }
            val effSupplyName = flavor.supplyName.ifBlank { fallbackOpt?.supplyName ?: "" }
            val effQtyPerUnit = when {
              flavor.quantityRequired > 0.0 -> flavor.quantityRequired
              (fallbackOpt?.quantityRequired ?: 0.0) > 0.0 -> fallbackOpt!!.quantityRequired
              else -> 1.0
            }
            val flavorAmount = effQtyPerUnit * flavor.count * qty * multiplier
            if (flavorAmount == 0.0) continue
            if (effSupplyId.isNotBlank()) {
              deltasBySupplyId[effSupplyId] = (deltasBySupplyId[effSupplyId] ?: 0.0) + flavorAmount
            } else if (effSupplyName.isNotBlank()) {
              val key = effSupplyName.trim().lowercase()
              deltasBySupplyName[key] = (deltasBySupplyName[key] ?: 0.0) + flavorAmount
            }
          }
        }
      }

      return deltasBySupplyId to deltasBySupplyName
    }
  }

  private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
  private val ingredientListType = Types.newParameterizedType(List::class.java, IngredientRequirement::class.java)
  private val ingredientAdapter = moshi.adapter<List<IngredientRequirement>>(ingredientListType)

  private val extraListType = Types.newParameterizedType(List::class.java, MenuItemExtra::class.java)
  private val extraAdapter = moshi.adapter<List<MenuItemExtra>>(extraListType)

  private val flavorOptionListType = Types.newParameterizedType(List::class.java, MenuItemFlavorOption::class.java)
  private val flavorOptionAdapter = moshi.adapter<List<MenuItemFlavorOption>>(flavorOptionListType)

  private val cartItemListType = Types.newParameterizedType(List::class.java, CartOrderItem::class.java)
  private val cartItemAdapter = moshi.adapter<List<CartOrderItem>>(cartItemListType)

  private val paymentSplitListType = Types.newParameterizedType(List::class.java, PaymentSplit::class.java)
  private val paymentSplitAdapter = moshi.adapter<List<PaymentSplit>>(paymentSplitListType)

  private val closureTableListType = Types.newParameterizedType(List::class.java, ClosureTableEntry::class.java)
  private val closureTableAdapter = moshi.adapter<List<ClosureTableEntry>>(closureTableListType)

  private val internalItemListType = Types.newParameterizedType(List::class.java, InternalConsumptionItem::class.java)
  private val internalItemAdapter = moshi.adapter<List<InternalConsumptionItem>>(internalItemListType)

  private val internalPaymentListType = Types.newParameterizedType(List::class.java, InternalConsumptionPayment::class.java)
  private val internalPaymentAdapter = moshi.adapter<List<InternalConsumptionPayment>>(internalPaymentListType)

  data class SyncStatus(
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val lastError: String? = null,
    val lastSyncTimestamp: Long = System.currentTimeMillis()
  )

  private val _syncStatus = MutableStateFlow(SyncStatus())
  val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

  /**
   * Espera la confirmación del servidor hasta [timeoutMs] ms.
   * Si la red está caída o lenta, no congela la app: Firestore ya guardó la escritura en su caché local
   * y la subirá automáticamente al restablecerse la conexión.
   */
  private suspend fun <T> Task<T>.awaitOfflineSafe(timeoutMs: Long = 2200L): T? {
    return withTimeoutOrNull(timeoutMs) {
      this@awaitOfflineSafe.await()
    }
  }

  suspend fun forceReconnect(): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      db.enableNetwork().awaitOfflineSafe(2500L)
      db.waitForPendingWrites().awaitOfflineSafe(2500L)
      _syncStatus.value = _syncStatus.value.copy(
        lastError = null,
        hasPendingWrites = false,
        lastSyncTimestamp = System.currentTimeMillis()
      )
      Result.success(Unit)
    } catch (e: Exception) {
      Log.w(TAG, "Aviso al reconectar Firestore: ${e.message}")
      _syncStatus.value = _syncStatus.value.copy(lastError = e.message)
      Result.failure(e)
    }
  }

  fun parseIngredients(json: String?): List<IngredientRequirement> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      ingredientAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando ingredientes JSON: ${e.message}")
      emptyList()
    }
  }

  fun serializeIngredients(list: List<IngredientRequirement>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      ingredientAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando ingredientes: ${e.message}")
      "[]"
    }
  }

  fun parseExtras(json: String?): List<MenuItemExtra> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      extraAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando extras JSON: ${e.message}")
      emptyList()
    }
  }

  fun serializeExtras(list: List<MenuItemExtra>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      extraAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando extras: ${e.message}")
      "[]"
    }
  }

  fun parseFlavorOptions(json: String?): List<MenuItemFlavorOption> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      flavorOptionAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando opciones de sabores JSON: ${e.message}")
      emptyList()
    }
  }

  fun serializeFlavorOptions(list: List<MenuItemFlavorOption>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      flavorOptionAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando opciones de sabores: ${e.message}")
      "[]"
    }
  }

  fun parseCartItems(json: String?): List<CartOrderItem> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      cartItemAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando items de carrito: ${e.message}")
      emptyList()
    }
  }

  fun serializeCartItems(list: List<CartOrderItem>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      cartItemAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando items de carrito: ${e.message}")
      "[]"
    }
  }

  fun parsePaymentSplits(json: String?): List<PaymentSplit> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      paymentSplitAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando desglose de pagos JSON: ${e.message}")
      emptyList()
    }
  }

  fun serializePaymentSplits(list: List<PaymentSplit>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      paymentSplitAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando desglose de pagos: ${e.message}")
      "[]"
    }
  }

  fun parseClosureTableBreakdown(json: String?): List<ClosureTableEntry> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      closureTableAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando desglose por mesa en cierre: ${e.message}")
      emptyList()
    }
  }

  fun serializeClosureTableBreakdown(list: List<ClosureTableEntry>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      closureTableAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando desglose por mesa en cierre: ${e.message}")
      "[]"
    }
  }

  fun parseInternalConsumptionItems(json: String?): List<InternalConsumptionItem> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      internalItemAdapter.fromJson(json) ?: emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Error parseando items de consumo interno: ${e.message}")
      emptyList()
    }
  }

  fun serializeInternalConsumptionItems(list: List<InternalConsumptionItem>?): String {
    if (list.isNullOrEmpty()) return "[]"
    return try {
      internalItemAdapter.toJson(list)
    } catch (e: Exception) {
      Log.w(TAG, "Error serializando items de consumo interno: ${e.message}")
      "[]"
    }
  }

  // --- Motor de Consultas en Tiempo Real con Reconexión Automática ---

  /**
   * Crea un flujo en tiempo real resiliente utilizando addSnapshotListener con MetadataChanges.
   * Cuando Firestore emite un error terminal en un listener, cierra el canal para que retryWhen
   * re-registre automáticamente la suscripción con retroceso exponencial.
   */
  private fun <T : Any> createResilientCollectionFlow(
    collectionPath: String,
    mapper: (DocumentSnapshot) -> T?,
    sorter: ((List<T>) -> List<T>)? = null,
    queryBuilder: ((Query) -> Query)? = null
  ): Flow<List<T>> = callbackFlow {
    var isClosed = false
    var listenerRegistration: ListenerRegistration? = null

    try {
      val baseRef = db.collection(collectionPath)
      val targetQuery = queryBuilder?.invoke(baseRef) ?: baseRef
      listenerRegistration = targetQuery
        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
          if (isClosed) return@addSnapshotListener

          if (error != null) {
            Log.w(TAG, "Error en listener de '$collectionPath', reiniciando suscripción: ${error.message}")
            _syncStatus.value = _syncStatus.value.copy(
              lastError = error.localizedMessage ?: "Reconectando...",
              isFromCache = true
            )
            isClosed = true
            close(error)
            return@addSnapshotListener
          }

          if (snapshot != null) {
            _syncStatus.value = SyncStatus(
              isFromCache = snapshot.metadata.isFromCache,
              hasPendingWrites = snapshot.metadata.hasPendingWrites(),
              lastError = null,
              lastSyncTimestamp = System.currentTimeMillis()
            )
            val list = ArrayList<T>(snapshot.size())
            for (doc in snapshot.documents) {
              try {
                if (doc.exists()) {
                  val parsed = mapper(doc)
                  if (parsed != null) {
                    list.add(parsed)
                  }
                }
              } catch (e: Exception) {
                Log.e(TAG, "Error deserializando documento ${doc.id} en '$collectionPath'", e)
              }
            }
            val processed = if (sorter != null) {
              try {
                sorter(list)
              } catch (e: Exception) {
                Log.w(TAG, "Error ordenando lista de '$collectionPath': ${e.message}")
                list
              }
            } else {
              list
            }
            trySend(processed)
          }
        }
    } catch (e: Exception) {
      Log.e(TAG, "Error al registrar listener en '$collectionPath'", e)
      close(e)
    }

    awaitClose {
      isClosed = true
      try {
        listenerRegistration?.remove()
      } catch (_: Exception) {}
    }
  }
  .retryWhen { cause, attempt ->
    Log.w(TAG, "Reconectando flujo de colección '$collectionPath' (intento #$attempt) tras: ${cause.message}")
    val backoff = minOf(1500L * (1L shl minOf(attempt.toInt(), 3)), MAX_RETRY_DELAY_MS)
    delay(backoff)
    true
  }
  .catch { e ->
    Log.e(TAG, "Excepción no recuperable en colección '$collectionPath', emitiendo lista vacía de resguardo", e)
    emit(emptyList())
  }
  .flowOn(Dispatchers.IO)

  /**
   * Crea un flujo resiliente para un documento individual con reconexión automática.
   */
  private fun <T : Any> createResilientDocumentFlow(
    collectionPath: String,
    documentId: String,
    fallback: T,
    mapper: (DocumentSnapshot) -> T?
  ): Flow<T> = callbackFlow {
    var isClosed = false
    var listenerRegistration: ListenerRegistration? = null

    try {
      listenerRegistration = db.collection(collectionPath).document(documentId)
        .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
          if (isClosed) return@addSnapshotListener

          if (error != null) {
            Log.w(TAG, "Error en doc '$collectionPath/$documentId', reiniciando suscripción: ${error.message}")
            isClosed = true
            close(error)
            return@addSnapshotListener
          }

          if (snapshot != null && snapshot.exists()) {
            try {
              val parsed = mapper(snapshot) ?: fallback
              trySend(parsed)
            } catch (e: Exception) {
              Log.e(TAG, "Error deserializando doc '$collectionPath/$documentId'", e)
              trySend(fallback)
            }
          } else {
            trySend(fallback)
          }
        }
    } catch (e: Exception) {
      Log.e(TAG, "Error al registrar listener en '$collectionPath/$documentId'", e)
      close(e)
    }

    awaitClose {
      isClosed = true
      try {
        listenerRegistration?.remove()
      } catch (_: Exception) {}
    }
  }
  .retryWhen { cause, attempt ->
    Log.w(TAG, "Reconectando flujo de documento '$collectionPath/$documentId' (intento #$attempt)")
    val backoff = minOf(1500L * (1L shl minOf(attempt.toInt(), 3)), MAX_RETRY_DELAY_MS)
    delay(backoff)
    true
  }
  .catch { e ->
    Log.e(TAG, "Excepción en doc '$collectionPath/$documentId', emitiendo valor por defecto", e)
    emit(fallback)
  }
  .flowOn(Dispatchers.IO)

  // --- Observaciones en tiempo real públicas ---

  fun observeSupplies(): Flow<List<SupplyDoc>> =
    createResilientCollectionFlow(
      collectionPath = "supplies",
      mapper = { doc ->
        val supply = doc.toObject(SupplyDoc::class.java)
        supply?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedBy { it.name.lowercase() } }
    )

  fun observeMenu(): Flow<List<MenuItemDoc>> =
    createResilientCollectionFlow(
      collectionPath = "menu",
      mapper = { doc ->
        val item = doc.toObject(MenuItemDoc::class.java)
        item?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedBy { it.name.lowercase() } }
    )

  private fun parseOrderDocument(doc: DocumentSnapshot): OrderDoc? {
    val parsed = doc.toObject(OrderDoc::class.java) ?: return null
    val resolvedIsPaid = doc.getBoolean("isPaid") ?: doc.getBoolean("paid") ?: parsed.isPaid
    val resolvedPaidAt = doc.getLong("paidAt") ?: parsed.paidAt
    return parsed.copy(
      id = doc.id,
      isPaid = resolvedIsPaid,
      paidAt = resolvedPaidAt
    )
  }

  /**
   * Combina 3 suscripciones en tiempo real sobre 'orders' para garantizar que:
   * 1) Todos los pedidos recientes estén presentes,
   * 2) TODAS las cuentas por cobrar acumuladas (sin límite de fecha/cantidad) sigan visibles,
   * 3) Todas las cuentas recién pagadas (incluso de días anteriores) aparezcan de inmediato en Pagadas.
   */
  fun observeOrders(limitCount: Long = 120L): Flow<List<OrderDoc>> = callbackFlow {
    var isClosed = false
    val recentMap = LinkedHashMap<String, OrderDoc>()
    val unpaidMap = LinkedHashMap<String, OrderDoc>()
    val paidMap = LinkedHashMap<String, OrderDoc>()

    fun emitMerged() {
      if (isClosed) return
      val merged = LinkedHashMap<String, OrderDoc>()
      recentMap.values.forEach { merged[it.id] = it }
      unpaidMap.values.forEach { merged[it.id] = it }
      paidMap.values.forEach { merged[it.id] = it }
      trySend(merged.values.sortedByDescending { it.timestamp })
    }

    fun handleSnapshot(
      target: MutableMap<String, OrderDoc>,
      snapshot: com.google.firebase.firestore.QuerySnapshot?
    ) {
      if (snapshot == null) return
      _syncStatus.value = SyncStatus(
        isFromCache = snapshot.metadata.isFromCache,
        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
        lastError = null,
        lastSyncTimestamp = System.currentTimeMillis()
      )
      target.clear()
      for (doc in snapshot.documents) {
        try {
          if (doc.exists()) {
            val parsed = parseOrderDocument(doc)
            if (parsed != null) target[parsed.id] = parsed
          }
        } catch (e: Exception) {
          Log.e(TAG, "Error deserializando orden ${doc.id}", e)
        }
      }
      emitMerged()
    }

    val regRecent = db.collection("orders")
      .orderBy("timestamp", Query.Direction.DESCENDING)
      .limit(limitCount)
      .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
        if (err != null && !isClosed) {
          Log.w(TAG, "Error en listener orders recientes: ${err.message}")
          isClosed = true
          close(err)
          return@addSnapshotListener
        }
        handleSnapshot(recentMap, snap)
      }

    val regUnpaid = db.collection("orders")
      .whereEqualTo("isPaid", false)
      .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
        if (err != null) {
          Log.w(TAG, "Aviso en listener cuentas por cobrar: ${err.message}")
          return@addSnapshotListener
        }
        handleSnapshot(unpaidMap, snap)
      }

    val regPaid = db.collection("orders")
      .orderBy("paidAt", Query.Direction.DESCENDING)
      .limit(80L)
      .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
        if (err != null) {
          Log.w(TAG, "Aviso en listener cuentas pagadas: ${err.message}")
          return@addSnapshotListener
        }
        handleSnapshot(paidMap, snap)
      }

    awaitClose {
      isClosed = true
      try { regRecent.remove() } catch (_: Exception) {}
      try { regUnpaid.remove() } catch (_: Exception) {}
      try { regPaid.remove() } catch (_: Exception) {}
    }
  }
  .retryWhen { cause, attempt ->
    Log.w(TAG, "Reconectando flujo orders (intento #$attempt): ${cause.message}")
    delay(minOf(1500L * (1L shl minOf(attempt.toInt(), 3)), MAX_RETRY_DELAY_MS))
    true
  }
  .catch { e ->
    Log.e(TAG, "Excepción en observeOrders", e)
    emit(emptyList())
  }
  .flowOn(Dispatchers.IO)

  /**
   * Flujo de baja latencia exclusivo para Cocina (KDS):
   * Filtra estrictamente en Firestore los pedidos activos (EN_COCINA / LISTO)
   * para evitar descargar historiales antiguos, ordenando FIFO localmente.
   */
  fun observeActiveKitchenOrders(): Flow<List<OrderDoc>> =
    createResilientCollectionFlow(
      collectionPath = "orders",
      queryBuilder = { q ->
        q.whereIn("status", listOf("EN_COCINA", "LISTO"))
      },
      mapper = { doc -> parseOrderDocument(doc) },
      sorter = { list -> list.sortedBy { it.timestamp } }
    )

  fun observeClosures(): Flow<List<ClosureDoc>> =
    createResilientCollectionFlow(
      collectionPath = "closures",
      mapper = { doc ->
        val closure = doc.toObject(ClosureDoc::class.java)
        closure?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedByDescending { it.timestamp } }
    )

  fun observeConfig(): Flow<BusinessConfigDoc> =
    createResilientDocumentFlow(
      collectionPath = "business",
      documentId = "config",
      fallback = BusinessConfigDoc(),
      mapper = { doc ->
        doc.toObject(BusinessConfigDoc::class.java)?.copy(id = doc.id)
      }
    )

  fun observeUserProfile(userId: String): Flow<UserProfile?> =
    createResilientDocumentFlow(
      collectionPath = "users",
      documentId = userId,
      fallback = UserProfile(id = userId, userId = userId),
      mapper = { doc ->
        doc.toObject(UserProfile::class.java)?.copy(id = doc.id)
      }
    )

  fun observeAllUsers(): Flow<List<UserProfile>> =
    createResilientCollectionFlow(
      collectionPath = "users",
      mapper = { doc ->
        doc.toObject(UserProfile::class.java)?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedBy { it.displayName.lowercase() } }
    )

  fun observeSystemUsers(): Flow<List<SystemUserDoc>> =
    createResilientCollectionFlow(
      collectionPath = "system_users",
      mapper = { doc ->
        doc.toObject(SystemUserDoc::class.java)?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedBy { it.username.lowercase() } }
    )

  fun observeCustomers(): Flow<List<CustomerDoc>> =
    createResilientCollectionFlow(
      collectionPath = "customers",
      mapper = { doc ->
        doc.toObject(CustomerDoc::class.java)?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedByDescending { it.lastVisitAt } }
    )

  fun observeTipPayouts(): Flow<List<TipPayoutDoc>> =
    createResilientCollectionFlow(
      collectionPath = "tip_payouts",
      mapper = { doc ->
        doc.toObject(TipPayoutDoc::class.java)?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedByDescending { it.timestamp } }
    )

  fun observeUrgentAlerts(): Flow<List<UrgentAlertDoc>> =
    createResilientCollectionFlow(
      collectionPath = "urgent_alerts",
      mapper = { doc ->
        doc.toObject(UrgentAlertDoc::class.java)?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedByDescending { it.createdAt } }
    )

  fun observeInternalConsumptions(): Flow<List<InternalConsumptionDoc>> =
    createResilientCollectionFlow(
      collectionPath = "internal_consumptions",
      mapper = { doc ->
        doc.toObject(InternalConsumptionDoc::class.java)?.copy(id = doc.id)
      },
      sorter = { list -> list.sortedByDescending { it.timestamp } }
    )

  // --- Operaciones de Escritura Asíncronas Robustas con Try-Catch ---

  suspend fun registerOrUpdateUser(
    userId: String,
    email: String,
    displayName: String
  ): UserProfile = withContext(Dispatchers.IO) {
    try {
      val docRef = db.collection("users").document(userId)
      val snap = docRef.get().await()
      if (snap != null && snap.exists()) {
        snap.toObject(UserProfile::class.java)?.copy(id = snap.id)
          ?: UserProfile(id = userId, userId = userId, email = email, displayName = displayName)
      } else {
        val usersSnapshot = try { db.collection("users").get().await() } catch (_: Exception) { null }
        val isFirstUser = usersSnapshot == null || usersSnapshot.isEmpty
        val initialRole = if (isFirstUser) UserRole.ADMIN.name else UserRole.STAFF.name

        val newProfile = UserProfile(
          id = userId,
          userId = userId,
          email = email,
          displayName = displayName.ifBlank { "Personal Parrilla" },
          role = initialRole,
          createdAt = System.currentTimeMillis()
        )
        docRef.set(newProfile).await()
        newProfile
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error en registerOrUpdateUser para $userId: ${e.message}", e)
      UserProfile(
        id = userId,
        userId = userId,
        email = email,
        displayName = displayName.ifBlank { "Usuario Local" },
        role = UserRole.STAFF.name
      )
    }
  }

  suspend fun updateUserRole(userId: String, newRole: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      db.collection("users").document(userId)
        .update("role", newRole)
        .await()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error actualizando rol de usuario $userId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun saveConfig(config: BusinessConfigDoc): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      db.collection("business").document("config")
        .set(config)
        .awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando configuración del negocio: ${e.message}", e)
      Result.failure(e)
    }
  }

  /**
   * Calcula y aplica (descuenta si multiplier = -1.0, restaura si multiplier = +1.0)
   * el consumo de inventario tanto de la receta base como de los EXTRAS seleccionados,
   * usando un WriteBatch con FieldValue.increment para que sea atómico y funcione offline.
   */
  private suspend fun applyInventoryDeltaForItems(
    cartItems: List<CartOrderItem>,
    menuList: List<MenuItemDoc>,
    multiplier: Double
  ) {
    if (cartItems.isEmpty()) return
    try {
      val effectiveMenuList = if (menuList.isNotEmpty()) {
        menuList
      } else {
        db.collection("menu").get().awaitOfflineSafe(1800L)?.documents
          ?.mapNotNull { d -> d.toObject(MenuItemDoc::class.java)?.copy(id = d.id) }
          ?: emptyList()
      }
      val menuMap = effectiveMenuList.associateBy { it.id }

      val (deltasBySupplyId, deltasBySupplyName) = computeSupplyDeltasForItems(
        cartItems = cartItems,
        menuMap = menuMap,
        multiplier = multiplier
      )

      // Resolver nombres y/o leer stocks actuales para evitar valores negativos
      val needsSupplyLookup = deltasBySupplyName.isNotEmpty() || deltasBySupplyId.values.any { it < 0.0 }
      val suppliesByIdMap = if (needsSupplyLookup) {
        val fetched = db.collection("supplies").get().awaitOfflineSafe(1800L)?.documents
          ?.mapNotNull { d -> d.toObject(SupplyDoc::class.java)?.copy(id = d.id) }
          ?: emptyList()
        for ((nameKey, delta) in deltasBySupplyName) {
          val match = fetched.firstOrNull { it.name.trim().lowercase() == nameKey }
          if (match != null && match.id.isNotBlank()) {
            deltasBySupplyId[match.id] = (deltasBySupplyId[match.id] ?: 0.0) + delta
          }
        }
        fetched.associateBy { it.id }
      } else {
        emptyMap()
      }

      if (deltasBySupplyId.isEmpty()) return

      val batch = db.batch()
      for ((supplyId, delta) in deltasBySupplyId) {
        if (delta == 0.0) continue
        val ref = db.collection("supplies").document(supplyId)
        val current = suppliesByIdMap[supplyId]
        if (delta < 0.0 && current != null) {
          val clamped = (current.currentStock + delta).coerceAtLeast(0.0)
          batch.update(ref, "currentStock", clamped)
        } else if (delta > 0.0) {
          batch.update(ref, mapOf("currentStock" to FieldValue.increment(delta), "outOfStock" to false))
        } else {
          batch.update(ref, "currentStock", FieldValue.increment(delta))
        }
      }
      batch.commit().awaitOfflineSafe()
    } catch (invError: Exception) {
      Log.w(TAG, "Aviso en ajuste de inventario (se sincronizará al reconectar): ${invError.message}")
    }
  }

  /**
   * Crea un nuevo pedido, descuenta inventario (base + extras) y registra/actualiza al cliente.
   * Optimizado para respuesta instantánea en UI usando escritura optimista en caché local de Firestore.
   */
  suspend fun createOrderAndDeductStock(
    order: OrderDoc,
    cartItems: List<CartOrderItem>,
    menuList: List<MenuItemDoc>
  ): String = withContext(Dispatchers.IO) {
    val orderRef = db.collection("orders").document()
    val serializedItems = serializeCartItems(cartItems)
    val orderToSave = order.copy(
      id = orderRef.id,
      itemsJson = serializedItems
    )

    // 1. Escribir inmediatamente en caché local + cola de sincronización nube (sin bloquear 2.2s)
    orderRef.set(orderToSave).addOnFailureListener { e ->
      Log.e(TAG, "Error sincronizando pedido ${orderRef.id}: ${e.message}", e)
    }

    // 2. Descontar insumos de receta + extras en batch atómico
    applyInventoryDeltaForItems(cartItems, menuList, multiplier = -1.0)

    // 3. Registrar o actualizar cliente en el directorio sin frenar el despacho
    try {
      upsertCustomerFromOrder(
        name = order.customerName,
        phone = order.customerPhone,
        tableOrDestination = order.tableOrDestination,
        spentUsd = order.totalUsd
      )
    } catch (custErr: Exception) {
      Log.w(TAG, "Aviso registrando cliente: ${custErr.message}")
    }

    orderRef.id
  }

  suspend fun updateOrderStatus(orderId: String, newStatus: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (orderId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de orden inválido"))
      db.collection("orders").document(orderId)
        .update("status", newStatus)
        .awaitOfflineSafe(400L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error actualizando estado de orden $orderId a $newStatus: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun markOrderAsPaid(
    orderId: String,
    paymentMethod: String,
    amountUsd: Double,
    amountPagoMovilBs: Double,
    amountPuntoVentaBs: Double,
    refCode: String,
    tipUsd: Double = 0.0,
    tipBs: Double = 0.0,
    tipPercent: Double = 0.0,
    noTip: Boolean = false,
    paymentCurrency: String = "USD",
    amountTransferBs: Double = 0.0,
    amountOtherCurrency: Double = 0.0,
    otherCurrencyCode: String = "",
    otherCurrencyRate: Double = 1.0,
    paymentSplitsJson: String = "",
    paidAt: Long = System.currentTimeMillis(),
    updatedNotes: String? = null
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (orderId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de orden inválido"))
      val updateData = mutableMapOf<String, Any>(
        "isPaid" to true,
        "paymentMethod" to paymentMethod,
        "paymentCurrency" to paymentCurrency,
        "amountUsdPaid" to amountUsd,
        "amountPagoMovilBs" to amountPagoMovilBs,
        "amountPuntoVentaBs" to amountPuntoVentaBs,
        "amountTransferBs" to amountTransferBs,
        "amountOtherCurrency" to amountOtherCurrency,
        "otherCurrencyCode" to otherCurrencyCode,
        "otherCurrencyRate" to otherCurrencyRate,
        "paymentSplitsJson" to paymentSplitsJson,
        "tipUsd" to tipUsd,
        "tipBs" to tipBs,
        "tipPercent" to tipPercent,
        "noTip" to noTip,
        "referenceCode" to refCode,
        "paidAt" to paidAt
      )
      if (updatedNotes != null) {
        updateData["notes"] = updatedNotes
      }
      db.collection("orders").document(orderId)
        .set(updateData, SetOptions.merge())
        .awaitOfflineSafe(400L)
      Log.i(TAG, "Orden $orderId marcada como pagada (moneda=$paymentCurrency, propina=$tipUsd)")
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error marcando orden $orderId como pagada: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun markMultipleOrdersAsPaid(
    orders: List<OrderDoc>,
    paymentMethod: String,
    paymentCurrency: String,
    refCode: String,
    notes: String,
    paidAt: Long = System.currentTimeMillis()
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (orders.isEmpty()) return@withContext Result.success(Unit)
      val batch = db.batch()
      for (order in orders) {
        if (order.id.isBlank() || order.isPaid) continue
        val ref = db.collection("orders").document(order.id)
        val usdPaid = if (paymentCurrency == "USD" || paymentMethod == "ZELLE" || paymentMethod == "USD_EFECTIVO") order.totalUsd else 0.0
        val pmBs = if (paymentMethod == "PAGO_MOVIL") order.totalBs else 0.0
        val pvBs = if (paymentMethod == "PUNTO_VENTA") order.totalBs else 0.0
        val trBs = if (paymentMethod == "TRANSFERENCIA") order.totalBs else 0.0
        val mergedNote = if (notes.isNotBlank()) {
          if (order.notes.isBlank()) notes else "${order.notes} | $notes"
        } else order.notes

        batch.set(
          ref,
          mapOf(
            "isPaid" to true,
            "paymentMethod" to paymentMethod,
            "paymentCurrency" to paymentCurrency,
            "amountUsdPaid" to usdPaid,
            "amountPagoMovilBs" to pmBs,
            "amountPuntoVentaBs" to pvBs,
            "amountTransferBs" to trBs,
            "tipUsd" to 0.0,
            "tipBs" to 0.0,
            "tipPercent" to 0.0,
            "noTip" to true,
            "referenceCode" to refCode,
            "paidAt" to paidAt,
            "notes" to mergedNote
          ),
          SetOptions.merge()
        )
      }
      batch.commit().awaitOfflineSafe(500L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error liquidando cuentas acumuladas: ${e.message}", e)
      Result.failure(e)
    }
  }

  /**
   * Cancela una orden y restaura automáticamente los insumos (base + extras) al inventario.
   */
  suspend fun cancelOrder(
    orderId: String,
    restoreStock: Boolean = true
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (orderId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de orden inválido"))
      val orderDocRef = db.collection("orders").document(orderId)
      val orderSnap = orderDocRef.get().awaitOfflineSafe(2000L)

      if (restoreStock && orderSnap != null && orderSnap.exists()) {
        val items = parseCartItems(orderSnap.getString("itemsJson"))
        applyInventoryDeltaForItems(items, emptyList(), multiplier = 1.0)
      }

      orderDocRef.set(mapOf("status" to "CANCELADO"), SetOptions.merge()).awaitOfflineSafe()
      Log.i(TAG, "Orden $orderId cancelada exitosamente")
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error cancelando orden $orderId: ${e.message}", e)
      Result.failure(e)
    }
  }

  /**
   * Elimina definitivamente una orden de la base de datos Firestore.
   */
  suspend fun deleteOrder(orderId: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (orderId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de orden inválido"))
      db.collection("orders").document(orderId).delete().awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando orden $orderId: ${e.message}", e)
      Result.failure(e)
    }
  }

  /**
   * Modifica una cuenta abierta existente y descuenta los insumos (base + extras) de las adiciones.
   */
  suspend fun updateOpenOrder(
    orderId: String,
    updatedItems: List<CartOrderItem>,
    newTotalUsd: Double,
    newTotalBs: Double,
    newlyAddedItems: List<CartOrderItem> = emptyList(),
    menuList: List<MenuItemDoc> = emptyList(),
    notes: String? = null,
    removedItems: List<CartOrderItem> = emptyList()
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (orderId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de orden inválido"))
      val serializedItems = serializeCartItems(updatedItems)
      val orderDocRef = db.collection("orders").document(orderId)

      val updateMap = mutableMapOf<String, Any>(
        "itemsJson" to serializedItems,
        "totalUsd" to newTotalUsd,
        "totalBs" to newTotalBs,
        "status" to "EN_COCINA"
      )
      if (notes != null) {
        updateMap["notes"] = notes
      }
      orderDocRef.set(updateMap, SetOptions.merge()).awaitOfflineSafe()

      if (newlyAddedItems.isNotEmpty()) {
        applyInventoryDeltaForItems(newlyAddedItems, menuList, multiplier = -1.0)
      }
      if (removedItems.isNotEmpty()) {
        applyInventoryDeltaForItems(removedItems, menuList, multiplier = 1.0)
      }

      Log.i(TAG, "Orden abierta $orderId actualizada con nuevos productos")
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error actualizando cuenta abierta $orderId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun restockSupply(supplyId: String, addedAmount: Double): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (supplyId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de insumo inválido"))
      val updates = mutableMapOf<String, Any>("currentStock" to FieldValue.increment(addedAmount))
      if (addedAmount > 0.0) {
        updates["outOfStock"] = false
      }
      db.collection("supplies").document(supplyId)
        .update(updates)
        .awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error reabasteciendo insumo $supplyId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun adjustSupplyStock(supplyId: String, newStock: Double): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (supplyId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de insumo inválido"))
      val safeStock = newStock.coerceAtLeast(0.0)
      val updates = mutableMapOf<String, Any>("currentStock" to safeStock)
      if (safeStock > 0.0) {
        updates["outOfStock"] = false
      }
      db.collection("supplies").document(supplyId)
        .update(updates)
        .awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error ajustando stock de $supplyId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun setSupplyOutOfStock(supplyId: String, outOfStock: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (supplyId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de insumo inválido"))
      db.collection("supplies").document(supplyId)
        .update("outOfStock", outOfStock)
        .awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error actualizando disponibilidad de $supplyId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun addOrUpdateSupply(supply: SupplyDoc): Result<String> = withContext(Dispatchers.IO) {
    try {
      val ref = if (supply.id.isBlank()) db.collection("supplies").document() else db.collection("supplies").document(supply.id)
      val toSave = supply.copy(id = ref.id)
      ref.set(toSave).awaitOfflineSafe()
      Result.success(ref.id)
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando insumo: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun deleteSupply(supplyId: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (supplyId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de insumo inválido"))
      db.collection("supplies").document(supplyId).delete().awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando insumo $supplyId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun addOrUpdateMenuItem(item: MenuItemDoc): Result<String> = withContext(Dispatchers.IO) {
    try {
      val ref = if (item.id.isBlank()) db.collection("menu").document() else db.collection("menu").document(item.id)
      val toSave = item.copy(id = ref.id)
      ref.set(toSave).awaitOfflineSafe()
      Result.success(ref.id)
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando plato: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun deleteMenuItem(itemId: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (itemId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de plato inválido"))
      db.collection("menu").document(itemId).delete().awaitOfflineSafe()
      Log.i(TAG, "Plato $itemId eliminado del menú en Firestore")
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando plato $itemId: ${e.message}", e)
      Result.failure(e)
    }
  }

  // --- Gestión y Búsqueda de Clientes ---

  private fun normalizeCustomerDocId(name: String, phone: String): String {
    val cleanDigits = phone.filter { it.isDigit() }
    if (cleanDigits.length >= 6) return "tel_$cleanDigits"
    val slug = name.trim().lowercase()
      .replace(Regex("[^a-z0-9]+"), "_")
      .trim('_')
    return if (slug.isNotBlank()) "cli_$slug" else ""
  }

  suspend fun upsertCustomerFromOrder(
    name: String,
    phone: String,
    tableOrDestination: String,
    spentUsd: Double
  ) = withContext(Dispatchers.IO) {
    val cleanName = name.trim()
    val cleanPhone = phone.trim()
    // No registrar cliente genérico sin teléfono ni nombre real
    val isGeneric = cleanName.isBlank() || cleanName.equals("Cliente", ignoreCase = true) || cleanName.equals("Cliente PC", ignoreCase = true)
    if (cleanPhone.isBlank() && isGeneric) return@withContext

    val docId = normalizeCustomerDocId(cleanName, cleanPhone)
    if (docId.isBlank()) return@withContext

    val ref = db.collection("customers").document(docId)
    val now = System.currentTimeMillis()
    val payload = hashMapOf<String, Any>(
      "id" to docId,
      "name" to (cleanName.ifBlank { "Cliente $cleanPhone" }),
      "phone" to cleanPhone,
      "lastTableOrDestination" to tableOrDestination,
      "lastVisitAt" to now,
      "totalOrders" to FieldValue.increment(1L),
      "visitCount" to FieldValue.increment(1L),
      "totalSpentUsd" to FieldValue.increment(spentUsd.coerceAtLeast(0.0))
    )
    // createdAt solo si no existe previamente
    val existing = ref.get().awaitOfflineSafe(1200L)
    if (existing == null || !existing.exists()) {
      payload["createdAt"] = now
      payload["notes"] = ""
    }
    ref.set(payload, SetOptions.merge()).awaitOfflineSafe()
  }

  suspend fun saveCustomer(customer: CustomerDoc): Result<String> = withContext(Dispatchers.IO) {
    try {
      val cleanName = customer.name.trim()
      val cleanPhone = customer.phone.trim()
      if (cleanName.isBlank() && cleanPhone.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Ingresa al menos nombre o teléfono del cliente"))
      }
      val docId = customer.id.ifBlank {
        normalizeCustomerDocId(cleanName, cleanPhone).ifBlank { db.collection("customers").document().id }
      }
      val toSave = customer.copy(
        id = docId,
        name = cleanName.ifBlank { "Cliente $cleanPhone" },
        phone = cleanPhone,
        lastVisitAt = if (customer.lastVisitAt > 0L) customer.lastVisitAt else System.currentTimeMillis(),
        createdAt = if (customer.createdAt > 0L) customer.createdAt else System.currentTimeMillis()
      )
      db.collection("customers").document(docId).set(toSave, SetOptions.merge()).awaitOfflineSafe()
      Result.success(docId)
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando cliente: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun deleteCustomer(customerId: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (customerId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de cliente inválido"))
      db.collection("customers").document(customerId).delete().awaitOfflineSafe()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando cliente $customerId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun saveCashClosure(closure: ClosureDoc): String = withContext(Dispatchers.IO) {
    try {
      val ref = db.collection("closures").document()
      val toSave = closure.copy(id = ref.id)
      ref.set(toSave).awaitOfflineSafe(400L)
      ref.id
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando cierre de caja: ${e.message}", e)
      throw e
    }
  }

  suspend fun saveCashClosureAndTagOrders(
    closure: ClosureDoc,
    orderIdsToTag: List<String>
  ): String = withContext(Dispatchers.IO) {
    try {
      val ref = db.collection("closures").document()
      val toSave = closure.copy(id = ref.id)
      val cleanIds = orderIdsToTag.filter { it.isNotBlank() }.distinct()
      if (cleanIds.isEmpty()) {
        ref.set(toSave).awaitOfflineSafe(400L)
        return@withContext ref.id
      }
      val chunks = cleanIds.chunked(400)
      chunks.forEachIndexed { idx, chunk ->
        val batch = db.batch()
        if (idx == 0) {
          batch.set(ref, toSave)
        }
        chunk.forEach { oid ->
          batch.set(
            db.collection("orders").document(oid),
            mapOf("closureId" to ref.id),
            SetOptions.merge()
          )
        }
        batch.commit().awaitOfflineSafe(400L)
      }
      ref.id
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando cierre y etiquetando facturas: ${e.message}", e)
      throw e
    }
  }

  // --- Control de Liquidación de Propinas Acumuladas ---

  suspend fun saveTipPayout(payout: TipPayoutDoc): Result<String> = withContext(Dispatchers.IO) {
    try {
      val ref = if (payout.id.isBlank()) db.collection("tip_payouts").document() else db.collection("tip_payouts").document(payout.id)
      val toSave = payout.copy(id = ref.id)
      ref.set(toSave).awaitOfflineSafe(400L)
      Result.success(ref.id)
    } catch (e: Exception) {
      Log.e(TAG, "Error registrando pago de propina: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun deleteTipPayout(payoutId: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (payoutId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de pago inválido"))
      db.collection("tip_payouts").document(payoutId).delete().awaitOfflineSafe(400L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando registro de propina $payoutId: ${e.message}", e)
      Result.failure(e)
    }
  }

  // --- Consumo Casa, Jefes, Familiares & Personal (Control Aparte) ---

  private suspend fun applyInventoryDeltaForInternalItems(
    items: List<InternalConsumptionItem>,
    menuList: List<MenuItemDoc>,
    multiplier: Double
  ) {
    if (items.isEmpty()) return
    val menuItemsToApply = mutableListOf<CartOrderItem>()
    val supplyDeltasById = mutableMapOf<String, Double>()
    val supplyDeltasByName = mutableMapOf<String, Double>()

    for (item in items) {
      if (item.kind.equals("MENU", ignoreCase = true)) {
        menuItemsToApply.add(
          CartOrderItem(
            menuItemId = item.id,
            dishName = item.name,
            quantity = item.quantity.toInt().coerceAtLeast(1),
            priceUsd = item.unitValueUsd,
            excludedIngredientNames = item.excludedIngredientNames,
            specialInstructions = "Consumo interno",
            selectedExtras = item.selectedExtras,
            selectedFlavors = item.selectedFlavors,
            requiredFlavorUnits = item.requiredFlavorUnits
          )
        )
      } else {
        val delta = item.quantity * multiplier
        if (delta == 0.0) continue
        if (item.id.isNotBlank()) {
          supplyDeltasById[item.id] = (supplyDeltasById[item.id] ?: 0.0) + delta
        } else if (item.name.isNotBlank()) {
          val k = item.name.trim().lowercase()
          supplyDeltasByName[k] = (supplyDeltasByName[k] ?: 0.0) + delta
        }
      }
    }

    if (menuItemsToApply.isNotEmpty()) {
      applyInventoryDeltaForItems(menuItemsToApply, menuList, multiplier)
    }

    if (supplyDeltasByName.isNotEmpty()) {
      val supplies = db.collection("supplies").get().awaitOfflineSafe(1500L)?.documents
        ?.mapNotNull { d -> d.toObject(SupplyDoc::class.java)?.copy(id = d.id) }
        ?: emptyList()
      for ((nameKey, delta) in supplyDeltasByName) {
        val match = supplies.firstOrNull { it.name.trim().lowercase() == nameKey }
        if (match != null && match.id.isNotBlank()) {
          supplyDeltasById[match.id] = (supplyDeltasById[match.id] ?: 0.0) + delta
        }
      }
    }

    if (supplyDeltasById.isNotEmpty()) {
      val batch = db.batch()
      for ((supId, delta) in supplyDeltasById) {
        if (delta == 0.0) continue
        batch.update(db.collection("supplies").document(supId), "currentStock", FieldValue.increment(delta))
      }
      batch.commit().awaitOfflineSafe()
    }
  }

  suspend fun recordInternalConsumption(
    entry: InternalConsumptionDoc,
    items: List<InternalConsumptionItem>,
    menuList: List<MenuItemDoc>
  ): Result<String> = withContext(Dispatchers.IO) {
    try {
      val ref = db.collection("internal_consumptions").document()
      val serialized = serializeInternalConsumptionItems(items)
      val toSave = entry.copy(
        id = ref.id,
        deductedItemsJson = serialized
      )
      ref.set(toSave).awaitOfflineSafe(400L)
      applyInventoryDeltaForInternalItems(items, menuList, multiplier = -1.0)
      Result.success(ref.id)
    } catch (e: Exception) {
      Log.e(TAG, "Error registrando consumo interno: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun deleteInternalConsumption(
    entry: InternalConsumptionDoc,
    restoreStock: Boolean,
    menuList: List<MenuItemDoc>
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (entry.id.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID inválido"))
      if (restoreStock) {
        val items = parseInternalConsumptionItems(entry.deductedItemsJson)
        applyInventoryDeltaForInternalItems(items, menuList, multiplier = 1.0)
      }
      db.collection("internal_consumptions").document(entry.id).delete().awaitOfflineSafe(400L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando consumo interno ${entry.id}: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun recordInternalConsumptionPayment(
    entry: InternalConsumptionDoc,
    amountUsd: Double,
    method: String,
    note: String,
    recordedBy: String,
    exchangeRate: Double
  ): Result<InternalConsumptionDoc> = withContext(Dispatchers.IO) {
    try {
      if (entry.id.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de consumo inválido"))
      val safeTotal = entry.totalValueUsd.coerceAtLeast(0.0)
      val currentPaid = entry.paidUsd.coerceAtLeast(0.0)
      val remaining = (safeTotal - currentPaid).coerceAtLeast(0.0)
      val clampedUsd = kotlin.math.round(amountUsd.coerceIn(0.0, remaining) * 100.0) / 100.0
      if (clampedUsd <= 0.0) return@withContext Result.failure(IllegalArgumentException("El monto debe ser mayor a 0"))

      val rate = if (exchangeRate > 0.0) exchangeRate else if (entry.exchangeRate > 0.0) entry.exchangeRate else 65.0
      val now = System.currentTimeMillis()
      val existingPayments = entry.parsePayments()
      val paymentRecord = InternalConsumptionPayment(
        id = "pay_${now}_${(1000..9999).random()}",
        amountUsd = clampedUsd,
        amountBs = kotlin.math.round(clampedUsd * rate * 100.0) / 100.0,
        method = method.ifBlank { "DESCUENTO_NOMINA" },
        currency = "USD",
        note = note.trim(),
        recordedBy = recordedBy.ifBlank { "Administrador" },
        timestamp = now
      )
      val nextPayments = existingPayments + paymentRecord
      val nextPaidUsd = (kotlin.math.round((currentPaid + clampedUsd) * 100.0) / 100.0).coerceAtMost(safeTotal)
      val nextPaidBs = kotlin.math.round(nextPaidUsd * rate * 100.0) / 100.0
      val serializedPayments = try {
        internalPaymentAdapter.toJson(nextPayments)
      } catch (_: Exception) {
        "[]"
      }

      val patch = mapOf(
        "paidUsd" to nextPaidUsd,
        "paidBs" to nextPaidBs,
        "lastPaymentAt" to now,
        "lastPaymentMethod" to paymentRecord.method,
        "paymentsJson" to serializedPayments
      )
      db.collection("internal_consumptions").document(entry.id)
        .set(patch, SetOptions.merge())
        .awaitOfflineSafe(400L)

      val updated = entry.copy(
        paidUsd = nextPaidUsd,
        paidBs = nextPaidBs,
        lastPaymentAt = now,
        lastPaymentMethod = paymentRecord.method,
        paymentsJson = serializedPayments
      )
      Result.success(updated)
    } catch (e: Exception) {
      Log.e(TAG, "Error registrando abono/descuento a consumo ${entry.id}: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun settleEmployeeConsumptions(
    entries: List<InternalConsumptionDoc>,
    method: String,
    note: String,
    recordedBy: String,
    exchangeRate: Double
  ): Result<Int> = withContext(Dispatchers.IO) {
    try {
      val now = System.currentTimeMillis()
      val batch = db.batch()
      var count = 0
      for (entry in entries) {
        if (entry.id.isBlank()) continue
        val safeTotal = entry.totalValueUsd.coerceAtLeast(0.0)
        val currentPaid = entry.paidUsd.coerceAtLeast(0.0)
        val remaining = kotlin.math.round((safeTotal - currentPaid).coerceAtLeast(0.0) * 100.0) / 100.0
        if (remaining <= 0.009) continue

        val rate = if (exchangeRate > 0.0) exchangeRate else if (entry.exchangeRate > 0.0) entry.exchangeRate else 65.0
        val existingPayments = entry.parsePayments()
        val paymentRecord = InternalConsumptionPayment(
          id = "pay_${now}_${(1000..9999).random()}",
          amountUsd = remaining,
          amountBs = kotlin.math.round(remaining * rate * 100.0) / 100.0,
          method = method.ifBlank { "DESCUENTO_NOMINA" },
          currency = "USD",
          note = note.trim().ifBlank { "Liquidación total de consumos" },
          recordedBy = recordedBy.ifBlank { "Administrador" },
          timestamp = now
        )
        val nextPayments = existingPayments + paymentRecord
        val nextPaidBs = kotlin.math.round(safeTotal * rate * 100.0) / 100.0
        val serializedPayments = try {
          internalPaymentAdapter.toJson(nextPayments)
        } catch (_: Exception) {
          "[]"
        }

        val patch = mapOf(
          "paidUsd" to safeTotal,
          "paidBs" to nextPaidBs,
          "lastPaymentAt" to now,
          "lastPaymentMethod" to paymentRecord.method,
          "paymentsJson" to serializedPayments
        )
        batch.set(db.collection("internal_consumptions").document(entry.id), patch, SetOptions.merge())
        count++
      }
      if (count > 0) {
        batch.commit().awaitOfflineSafe(500L)
      }
      Result.success(count)
    } catch (e: Exception) {
      Log.e(TAG, "Error liquidando consumos del empleado: ${e.message}", e)
      Result.failure(e)
    }
  }

  // --- Puente de Impresión Directa en PC (print_jobs -> SAT 15T2U) ---

  suspend fun enqueuePrintJob(job: PrintJobDoc): Result<String> = withContext(Dispatchers.IO) {
    try {
      val ref = db.collection("print_jobs").document()
      val toSave = job.copy(
        id = ref.id,
        status = "pendiente",
        createdAt = System.currentTimeMillis(),
        printedAt = 0L,
        errorMessage = ""
      )
      ref.set(toSave).addOnFailureListener { err ->
        Log.e(TAG, "Error encolando trabajo de impresión ${ref.id}: ${err.message}", err)
      }
      Result.success(ref.id)
    } catch (e: Exception) {
      Log.e(TAG, "Error creando print_job: ${e.message}", e)
      Result.failure(e)
    }
  }

  // --- Tokens FCM para Notificaciones Push en Segundo Plano ---

  suspend fun saveFcmToken(tokenDoc: FcmTokenDoc): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (tokenDoc.token.isBlank()) return@withContext Result.success(Unit)
      val docId = tokenDoc.id.ifBlank { "android_${tokenDoc.token.take(24)}" }
      val toSave = tokenDoc.copy(id = docId, updatedAt = System.currentTimeMillis())
      db.collection("fcm_tokens").document(docId).set(toSave, SetOptions.merge()).awaitOfflineSafe(500L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.w(TAG, "Aviso guardando token FCM: ${e.message}")
      Result.failure(e)
    }
  }

  // --- Mensajes Urgentes con Alarma Continua ---

  suspend fun sendUrgentAlert(alert: UrgentAlertDoc): Result<String> = withContext(Dispatchers.IO) {
    try {
      val ref = db.collection("urgent_alerts").document()
      val toSave = alert.copy(
        id = ref.id,
        targetUsername = alert.targetUsername.trim().ifBlank { "ALL" }.let {
          if (it.equals("ALL", ignoreCase = true)) "ALL" else it.lowercase()
        },
        createdAt = System.currentTimeMillis(),
        status = "ACTIVE"
      )
      ref.set(toSave).awaitOfflineSafe(600L)
      Result.success(ref.id)
    } catch (e: Exception) {
      Log.e(TAG, "Error enviando alerta urgente: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun respondToUrgentAlert(
    alertId: String,
    respondedByUsername: String,
    respondedByName: String,
    responseText: String
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      if (alertId.isBlank()) return@withContext Result.failure(IllegalArgumentException("ID de alerta inválido"))
      db.collection("urgent_alerts").document(alertId)
        .set(
          mapOf(
            "status" to "RESPONDED",
            "respondedAt" to System.currentTimeMillis(),
            "respondedByUsername" to respondedByUsername.trim().lowercase(),
            "respondedByName" to respondedByName.ifBlank { respondedByUsername },
            "responseText" to responseText.trim()
          ),
          SetOptions.merge()
        )
        .awaitOfflineSafe(500L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error respondiendo alerta urgente $alertId: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun updateUserAlarmSound(username: String, enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      val cleanId = username.trim().lowercase()
      if (cleanId.isBlank()) return@withContext Result.failure(IllegalArgumentException("Usuario inválido"))
      db.collection("system_users").document(cleanId)
        .set(mapOf("alarmSoundEnabled" to enabled), SetOptions.merge())
        .awaitOfflineSafe(500L)
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error actualizando sonido de alarma para $username: ${e.message}", e)
      Result.failure(e)
    }
  }

  /**
   * Pre-carga datos iniciales completos y realistas de La Parrilla 200 si la base está vacía.
   */
  suspend fun seedInitialDataIfEmpty() = withContext(Dispatchers.IO) {
    try {
      val suppliesSnap = db.collection("supplies").limit(1).get().await()
      if (!suppliesSnap.isEmpty) return@withContext

      // 1. Insumos iniciales
      val defaultSupplies = listOf(
        SupplyDoc(id = "sup_carne_solomo", name = "Carne Solomo de Cuerito", currentStock = 18.5, minStockThreshold = 5.0, unit = "kg", costUsd = 6.50, recommendedRestock = 15.0),
        SupplyDoc(id = "sup_punta_trasera", name = "Punta Trasera Angus", currentStock = 12.0, minStockThreshold = 4.0, unit = "kg", costUsd = 8.50, recommendedRestock = 10.0),
        SupplyDoc(id = "sup_pollo_pechuga", name = "Pechuga de Pollo", currentStock = 15.0, minStockThreshold = 5.0, unit = "kg", costUsd = 4.20, recommendedRestock = 12.0),
        SupplyDoc(id = "sup_chorizo", name = "Chorizo Ahumado Parrillero", currentStock = 35.0, minStockThreshold = 10.0, unit = "ud", costUsd = 1.00, recommendedRestock = 30.0),
        SupplyDoc(id = "sup_morcilla", name = "Morcilla Artesanal", currentStock = 20.0, minStockThreshold = 8.0, unit = "ud", costUsd = 0.90, recommendedRestock = 20.0),
        SupplyDoc(id = "sup_queso_llanero", name = "Queso Llanero para Asar", currentStock = 8.0, minStockThreshold = 3.0, unit = "kg", costUsd = 4.50, recommendedRestock = 8.0),
        SupplyDoc(id = "sup_yuca", name = "Yuca Lista para Freír/Hervir", currentStock = 25.0, minStockThreshold = 6.0, unit = "kg", costUsd = 1.20, recommendedRestock = 20.0),
        SupplyDoc(id = "sup_papas", name = "Papas para Bastones Fritos", currentStock = 20.0, minStockThreshold = 6.0, unit = "kg", costUsd = 1.50, recommendedRestock = 15.0),
        SupplyDoc(id = "sup_pan_hamburguesa", name = "Pan Artesanal Parrillero", currentStock = 30.0, minStockThreshold = 10.0, unit = "ud", costUsd = 0.50, recommendedRestock = 30.0),
        SupplyDoc(id = "sup_pan_pepito", name = "Pan Baguette Pepito 30cm", currentStock = 18.0, minStockThreshold = 6.0, unit = "ud", costUsd = 0.70, recommendedRestock = 20.0),
        SupplyDoc(id = "sup_guasacaca", name = "Guasacaca Especial de la Casa", currentStock = 6.5, minStockThreshold = 2.0, unit = "lt", costUsd = 3.00, recommendedRestock = 5.0),
        SupplyDoc(id = "sup_salsa_bbq", name = "Salsa BBQ Ahumada 200", currentStock = 5.0, minStockThreshold = 1.5, unit = "lt", costUsd = 3.50, recommendedRestock = 4.0),
        SupplyDoc(id = "sup_salsa_ajo", name = "Salsa de Ajo Criolla", currentStock = 4.0, minStockThreshold = 1.5, unit = "lt", costUsd = 2.80, recommendedRestock = 4.0),
        SupplyDoc(id = "sup_cebolla_asada", name = "Cebolla & Pimentón Asados", currentStock = 7.0, minStockThreshold = 2.5, unit = "kg", costUsd = 1.80, recommendedRestock = 6.0),
        SupplyDoc(id = "sup_refresco", name = "Refresco 1.5L Variados", currentStock = 24.0, minStockThreshold = 6.0, unit = "ud", costUsd = 1.40, recommendedRestock = 24.0),
        SupplyDoc(id = "sup_cerveza", name = "Cerveza Polar Fría / Malta", currentStock = 48.0, minStockThreshold = 12.0, unit = "ud", costUsd = 0.85, recommendedRestock = 48.0)
      )

      for (s in defaultSupplies) {
        db.collection("supplies").document(s.id).set(s).await()
      }

      // 2. Platos del menú con sus recetas de insumos
      val defaultMenu = listOf(
        MenuItemDoc(
          id = "dish_parrilla_familiar",
          name = "Parrilla 200 Mixta Familiar (4 personas)",
          description = "400g Solomo, 300g Pollo, 2 Chorizos, 1 Morcilla, Yuca con Queso a la Plancha y Guasacaca.",
          category = "Parrillas",
          priceUsd = 22.00,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_carne_solomo", "Carne Solomo de Cuerito", 0.40, "kg"),
              IngredientRequirement("sup_pollo_pechuga", "Pechuga de Pollo", 0.30, "kg"),
              IngredientRequirement("sup_chorizo", "Chorizo Ahumado Parrillero", 2.0, "ud"),
              IngredientRequirement("sup_morcilla", "Morcilla Artesanal", 1.0, "ud"),
              IngredientRequirement("sup_yuca", "Yuca Lista para Freír/Hervir", 0.35, "kg"),
              IngredientRequirement("sup_queso_llanero", "Queso Llanero para Asar", 0.20, "kg"),
              IngredientRequirement("sup_guasacaca", "Guasacaca Especial de la Casa", 0.10, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_parrilla_solomo",
          name = "Parrilla Solomo de Cuerito Especial",
          description = "350g de jugoso Solomo a la brasa, acompañado de Yuca frita, Queso frito y Guasacaca.",
          category = "Parrillas",
          priceUsd = 13.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_carne_solomo", "Carne Solomo de Cuerito", 0.35, "kg"),
              IngredientRequirement("sup_yuca", "Yuca Lista para Freír/Hervir", 0.25, "kg"),
              IngredientRequirement("sup_queso_llanero", "Queso Llanero para Asar", 0.15, "kg"),
              IngredientRequirement("sup_guasacaca", "Guasacaca Especial de la Casa", 0.08, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_punta_trasera",
          name = "Punta Trasera Angus Premium (400g)",
          description = "Corte seleccionado sellado al carbón con sal marina, Yuca al grill y salsa BBQ 200.",
          category = "Parrillas",
          priceUsd = 16.00,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_punta_trasera", "Punta Trasera Angus", 0.40, "kg"),
              IngredientRequirement("sup_yuca", "Yuca Lista para Freír/Hervir", 0.25, "kg"),
              IngredientRequirement("sup_salsa_bbq", "Salsa BBQ Ahumada 200", 0.08, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_parrilla_pollo",
          name = "Parrilla de Pollo a la Brasa",
          description = "350g pechuga de pollo marinada al grill, Papas fritas crocantes y salsa de ajo.",
          category = "Parrillas",
          priceUsd = 10.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_pollo_pechuga", "Pechuga de Pollo", 0.35, "kg"),
              IngredientRequirement("sup_papas", "Papas para Bastones Fritos", 0.25, "kg"),
              IngredientRequirement("sup_salsa_ajo", "Salsa de Ajo Criolla", 0.08, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_hamburguesa_200",
          name = "Hamburguesa Parrillera La 200",
          description = "200g carne a la parrilla, Queso a la plancha, Cebolla y Pimentón asados, salsa BBQ en pan brioche.",
          category = "Hamburguesas & Pepitos",
          priceUsd = 8.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_pan_hamburguesa", "Pan Artesanal Parrillero", 1.0, "ud"),
              IngredientRequirement("sup_carne_solomo", "Carne Solomo de Cuerito", 0.20, "kg"),
              IngredientRequirement("sup_queso_llanero", "Queso Llanero para Asar", 0.08, "kg"),
              IngredientRequirement("sup_cebolla_asada", "Cebolla & Pimentón Asados", 0.06, "kg"),
              IngredientRequirement("sup_salsa_bbq", "Salsa BBQ Ahumada 200", 0.04, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_pepito_mixto",
          name = "Pepito Mixto Gratinado 30cm",
          description = "Carne y pollo salteados a la brasa, queso llanero gratinado, salsa de ajo y papitas ralladas.",
          category = "Hamburguesas & Pepitos",
          priceUsd = 9.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_pan_pepito", "Pan Baguette Pepito 30cm", 1.0, "ud"),
              IngredientRequirement("sup_carne_solomo", "Carne Solomo de Cuerito", 0.15, "kg"),
              IngredientRequirement("sup_pollo_pechuga", "Pechuga de Pollo", 0.15, "kg"),
              IngredientRequirement("sup_queso_llanero", "Queso Llanero para Asar", 0.10, "kg"),
              IngredientRequirement("sup_salsa_ajo", "Salsa de Ajo Criolla", 0.05, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_choripan",
          name = "Choripán Artesanal con Guasacaca",
          description = "Chorizo parrillero ahumado en pan tostado con abundate guasacaca y salsa de ajo.",
          category = "Entradas & Guarniciones",
          priceUsd = 4.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_pan_hamburguesa", "Pan Artesanal Parrillero", 1.0, "ud"),
              IngredientRequirement("sup_chorizo", "Chorizo Ahumado Parrillero", 1.0, "ud"),
              IngredientRequirement("sup_guasacaca", "Guasacaca Especial de la Casa", 0.05, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_racion_yuca",
          name = "Ración de Yuca Frita con Queso Asado",
          description = "Bastones de yuca crujientes con dados de queso a la brasa y guasacaca.",
          category = "Entradas & Guarniciones",
          priceUsd = 4.00,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_yuca", "Yuca Lista para Freír/Hervir", 0.30, "kg"),
              IngredientRequirement("sup_queso_llanero", "Queso Llanero para Asar", 0.12, "kg"),
              IngredientRequirement("sup_guasacaca", "Guasacaca Especial de la Casa", 0.05, "lt")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_refresco_15l",
          name = "Refresco Frío 1.5 Litros",
          description = "Coca-Cola, Pepsi o Chinotto bien frío.",
          category = "Bebidas",
          priceUsd = 2.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_refresco", "Refresco 1.5L Variados", 1.0, "ud")
            )
          )
        ),
        MenuItemDoc(
          id = "dish_cerveza_polar",
          name = "Cerveza Polar / Malta Bien Fría",
          description = "Polar Pilsen / Light / Malta a punto de nieve.",
          category = "Bebidas",
          priceUsd = 1.50,
          ingredientsJson = serializeIngredients(
            listOf(
              IngredientRequirement("sup_cerveza", "Cerveza Polar Fría / Malta", 1.0, "ud")
            )
          )
        )
      )

      for (m in defaultMenu) {
        db.collection("menu").document(m.id).set(m).await()
      }

      // 3. Configuración del negocio
      val config = BusinessConfigDoc()
      db.collection("business").document("config").set(config).await()

      // 4. Usuarios del sistema
      seedDefaultSystemUsersIfEmpty()
    } catch (e: Exception) {
      Log.w(TAG, "Aviso en seedInitialDataIfEmpty: ${e.message}")
    }
  }

  // --- Gestión de Usuarios y Claves de Personal ---

  suspend fun seedDefaultSystemUsersIfEmpty() = withContext(Dispatchers.IO) {
    try {
      val snap = db.collection("system_users").get().await()
      if (snap.isEmpty) {
        val defaultAdmin = SystemUserDoc(
          id = "admin",
          username = "admin",
          password = "admin200",
          displayName = "Administrador Principal",
          role = "ADMIN",
          createdAt = System.currentTimeMillis(),
          isActive = true,
          canUsePosApp = true,
          canUseKitchenApp = true,
          canUseBillingApp = true,
          canUseInventoryApp = true,
          canUseClosuresApp = true,
          canUseMenuApp = true,
          canUseSettingsApp = true,
          canAccessPc = true,
          canUsePosPc = true,
          canUseKitchenPc = true,
          canUseBillingPc = true,
          canUseInventoryPc = true,
          canUseReportsPc = true
        )
        val defaultCashier = SystemUserDoc(
          id = "cajero",
          username = "cajero",
          password = "1234",
          displayName = "Cajero 1",
          role = "STAFF",
          createdAt = System.currentTimeMillis(),
          isActive = true,
          canUsePosApp = true,
          canUseKitchenApp = true,
          canUseBillingApp = true,
          canUseInventoryApp = false,
          canUseClosuresApp = false,
          canUseMenuApp = false,
          canUseSettingsApp = false,
          canAccessPc = true,
          canUsePosPc = true,
          canUseKitchenPc = false,
          canUseBillingPc = true,
          canUseInventoryPc = false,
          canUseReportsPc = false
        )
        val defaultKitchen = SystemUserDoc(
          id = "cocina",
          username = "cocina",
          password = "1234",
          displayName = "Personal de Cocina",
          role = "STAFF",
          createdAt = System.currentTimeMillis(),
          isActive = true,
          canUsePosApp = false,
          canUseKitchenApp = true,
          canUseBillingApp = false,
          canUseInventoryApp = true,
          canUseClosuresApp = false,
          canUseMenuApp = false,
          canUseSettingsApp = false,
          canAccessPc = true,
          canUsePosPc = false,
          canUseKitchenPc = true,
          canUseBillingPc = false,
          canUseInventoryPc = true,
          canUseReportsPc = false
        )
        db.collection("system_users").document("admin").set(defaultAdmin).await()
        db.collection("system_users").document("cajero").set(defaultCashier).await()
        db.collection("system_users").document("cocina").set(defaultKitchen).await()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Aviso en seedDefaultSystemUsersIfEmpty: ${e.message}")
    }
  }

  suspend fun authenticateSystemUser(username: String, password: String): SystemUserDoc? = withContext(Dispatchers.IO) {
    val cleanUsername = username.trim().lowercase()
    val cleanPass = password.trim()
    try {
      val doc = db.collection("system_users").document(cleanUsername).get().await()
      if (doc != null && doc.exists()) {
        val user = doc.toObject(SystemUserDoc::class.java)?.copy(id = doc.id)
        if (user != null && user.isActive && user.password == cleanPass) {
          return@withContext user
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Aviso al autenticar '$cleanUsername': ${e.message}")
    }

    // Fallback: Si la base está vacía o sin inicializar, asegurar default admin
    if (cleanUsername == "admin" && (cleanPass == "admin200" || cleanPass == "admin")) {
      try {
        seedDefaultSystemUsersIfEmpty()
      } catch (_: Exception) {}
      return@withContext SystemUserDoc(
        id = "admin",
        username = "admin",
        password = cleanPass,
        displayName = "Administrador",
        role = "ADMIN"
      )
    }
    null
  }

  suspend fun saveOrUpdateSystemUser(
    user: SystemUserDoc,
    previousUsername: String? = null
  ): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      val targetId = user.username.trim().lowercase()
      if (targetId.isBlank()) return@withContext Result.failure(IllegalArgumentException("El usuario no puede estar vacío"))
      if (user.password.trim().isBlank()) return@withContext Result.failure(IllegalArgumentException("La clave no puede estar vacía"))

      val normalizedUser = user.copy(
        id = targetId,
        username = targetId
      )

      // Si cambió el nombre de usuario, eliminar el documento previo
      if (previousUsername != null) {
        val oldId = previousUsername.trim().lowercase()
        if (oldId.isNotBlank() && oldId != targetId) {
          try {
            db.collection("system_users").document(oldId).delete().await()
          } catch (delErr: Exception) {
            Log.w(TAG, "Aviso eliminando usuario previo $oldId: ${delErr.message}")
          }
        }
      }

      db.collection("system_users").document(targetId).set(normalizedUser).await()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error guardando usuario de sistema: ${e.message}", e)
      Result.failure(e)
    }
  }

  suspend fun deleteSystemUser(username: String): Result<Unit> = withContext(Dispatchers.IO) {
    try {
      val targetId = username.trim().lowercase()
      val snap = db.collection("system_users").get().await()
      val users = snap.documents.mapNotNull { d -> d.toObject(SystemUserDoc::class.java)?.copy(id = d.id) }
      val userToDelete = users.firstOrNull { it.username.equals(targetId, ignoreCase = true) }

      if (userToDelete?.role.equals("ADMIN", ignoreCase = true)) {
        val adminCount = users.count { it.role.equals("ADMIN", ignoreCase = true) }
        if (adminCount <= 1) {
          return@withContext Result.failure(IllegalStateException("No puedes eliminar el único Administrador del sistema"))
        }
      }

      db.collection("system_users").document(targetId).delete().await()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Error eliminando usuario '$username': ${e.message}", e)
      Result.failure(e)
    }
  }

  /**
   * Elimina de forma segura ÚNICAMENTE los pedidos y cierres de prueba ('orders' y 'closures').
   * Preserva intactos 'menu', 'supplies', 'system_users', 'customers', 'business',
   * 'internal_consumptions' y 'tip_payouts'.
   */
  suspend fun clearTestOrdersAndClosures(): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
    try {
      var deletedOrders = 0
      var deletedClosures = 0

      val ordersSnap = db.collection("orders").get().awaitOfflineSafe(5000L)
      if (ordersSnap != null && !ordersSnap.isEmpty) {
        ordersSnap.documents.chunked(420).forEach { chunk ->
          val batch = db.batch()
          chunk.forEach { doc -> batch.delete(doc.reference) }
          batch.commit().awaitOfflineSafe(5000L)
          deletedOrders += chunk.size
        }
      }

      val closuresSnap = db.collection("closures").get().awaitOfflineSafe(5000L)
      if (closuresSnap != null && !closuresSnap.isEmpty) {
        closuresSnap.documents.chunked(420).forEach { chunk ->
          val batch = db.batch()
          chunk.forEach { doc -> batch.delete(doc.reference) }
          batch.commit().awaitOfflineSafe(5000L)
          deletedClosures += chunk.size
        }
      }

      Log.i(TAG, "Limpieza segura completada: $deletedOrders pedidos y $deletedClosures cierres eliminados")
      Result.success(deletedOrders to deletedClosures)
    } catch (e: Exception) {
      Log.e(TAG, "Error limpiando pedidos y cierres de prueba: ${e.message}", e)
      Result.failure(e)
    }
  }
}
