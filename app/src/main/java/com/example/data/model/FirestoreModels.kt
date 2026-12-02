package com.example.data.model

import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import org.json.JSONArray

/**
 * Roles de usuario en el sistema
 */
enum class UserRole {
  ADMIN,
  STAFF
}

@IgnoreExtraProperties
data class UserProfile(
  val id: String = "",
  val userId: String = "",
  val email: String = "",
  val displayName: String = "",
  val role: String = "STAFF", // "ADMIN" o "STAFF"
  val createdAt: Long = System.currentTimeMillis()
)

@IgnoreExtraProperties
data class SystemUserDoc(
  val id: String = "", // username in lowercase
  val username: String = "admin",
  val password: String = "admin200",
  val displayName: String = "Administrador",
  val role: String = "ADMIN", // "ADMIN" o "STAFF"
  val createdAt: Long = System.currentTimeMillis(),
  @get:PropertyName("isActive")
  @field:PropertyName("isActive")
  val isActive: Boolean = true,

  // --- Permisos de Acceso a la Aplicación Android (Tablet / Teléfono) ---
  val canUsePosApp: Boolean = true,        // Tomar pedidos y crear comandas
  val canUseKitchenApp: Boolean = true,    // Monitor de Cocina KDS
  val canUseBillingApp: Boolean = true,    // Cobrar cuentas y emitir recibos
  val canUseInventoryApp: Boolean = false, // Inventario e Insumos
  val canUseClosuresApp: Boolean = false,  // Cierres de Caja y Reportes Financieros
  val canUseMenuApp: Boolean = false,      // Gestión de Menú y Precios
  val canUseSettingsApp: Boolean = false,  // Ajustes del Sistema y Usuarios

  // --- Permisos de Acceso a la Computadora (PC / Web) ---
  val canAccessPc: Boolean = true,         // Permiso general para entrar desde PC
  val canUsePosPc: Boolean = true,         // Tomar pedidos desde PC
  val canUseKitchenPc: Boolean = true,     // Monitor de Cocina en PC
  val canUseBillingPc: Boolean = true,     // Cobrar y ver cuentas en PC
  val canUseInventoryPc: Boolean = false,  // Control de Stock e Insumos en PC
  val canUseReportsPc: Boolean = false,    // Cierres y Reportes Financieros en PC
  val alarmSoundEnabled: Boolean = true    // Solo editable por el Administrador Principal
) {
  val isAdmin: Boolean get() = role.equals("ADMIN", ignoreCase = true)

  fun hasPosApp(): Boolean = isAdmin || canUsePosApp
  fun hasKitchenApp(): Boolean = isAdmin || canUseKitchenApp
  fun hasBillingApp(): Boolean = isAdmin || canUseBillingApp
  fun hasInventoryApp(): Boolean = isAdmin || canUseInventoryApp
  fun hasClosuresApp(): Boolean = isAdmin || canUseClosuresApp
  fun hasMenuApp(): Boolean = isAdmin || canUseMenuApp
  fun hasSettingsApp(): Boolean = isAdmin || canUseSettingsApp

  fun hasAccessPc(): Boolean = isAdmin || canAccessPc
  fun hasPosPc(): Boolean = isAdmin || (canAccessPc && canUsePosPc)
  fun hasKitchenPc(): Boolean = isAdmin || (canAccessPc && canUseKitchenPc)
  fun hasBillingPc(): Boolean = isAdmin || (canAccessPc && canUseBillingPc)
  fun hasInventoryPc(): Boolean = isAdmin || (canAccessPc && canUseInventoryPc)
  fun hasReportsPc(): Boolean = isAdmin || (canAccessPc && canUseReportsPc)
}

@IgnoreExtraProperties
data class SupplyDoc(
  val id: String = "",
  val name: String = "",
  val currentStock: Double = 0.0,
  val minStockThreshold: Double = 5.0,
  val unit: String = "kg", // "kg", "g", "ud", "porc", "lt"
  val costUsd: Double = 0.0,
  val recommendedRestock: Double = 10.0,
  val outOfStock: Boolean = false
)

@IgnoreExtraProperties
data class IngredientRequirement(
  val supplyId: String = "",
  val supplyName: String = "",
  val quantityRequired: Double = 0.0,
  val unit: String = "kg",
  @get:PropertyName("isRemovable")
  @field:PropertyName("isRemovable")
  val isRemovable: Boolean = true
)

@IgnoreExtraProperties
data class MenuItemExtra(
  val name: String = "",
  val priceUsd: Double = 0.0,
  val supplyId: String = "",
  val supplyName: String = "",
  val quantityRequired: Double = 0.0,
  val unit: String = ""
)

@IgnoreExtraProperties
data class MenuItemFlavorOption(
  val name: String = "",
  val supplyId: String = "",
  val supplyName: String = "",
  val quantityRequired: Double = 1.0,
  val unit: String = "ud"
)

@IgnoreExtraProperties
data class SelectedFlavorOption(
  val name: String = "",
  val count: Int = 0,
  val supplyId: String = "",
  val supplyName: String = "",
  val quantityRequired: Double = 1.0,
  val unit: String = "ud"
)

data class FlavorOptionAvailability(
  val option: MenuItemFlavorOption,
  val supply: SupplyDoc?,
  val isAvailable: Boolean,
  val maxUnits: Int
)

@IgnoreExtraProperties
data class MenuItemDoc(
  val id: String = "",
  val name: String = "",
  val description: String = "",
  val category: String = "Parrillas",
  val priceUsd: Double = 0.0,
  @get:PropertyName("isAvailable")
  @field:PropertyName("isAvailable")
  val isAvailable: Boolean = true,
  val ingredientsJson: String = "", // Lista de IngredientRequirement en JSON
  val extrasJson: String = "",      // Lista de MenuItemExtra en JSON
  @get:PropertyName("isConfigurableOptions")
  @field:PropertyName("isConfigurableOptions")
  val isConfigurableOptions: Boolean = false,
  val requiredOptionUnits: Int = 6,
  val flavorOptionsJson: String = "" // Lista de MenuItemFlavorOption en JSON
)

@IgnoreExtraProperties
data class CartOrderItem(
  val menuItemId: String = "",
  val dishName: String = "",
  val quantity: Int = 1,
  val priceUsd: Double = 0.0,
  val excludedIngredientNames: List<String> = emptyList(),
  val specialInstructions: String = "",
  val selectedExtras: List<MenuItemExtra> = emptyList(),
  val selectedFlavors: List<SelectedFlavorOption> = emptyList(),
  val requiredFlavorUnits: Int = 0
)

@IgnoreExtraProperties
data class PaymentSplit(
  val method: String = "USD_EFECTIVO", // "USD_EFECTIVO", "PAGO_MOVIL", "PUNTO_VENTA", "TRANSFERENCIA", "ZELLE", "OTRA_DIVISA"
  val currency: String = "USD",        // "USD", "VES", "EUR", "COP", "USDT"
  val amount: Double = 0.0,
  val equivalentUsd: Double = 0.0,
  val exchangeRateUsed: Double = 1.0,
  val reference: String = ""
)

@IgnoreExtraProperties
data class OrderDoc(
  val id: String = "",
  val orderNumber: Int = 1,
  val customerName: String = "Cliente",
  val customerPhone: String = "",
  val tableOrDestination: String = "Mesa 1",
  val timestamp: Long = System.currentTimeMillis(),
  val status: String = "EN_COCINA", // "EN_COCINA", "LISTO", "ENTREGADO", "CANCELADO"
  val totalUsd: Double = 0.0,
  val exchangeRate: Double = 65.0,
  val totalBs: Double = 0.0,
  val tipUsd: Double = 0.0,
  val tipBs: Double = 0.0,
  val tipPercent: Double = 0.0,
  val noTip: Boolean = false,
  val paymentMethod: String = "PENDIENTE", // "USD_EFECTIVO", "PAGO_MOVIL", "PUNTO_VENTA", "TRANSFERENCIA", "ZELLE", "OTRA_DIVISA", "MIXTO", "PENDIENTE"
  val paymentCurrency: String = "USD",     // "USD", "VES", "EUR", "COP", "USDT", "MIXTO"
  val amountUsdPaid: Double = 0.0,
  val amountPagoMovilBs: Double = 0.0,
  val amountPuntoVentaBs: Double = 0.0,
  val amountTransferBs: Double = 0.0,
  val amountOtherCurrency: Double = 0.0,
  val otherCurrencyCode: String = "",
  val otherCurrencyRate: Double = 1.0,
  val paymentSplitsJson: String = "",
  val referenceCode: String = "",
  val notes: String = "",
  @get:PropertyName("isPaid")
  @field:PropertyName("isPaid")
  val isPaid: Boolean = false,
  val paidAt: Long = 0L,
  val createdBy: String = "",
  val itemsJson: String = "", // Lista de CartOrderItem
  val closureId: String? = null
) {
  val grandTotalUsd: Double get() = totalUsd + tipUsd
  val grandTotalBs: Double get() = totalBs + tipBs
}

@IgnoreExtraProperties
data class CustomerDoc(
  val id: String = "",
  val name: String = "",
  val phone: String = "",
  val lastTableOrDestination: String = "Mesa 1",
  val notes: String = "",
  val totalOrders: Int = 0,
  val visitCount: Int = 0,
  val totalSpentUsd: Double = 0.0,
  val lastVisitAt: Long = System.currentTimeMillis(),
  val createdAt: Long = System.currentTimeMillis()
) {
  val effectiveVisits: Int get() = maxOf(visitCount, totalOrders)
}

@IgnoreExtraProperties
data class ClosureTableEntry(
  val orderNumber: Int = 0,
  val tableOrDestination: String = "",
  val customerName: String = "",
  val netUsd: Double = 0.0,
  val tipUsd: Double = 0.0,
  val totalPaidUsd: Double = 0.0,
  val totalPaidBs: Double = 0.0,
  val paymentMethod: String = "",
  val paymentCurrency: String = "USD",
  @get:PropertyName("isPaid")
  @field:PropertyName("isPaid")
  val isPaid: Boolean = true,
  val timestamp: Long = 0L
)

@IgnoreExtraProperties
data class ClosureDoc(
  val id: String = "",
  val closureType: String = "DIARIO", // "DIARIO", "SEMANAL", "MENSUAL"
  val closureNumber: Int = 1,
  val timestamp: Long = System.currentTimeMillis(),
  val startDate: Long = 0L,
  val endDate: Long = System.currentTimeMillis(),
  val totalSalesUsd: Double = 0.0,
  val totalSalesBs: Double = 0.0,
  val netSalesUsd: Double = 0.0,
  val netSalesBs: Double = 0.0,
  val totalTipsUsd: Double = 0.0,
  val totalTipsBs: Double = 0.0,
  val totalUsdCash: Double = 0.0,
  val totalPagoMovilBs: Double = 0.0,
  val totalPuntoVentaBs: Double = 0.0,
  val totalTransferBs: Double = 0.0,
  val totalOtherCurrencySummary: String = "",
  val orderCount: Int = 0,
  val firstOrderNumber: Int = 0,
  val lastOrderNumber: Int = 0,
  val closedBy: String = "",
  val notes: String = "",
  val tableBreakdownJson: String = ""
)

@IgnoreExtraProperties
data class UrgentAlertDoc(
  val id: String = "",
  val senderUsername: String = "",
  val senderName: String = "",
  val targetUsername: String = "ALL", // "ALL" o username en minúsculas
  val targetDisplayName: String = "Todos",
  val title: String = "Mensaje Urgente",
  val message: String = "",
  @get:PropertyName("isHighVolumeAlarm")
  @field:PropertyName("isHighVolumeAlarm")
  val isHighVolumeAlarm: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val status: String = "ACTIVE", // "ACTIVE", "RESPONDED"
  val respondedAt: Long = 0L,
  val respondedByUsername: String = "",
  val respondedByName: String = "",
  val responseText: String = ""
)

@IgnoreExtraProperties
data class TipPayoutDoc(
  val id: String = "",
  val amountUsd: Double = 0.0,
  val amountBs: Double = 0.0,
  val paidTo: String = "Personal de Turno",
  val notes: String = "",
  val paidBy: String = "",
  val timestamp: Long = System.currentTimeMillis(),
  @get:PropertyName("isFullSettlement")
  @field:PropertyName("isFullSettlement")
  val isFullSettlement: Boolean = false
)

@IgnoreExtraProperties
data class FcmTokenDoc(
  val id: String = "",
  val token: String = "",
  val platform: String = "ANDROID",
  val username: String = "",
  val displayName: String = "",
  val role: String = "STAFF",
  val enabled: Boolean = true,
  val updatedAt: Long = System.currentTimeMillis()
)

@IgnoreExtraProperties
data class BusinessConfigDoc(
  val id: String = "config",
  val businessName: String = "LA PARRILLA 200",
  val rif: String = "J-40982314-0",
  val phone: String = "+58 412-5552000",
  val address: String = "Sector Parrillera 200",
  val ticketHeader: String = "¡Los mejores cortes y sabor a la brasa!",
  val ticketFooter: String = "¡Gracias por su compra! Vuelva pronto.\nTicket de control para despacho.",
  val printerWidthMm: Int = 48,
  val exchangeRateUsdToBs: Double = 65.0,
  val eurToUsdRate: Double = 1.08,
  val copToUsdRate: Double = 4200.0
)

@IgnoreExtraProperties
data class InternalConsumptionItem(
  val kind: String = "MENU", // "MENU" o "SUPPLY"
  val id: String = "",
  val name: String = "",
  val quantity: Double = 1.0,
  val unit: String = "ud",
  val excludedIngredientNames: List<String> = emptyList(),
  val selectedExtras: List<MenuItemExtra> = emptyList(),
  val selectedFlavors: List<SelectedFlavorOption> = emptyList(),
  val requiredFlavorUnits: Int = 0,
  val unitValueUsd: Double = 0.0,
  val totalValueUsd: Double = 0.0
)

@IgnoreExtraProperties
data class InternalConsumptionPayment(
  val id: String = "",
  val amountUsd: Double = 0.0,
  val amountBs: Double = 0.0,
  val method: String = "DESCUENTO_NOMINA",
  val currency: String = "USD",
  val note: String = "",
  val recordedBy: String = "",
  val timestamp: Long = System.currentTimeMillis()
)

@IgnoreExtraProperties
data class InternalConsumptionDoc(
  val id: String = "",
  val timestamp: Long = System.currentTimeMillis(),
  val consumerGroup: String = "JEFES", // "JEFES", "FAMILIARES", "TRABAJADORES"
  val consumerName: String = "",
  val itemSource: String = "MENU", // "MENU", "SUPPLY", "MIXTO"
  val itemsSummary: String = "",
  val deductedItemsJson: String = "[]",
  val totalValueUsd: Double = 0.0,
  val exchangeRate: Double = 65.0,
  val totalValueBs: Double = 0.0,
  val notes: String = "",
  val recordedBy: String = "",
  val paidUsd: Double = 0.0,
  val paidBs: Double = 0.0,
  val lastPaymentAt: Long = 0L,
  val lastPaymentMethod: String = "",
  val paymentsJson: String = "[]"
) {
  val remainingUsd: Double
    get() = (totalValueUsd - paidUsd).coerceAtLeast(0.0)

  val isFullySettled: Boolean
    get() = remainingUsd <= 0.009

  fun remainingBs(currentRate: Double): Double {
    val effRate = if (currentRate > 0.0) currentRate else if (exchangeRate > 0.0) exchangeRate else 65.0
    return remainingUsd * effRate
  }

  fun parsePayments(): List<InternalConsumptionPayment> {
    if (paymentsJson.isBlank()) return emptyList()
    return try {
      val arr = JSONArray(paymentsJson)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          add(
            InternalConsumptionPayment(
              id = obj.optString("id", ""),
              amountUsd = obj.optDouble("amountUsd", 0.0),
              amountBs = obj.optDouble("amountBs", 0.0),
              method = obj.optString("method", "DESCUENTO_NOMINA"),
              currency = obj.optString("currency", "USD"),
              note = obj.optString("note", ""),
              recordedBy = obj.optString("recordedBy", ""),
              timestamp = obj.optLong("timestamp", 0L)
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }
}

@IgnoreExtraProperties
data class PrintJobDoc(
  val id: String = "",
  val status: String = "pendiente", // "pendiente", "imprimiendo", "impreso", "error"
  val jobType: String = "RECEIPT",  // "RECEIPT", "KITCHEN", "CLOSURE", "CONSUMPTION", "SPECIAL_SHEET", "OTHER"
  val orderId: String = "",
  val orderNumber: Int = 0,
  val tableOrDestination: String = "",
  val customerName: String = "",
  val itemsSummary: String = "",
  val totalUsd: Double = 0.0,
  val totalBs: Double = 0.0,
  val exchangeRate: Double = 65.0,
  val paperWidth: Int = 58, // 58 o 80
  val title: String = "",
  val html: String = "",
  val requestedBy: String = "",
  val sourcePlatform: String = "ANDROID",
  val createdAt: Long = System.currentTimeMillis(),
  val printedAt: Long = 0L,
  val errorMessage: String = ""
)

enum class AppThemeMode(val id: String, val label: String) {
  DARK("DARK", "Modo Oscuro"),
  LIGHT("LIGHT", "Modo Claro");

  companion object {
    fun fromId(raw: String?): AppThemeMode {
      return if (raw?.trim()?.uppercase() == "LIGHT") LIGHT else DARK
    }
  }
}

enum class TvCardScale(val id: String, val label: String, val shortLabel: String) {
  LARGE("LARGE", "Grande (2-3 pedidos)", "Grande"),
  NORMAL("NORMAL", "Normal TV 32\" (4+ pedidos)", "4+ TV"),
  COMPACT("COMPACT", "Compacto (5-6 pedidos)", "Compacto");

  companion object {
    fun fromId(raw: String?): TvCardScale {
      return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: NORMAL
    }
  }
}

enum class TvBgMusicTrack(val id: String, val label: String, val description: String) {
  NONE("NONE", "Sin música", "No reproducir audio ambiental cuando TV esté libre"),
  BOSSANOVA_BRASA("BOSSANOVA_BRASA", "Bossa Nova Brasa", "Acordes cálidos relajantes estilo parrilla nocturna"),
  LOFI_PARRILLA("LOFI_PARRILLA", "Lo-Fi Parrilla", "Pulso suave ambiental ideal para espera en cocina"),
  ACUSTICA_SUAVE("ACUSTICA_SUAVE", "Acústica Suave", "Arpegios limpios suaves mientras no haya pedidos"),
  CUSTOM_FILE("CUSTOM_FILE", "Archivo de Audio Propio", "Reproduce un archivo MP3/WAV/M4A elegido del dispositivo");

  companion object {
    fun fromId(raw: String?): TvBgMusicTrack {
      return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: BOSSANOVA_BRASA
    }
  }
}

