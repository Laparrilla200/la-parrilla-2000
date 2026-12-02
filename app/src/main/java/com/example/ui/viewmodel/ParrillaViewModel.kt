package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppThemeMode
import com.example.data.model.BusinessConfigDoc
import com.example.data.model.CartOrderItem
import com.example.data.model.ClosureDoc
import com.example.data.model.ClosureTableEntry
import com.example.data.model.CustomerDoc
import com.example.data.model.FcmTokenDoc
import com.example.data.model.FlavorOptionAvailability
import com.example.data.model.IngredientRequirement
import com.example.data.model.InternalConsumptionDoc
import com.example.data.model.InternalConsumptionItem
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
import com.example.data.model.TvBgMusicTrack
import com.example.data.model.TvCardScale
import com.example.data.model.UrgentAlertDoc
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.printer.ThermalTicketHelper
import com.example.printer.HtmlTicketGenerator
import com.example.printer.PaperWidth
import com.example.printer.ThermalPrinterManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.notification.InventoryNotificationHelper
import com.example.data.notification.KitchenAlertTone
import com.example.data.notification.KitchenNewOrderPlayer
import com.example.data.notification.KitchenTvBgMusicPlayer
import com.example.data.notification.OrderReadyNotificationHelper
import com.example.data.notification.ParrillaFirebaseMessagingService
import com.example.data.notification.UrgentAlarmPlayer
import com.example.data.repository.ParrillaRepository
import com.example.data.session.SessionManager
import com.example.data.web.LocalWebServer
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class AppScreen {
  POS,
  KITCHEN,
  INVENTORY,
  CLOSURES,
  MENU_ADMIN,
  SETTINGS,
  PROFILE,
  AI_ASSISTANT
}

data class RestockItem(
  val supply: SupplyDoc,
  val shortageAmount: Double,
  val toBuyAmount: Double,
  val estimatedCostUsd: Double,
  val estimatedCostBs: Double
)

data class CustomerDebtGroup(
  val groupKey: String,
  val customerName: String,
  val customerPhone: String,
  val orders: List<OrderDoc>,
  val totalDebtUsd: Double,
  val totalDebtBs: Double,
  val oldestTimestamp: Long
)

data class PrintBridgePayload(
  val jobType: String = "OTHER",
  val orderId: String = "",
  val orderNumber: Int = 0,
  val tableOrDestination: String = "",
  val customerName: String = "",
  val itemsSummary: String = "",
  val totalUsd: Double = 0.0,
  val totalBs: Double = 0.0,
  val exchangeRate: Double = 65.0,
  val title: String = "",
  val html58Mm: String = "",
  val html80Mm: String = ""
)

class ParrillaViewModel(
  private val repository: ParrillaRepository,
  context: Context? = null
) : ViewModel() {

  private val sessionManager: SessionManager? = context?.let { SessionManager(it.applicationContext) }
  private val appContext: Context? = context?.applicationContext
  private var connectivityManager: ConnectivityManager? = null
  private var networkCallback: ConnectivityManager.NetworkCallback? = null

  private val _isNetworkOnline = MutableStateFlow(true)
  val isNetworkOnline: StateFlow<Boolean> = _isNetworkOnline.asStateFlow()

  val syncStatus: StateFlow<ParrillaRepository.SyncStatus> = repository.syncStatus

  private val _currentScreen = MutableStateFlow(AppScreen.POS)
  val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

  // Inicializa con la sesión persistida para que NUNCA se cierre de golpe
  private val _currentLoggedUser = MutableStateFlow<SystemUserDoc?>(sessionManager?.getSession())
  val currentLoggedUser: StateFlow<SystemUserDoc?> = _currentLoggedUser.asStateFlow()

  val systemUsers: StateFlow<List<SystemUserDoc>> = repository.observeSystemUsers()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val userProfile: StateFlow<UserProfile?> = _currentLoggedUser.map { user ->
    if (user != null) {
      UserProfile(
        id = user.id,
        userId = user.username,
        email = "@${user.username}",
        displayName = user.displayName,
        role = user.role,
        createdAt = user.createdAt
      )
    } else null
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  // Permite al Administrador simular la vista del Personal de Cocina
  private val _roleViewMode = MutableStateFlow<UserRole?>(null)
  val roleViewMode: StateFlow<UserRole?> = _roleViewMode.asStateFlow()

  val currentEffectiveRole: UserRole
    get() {
      _roleViewMode.value?.let { return it }
      val profileRole = _currentLoggedUser.value?.role
      return if (profileRole.equals("ADMIN", ignoreCase = true)) UserRole.ADMIN else UserRole.STAFF
    }

  val isCurrentUserAdmin: Boolean
    get() = _currentLoggedUser.value?.role.equals("ADMIN", ignoreCase = true)

  fun canUserAccessScreen(screen: AppScreen): Boolean {
    val user = _currentLoggedUser.value ?: return false
    if (user.role.equals("ADMIN", ignoreCase = true)) {
      if (_roleViewMode.value == UserRole.STAFF) {
        return screen in listOf(AppScreen.POS, AppScreen.KITCHEN, AppScreen.PROFILE, AppScreen.AI_ASSISTANT)
      }
      return true
    }
    return when (screen) {
      AppScreen.POS -> user.canUsePosApp
      AppScreen.KITCHEN -> user.canUseKitchenApp
      AppScreen.INVENTORY -> user.canUseInventoryApp
      AppScreen.CLOSURES -> user.canUseClosuresApp
      AppScreen.MENU_ADMIN -> user.canUseMenuApp
      AppScreen.SETTINGS -> user.canUseSettingsApp
      AppScreen.PROFILE -> true
      AppScreen.AI_ASSISTANT -> true
    }
  }

  fun canUserBill(): Boolean {
    val user = _currentLoggedUser.value ?: return false
    if (_roleViewMode.value == UserRole.STAFF && !user.canUseBillingApp) return false
    return user.hasBillingApp()
  }

  // --- Datos en tiempo real de Firestore ---
  val supplies: StateFlow<List<SupplyDoc>> = repository.observeSupplies()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val menuItems: StateFlow<List<MenuItemDoc>> = repository.observeMenu()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  // --- Modo Vista Limpia (oculta barra superior) & Colapso por Scroll + Notificaciones FCM + Tono Cocina ---
  private val _isCleanViewMode = MutableStateFlow(false)
  val isCleanViewMode: StateFlow<Boolean> = _isCleanViewMode.asStateFlow()

  private val _isHeaderCollapsedByScroll = MutableStateFlow(false)
  val isHeaderCollapsedByScroll: StateFlow<Boolean> = _isHeaderCollapsedByScroll.asStateFlow()

  private val _fcmTokenStatus = MutableStateFlow("Listo")
  val fcmTokenStatus: StateFlow<String> = _fcmTokenStatus.asStateFlow()

  private val _selectedKitchenTone = MutableStateFlow(
    KitchenAlertTone.fromId(sessionManager?.getKitchenAlertToneId())
  )
  val selectedKitchenTone: StateFlow<KitchenAlertTone> = _selectedKitchenTone.asStateFlow()

  fun setKitchenAlertTone(tone: KitchenAlertTone) {
    _selectedKitchenTone.value = tone
    sessionManager?.saveKitchenAlertToneId(tone.id)
  }

  fun testKitchenAlertTone(
    isTvMode: Boolean = false,
    toneOverride: KitchenAlertTone = _selectedKitchenTone.value
  ) {
    KitchenNewOrderPlayer.playNewOrderSong(
      context = appContext,
      isTvMode = isTvMode,
      tone = toneOverride,
      forceRestart = true
    )
  }

  fun stopKitchenAlertTone() {
    KitchenNewOrderPlayer.stop()
  }

  // --- Tema Visual (Oscuro / Claro), Escala de Tarjetas TV y Música Ambiental TV ---
  private val _appTheme = MutableStateFlow(
    AppThemeMode.fromId(sessionManager?.getAppThemeId())
  )
  val appTheme: StateFlow<AppThemeMode> = _appTheme.asStateFlow()

  fun setAppTheme(mode: AppThemeMode) {
    _appTheme.value = mode
    sessionManager?.saveAppThemeId(mode.id)
  }

  fun toggleAppTheme() {
    val next = if (_appTheme.value == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
    setAppTheme(next)
  }

  private val _tvCardScale = MutableStateFlow(
    TvCardScale.fromId(sessionManager?.getTvCardScaleId())
  )
  val tvCardScale: StateFlow<TvCardScale> = _tvCardScale.asStateFlow()

  fun setTvCardScale(scale: TvCardScale) {
    _tvCardScale.value = scale
    sessionManager?.saveTvCardScaleId(scale.id)
  }

  private val _hideKitchenSoundBar = MutableStateFlow(
    sessionManager?.getHideKitchenSoundBar() ?: false
  )
  val hideKitchenSoundBar: StateFlow<Boolean> = _hideKitchenSoundBar.asStateFlow()

  fun setHideKitchenSoundBar(hide: Boolean) {
    _hideKitchenSoundBar.value = hide
    sessionManager?.saveHideKitchenSoundBar(hide)
  }

  private val _tvBgMusicEnabled = MutableStateFlow(
    sessionManager?.getTvBgMusicEnabled() ?: false
  )
  val tvBgMusicEnabled: StateFlow<Boolean> = _tvBgMusicEnabled.asStateFlow()

  private val _tvBgMusicTrack = MutableStateFlow(
    TvBgMusicTrack.fromId(sessionManager?.getTvBgMusicTrackId())
  )
  val tvBgMusicTrack: StateFlow<TvBgMusicTrack> = _tvBgMusicTrack.asStateFlow()

  private val _tvBgMusicVolume = MutableStateFlow(
    sessionManager?.getTvBgMusicVolume() ?: 0.35f
  )
  val tvBgMusicVolume: StateFlow<Float> = _tvBgMusicVolume.asStateFlow()

  private val _tvCustomMusicUri = MutableStateFlow(
    sessionManager?.getTvCustomMusicUri() ?: ""
  )
  val tvCustomMusicUri: StateFlow<String> = _tvCustomMusicUri.asStateFlow()

  private val _tvCustomMusicName = MutableStateFlow(
    sessionManager?.getTvCustomMusicName() ?: ""
  )
  val tvCustomMusicName: StateFlow<String> = _tvCustomMusicName.asStateFlow()

  fun setTvBgMusicEnabled(enabled: Boolean) {
    _tvBgMusicEnabled.value = enabled
    sessionManager?.saveTvBgMusicEnabled(enabled)
    if (!enabled) {
      KitchenTvBgMusicPlayer.stop()
    }
  }

  fun setTvBgMusicTrack(track: TvBgMusicTrack) {
    _tvBgMusicTrack.value = track
    sessionManager?.saveTvBgMusicTrackId(track.id)
    if (track == TvBgMusicTrack.NONE) {
      KitchenTvBgMusicPlayer.stop()
    }
  }

  fun setTvBgMusicVolume(volume: Float) {
    val safe = volume.coerceIn(0.05f, 1.0f)
    _tvBgMusicVolume.value = safe
    sessionManager?.saveTvBgMusicVolume(safe)
    KitchenTvBgMusicPlayer.setVolume(safe)
  }

  fun setTvCustomMusic(uri: String, displayName: String) {
    _tvCustomMusicUri.value = uri
    _tvCustomMusicName.value = displayName
    sessionManager?.saveTvCustomMusic(uri, displayName)
    _tvBgMusicTrack.value = TvBgMusicTrack.CUSTOM_FILE
    sessionManager?.saveTvBgMusicTrackId(TvBgMusicTrack.CUSTOM_FILE.id)
    if (!_tvBgMusicEnabled.value) {
      _tvBgMusicEnabled.value = true
      sessionManager?.saveTvBgMusicEnabled(true)
    }
    _userMessage.value = "🎵 Música seleccionada para TV: ${displayName.ifBlank { "Archivo propio" }}"
  }

  fun stopTvBgMusic() {
    KitchenTvBgMusicPlayer.stop()
  }

  // --- Órdenes con soporte para actualización optimista instantánea sin parpadeos de caché ---
  private val pendingOrderPatches = ConcurrentHashMap<String, OrderDoc>()
  private val pendingDeletedOrderIds = ConcurrentHashMap.newKeySet<String>()

  private val _orders = MutableStateFlow<List<OrderDoc>>(emptyList())
  val orders: StateFlow<List<OrderDoc>> = _orders.asStateFlow()

  private val _activeKitchenOrders = MutableStateFlow<List<OrderDoc>>(emptyList())
  val activeKitchenOrders: StateFlow<List<OrderDoc>> = _activeKitchenOrders.asStateFlow()

  private fun applyOptimisticPatchToKitchenList(patched: OrderDoc) {
    _activeKitchenOrders.update { list ->
      val filtered = list.filterNot { it.id == patched.id }
      if (patched.status == "EN_COCINA" || patched.status == "LISTO") {
        (filtered + patched).sortedBy { it.timestamp }
      } else {
        filtered
      }
    }
  }

  // Cuentas activas pendientes de cobro (se quitan al primer toque inmediatamente)
  val unpaidOrders: StateFlow<List<OrderDoc>> = _orders.map { list ->
    list.filter { !it.isPaid && it.status != "CANCELADO" }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private fun currentStartOfTodayMs(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  val todayUnpaidOrders: StateFlow<List<OrderDoc>> = unpaidOrders.map { list ->
    val startOfToday = currentStartOfTodayMs()
    list.filter { it.timestamp >= startOfToday }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val previousDaysDebtGroups: StateFlow<List<CustomerDebtGroup>> = unpaidOrders.map { list ->
    val startOfToday = currentStartOfTodayMs()
    val prevOrders = list.filter { it.timestamp < startOfToday }
    val grouped = prevOrders.groupBy { ord ->
      val phoneDigits = ord.customerPhone.filter { it.isDigit() }
      when {
        phoneDigits.length >= 6 -> "tel_$phoneDigits"
        ord.customerName.isNotBlank() &&
          !ord.customerName.equals("Cliente", ignoreCase = true) &&
          !ord.customerName.equals("Cliente PC", ignoreCase = true) ->
          "cli_${ord.customerName.trim().lowercase()}"
        else -> "ord_${ord.id}"
      }
    }
    grouped.map { (key, ords) ->
      val sortedOrds = ords.sortedByDescending { it.timestamp }
      val bestName = sortedOrds.firstOrNull {
        it.customerName.isNotBlank() && !it.customerName.equals("Cliente", ignoreCase = true)
      }?.customerName ?: sortedOrds.first().customerName.ifBlank { "Cliente" }
      val bestPhone = sortedOrds.firstOrNull { it.customerPhone.isNotBlank() }?.customerPhone ?: ""
      CustomerDebtGroup(
        groupKey = key,
        customerName = bestName,
        customerPhone = bestPhone,
        orders = sortedOrds,
        totalDebtUsd = sortedOrds.sumOf { it.totalUsd },
        totalDebtBs = sortedOrds.sumOf { it.totalBs },
        oldestTimestamp = sortedOrds.minOf { it.timestamp }
      )
    }.sortedByDescending { it.totalDebtUsd }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // Cuentas ya liquidadas / pagadas para control y evitar volver a cobrar
  val paidOrders: StateFlow<List<OrderDoc>> = _orders.map { list ->
    list.filter { it.isPaid && it.status != "CANCELADO" }
      .sortedByDescending { maxOf(it.paidAt, it.timestamp) }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // --- Mensajes Urgentes y Alarma Persistente ---
  val urgentAlerts: StateFlow<List<UrgentAlertDoc>> = repository.observeUrgentAlerts()
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val activeAlarmForMe: StateFlow<UrgentAlertDoc?> = combine(
    urgentAlerts,
    _currentLoggedUser,
    systemUsers
  ) { alerts, loggedUser, usersList ->
    if (loggedUser == null) return@combine null
    val myUsername = loggedUser.username.trim().lowercase()
    val refreshedUser = usersList.firstOrNull { it.username.equals(myUsername, ignoreCase = true) }
    val effectiveUser = refreshedUser ?: loggedUser
    val active = alerts.firstOrNull { alert ->
      if (alert.status != "ACTIVE") return@firstOrNull false
      val target = alert.targetUsername.trim().lowercase()
      val sender = alert.senderUsername.trim().lowercase()
      if (target == "all") {
        sender != myUsername
      } else {
        target == myUsername
      }
    }
    if (active != null && refreshedUser != null && refreshedUser.alarmSoundEnabled != loggedUser.alarmSoundEnabled) {
      val synced = loggedUser.copy(alarmSoundEnabled = refreshedUser.alarmSoundEnabled)
      _currentLoggedUser.value = synced
      sessionManager?.saveSession(synced)
    }
    active
  }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

  // Servidor Web para gestión por Computadora / PC en la red local
  val localWebServer = LocalWebServer(repository)
  private val _webServerUrl = MutableStateFlow(localWebServer.getServerUrl())
  val webServerUrl: StateFlow<String> = _webServerUrl.asStateFlow()

  val closures: StateFlow<List<ClosureDoc>> = repository.observeClosures()
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // --- Control de Facturas por Jornada / Cierre (reinicia en #1 tras cada cierre DIARIO) ---
  private fun computeLastShiftClosureEndMs(closuresList: List<ClosureDoc> = closures.value): Long {
    return closuresList
      .filter { it.closureType.equals("DIARIO", ignoreCase = true) }
      .maxOfOrNull { maxOf(it.endDate, it.timestamp) } ?: 0L
  }

  private fun computeActiveShiftOrders(
    ordersList: List<OrderDoc> = _orders.value,
    closuresList: List<ClosureDoc> = closures.value
  ): List<OrderDoc> {
    val lastEnd = computeLastShiftClosureEndMs(closuresList)
    return ordersList.filter { ord ->
      ord.status != "CANCELADO" &&
        ord.closureId.isNullOrBlank() &&
        ord.timestamp > lastEnd
    }.sortedBy { it.orderNumber }
  }

  private fun computeNextShiftOrderNumber(): Int {
    return (computeActiveShiftOrders().maxOfOrNull { it.orderNumber } ?: 0) + 1
  }

  val lastShiftClosureEndMs: StateFlow<Long> = closures.map { list ->
    computeLastShiftClosureEndMs(list)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

  val activeShiftOrders: StateFlow<List<OrderDoc>> = combine(_orders, closures) { ordersList, closuresList ->
    computeActiveShiftOrders(ordersList, closuresList)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val nextShiftOrderNumber: StateFlow<Int> = activeShiftOrders.map { list ->
    (list.maxOfOrNull { it.orderNumber } ?: 0) + 1
  }.stateIn(viewModelScope, SharingStarted.Eagerly, 1)

  // --- Control de Propinas Acumuladas y Pagos al Personal ---
  val tipPayouts: StateFlow<List<TipPayoutDoc>> = repository.observeTipPayouts()
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val totalAccumulatedTipsUsd: StateFlow<Double> = paidOrders.map { list ->
    list.sumOf { it.tipUsd }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

  val totalTipsPaidUsd: StateFlow<Double> = tipPayouts.map { list ->
    list.sumOf { it.amountUsd }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

  val remainingTipsUsd: StateFlow<Double> = combine(totalAccumulatedTipsUsd, totalTipsPaidUsd) { acc, paid ->
    (acc - paid).coerceAtLeast(0.0)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

  val config: StateFlow<BusinessConfigDoc> = repository.observeConfig()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessConfigDoc())

  val allUsers: StateFlow<List<UserProfile>> = repository.observeAllUsers()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val customers: StateFlow<List<CustomerDoc>> = repository.observeCustomers()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val internalConsumptions: StateFlow<List<InternalConsumptionDoc>> = repository.observeInternalConsumptions()
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val _inventoryInitialTab = MutableStateFlow(0)
  val inventoryInitialTab: StateFlow<Int> = _inventoryInitialTab.asStateFlow()

  // --- Alertas de Inventario Crítico y Recomendaciones de Reabastecimiento ---
  val criticalSupplies: StateFlow<List<SupplyDoc>> = supplies.combine(config) { list, _ ->
    list.filter { it.currentStock <= it.minStockThreshold }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val restockRecommendations: StateFlow<List<RestockItem>> = supplies.combine(config) { list, cfg ->
    list.filter { it.currentStock <= it.minStockThreshold }
      .map { sup ->
        val shortage = (sup.minStockThreshold - sup.currentStock).coerceAtLeast(0.0)
        val toBuy = if (sup.recommendedRestock > 0) sup.recommendedRestock else (shortage + 5.0)
        val costUsd = toBuy * sup.costUsd
        val costBs = costUsd * cfg.exchangeRateUsdToBs
        RestockItem(
          supply = sup,
          shortageAmount = shortage,
          toBuyAmount = toBuy,
          estimatedCostUsd = costUsd,
          estimatedCostBs = costBs
        )
      }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  // --- Carrito de Compras en Punto de Venta ---
  private val _cart = MutableStateFlow<List<CartOrderItem>>(emptyList())
  val cart: StateFlow<List<CartOrderItem>> = _cart.asStateFlow()

  private val _customerName = MutableStateFlow("Cliente")
  val customerName: StateFlow<String> = _customerName.asStateFlow()

  private val _customerPhone = MutableStateFlow("")
  val customerPhone: StateFlow<String> = _customerPhone.asStateFlow()

  private val _tableOrDestination = MutableStateFlow("Mesa 1")
  val tableOrDestination: StateFlow<String> = _tableOrDestination.asStateFlow()

  // --- Diálogo de Ticket Térmico de 48mm ---
  private val _showTicketDialog = MutableStateFlow(false)
  val showTicketDialog: StateFlow<Boolean> = _showTicketDialog.asStateFlow()

  private val _currentTicketTitle = MutableStateFlow("")
  val currentTicketTitle: StateFlow<String> = _currentTicketTitle.asStateFlow()

  private val _currentTicketText = MutableStateFlow("")
  val currentTicketText: StateFlow<String> = _currentTicketText.asStateFlow()

  private val _currentPrintBridgePayload = MutableStateFlow<PrintBridgePayload?>(null)
  val currentPrintBridgePayload: StateFlow<PrintBridgePayload?> = _currentPrintBridgePayload.asStateFlow()

  // Mensaje de éxito / error (Snackbar)
  private val _userMessage = MutableStateFlow<String?>(null)
  val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

  init {
    viewModelScope.launch {
      // 0. Sincronizar órdenes en tiempo real combinando con parches optimistas locales para respuesta inmediata
      launch {
        repository.observeOrders().collect { serverList ->
          val serverIds = serverList.map { it.id }.toSet()
          pendingDeletedOrderIds.removeIf { it !in serverIds }

          val merged = serverList
            .filterNot { pendingDeletedOrderIds.contains(it.id) }
            .map { serverOrder ->
              val patch = pendingOrderPatches[serverOrder.id]
              if (patch != null) {
                val synced = serverOrder.isPaid == patch.isPaid &&
                  serverOrder.status == patch.status &&
                  serverOrder.paymentMethod == patch.paymentMethod &&
                  serverOrder.referenceCode == patch.referenceCode &&
                  serverOrder.paidAt == patch.paidAt &&
                  serverOrder.itemsJson == patch.itemsJson &&
                  (serverOrder.closureId ?: "") == (patch.closureId ?: "") &&
                  kotlin.math.abs(serverOrder.totalUsd - patch.totalUsd) < 0.01 &&
                  kotlin.math.abs(serverOrder.tipUsd - patch.tipUsd) < 0.001
                if (synced) {
                  pendingOrderPatches.remove(serverOrder.id)
                  serverOrder
                } else {
                  patch
                }
              } else {
                serverOrder
              }
            }
          val extraLocalOrders = pendingOrderPatches.values.filter { patch ->
            patch.id.isNotBlank() && patch.id !in serverIds && !pendingDeletedOrderIds.contains(patch.id)
          }
          _orders.value = (extraLocalOrders + merged).sortedByDescending { it.timestamp }
        }
      }

      // 0b. Listener dedicado de baja latencia exclusivamente para Comandas Activas en Cocina (EN_COCINA / LISTO)
      launch {
        repository.observeActiveKitchenOrders().collect { serverActiveList ->
          val serverIds = serverActiveList.map { it.id }.toSet()
          val merged = serverActiveList
            .filterNot { pendingDeletedOrderIds.contains(it.id) }
            .mapNotNull { serverOrder ->
              val patch = pendingOrderPatches[serverOrder.id]
              if (patch != null) {
                val synced = serverOrder.status == patch.status &&
                  serverOrder.isPaid == patch.isPaid &&
                  serverOrder.paymentMethod == patch.paymentMethod &&
                  serverOrder.referenceCode == patch.referenceCode &&
                  serverOrder.itemsJson == patch.itemsJson &&
                  serverOrder.notes == patch.notes
                if (synced) {
                  pendingOrderPatches.remove(serverOrder.id)
                  serverOrder
                } else if (patch.status == "EN_COCINA" || patch.status == "LISTO") {
                  patch
                } else {
                  null
                }
              } else {
                serverOrder
              }
            }
          val extraLocalActive = pendingOrderPatches.values.filter { patch ->
            patch.id.isNotBlank() &&
              patch.id !in serverIds &&
              !pendingDeletedOrderIds.contains(patch.id) &&
              (patch.status == "EN_COCINA" || patch.status == "LISTO")
          }
          _activeKitchenOrders.value = (merged + extraLocalActive).sortedBy { it.timestamp }
        }
      }

      if (appContext != null) {
        ParrillaFirebaseMessagingService.ensureAllChannels(appContext)
        if (_currentLoggedUser.value != null) {
          syncFcmToken()
        }
      }

      // 1. Pre-cargar catálogo de platos e insumos y usuarios del sistema si la base está nueva
      repository.seedInitialDataIfEmpty()
      repository.seedDefaultSystemUsersIfEmpty()

      // 2. Iniciar Servidor Web local para Computadora / PC
      localWebServer.start(viewModelScope)
      _webServerUrl.value = localWebServer.getServerUrl()

      // 2. Iniciar monitoreo de red para reconexión automática de Firestore
      if (appContext != null) {
        try {
          val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
          connectivityManager = cm
          if (cm != null) {
            val activeNet = cm.activeNetwork
            val caps = cm.getNetworkCapabilities(activeNet)
            _isNetworkOnline.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

            val cb = object : ConnectivityManager.NetworkCallback() {
              override fun onAvailable(network: Network) {
                _isNetworkOnline.value = true
                viewModelScope.launch { repository.forceReconnect() }
              }

              override fun onLost(network: Network) {
                val nowActive = cm.activeNetwork
                val nowCaps = cm.getNetworkCapabilities(nowActive)
                _isNetworkOnline.value = nowCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
              }
            }
            networkCallback = cb
            val req = NetworkRequest.Builder()
              .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
              .build()
            cm.registerNetworkCallback(req, cb)
          }
        } catch (_: Exception) {}
      }

      // 3. Notificaciones push al Administrador por insumos faltantes o críticos
      if (context != null) {
        launch {
          criticalSupplies.collect { critList ->
            val isAdmin = _currentLoggedUser.value?.role?.equals("ADMIN", ignoreCase = true) == true ||
              currentEffectiveRole == UserRole.ADMIN
            if (isAdmin && critList.isNotEmpty()) {
              for (sup in critList) {
                InventoryNotificationHelper.notifyCriticalSupply(
                  context = context,
                  supplyId = sup.id,
                  supplyName = sup.name,
                  currentStock = sup.currentStock,
                  minThreshold = sup.minStockThreshold,
                  unit = sup.unit
                )
              }
            }
          }
        }

        // 4. Notificaciones push a Cajero y Mesoneros cuando un pedido está LISTO en cocina
        launch {
          var previousStatuses = emptyMap<String, String>()
          orders.collect { orderList ->
            val currentRole = _currentLoggedUser.value?.role?.uppercase() ?: ""
            val isEligibleToReceive = currentRole in listOf("CAJERO", "MESONERO", "WAITER", "STAFF", "ADMIN") ||
              currentEffectiveRole in listOf(UserRole.ADMIN, UserRole.STAFF)

            if (previousStatuses.isNotEmpty()) {
              for (order in orderList) {
                val prevStatus = previousStatuses[order.id]
                if (order.status == "LISTO" && prevStatus != null && prevStatus != "LISTO") {
                  if (isEligibleToReceive) {
                    OrderReadyNotificationHelper.notifyOrderReady(context, order)
                    _userMessage.value = "🔔 ¡Pedido #${order.orderNumber} (${order.tableOrDestination}) LISTO para servir!"
                  }
                }
              }
            }
            previousStatuses = orderList.associate { it.id to it.status }
          }
        }
      }

      // 5. Reproducir alarma continua cuando haya un mensaje urgente ACTIVE para el usuario actual
      if (appContext != null) {
        launch {
          combine(activeAlarmForMe, _currentLoggedUser, systemUsers) { alarm, user, usersList ->
            Triple(alarm, user, usersList)
          }.collect { (alarm, user, usersList) ->
            if (alarm != null && user != null) {
              val latestUser = usersList.firstOrNull { it.username.equals(user.username, ignoreCase = true) } ?: user
              if (latestUser.alarmSoundEnabled && alarm.isHighVolumeAlarm) {
                UrgentAlarmPlayer.startAlarm(appContext)
              } else {
                UrgentAlarmPlayer.stopAlarm()
              }
            } else {
              UrgentAlarmPlayer.stopAlarm()
            }
          }
        }
      }
    }
  }

  fun reconnectCloud() {
    viewModelScope.launch {
      _userMessage.value = "Sincronizando con la nube..."
      val res = repository.forceReconnect()
      res.fold(
        onSuccess = { _userMessage.value = "✅ Conexión con la nube sincronizada" },
        onFailure = { _userMessage.value = "⚠️ Modo local activo (se sincronizará al volver el internet)" }
      )
    }
  }

  fun login(
    username: String,
    pass: String,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val cleanUser = username.trim().lowercase()
      val cleanPass = pass.trim()
      if (cleanUser.isBlank() || cleanPass.isBlank()) {
        onResult(false, "Por favor ingresa usuario y contraseña")
        return@launch
      }

      val user = repository.authenticateSystemUser(cleanUser, cleanPass)
      if (user != null) {
        _currentLoggedUser.value = user
        sessionManager?.saveSession(user)
        _roleViewMode.value = null
        syncFcmToken()
        _userMessage.value = "Bienvenido, ${user.displayName}"
        onResult(true, null)
      } else {
        onResult(false, "Usuario o contraseña incorrectos")
      }
    }
  }

  fun logout() {
    UrgentAlarmPlayer.stopAlarm()
    KitchenTvBgMusicPlayer.stop()
    sessionManager?.clearSession()
    _currentLoggedUser.value = null
    _roleViewMode.value = null
    _cart.value = emptyList()
  }

  fun sendUrgentAlert(
    targetUsername: String,
    targetDisplayName: String,
    title: String,
    message: String,
    isHighVolumeAlarm: Boolean = true
  ) {
    val sender = _currentLoggedUser.value ?: return
    if (message.isBlank()) {
      _userMessage.value = "Escribe el mensaje antes de enviar"
      return
    }
    viewModelScope.launch {
      val alert = UrgentAlertDoc(
        senderUsername = sender.username,
        senderName = sender.displayName.ifBlank { sender.username },
        targetUsername = targetUsername,
        targetDisplayName = targetDisplayName,
        title = title.ifBlank { "Mensaje Urgente" },
        message = message.trim(),
        isHighVolumeAlarm = isHighVolumeAlarm
      )
      val res = repository.sendUrgentAlert(alert)
      res.fold(
        onSuccess = { _userMessage.value = "🚨 Alerta urgente enviada a $targetDisplayName" },
        onFailure = { _userMessage.value = "Error enviando alerta: ${it.localizedMessage}" }
      )
    }
  }

  fun respondToUrgentAlert(alert: UrgentAlertDoc, responseText: String) {
    val responder = _currentLoggedUser.value ?: return
    val cleanReply = responseText.trim()
    if (cleanReply.isBlank()) {
      _userMessage.value = "Debes escribir una respuesta para detener la alarma"
      return
    }
    UrgentAlarmPlayer.stopAlarm()
    viewModelScope.launch {
      val res = repository.respondToUrgentAlert(
        alertId = alert.id,
        respondedByUsername = responder.username,
        respondedByName = responder.displayName.ifBlank { responder.username },
        responseText = cleanReply
      )
      res.fold(
        onSuccess = { _userMessage.value = "✅ Respuesta enviada. Alarma detenida." },
        onFailure = { _userMessage.value = "Error enviando respuesta: ${it.localizedMessage}" }
      )
    }
  }

  fun toggleUserAlarmSound(targetUsername: String, enabled: Boolean) {
    if (!isCurrentUserAdmin) {
      _userMessage.value = "Solo el Administrador Principal puede modificar el sonido de alarma"
      return
    }
    viewModelScope.launch {
      val res = repository.updateUserAlarmSound(targetUsername, enabled)
      res.fold(
        onSuccess = {
          val stateLabel = if (enabled) "activado 🔊" else "desactivado 🔇"
          _userMessage.value = "Sonido de alarma $stateLabel para @$targetUsername"
        },
        onFailure = { _userMessage.value = "Error actualizando sonido: ${it.localizedMessage}" }
      )
    }
  }

  fun saveSystemUser(
    user: SystemUserDoc,
    previousUsername: String? = null,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val res = repository.saveOrUpdateSystemUser(user, previousUsername)
      res.fold(
        onSuccess = {
          val current = _currentLoggedUser.value
          if (current != null && (current.username.equals(previousUsername, ignoreCase = true) || current.username.equals(user.username, ignoreCase = true))) {
            val updated = user.copy(username = user.username.trim().lowercase())
            _currentLoggedUser.value = updated
            sessionManager?.saveSession(updated)
          }
          _userMessage.value = "Usuario '${user.username}' guardado exitosamente"
          onResult(true, null)
        },
        onFailure = { e ->
          _userMessage.value = "Error: ${e.message}"
          onResult(false, e.message ?: "Error al guardar usuario")
        }
      )
    }
  }

  fun deleteSystemUser(
    username: String,
    onResult: (Boolean, String?) -> Unit
  ) {
    viewModelScope.launch {
      val res = repository.deleteSystemUser(username)
      res.fold(
        onSuccess = {
          _userMessage.value = "Usuario '$username' eliminado"
          onResult(true, null)
        },
        onFailure = { e ->
          _userMessage.value = "Error: ${e.message}"
          onResult(false, e.message ?: "Error al eliminar usuario")
        }
      )
    }
  }

  fun setScreen(screen: AppScreen) {
    _currentScreen.value = screen
    _isHeaderCollapsedByScroll.value = false
  }

  fun setInventoryInitialTab(tabIndex: Int) {
    _inventoryInitialTab.value = tabIndex.coerceIn(0, 2)
  }

  fun openHouseConsumptionScreen() {
    _inventoryInitialTab.value = 2
    _currentScreen.value = AppScreen.INVENTORY
    _isHeaderCollapsedByScroll.value = false
  }

  fun toggleCleanViewMode() {
    _isCleanViewMode.value = !_isCleanViewMode.value
  }

  fun setCleanViewMode(enabled: Boolean) {
    _isCleanViewMode.value = enabled
  }

  fun setHeaderCollapsedByScroll(collapsed: Boolean) {
    if (_isHeaderCollapsedByScroll.value != collapsed) {
      _isHeaderCollapsedByScroll.value = collapsed
    }
  }

  fun syncFcmToken() {
    val ctx = appContext
    if (ctx != null) {
      ParrillaFirebaseMessagingService.ensureAllChannels(ctx)
    }
    try {
      FirebaseMessaging.getInstance().token
        .addOnSuccessListener { token ->
          if (!token.isNullOrBlank()) {
            _fcmTokenStatus.value = "Activo (2do plano)"
            val user = _currentLoggedUser.value
            viewModelScope.launch {
              repository.saveFcmToken(
                FcmTokenDoc(
                  id = "android_${token.take(24)}",
                  token = token,
                  platform = "ANDROID",
                  username = user?.username ?: "anon",
                  displayName = user?.displayName ?: "Dispositivo Android",
                  role = user?.role ?: "STAFF",
                  enabled = true
                )
              )
            }
          }
        }
        .addOnFailureListener { err ->
          _fcmTokenStatus.value = "Local activo (${err.localizedMessage ?: "sin FCM"})"
        }
    } catch (e: Exception) {
      _fcmTokenStatus.value = "Solo notificaciones locales"
    }
  }

  fun toggleRoleViewMode(targetRole: UserRole?) {
    _roleViewMode.value = targetRole
  }

  fun clearUserMessage() {
    _userMessage.value = null
  }

  fun setCustomerName(name: String) {
    _customerName.value = name
  }

  fun setCustomerPhone(phone: String) {
    _customerPhone.value = phone
  }

  fun setTableOrDestination(table: String) {
    _tableOrDestination.value = table
  }

  fun selectRegisteredCustomer(customer: CustomerDoc) {
    _customerName.value = customer.name
    _customerPhone.value = customer.phone
    if (customer.lastTableOrDestination.isNotBlank()) {
      _tableOrDestination.value = customer.lastTableOrDestination
    }
    _userMessage.value = "Cliente cargado: ${customer.name} (${customer.phone})"
  }

  fun saveCustomer(customer: CustomerDoc, onComplete: ((Boolean) -> Unit)? = null) {
    viewModelScope.launch {
      val res = repository.saveCustomer(customer)
      res.fold(
        onSuccess = {
          _userMessage.value = "Cliente '${customer.name}' guardado"
          onComplete?.invoke(true)
        },
        onFailure = {
          _userMessage.value = "Error: ${it.localizedMessage}"
          onComplete?.invoke(false)
        }
      )
    }
  }

  fun deleteCustomer(customerId: String) {
    viewModelScope.launch {
      val res = repository.deleteCustomer(customerId)
      res.fold(
        onSuccess = { _userMessage.value = "Cliente eliminado del directorio" },
        onFailure = { _userMessage.value = "Error al eliminar cliente: ${it.localizedMessage}" }
      )
    }
  }

  // --- Gestión de Carrito y Personalización de Ingredientes y Extras ---

  fun addToCart(
    menuItem: MenuItemDoc,
    quantity: Int = 1,
    excludedIngredients: List<String> = emptyList(),
    specialInstructions: String = "",
    selectedExtras: List<MenuItemExtra> = emptyList(),
    selectedFlavors: List<SelectedFlavorOption> = emptyList(),
    requiredFlavorUnits: Int = if (menuItem.isConfigurableOptions) menuItem.requiredOptionUnits else 0
  ) {
    val currentList = _cart.value.toMutableList()
    val extrasSum = selectedExtras.sumOf { it.priceUsd }
    val unitPrice = menuItem.priceUsd + extrasSum
    val cleanFlavors = selectedFlavors.filter { it.count > 0 }
    val displayName = if (selectedExtras.isNotEmpty()) {
      "${menuItem.name} (+ ${selectedExtras.joinToString(", ") { it.name }})"
    } else {
      menuItem.name
    }

    fun flavorKey(list: List<SelectedFlavorOption>): String =
      list.filter { it.count > 0 }
        .map { "${it.name.trim().lowercase()}:${it.count}:${it.supplyId.trim()}" }
        .sorted()
        .joinToString("|")

    val targetFlavorKey = flavorKey(cleanFlavors)
    val existingIndex = currentList.indexOfFirst {
      it.menuItemId == menuItem.id &&
        it.excludedIngredientNames == excludedIngredients &&
        it.specialInstructions.equals(specialInstructions, ignoreCase = true) &&
        it.selectedExtras == selectedExtras &&
        flavorKey(it.selectedFlavors) == targetFlavorKey
    }

    if (existingIndex >= 0) {
      val existing = currentList[existingIndex]
      currentList[existingIndex] = existing.copy(quantity = existing.quantity + quantity)
    } else {
      currentList.add(
        CartOrderItem(
          menuItemId = menuItem.id,
          dishName = displayName,
          quantity = quantity,
          priceUsd = unitPrice,
          excludedIngredientNames = excludedIngredients,
          specialInstructions = specialInstructions,
          selectedExtras = selectedExtras,
          selectedFlavors = cleanFlavors,
          requiredFlavorUnits = if (cleanFlavors.isNotEmpty()) requiredFlavorUnits.coerceAtLeast(1) else 0
        )
      )
    }
    _cart.value = currentList
    _userMessage.value = "Agregado: $displayName"
  }

  fun updateCartItemQuantity(index: Int, newQuantity: Int) {
    if (index !in _cart.value.indices) return
    val currentList = _cart.value.toMutableList()
    if (newQuantity <= 0) {
      currentList.removeAt(index)
    } else {
      currentList[index] = currentList[index].copy(quantity = newQuantity)
    }
    _cart.value = currentList
  }

  fun clearCart() {
    _cart.value = emptyList()
  }

  fun parseIngredients(json: String): List<IngredientRequirement> =
    repository.parseIngredients(json)

  fun serializeIngredients(list: List<IngredientRequirement>): String =
    repository.serializeIngredients(list)

  fun parseExtras(json: String): List<MenuItemExtra> =
    repository.parseExtras(json)

  fun serializeExtras(list: List<MenuItemExtra>): String =
    repository.serializeExtras(list)

  fun parseFlavorOptions(json: String): List<MenuItemFlavorOption> =
    repository.parseFlavorOptions(json)

  fun serializeFlavorOptions(list: List<MenuItemFlavorOption>): String =
    repository.serializeFlavorOptions(list)

  fun parseCartItems(json: String): List<CartOrderItem> =
    repository.parseCartItems(json)

  fun parsePaymentSplits(json: String): List<PaymentSplit> =
    repository.parsePaymentSplits(json)

  fun serializePaymentSplits(list: List<PaymentSplit>): String =
    repository.serializePaymentSplits(list)

  fun getFlavorAvailabilityList(
    dish: MenuItemDoc,
    suppliesList: List<SupplyDoc> = supplies.value
  ): List<FlavorOptionAvailability> {
    val options = parseFlavorOptions(dish.flavorOptionsJson)
    return computeFlavorAvailabilityList(options, suppliesList)
  }

  fun isDishAvailableWithSupplies(
    dish: MenuItemDoc,
    suppliesList: List<SupplyDoc> = supplies.value
  ): Boolean {
    return computeDishAvailabilityWithSupplies(
      dish = dish,
      ingredients = parseIngredients(dish.ingredientsJson),
      flavorOptions = parseFlavorOptions(dish.flavorOptionsJson),
      suppliesList = suppliesList
    )
  }

  companion object {
    internal fun computeFlavorAvailabilityList(
      options: List<MenuItemFlavorOption>,
      suppliesList: List<SupplyDoc>
    ): List<FlavorOptionAvailability> {
      if (options.isEmpty()) return emptyList()
      val byId = suppliesList.filter { it.id.isNotBlank() }.associateBy { it.id }
      val byName = suppliesList.filter { it.name.isNotBlank() }.associateBy { it.name.trim().lowercase() }
      return options.map { opt ->
        val sup = (if (opt.supplyId.isNotBlank()) byId[opt.supplyId] else null)
          ?: (if (opt.supplyName.isNotBlank()) byName[opt.supplyName.trim().lowercase()] else null)
        if (sup == null) {
          FlavorOptionAvailability(
            option = opt,
            supply = null,
            isAvailable = true,
            maxUnits = Int.MAX_VALUE
          )
        } else {
          val req = opt.quantityRequired.coerceAtLeast(0.0)
          if (sup.outOfStock || sup.currentStock <= 0.0 || (req > 0.0 && sup.currentStock + 0.0001 < req)) {
            FlavorOptionAvailability(
              option = opt,
              supply = sup,
              isAvailable = false,
              maxUnits = 0
            )
          } else {
            val maxUnits = if (req > 0.0) {
              kotlin.math.floor((sup.currentStock + 0.0001) / req).toInt()
            } else {
              Int.MAX_VALUE
            }
            FlavorOptionAvailability(
              option = opt,
              supply = sup,
              isAvailable = maxUnits >= 1,
              maxUnits = maxUnits
            )
          }
        }
      }
    }

    internal fun computeDishAvailabilityWithSupplies(
      dish: MenuItemDoc,
      ingredients: List<IngredientRequirement>,
      flavorOptions: List<MenuItemFlavorOption>,
      suppliesList: List<SupplyDoc>
    ): Boolean {
      if (!dish.isAvailable) return false
      if (suppliesList.isEmpty()) return true

      val byId = suppliesList.filter { it.id.isNotBlank() }.associateBy { it.id }
      val byName = suppliesList.filter { it.name.isNotBlank() }.associateBy { it.name.trim().lowercase() }

      for (ing in ingredients) {
        val sup = (if (ing.supplyId.isNotBlank()) byId[ing.supplyId] else null)
          ?: (if (ing.supplyName.isNotBlank()) byName[ing.supplyName.trim().lowercase()] else null)
          ?: continue
        if (sup.outOfStock || sup.currentStock <= 0.0) return false
        if (ing.quantityRequired > 0.0 && sup.currentStock + 0.0001 < ing.quantityRequired) return false
      }

      if (dish.isConfigurableOptions) {
        val availFlavors = computeFlavorAvailabilityList(flavorOptions, suppliesList)
        if (availFlavors.isNotEmpty()) {
          val availableOnes = availFlavors.filter { it.isAvailable }
          if (availableOnes.isEmpty()) return false
          val neededUnits = dish.requiredOptionUnits.coerceAtLeast(1)
          val hasUnlimited = availableOnes.any { it.maxUnits == Int.MAX_VALUE }
          if (!hasUnlimited) {
            val totalCapacity = availableOnes.sumOf { it.maxUnits.toLong() }
            if (totalCapacity < neededUnits.toLong()) return false
          }
        }
      }

      return true
    }
  }

  // --- Procesamiento de Pedidos con Descuento Automático en Tiempo Real ---

  fun submitOrderAndCheckout(
    paymentMethod: String,
    amountUsdPaid: Double,
    amountPagoMovilBs: Double,
    amountPuntoVentaBs: Double,
    referenceCode: String,
    isPaid: Boolean,
    notes: String = "",
    context: Context? = null,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM,
    tipUsd: Double = 0.0,
    tipPercent: Double = 0.0,
    noTip: Boolean = false,
    paymentCurrency: String = "USD",
    amountTransferBs: Double = 0.0,
    amountOtherCurrency: Double = 0.0,
    otherCurrencyCode: String = "",
    otherCurrencyRate: Double = 1.0,
    paymentSplitsJson: String = ""
  ) {
    val currentCartItems = _cart.value
    if (currentCartItems.isEmpty()) {
      _userMessage.value = "El carrito está vacío"
      return
    }

    val nextOrderNumber = computeNextShiftOrderNumber()
    val rate = config.value.exchangeRateUsdToBs
    val totalUsd = currentCartItems.sumOf { it.priceUsd * it.quantity }
    val totalBs = totalUsd * rate
    val safeTipUsd = if (noTip) 0.0 else tipUsd.coerceAtLeast(0.0)
    val safeTipBs = safeTipUsd * rate
    val now = System.currentTimeMillis()
    val serializedItems = repository.serializeCartItems(currentCartItems)

    val draftOrder = OrderDoc(
      orderNumber = nextOrderNumber,
      customerName = _customerName.value.ifBlank { "Cliente" },
      customerPhone = _customerPhone.value.trim(),
      tableOrDestination = _tableOrDestination.value.ifBlank { "Mesa 1" },
      timestamp = now,
      status = "EN_COCINA",
      totalUsd = totalUsd,
      exchangeRate = rate,
      totalBs = totalBs,
      tipUsd = safeTipUsd,
      tipBs = safeTipBs,
      tipPercent = if (noTip) 0.0 else tipPercent,
      noTip = noTip,
      paymentMethod = paymentMethod,
      paymentCurrency = paymentCurrency,
      amountUsdPaid = amountUsdPaid,
      amountPagoMovilBs = amountPagoMovilBs,
      amountPuntoVentaBs = amountPuntoVentaBs,
      amountTransferBs = amountTransferBs,
      amountOtherCurrency = amountOtherCurrency,
      otherCurrencyCode = otherCurrencyCode,
      otherCurrencyRate = otherCurrencyRate,
      paymentSplitsJson = paymentSplitsJson,
      referenceCode = referenceCode,
      notes = notes,
      isPaid = isPaid,
      paidAt = if (isPaid) now else 0L,
      createdBy = _currentLoggedUser.value?.displayName ?: "Personal",
      itemsJson = serializedItems
    )

    // Limpiar carrito de inmediato para agilidad en caja
    clearCart()
    _customerName.value = "Cliente"
    _customerPhone.value = ""

    viewModelScope.launch {
      try {
        val newOrderId = repository.createOrderAndDeductStock(
          order = draftOrder,
          cartItems = currentCartItems,
          menuList = menuItems.value
        )

        val savedOrder = draftOrder.copy(id = newOrderId)
        pendingOrderPatches[newOrderId] = savedOrder
        _orders.update { list -> listOf(savedOrder) + list.filterNot { it.id == newOrderId } }
        applyOptimisticPatchToKitchenList(savedOrder)

        val ticketText = ThermalTicketHelper.generateOrderReceiptText(
          order = savedOrder,
          items = currentCartItems,
          config = config.value,
          paperWidth = paperWidth
        )
        val bridgePayload = buildOrderReceiptPrintPayload(savedOrder, currentCartItems)
        if (context != null) {
          ThermalTicketHelper.printTicketViaPrintManager(
            context = context,
            title = "Ticket Pedido #${savedOrder.orderNumber}",
            ticketText = ticketText,
            paperWidth = paperWidth
          )
        }
        showThermalTicket("Ticket Pedido #${savedOrder.orderNumber}", ticketText, bridgePayload)
        _userMessage.value = if (isPaid) {
          "💳 ¡Pedido #${savedOrder.orderNumber} cobrado y enviado a cocina!"
        } else {
          "🍽️ ¡Pedido #${savedOrder.orderNumber} abierto y enviado a cocina!"
        }
      } catch (e: Exception) {
        _userMessage.value = "Error al procesar pedido: ${e.localizedMessage}"
      }
    }
  }

  fun updateOrderStatus(orderId: String, newStatus: String) {
    val current = _orders.value.firstOrNull { it.id == orderId }
      ?: _activeKitchenOrders.value.firstOrNull { it.id == orderId }
    if (current != null) {
      val patched = current.copy(status = newStatus)
      pendingOrderPatches[orderId] = patched
      _orders.update { list -> list.map { if (it.id == orderId) patched else it } }
      applyOptimisticPatchToKitchenList(patched)
    }
    viewModelScope.launch {
      try {
        val res = repository.updateOrderStatus(orderId, newStatus)
        res.fold(
          onSuccess = { _userMessage.value = "Estado actualizado a $newStatus" },
          onFailure = { _userMessage.value = "Error al actualizar estado: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun markOrderPaid(
    order: OrderDoc,
    paymentMethod: String,
    usd: Double,
    pagoMovilBs: Double,
    puntoVentaBs: Double,
    ref: String,
    tipUsd: Double = 0.0,
    tipPercent: Double = 0.0,
    noTip: Boolean = false,
    paymentCurrency: String = "USD",
    amountTransferBs: Double = 0.0,
    amountOtherCurrency: Double = 0.0,
    otherCurrencyCode: String = "",
    otherCurrencyRate: Double = 1.0,
    paymentSplitsJson: String = ""
  ) {
    val safeTipUsd = if (noTip) 0.0 else tipUsd.coerceAtLeast(0.0)
    val safeTipBs = safeTipUsd * order.exchangeRate
    val now = System.currentTimeMillis()

    val patched = order.copy(
      isPaid = true,
      paymentMethod = paymentMethod,
      paymentCurrency = paymentCurrency,
      amountUsdPaid = usd,
      amountPagoMovilBs = pagoMovilBs,
      amountPuntoVentaBs = puntoVentaBs,
      amountTransferBs = amountTransferBs,
      amountOtherCurrency = amountOtherCurrency,
      otherCurrencyCode = otherCurrencyCode,
      otherCurrencyRate = otherCurrencyRate,
      paymentSplitsJson = paymentSplitsJson,
      tipUsd = safeTipUsd,
      tipBs = safeTipBs,
      tipPercent = if (noTip) 0.0 else tipPercent,
      noTip = noTip,
      referenceCode = ref,
      paidAt = now
    )
    pendingOrderPatches[order.id] = patched
    _orders.update { list -> list.map { if (it.id == order.id) patched else it } }
    applyOptimisticPatchToKitchenList(patched)

    viewModelScope.launch {
      try {
        val res = repository.markOrderAsPaid(
          orderId = order.id,
          paymentMethod = paymentMethod,
          amountUsd = usd,
          amountPagoMovilBs = pagoMovilBs,
          amountPuntoVentaBs = puntoVentaBs,
          refCode = ref,
          tipUsd = safeTipUsd,
          tipBs = safeTipBs,
          tipPercent = if (noTip) 0.0 else tipPercent,
          noTip = noTip,
          paymentCurrency = paymentCurrency,
          amountTransferBs = amountTransferBs,
          amountOtherCurrency = amountOtherCurrency,
          otherCurrencyCode = otherCurrencyCode,
          otherCurrencyRate = otherCurrencyRate,
          paymentSplitsJson = paymentSplitsJson,
          paidAt = now
        )
        res.fold(
          onSuccess = { _userMessage.value = "💳 ¡Pedido #${order.orderNumber} marcado como PAGADO!" },
          onFailure = { _userMessage.value = "Error al registrar pago: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun cancelOrder(orderId: String, restoreStock: Boolean = true, onComplete: ((Boolean) -> Unit)? = null) {
    val current = _orders.value.firstOrNull { it.id == orderId }
      ?: _activeKitchenOrders.value.firstOrNull { it.id == orderId }
    if (current != null) {
      val patched = current.copy(status = "CANCELADO")
      pendingOrderPatches[orderId] = patched
      _orders.update { list -> list.map { if (it.id == orderId) patched else it } }
      applyOptimisticPatchToKitchenList(patched)
    }
    viewModelScope.launch {
      try {
        val res = repository.cancelOrder(orderId, restoreStock)
        res.fold(
          onSuccess = {
            _userMessage.value = "Pedido cancelado y productos restaurados"
            onComplete?.invoke(true)
          },
          onFailure = {
            _userMessage.value = "Error al cancelar pedido: ${it.localizedMessage}"
            onComplete?.invoke(false)
          }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
        onComplete?.invoke(false)
      }
    }
  }

  fun deleteOrder(orderId: String, onComplete: ((Boolean) -> Unit)? = null) {
    // Eliminación optimista instantánea: desaparece de inmediato de pantalla y no regresa por caché
    pendingDeletedOrderIds.add(orderId)
    pendingOrderPatches.remove(orderId)
    _orders.update { list -> list.filterNot { it.id == orderId } }
    _activeKitchenOrders.update { list -> list.filterNot { it.id == orderId } }
    viewModelScope.launch {
      try {
        val res = repository.deleteOrder(orderId)
        res.fold(
          onSuccess = {
            _userMessage.value = "Cuenta eliminada del sistema definitivamente"
            onComplete?.invoke(true)
          },
          onFailure = {
            _userMessage.value = "Error al eliminar: ${it.localizedMessage}"
            onComplete?.invoke(false)
          }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
        onComplete?.invoke(false)
      }
    }
  }

  fun editOpenOrder(
    orderId: String,
    updatedItems: List<CartOrderItem>,
    newlyAddedItems: List<CartOrderItem> = emptyList(),
    notes: String? = null,
    removedItems: List<CartOrderItem> = emptyList(),
    onComplete: ((Boolean) -> Unit)? = null
  ) {
    val rate = config.value.exchangeRateUsdToBs
    val newTotalUsd = updatedItems.sumOf { it.priceUsd * it.quantity }
    val newTotalBs = newTotalUsd * rate
    val current = _orders.value.firstOrNull { it.id == orderId }
    if (current != null) {
      val patched = current.copy(
        itemsJson = repository.serializeCartItems(updatedItems),
        totalUsd = newTotalUsd,
        totalBs = newTotalBs,
        status = "EN_COCINA",
        notes = notes ?: current.notes
      )
      pendingOrderPatches[orderId] = patched
      _orders.update { list -> list.map { if (it.id == orderId) patched else it } }
      applyOptimisticPatchToKitchenList(patched)
    }
    viewModelScope.launch {
      try {
        val res = repository.updateOpenOrder(
          orderId = orderId,
          updatedItems = updatedItems,
          newTotalUsd = newTotalUsd,
          newTotalBs = newTotalBs,
          newlyAddedItems = newlyAddedItems,
          menuList = menuItems.value,
          notes = notes,
          removedItems = removedItems
        )
        res.fold(
          onSuccess = {
            _userMessage.value = "¡Cuenta abierta actualizada exitosamente!"
            onComplete?.invoke(true)
          },
          onFailure = {
            _userMessage.value = "Error al actualizar cuenta: ${it.localizedMessage}"
            onComplete?.invoke(false)
          }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
        onComplete?.invoke(false)
      }
    }
  }

  // --- Cierres de Caja (Diario, Semanal, Mensual) ---

  fun generateCashClosure(
    closureType: String, // "DIARIO", "SEMANAL", "MENSUAL"
    notes: String = ""
  ) {
    viewModelScope.launch {
      try {
        val now = System.currentTimeMillis()
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = now
        val isDailyShiftClosure = closureType.equals("DIARIO", ignoreCase = true)

        val (startDate, relevantOrders) = if (isDailyShiftClosure) {
          val lastEnd = computeLastShiftClosureEndMs()
          val shiftOrders = computeActiveShiftOrders()
          val shiftStart = when {
            lastEnd > 0L -> lastEnd
            shiftOrders.isNotEmpty() -> shiftOrders.minOf { it.timestamp }
            else -> currentStartOfTodayMs()
          }
          shiftStart to shiftOrders
        } else {
          val periodStart = when (closureType) {
            "SEMANAL" -> {
              calendar.add(Calendar.DAY_OF_YEAR, -7)
              calendar.timeInMillis
            }
            "MENSUAL" -> {
              calendar.add(Calendar.DAY_OF_YEAR, -30)
              calendar.timeInMillis
            }
            else -> currentStartOfTodayMs()
          }
          periodStart to _orders.value.filter {
            it.timestamp in periodStart..now && it.status != "CANCELADO"
          }
        }

        val netSalesUsd = relevantOrders.sumOf { it.totalUsd }
        val netSalesBs = relevantOrders.sumOf { it.totalBs }
        val totalTipsUsd = relevantOrders.sumOf { it.tipUsd }
        val totalTipsBs = relevantOrders.sumOf { it.tipBs }
        val totalSalesUsd = netSalesUsd + totalTipsUsd
        val totalSalesBs = netSalesBs + totalTipsBs

        val totalUsdCash = relevantOrders.sumOf { it.amountUsdPaid }
        val totalPagoMovilBs = relevantOrders.sumOf { it.amountPagoMovilBs }
        val totalPuntoVentaBs = relevantOrders.sumOf { it.amountPuntoVentaBs }
        val totalTransferBs = relevantOrders.sumOf { it.amountTransferBs }

        val otherTotals = mutableMapOf<String, Double>()
        for (o in relevantOrders) {
          if (o.amountOtherCurrency > 0.0 && o.otherCurrencyCode.isNotBlank()) {
            otherTotals[o.otherCurrencyCode] = (otherTotals[o.otherCurrencyCode] ?: 0.0) + o.amountOtherCurrency
          }
        }
        val otherSummary = otherTotals.entries.joinToString(" • ") { (code, amt) ->
          "${String.format(Locale.US, "%.2f", amt)} $code"
        }

        val nextClosureNumber = (closures.value.maxOfOrNull { it.closureNumber } ?: 0) + 1
        val firstOrderNumber = relevantOrders.minOfOrNull { it.orderNumber } ?: 0
        val lastOrderNumber = relevantOrders.maxOfOrNull { it.orderNumber } ?: 0

        val tableBreakdownList = relevantOrders
          .sortedBy { it.orderNumber }
          .map { ord ->
            ClosureTableEntry(
              orderNumber = ord.orderNumber,
              tableOrDestination = ord.tableOrDestination.ifBlank { "Mesa" },
              customerName = ord.customerName.ifBlank { "Cliente" },
              netUsd = ord.totalUsd,
              tipUsd = ord.tipUsd,
              totalPaidUsd = ord.totalUsd + ord.tipUsd,
              totalPaidBs = ord.totalBs + ord.tipBs,
              paymentMethod = ord.paymentMethod,
              paymentCurrency = ord.paymentCurrency.ifBlank { "USD" },
              isPaid = ord.isPaid,
              timestamp = ord.timestamp
            )
          }
        val tableBreakdownJson = repository.serializeClosureTableBreakdown(tableBreakdownList)

        val closure = ClosureDoc(
          closureType = closureType,
          closureNumber = nextClosureNumber,
          timestamp = now,
          startDate = startDate,
          endDate = now,
          totalSalesUsd = totalSalesUsd,
          totalSalesBs = totalSalesBs,
          netSalesUsd = netSalesUsd,
          netSalesBs = netSalesBs,
          totalTipsUsd = totalTipsUsd,
          totalTipsBs = totalTipsBs,
          totalUsdCash = totalUsdCash,
          totalPagoMovilBs = totalPagoMovilBs,
          totalPuntoVentaBs = totalPuntoVentaBs,
          totalTransferBs = totalTransferBs,
          totalOtherCurrencySummary = otherSummary,
          orderCount = relevantOrders.size,
          firstOrderNumber = firstOrderNumber,
          lastOrderNumber = lastOrderNumber,
          closedBy = _currentLoggedUser.value?.displayName ?: "Administrador",
          notes = notes,
          tableBreakdownJson = tableBreakdownJson
        )

        val closureId = if (isDailyShiftClosure) {
          repository.saveCashClosureAndTagOrders(closure, relevantOrders.map { it.id })
        } else {
          repository.saveCashClosure(closure)
        }
        val savedClosure = closure.copy(id = closureId)

        if (isDailyShiftClosure && relevantOrders.isNotEmpty()) {
          val closedOrderIds = relevantOrders.map { it.id }.toSet()
          _orders.update { list ->
            list.map { ord ->
              if (ord.id in closedOrderIds) {
                val tagged = ord.copy(closureId = closureId)
                pendingOrderPatches[ord.id] = tagged
                tagged
              } else ord
            }
          }
        }

        // Generar e imprimir automáticamente el ticket de cierre de 48mm/58mm/80mm
        val closureTicket = ThermalTicketHelper.generateClosureReceiptText(savedClosure, config.value)
        showThermalTicket(
          "Cierre $closureType #${savedClosure.closureNumber}",
          closureTicket,
          buildClosurePrintPayload(savedClosure)
        )
        _userMessage.value = if (isDailyShiftClosure) {
          "¡Cierre de jornada #${savedClosure.closureNumber} listo! La próxima factura iniciará en #1."
        } else {
          "¡Cierre $closureType #${savedClosure.closureNumber} generado con éxito!"
        }
      } catch (e: Exception) {
        _userMessage.value = "Error al generar cierre: ${e.localizedMessage}"
      }
    }
  }

  // --- Control y Liquidación de Propinas Acumuladas ---

  fun recordTipPayout(
    amountUsd: Double,
    paidTo: String,
    notes: String = "",
    isFullSettlement: Boolean = false
  ) {
    if (amountUsd <= 0.0) {
      _userMessage.value = "El monto a pagar de propina debe ser mayor a $0.00"
      return
    }
    val rate = config.value.exchangeRateUsdToBs
    val payout = TipPayoutDoc(
      amountUsd = amountUsd,
      amountBs = amountUsd * rate,
      paidTo = paidTo.ifBlank { "Personal de Turno" },
      notes = notes,
      paidBy = _currentLoggedUser.value?.displayName ?: "Administrador",
      timestamp = System.currentTimeMillis(),
      isFullSettlement = isFullSettlement
    )
    viewModelScope.launch {
      val res = repository.saveTipPayout(payout)
      res.fold(
        onSuccess = {
          _userMessage.value = "💵 Pago de propina registrado: $${String.format(Locale.US, "%.2f", amountUsd)}"
        },
        onFailure = {
          _userMessage.value = "Error al registrar pago de propina: ${it.localizedMessage}"
        }
      )
    }
  }

  fun settleAllRemainingTips(
    paidTo: String = "Personal de Turno",
    notes: String = "Liquidación total de propinas acumuladas"
  ) {
    val pending = remainingTipsUsd.value
    if (pending <= 0.009) {
      _userMessage.value = "Todas las propinas acumuladas ya están pagadas"
      return
    }
    recordTipPayout(
      amountUsd = pending,
      paidTo = paidTo,
      notes = notes,
      isFullSettlement = true
    )
  }

  fun deleteTipPayout(payoutId: String) {
    viewModelScope.launch {
      val res = repository.deleteTipPayout(payoutId)
      res.fold(
        onSuccess = { _userMessage.value = "Registro de pago de propina eliminado" },
        onFailure = { _userMessage.value = "Error al eliminar pago de propina: ${it.localizedMessage}" }
      )
    }
  }

  // --- Gestión de Inventario y Reabastecimiento ---

  fun restockSupply(supplyId: String, addedAmount: Double) {
    viewModelScope.launch {
      try {
        val res = repository.restockSupply(supplyId, addedAmount)
        res.fold(
          onSuccess = { _userMessage.value = "Inventario actualizado exitosamente" },
          onFailure = { _userMessage.value = "Error al actualizar inventario: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun saveSupply(supply: SupplyDoc) {
    viewModelScope.launch {
      try {
        val res = repository.addOrUpdateSupply(supply)
        res.fold(
          onSuccess = { _userMessage.value = "Insumo guardado" },
          onFailure = { _userMessage.value = "Error al guardar insumo: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun adjustSupplyStock(supplyId: String, newStock: Double) {
    viewModelScope.launch {
      try {
        val res = repository.adjustSupplyStock(supplyId, newStock)
        res.fold(
          onSuccess = { _userMessage.value = "Stock ajustado a ${String.format(java.util.Locale.US, "%.2f", newStock.coerceAtLeast(0.0))}" },
          onFailure = { _userMessage.value = "Error al ajustar stock: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun setSupplyOutOfStock(supplyId: String, outOfStock: Boolean) {
    viewModelScope.launch {
      try {
        val res = repository.setSupplyOutOfStock(supplyId, outOfStock)
        res.fold(
          onSuccess = {
            _userMessage.value = if (outOfStock) {
              "Insumo marcado SIN EXISTENCIA (platos dependientes ocultos del menú)"
            } else {
              "Insumo marcado DISPONIBLE (platos habilitados en el menú)"
            }
          },
          onFailure = { _userMessage.value = "Error al actualizar disponibilidad: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun deleteSupply(supplyId: String) {
    viewModelScope.launch {
      try {
        val res = repository.deleteSupply(supplyId)
        res.fold(
          onSuccess = { _userMessage.value = "Insumo eliminado del inventario" },
          onFailure = { _userMessage.value = "Error al eliminar insumo: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun saveMenuItem(item: MenuItemDoc) {
    viewModelScope.launch {
      try {
        val res = repository.addOrUpdateMenuItem(item)
        res.fold(
          onSuccess = { _userMessage.value = "Plato guardado con receta y extras" },
          onFailure = { _userMessage.value = "Error al guardar plato: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun deleteMenuItem(itemId: String) {
    viewModelScope.launch {
      try {
        val res = repository.deleteMenuItem(itemId)
        res.fold(
          onSuccess = { _userMessage.value = "Plato eliminado del menú" },
          onFailure = { _userMessage.value = "Error al eliminar plato: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun updateExchangeRate(newRate: Double) {
    viewModelScope.launch {
      try {
        val updated = config.value.copy(exchangeRateUsdToBs = newRate)
        val res = repository.saveConfig(updated)
        res.fold(
          onSuccess = { _userMessage.value = "Tasa de cambio actualizada a $newRate Bs/$" },
          onFailure = { _userMessage.value = "Error al actualizar tasa: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun saveConfig(newConfig: BusinessConfigDoc) {
    viewModelScope.launch {
      try {
        val res = repository.saveConfig(newConfig)
        res.fold(
          onSuccess = { _userMessage.value = "Configuración guardada" },
          onFailure = { _userMessage.value = "Error al guardar configuración: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  fun updateUserRole(userId: String, newRole: String) {
    viewModelScope.launch {
      try {
        val res = repository.updateUserRole(userId, newRole)
        res.fold(
          onSuccess = { _userMessage.value = "Rol de usuario actualizado a $newRole" },
          onFailure = { _userMessage.value = "Error al actualizar rol: ${it.localizedMessage}" }
        )
      } catch (e: Exception) {
        _userMessage.value = "Error: ${e.localizedMessage}"
      }
    }
  }

  // --- Diálogo de Tickets Térmicos y Puente Directo PC (SAT 15T2U) ---

  private fun formatItemsSummary(items: List<CartOrderItem>): String {
    return items.joinToString(", ") { item ->
      val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
      if (activeFlavors.isEmpty()) {
        "${item.quantity}x ${item.dishName}"
      } else {
        val unitsLabel = if (item.requiredFlavorUnits > 0) " (${item.requiredFlavorUnits} uds)" else ""
        val flText = activeFlavors.joinToString(" / ") { "${it.count} ${it.name}" }
        "${item.quantity}x ${item.dishName}$unitsLabel: [$flText]"
      }
    }
  }

  private fun buildOrderReceiptPrintPayload(order: OrderDoc, items: List<CartOrderItem>): PrintBridgePayload {
    val cfg = config.value
    val summary = formatItemsSummary(items)
    return PrintBridgePayload(
      jobType = "RECEIPT",
      orderId = order.id,
      orderNumber = order.orderNumber,
      tableOrDestination = order.tableOrDestination,
      customerName = order.customerName,
      itemsSummary = summary,
      totalUsd = order.grandTotalUsd,
      totalBs = order.grandTotalBs,
      exchangeRate = order.exchangeRate,
      title = "Ticket #${order.orderNumber}",
      html58Mm = HtmlTicketGenerator.generateOrderReceiptHtml(order, items, cfg, PaperWidth.WIDTH_58MM),
      html80Mm = HtmlTicketGenerator.generateOrderReceiptHtml(order, items, cfg, PaperWidth.WIDTH_80MM)
    )
  }

  private fun buildKitchenTicketPrintPayload(order: OrderDoc, items: List<CartOrderItem>): PrintBridgePayload {
    val summary = formatItemsSummary(items)
    return PrintBridgePayload(
      jobType = "KITCHEN",
      orderId = order.id,
      orderNumber = order.orderNumber,
      tableOrDestination = order.tableOrDestination,
      customerName = order.customerName,
      itemsSummary = summary,
      totalUsd = order.totalUsd,
      totalBs = order.totalBs,
      exchangeRate = order.exchangeRate,
      title = "Comanda Cocina #${order.orderNumber}",
      html58Mm = HtmlTicketGenerator.generateKitchenTicketHtml(order, items, PaperWidth.WIDTH_58MM),
      html80Mm = HtmlTicketGenerator.generateKitchenTicketHtml(order, items, PaperWidth.WIDTH_80MM)
    )
  }

  private fun buildClosurePrintPayload(closure: ClosureDoc): PrintBridgePayload {
    val cfg = config.value
    return PrintBridgePayload(
      jobType = "CLOSURE",
      orderNumber = closure.closureNumber,
      tableOrDestination = "Cierre ${closure.closureType}",
      customerName = closure.closedBy.ifBlank { "Caja" },
      itemsSummary = "${closure.orderCount} facturas cerradas",
      totalUsd = closure.totalSalesUsd,
      totalBs = closure.totalSalesBs,
      exchangeRate = cfg.exchangeRateUsdToBs,
      title = "Cierre ${closure.closureType} #${closure.closureNumber}",
      html58Mm = HtmlTicketGenerator.generateClosureReceiptHtml(closure, cfg, PaperWidth.WIDTH_58MM),
      html80Mm = HtmlTicketGenerator.generateClosureReceiptHtml(closure, cfg, PaperWidth.WIDTH_80MM)
    )
  }

  private fun buildConsumptionPrintPayload(entry: InternalConsumptionDoc): PrintBridgePayload {
    val cfg = config.value
    val items = parseInternalConsumptionItems(entry.deductedItemsJson)
    return PrintBridgePayload(
      jobType = "CONSUMPTION",
      tableOrDestination = entry.consumerGroup,
      customerName = entry.consumerName,
      itemsSummary = entry.itemsSummary,
      totalUsd = entry.remainingUsd,
      totalBs = entry.remainingBs(cfg.exchangeRateUsdToBs),
      exchangeRate = cfg.exchangeRateUsdToBs,
      title = "Consumo ${entry.consumerName}",
      html58Mm = HtmlTicketGenerator.generateInternalConsumptionReceiptHtml(entry, items, cfg, PaperWidth.WIDTH_58MM),
      html80Mm = HtmlTicketGenerator.generateInternalConsumptionReceiptHtml(entry, items, cfg, PaperWidth.WIDTH_80MM)
    )
  }

  fun showThermalTicket(
    title: String,
    ticketText: String,
    printPayload: PrintBridgePayload? = null
  ) {
    _currentTicketTitle.value = title
    _currentTicketText.value = ticketText
    _currentPrintBridgePayload.value = printPayload ?: PrintBridgePayload(
      jobType = "OTHER",
      tableOrDestination = "Ticket",
      customerName = _customerName.value,
      itemsSummary = title,
      exchangeRate = config.value.exchangeRateUsdToBs,
      title = title,
      html58Mm = HtmlTicketGenerator.generatePlainTextTicketHtml(title, ticketText, PaperWidth.WIDTH_58MM),
      html80Mm = HtmlTicketGenerator.generatePlainTextTicketHtml(title, ticketText, PaperWidth.WIDTH_80MM)
    )
    _showTicketDialog.value = true
  }

  fun closeTicketDialog() {
    _showTicketDialog.value = false
  }

  fun showOrderKitchenTicket(order: OrderDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val items = parseCartItems(order.itemsJson)
    val ticket = ThermalTicketHelper.generateKitchenTicketText(order, items, paperWidth)
    showThermalTicket(
      "Comanda Cocina #${order.orderNumber}",
      ticket,
      buildKitchenTicketPrintPayload(order, items)
    )
  }

  fun showOrderReceiptTicket(order: OrderDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val items = parseCartItems(order.itemsJson)
    val ticket = ThermalTicketHelper.generateOrderReceiptText(order, items, config.value, paperWidth)
    showThermalTicket(
      "Ticket Pedido #${order.orderNumber}",
      ticket,
      buildOrderReceiptPrintPayload(order, items)
    )
  }

  fun showClosureTicket(closure: ClosureDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val ticket = ThermalTicketHelper.generateClosureReceiptText(closure, config.value, paperWidth)
    showThermalTicket(
      "Ticket Cierre #${closure.closureNumber}",
      ticket,
      buildClosurePrintPayload(closure)
    )
  }

  fun showConsumptionTicket(entry: InternalConsumptionDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val items = parseInternalConsumptionItems(entry.deductedItemsJson)
    val ticket = ThermalTicketHelper.generateInternalConsumptionReceiptText(entry, items, config.value, paperWidth)
    showThermalTicket(
      "Consumo ${entry.consumerName}",
      ticket,
      buildConsumptionPrintPayload(entry)
    )
  }

  private fun enqueuePayloadToPc(payload: PrintBridgePayload, paperWidth: PaperWidth) {
    val mm = paperWidth.mmWidth.let { if (it >= 75) 80 else 58 }
    val html = if (mm == 80) payload.html80Mm.ifBlank { payload.html58Mm } else payload.html58Mm.ifBlank { payload.html80Mm }
    val requester = _currentLoggedUser.value?.displayName ?: _currentLoggedUser.value?.username ?: "Móvil"
    viewModelScope.launch {
      val res = repository.enqueuePrintJob(
        PrintJobDoc(
          status = "pendiente",
          jobType = payload.jobType,
          orderId = payload.orderId,
          orderNumber = payload.orderNumber,
          tableOrDestination = payload.tableOrDestination,
          customerName = payload.customerName,
          itemsSummary = payload.itemsSummary,
          totalUsd = payload.totalUsd,
          totalBs = payload.totalBs,
          exchangeRate = payload.exchangeRate,
          paperWidth = mm,
          title = payload.title,
          html = html,
          requestedBy = requester,
          sourcePlatform = "ANDROID"
        )
      )
      res.fold(
        onSuccess = { _userMessage.value = "🖨️ Enviado a imprimir en PC (15T2U)" },
        onFailure = { _userMessage.value = "Error enviando impresión a PC: ${it.localizedMessage}" }
      )
    }
  }

  fun sendOrderReceiptToPc(order: OrderDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val items = parseCartItems(order.itemsJson)
    enqueuePayloadToPc(buildOrderReceiptPrintPayload(order, items), paperWidth)
  }

  fun sendKitchenTicketToPc(order: OrderDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val items = parseCartItems(order.itemsJson)
    enqueuePayloadToPc(buildKitchenTicketPrintPayload(order, items), paperWidth)
  }

  fun sendClosureToPc(closure: ClosureDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    enqueuePayloadToPc(buildClosurePrintPayload(closure), paperWidth)
  }

  fun sendConsumptionToPc(entry: InternalConsumptionDoc, paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    enqueuePayloadToPc(buildConsumptionPrintPayload(entry), paperWidth)
  }

  fun sendSpecialSheetToPc(
    customerName: String,
    html58Mm: String,
    html80Mm: String = html58Mm,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ) {
    val payload = PrintBridgePayload(
      jobType = "SPECIAL_SHEET",
      tableOrDestination = "Hoja Especial",
      customerName = customerName,
      itemsSummary = "Hoja especial de agradecimiento",
      exchangeRate = config.value.exchangeRateUsdToBs,
      title = "Hoja Especial - $customerName",
      html58Mm = html58Mm,
      html80Mm = html80Mm
    )
    enqueuePayloadToPc(payload, paperWidth)
  }

  fun sendCurrentTicketDialogToPc(paperWidth: PaperWidth = PaperWidth.WIDTH_58MM) {
    val payload = _currentPrintBridgePayload.value ?: PrintBridgePayload(
      jobType = "OTHER",
      tableOrDestination = "Ticket",
      customerName = _customerName.value,
      itemsSummary = _currentTicketTitle.value,
      exchangeRate = config.value.exchangeRateUsdToBs,
      title = _currentTicketTitle.value.ifBlank { "Ticket" },
      html58Mm = HtmlTicketGenerator.generatePlainTextTicketHtml(_currentTicketTitle.value, _currentTicketText.value, PaperWidth.WIDTH_58MM),
      html80Mm = HtmlTicketGenerator.generatePlainTextTicketHtml(_currentTicketTitle.value, _currentTicketText.value, PaperWidth.WIDTH_80MM)
    )
    enqueuePayloadToPc(payload, paperWidth)
  }

  /**
   * Toma Rápida de Pedido: Envía directo a cocina e imprime automáticamente la comanda térmica en 58mm o 80mm.
   * Deja la comanda abierta para ingresar el pago con el método utilizado posteriormente.
   */
  fun submitFastOrderToKitchen(
    context: Context,
    customerName: String = _customerName.value,
    customerPhone: String = _customerPhone.value,
    tableOrDestination: String = _tableOrDestination.value,
    notes: String = "",
    paperWidth: PaperWidth = ThermalPrinterManager.getPaperWidth(context)
  ) {
    val currentCartItems = _cart.value
    if (currentCartItems.isEmpty()) {
      _userMessage.value = "Agregue al menos un plato a la comanda"
      return
    }

    viewModelScope.launch {
      try {
        val nextOrderNumber = computeNextShiftOrderNumber()
        val rate = config.value.exchangeRateUsdToBs
        val totalUsd = currentCartItems.sumOf { it.priceUsd * it.quantity }
        val totalBs = totalUsd * rate

        val serializedItems = repository.serializeCartItems(currentCartItems)
        val order = OrderDoc(
          orderNumber = nextOrderNumber,
          customerName = customerName.ifBlank { "Cliente" },
          customerPhone = customerPhone.trim(),
          tableOrDestination = tableOrDestination.ifBlank { "Mesa 1" },
          timestamp = System.currentTimeMillis(),
          status = "EN_COCINA",
          totalUsd = totalUsd,
          exchangeRate = rate,
          totalBs = totalBs,
          paymentMethod = "PENDIENTE",
          isPaid = false,
          notes = notes,
          createdBy = _currentLoggedUser.value?.displayName ?: "Personal",
          itemsJson = serializedItems
        )

        val newOrderId = repository.createOrderAndDeductStock(
          order = order,
          cartItems = currentCartItems,
          menuList = menuItems.value
        )

        // Limpiar comanda inmediatamente para atender al siguiente cliente al instante
        clearCart()
        _customerName.value = "Cliente"
        _customerPhone.value = ""

        val savedOrder = order.copy(id = newOrderId)
        pendingOrderPatches[newOrderId] = savedOrder
        _orders.update { list -> listOf(savedOrder) + list.filterNot { it.id == newOrderId } }
        applyOptimisticPatchToKitchenList(savedOrder)
        val kitchenTicketText = ThermalTicketHelper.generateKitchenTicketText(savedOrder, currentCartItems, paperWidth)

        // Impresión automática de la comanda de cocina en máquina térmica (58mm / 80mm)
        ThermalTicketHelper.printTicketViaPrintManager(
          context = context,
          title = "Comanda Cocina #${savedOrder.orderNumber}",
          ticketText = kitchenTicketText,
          paperWidth = paperWidth
        )

        showThermalTicket(
          "Comanda Cocina #${savedOrder.orderNumber}",
          kitchenTicketText,
          buildKitchenTicketPrintPayload(savedOrder, currentCartItems)
        )
        _userMessage.value = "⚡ ¡Comanda #${savedOrder.orderNumber} enviada e impresa automáticamente en cocina!"
      } catch (e: Exception) {
        _userMessage.value = "Error al enviar comanda: ${e.localizedMessage}"
      }
    }
  }

  /**
   * Cobro Posterior de Comanda: Permite ingresar el pago con cualquier moneda/método (o mixto) + propina configurable
   * y vuelve a imprimir el ticket con los montos y métodos de pago aplicados en 58mm o 80mm.
   * Evita expresamente volver a cobrar una cuenta ya pagada y desaparece al primer toque de "Por Cobrar".
   */
  fun settlePaymentAndPrintReceipt(
    context: Context,
    order: OrderDoc,
    paymentMethod: String,
    usdPaid: Double,
    pagoMovilBs: Double,
    puntoVentaBs: Double,
    refCode: String,
    notes: String = "",
    paperWidth: PaperWidth = ThermalPrinterManager.getPaperWidth(context),
    tipUsd: Double = 0.0,
    tipPercent: Double = 0.0,
    noTip: Boolean = false,
    paymentCurrency: String = "USD",
    amountTransferBs: Double = 0.0,
    amountOtherCurrency: Double = 0.0,
    otherCurrencyCode: String = "",
    otherCurrencyRate: Double = 1.0,
    paymentSplitsJson: String = ""
  ) {
    if (order.isPaid) {
      _userMessage.value = "⚠️ La orden #${order.orderNumber} ya fue pagada con ${order.paymentMethod}. No se puede volver a cobrar."
      return
    }

    val safeTipUsd = if (noTip) 0.0 else tipUsd.coerceAtLeast(0.0)
    val safeTipBs = safeTipUsd * order.exchangeRate
    val now = System.currentTimeMillis()
    val mergedNotes = if (notes.isNotBlank()) {
      if (order.notes.isBlank()) notes else "${order.notes} | $notes"
    } else order.notes

    val updatedOrder = order.copy(
      isPaid = true,
      paymentMethod = paymentMethod,
      paymentCurrency = paymentCurrency,
      amountUsdPaid = usdPaid,
      amountPagoMovilBs = pagoMovilBs,
      amountPuntoVentaBs = puntoVentaBs,
      amountTransferBs = amountTransferBs,
      amountOtherCurrency = amountOtherCurrency,
      otherCurrencyCode = otherCurrencyCode,
      otherCurrencyRate = otherCurrencyRate,
      paymentSplitsJson = paymentSplitsJson,
      tipUsd = safeTipUsd,
      tipBs = safeTipBs,
      tipPercent = if (noTip) 0.0 else tipPercent,
      noTip = noTip,
      referenceCode = refCode,
      paidAt = now,
      notes = mergedNotes
    )

    // Actualización optimista instantánea + registro en overlay para evitar reversión por snapshots en caché
    pendingOrderPatches[order.id] = updatedOrder
    _orders.update { list -> list.map { if (it.id == order.id) updatedOrder else it } }
    applyOptimisticPatchToKitchenList(updatedOrder)

    // Mostrar e imprimir recibo al instante sin bloquear por red
    val items = parseCartItems(order.itemsJson)
    val receiptText = ThermalTicketHelper.generateOrderReceiptText(
      order = updatedOrder,
      items = items,
      config = config.value,
      paperWidth = paperWidth
    )
    ThermalTicketHelper.printTicketViaPrintManager(
      context = context,
      title = "Factura Cliente #${updatedOrder.orderNumber}",
      ticketText = receiptText,
      paperWidth = paperWidth
    )
    showThermalTicket(
      "Factura Cliente #${updatedOrder.orderNumber}",
      receiptText,
      buildOrderReceiptPrintPayload(updatedOrder, items)
    )
    _userMessage.value = "💳 ¡Orden #${updatedOrder.orderNumber} marcada como PAGADA!"

    viewModelScope.launch {
      try {
        repository.markOrderAsPaid(
          orderId = order.id,
          paymentMethod = paymentMethod,
          amountUsd = usdPaid,
          amountPagoMovilBs = pagoMovilBs,
          amountPuntoVentaBs = puntoVentaBs,
          refCode = refCode,
          tipUsd = safeTipUsd,
          tipBs = safeTipBs,
          tipPercent = if (noTip) 0.0 else tipPercent,
          noTip = noTip,
          paymentCurrency = paymentCurrency,
          amountTransferBs = amountTransferBs,
          amountOtherCurrency = amountOtherCurrency,
          otherCurrencyCode = otherCurrencyCode,
          otherCurrencyRate = otherCurrencyRate,
          paymentSplitsJson = paymentSplitsJson,
          paidAt = now,
          updatedNotes = mergedNotes
        )
      } catch (e: Exception) {
        _userMessage.value = "⚠️ Pago guardado localmente (pendiente de nube): ${e.localizedMessage}"
      }
    }
  }

  /**
   * Cobro Rápido en un solo toque (soporta propina rápida opcional o "Sin propina", desaparece de Por Cobrar al instante)
   */
  fun quickMarkOrderAsPaidCash(
    context: Context,
    order: OrderDoc,
    paperWidth: PaperWidth = ThermalPrinterManager.getPaperWidth(context),
    tipUsd: Double = 0.0,
    tipPercent: Double = 0.0,
    noTip: Boolean = true,
    paymentMethod: String = "USD_EFECTIVO",
    paymentCurrency: String = "USD",
    referenceCode: String = ""
  ) {
    if (order.isPaid) {
      _userMessage.value = "⚠️ La orden #${order.orderNumber} ya está pagada. No se puede volver a cobrar."
      return
    }
    val safeTip = if (noTip) 0.0 else tipUsd.coerceAtLeast(0.0)
    val totalWithTipUsd = order.totalUsd + safeTip
    val totalWithTipBs = totalWithTipUsd * order.exchangeRate
    val usdPaid = if (paymentCurrency == "USD" || paymentCurrency == "USDT") totalWithTipUsd else 0.0
    val pmBs = if (paymentMethod == "PAGO_MOVIL") totalWithTipBs else 0.0
    val pvBs = if (paymentMethod == "PUNTO_VENTA") totalWithTipBs else 0.0
    val trBs = if (paymentMethod == "TRANSFERENCIA") totalWithTipBs else 0.0
    val cleanRef = referenceCode.trim()
    val finalRef = cleanRef.ifBlank { "COBRO_RAPIDO" }
    val finalNotes = if (cleanRef.isNotBlank()) "Cobro Rápido • Ref: $cleanRef" else "Cobro Rápido"

    settlePaymentAndPrintReceipt(
      context = context,
      order = order,
      paymentMethod = paymentMethod,
      usdPaid = usdPaid,
      pagoMovilBs = pmBs,
      puntoVentaBs = pvBs,
      refCode = finalRef,
      notes = finalNotes,
      paperWidth = paperWidth,
      tipUsd = safeTip,
      tipPercent = if (noTip) 0.0 else tipPercent,
      noTip = noTip,
      paymentCurrency = paymentCurrency,
      amountTransferBs = trBs
    )
  }

  /**
   * Re-impresión de Factura de Cuenta ya Pagada (sin alterar el estado ni volver a cobrar)
   */
  fun reprintPaidOrderReceipt(
    context: Context,
    order: OrderDoc,
    paperWidth: PaperWidth = ThermalPrinterManager.getPaperWidth(context)
  ) {
    val items = parseCartItems(order.itemsJson)
    val receiptText = ThermalTicketHelper.generateOrderReceiptText(
      order = order,
      items = items,
      config = config.value,
      paperWidth = paperWidth
    )
    ThermalTicketHelper.printTicketViaPrintManager(
      context = context,
      title = "Copia Factura #${order.orderNumber}",
      ticketText = receiptText,
      paperWidth = paperWidth
    )
    showThermalTicket(
      "Copia Factura #${order.orderNumber}",
      receiptText,
      buildOrderReceiptPrintPayload(order, items)
    )
    _userMessage.value = "🖨️ Re-imprimiendo factura de Orden #${order.orderNumber} (PAGADA)"
  }

  /**
   * Liquida todas las cuentas acumuladas de días previos de un cliente en un solo toque.
   * Las marca como pagadas de inmediato para quitarlas de cuentas por cobrar acumuladas.
   */
  fun settleCustomerDebtGroup(
    group: CustomerDebtGroup,
    paymentMethod: String = "USD_EFECTIVO",
    paymentCurrency: String = "USD",
    refCode: String = "LIQ_ACUMULADA",
    notes: String = "Liquidación de saldo acumulado"
  ) {
    val ordersToPay = group.orders.filter { !it.isPaid && it.status != "CANCELADO" }
    if (ordersToPay.isEmpty()) return
    val now = System.currentTimeMillis()
    val paidIds = ordersToPay.map { it.id }.toSet()

    _orders.update { list ->
      list.map { ord ->
        if (ord.id in paidIds) {
          val patched = ord.copy(
            isPaid = true,
            paymentMethod = paymentMethod,
            paymentCurrency = paymentCurrency,
            amountUsdPaid = if (paymentCurrency == "USD" || paymentMethod == "ZELLE" || paymentMethod == "USD_EFECTIVO") ord.totalUsd else 0.0,
            amountPagoMovilBs = if (paymentMethod == "PAGO_MOVIL") ord.totalBs else 0.0,
            amountPuntoVentaBs = if (paymentMethod == "PUNTO_VENTA") ord.totalBs else 0.0,
            amountTransferBs = if (paymentMethod == "TRANSFERENCIA") ord.totalBs else 0.0,
            noTip = true,
            tipUsd = 0.0,
            tipBs = 0.0,
            referenceCode = refCode,
            paidAt = now
          )
          pendingOrderPatches[ord.id] = patched
          applyOptimisticPatchToKitchenList(patched)
          patched
        } else ord
      }
    }

    _userMessage.value = "✅ Saldo acumulado de ${group.customerName} ($${String.format(Locale.US, "%.2f", group.totalDebtUsd)}) marcado como PAGADO"

    viewModelScope.launch {
      val res = repository.markMultipleOrdersAsPaid(
        orders = ordersToPay,
        paymentMethod = paymentMethod,
        paymentCurrency = paymentCurrency,
        refCode = refCode,
        notes = notes,
        paidAt = now
      )
      res.onFailure {
        _userMessage.value = "⚠️ Guardado localmente (pendiente nube): ${it.localizedMessage}"
      }
    }
  }

  fun parseClosureTableBreakdown(json: String): List<ClosureTableEntry> =
    repository.parseClosureTableBreakdown(json)

  fun parseInternalConsumptionItems(json: String): List<InternalConsumptionItem> =
    repository.parseInternalConsumptionItems(json)

  fun recordInternalConsumption(
    consumerGroup: String,
    consumerName: String,
    items: List<InternalConsumptionItem>,
    totalValueUsd: Double,
    notes: String = ""
  ) {
    if (items.isEmpty()) {
      _userMessage.value = "Agrega al menos un plato o insumo del inventario"
      return
    }
    val rate = config.value.exchangeRateUsdToBs
    val hasMenu = items.any { it.kind.equals("MENU", ignoreCase = true) }
    val hasSupply = items.any { it.kind.equals("SUPPLY", ignoreCase = true) }
    val itemSource = when {
      hasMenu && hasSupply -> "MIXTO"
      hasSupply -> "SUPPLY"
      else -> "MENU"
    }
    val summary = items.joinToString(" • ") { it ->
      val unitSuffix = if (it.kind.equals("SUPPLY", ignoreCase = true)) it.unit else "x"
      val ex = if (it.excludedIngredientNames.isNotEmpty()) {
        " (SIN ${it.excludedIngredientNames.joinToString(", ")})"
      } else ""
      "${String.format(Locale.US, "%.2f", it.quantity).trimEnd('0').trimEnd('.')}$unitSuffix ${it.name}$ex"
    }
    val safeVal = totalValueUsd.coerceAtLeast(0.0)
    val doc = InternalConsumptionDoc(
      timestamp = System.currentTimeMillis(),
      consumerGroup = consumerGroup,
      consumerName = consumerName.ifBlank {
        when (consumerGroup) {
          "JEFES" -> "Jefe / Dueño"
          "FAMILIARES" -> "Familiar"
          else -> "Trabajador"
        }
      },
      itemSource = itemSource,
      itemsSummary = summary,
      totalValueUsd = safeVal,
      exchangeRate = rate,
      totalValueBs = safeVal * rate,
      notes = notes.trim(),
      recordedBy = _currentLoggedUser.value?.displayName ?: "Administrador"
    )
    viewModelScope.launch {
      val res = repository.recordInternalConsumption(doc, items, menuItems.value)
      res.fold(
        onSuccess = {
          _userMessage.value = String.format(Locale.US, "🏠 Consumo interno descontado ($%.2f)", safeVal)
        },
        onFailure = {
          _userMessage.value = "Error registrando consumo interno: ${it.localizedMessage}"
        }
      )
    }
  }

  fun deleteInternalConsumption(entry: InternalConsumptionDoc, restoreStock: Boolean = true) {
    viewModelScope.launch {
      val res = repository.deleteInternalConsumption(entry, restoreStock, menuItems.value)
      res.fold(
        onSuccess = {
          _userMessage.value = if (restoreStock) "Consumo eliminado y stock restaurado" else "Registro eliminado"
        },
        onFailure = {
          _userMessage.value = "Error eliminando consumo: ${it.localizedMessage}"
        }
      )
    }
  }

  fun recordInternalConsumptionPayment(
    entry: InternalConsumptionDoc,
    amountUsd: Double,
    method: String = "DESCUENTO_NOMINA",
    note: String = ""
  ) {
    if (amountUsd <= 0.0) {
      _userMessage.value = "Ingresa un monto mayor a $0.00"
      return
    }
    val recordedBy = _currentLoggedUser.value?.displayName ?: "Administrador"
    val rate = config.value.exchangeRateUsdToBs
    viewModelScope.launch {
      val res = repository.recordInternalConsumptionPayment(
        entry = entry,
        amountUsd = amountUsd,
        method = method,
        note = note,
        recordedBy = recordedBy,
        exchangeRate = rate
      )
      res.fold(
        onSuccess = { updated ->
          _userMessage.value = if (updated.isFullySettled) {
            "✅ Consumo de ${updated.consumerName} SALDADO por completo"
          } else {
            String.format(
              Locale.US,
              "💵 Descuento de $%.2f aplicado a ${updated.consumerName} (Falta: $%.2f)",
              amountUsd.coerceAtMost(entry.remainingUsd),
              updated.remainingUsd
            )
          }
        },
        onFailure = {
          _userMessage.value = "Error registrando descuento: ${it.localizedMessage}"
        }
      )
    }
  }

  fun settleEmployeeConsumptions(
    consumerName: String,
    entries: List<InternalConsumptionDoc>,
    method: String = "DESCUENTO_NOMINA",
    note: String = "Liquidación total de consumos"
  ) {
    val pending = entries.filter { !it.isFullySettled }
    if (pending.isEmpty()) {
      _userMessage.value = "$consumerName no tiene saldo pendiente"
      return
    }
    val recordedBy = _currentLoggedUser.value?.displayName ?: "Administrador"
    val rate = config.value.exchangeRateUsdToBs
    viewModelScope.launch {
      val res = repository.settleEmployeeConsumptions(
        entries = pending,
        method = method,
        note = note,
        recordedBy = recordedBy,
        exchangeRate = rate
      )
      res.fold(
        onSuccess = { count ->
          _userMessage.value = "✅ Se saldaron $count factura(s) de consumo de $consumerName"
        },
        onFailure = {
          _userMessage.value = "Error liquidando consumos: ${it.localizedMessage}"
        }
      )
    }
  }

  fun clearTestOrdersAndClosures() {
    if (_currentLoggedUser.value?.username?.trim()?.lowercase() != "admin") {
      _userMessage.value = "Solo el administrador principal (admin) puede limpiar pedidos y cierres de prueba"
      return
    }
    viewModelScope.launch {
      _userMessage.value = "Limpiando pedidos y cierres de prueba..."
      val res = repository.clearTestOrdersAndClosures()
      res.fold(
        onSuccess = { (deletedOrders, deletedClosures) ->
          pendingOrderPatches.clear()
          pendingDeletedOrderIds.clear()
          _orders.value = emptyList()
          _activeKitchenOrders.value = emptyList()
          _userMessage.value = "🧹 Listo: $deletedOrders pedidos y $deletedClosures cierres eliminados (Menú e Inventario intactos)"
        },
        onFailure = {
          _userMessage.value = "Error limpiando datos de prueba: ${it.localizedMessage}"
        }
      )
    }
  }

  override fun onCleared() {
    super.onCleared()
    UrgentAlarmPlayer.stopAlarm()
    KitchenTvBgMusicPlayer.stop()
    localWebServer.stop()
    try {
      networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
    } catch (_: Exception) {}
  }
}
