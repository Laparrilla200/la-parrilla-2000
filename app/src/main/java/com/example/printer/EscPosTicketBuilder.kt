package com.example.printer

import com.example.data.model.BusinessConfigDoc
import com.example.data.model.CartOrderItem
import com.example.data.model.ClosureDoc
import com.example.data.model.OrderDoc
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Constructor de comandos ESC/POS para impresión directa en impresoras térmicas (Bluetooth / Red IP)
 * con soporte para anchos de 58mm (32 columnas) y 80mm (48 columnas), alineaciones y corte de papel.
 */
object EscPosTicketBuilder {

  private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

  /**
   * Genera el flujo binario ESC/POS para el recibo de venta / factura de cliente.
   */
  fun buildOrderReceiptBytes(
    order: OrderDoc,
    items: List<CartOrderItem>,
    config: BusinessConfigDoc,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): ByteArray {
    val builder = EscPosBuilder(paperWidth)
    val dateStr = dateFormat.format(Date(order.timestamp))
    val businessName = config.businessName.ifBlank { "LA PARRILLA 200" }

    // Encabezado centrado
    builder.align(EscAlign.CENTER)
    builder.bold(true).doubleSize(true).textLine(businessName)
    builder.doubleSize(false)
    if (config.rif.isNotBlank()) builder.textLine("RIF: ${config.rif}")
    if (config.phone.isNotBlank()) builder.textLine("Telf: ${config.phone}")
    if (config.address.isNotBlank()) builder.textLine(config.address)
    builder.bold(false)

    builder.divider('=')

    // Información de Orden
    builder.row("TICKET: #${String.format(Locale.US, "%04d", order.orderNumber)}", order.tableOrDestination)
    builder.row("CLIENTE: ${order.customerName.take(18)}", "")
    if (order.customerPhone.isNotBlank()) {
      builder.row("TELF: ${order.customerPhone.take(20)}", "")
    }
    builder.row("FECHA: $dateStr", "")
    if (order.createdBy.isNotBlank()) {
      builder.row("OPERADOR: ${order.createdBy.take(18)}", "")
    }

    builder.divider('-')
    builder.row("CANT DESCRIPCION", "TOTAL($)")
    builder.divider('-')

    // Platos
    for (item in items) {
      val itemTotal = item.priceUsd * item.quantity
      val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
      val unitSuffix = if (item.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) " (${item.requiredFlavorUnits} uds)" else ""
      val nameLine = "${item.quantity}x ${item.dishName}$unitSuffix"
      val priceLine = String.format(Locale.US, "$%.2f", itemTotal)
      val maxNameLen = builder.columns - priceLine.length - 1

      builder.bold(true)
      builder.row(nameLine.take(maxNameLen), priceLine)
      builder.bold(false)

      if (activeFlavors.isNotEmpty()) {
        for (flavor in activeFlavors) {
          builder.textLine("   * ${flavor.count} ${flavor.name.uppercase()}")
        }
      }

      // Insumos modificados / notas
      if (item.excludedIngredientNames.isNotEmpty()) {
        for (excluded in item.excludedIngredientNames) {
          builder.textLine("   [!] SIN: ${excluded.uppercase()}")
        }
      }
      if (item.specialInstructions.isNotBlank()) {
        builder.textLine("   * NOTA: ${item.specialInstructions}")
      }
    }

    builder.divider('-')

    // Totales + Propinas
    val grandTotalUsd = order.totalUsd + order.tipUsd
    val grandTotalBs = order.totalBs + order.tipBs
    val tipText = when {
      order.noTip -> "No dejo propina"
      order.tipUsd > 0 -> String.format(Locale.US, "$%.2f", order.tipUsd) +
        if (order.tipPercent > 0) String.format(Locale.US, " (%.0f%%)", order.tipPercent) else ""
      else -> "$0.00"
    }

    builder.row("CONSUMO NETO ($):", String.format(Locale.US, "$%.2f", order.totalUsd))
    builder.row("PROPINA:", tipText)
    builder.bold(true)
    builder.row("TOTAL COBRADO ($):", String.format(Locale.US, "$%.2f", grandTotalUsd))
    builder.bold(false)
    builder.row("TASA DEL DIA:", String.format(Locale.US, "%.2f Bs/$", order.exchangeRate))
    builder.bold(true)
    builder.row("TOTAL COBRADO BS:", String.format(Locale.US, "%.2f Bs", grandTotalBs))
    builder.bold(false)

    builder.divider('-')

    // Sección de Pago
    builder.align(EscAlign.CENTER).bold(true).textLine("PAGO Y DETALLE").bold(false)
    val metodoName = when (order.paymentMethod) {
      "USD_EFECTIVO" -> "EFECTIVO"
      "PAGO_MOVIL" -> "PAGO MOVIL (Bs)"
      "PUNTO_VENTA" -> "PUNTO DE VENTA (Bs)"
      "TRANSFERENCIA" -> "TRANSFERENCIA"
      "ZELLE" -> "ZELLE / DIGITAL"
      "OTRA_DIVISA" -> "OTRA DIVISA"
      "MIXTO" -> "PAGO MIXTO"
      else -> "PENDIENTE"
    }
    builder.row("METODO:", metodoName)
    if (order.paymentCurrency.isNotBlank()) {
      builder.row("MONEDA:", order.paymentCurrency)
    }
    if (order.amountUsdPaid > 0) {
      builder.row("USD EFECTIVO:", String.format(Locale.US, "$%.2f", order.amountUsdPaid))
    }
    if (order.amountPagoMovilBs > 0) {
      builder.row("PAGO MOVIL:", String.format(Locale.US, "%.2f Bs", order.amountPagoMovilBs))
    }
    if (order.amountPuntoVentaBs > 0) {
      builder.row("PUNTO VENTA:", String.format(Locale.US, "%.2f Bs", order.amountPuntoVentaBs))
    }
    if (order.amountTransferBs > 0) {
      builder.row("TRANSFERENCIA:", String.format(Locale.US, "%.2f Bs", order.amountTransferBs))
    }
    if (order.amountOtherCurrency > 0) {
      val code = order.otherCurrencyCode.ifBlank { order.paymentCurrency }.ifBlank { "DIV" }
      builder.row("$code:", String.format(Locale.US, "%.2f $code", order.amountOtherCurrency))
    }
    if (order.referenceCode.isNotBlank()) {
      builder.row("REF / LOTE:", order.referenceCode)
    }
    builder.row("ESTADO:", if (order.isPaid) "PAGADO - CONFORME" else "PENDIENTE")

    builder.divider('=')

    // Pie de página
    if (config.ticketFooter.isNotBlank()) {
      for (line in config.ticketFooter.lines()) {
        builder.centerLine(line)
      }
    } else {
      builder.centerLine("GRACIAS POR SU PREFERENCIA")
    }
    builder.centerLine("*** TICKET TERMICO ${paperWidth.label.take(4)} ***")

    // Alimentar papel y cortar ordenadamente
    builder.cut()

    return builder.build()
  }

  /**
   * Genera el flujo binario ESC/POS para la comanda de cocina.
   */
  fun buildKitchenTicketBytes(
    order: OrderDoc,
    items: List<CartOrderItem>,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): ByteArray {
    val builder = EscPosBuilder(paperWidth)
    val dateStr = dateFormat.format(Date(order.timestamp))

    builder.divider('*')
    builder.align(EscAlign.CENTER)
    builder.bold(true).doubleSize(true).textLine("*** COMANDA COCINA ***")
    builder.doubleSize(false).bold(false)
    builder.divider('*')

    builder.bold(true)
    builder.row("ORDEN: #${String.format(Locale.US, "%04d", order.orderNumber)}", order.tableOrDestination)
    builder.bold(false)
    builder.row("HORA: $dateStr", "")
    if (order.customerName.isNotBlank()) {
      builder.row("CLIENTE: ${order.customerName}", "")
    }
    if (order.customerPhone.isNotBlank()) {
      builder.row("TELF: ${order.customerPhone}", "")
    }

    builder.divider('=')
    builder.centerLine("PLATOS A PREPARAR")
    builder.divider('=')

    for (item in items) {
      val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
      val unitSuffix = if (item.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) " (${item.requiredFlavorUnits} UDS)" else ""
      builder.bold(true).doubleSize(true)
      builder.textLine(">> [ ${item.quantity}x ] ${item.dishName.uppercase()}$unitSuffix")
      builder.doubleSize(false).bold(false)

      if (activeFlavors.isNotEmpty()) {
        builder.bold(true)
        builder.textLine("   >>> SABORES:")
        for (flavor in activeFlavors) {
          builder.textLine("   * ${flavor.count} ${flavor.name.uppercase()}")
        }
        builder.bold(false)
      }

      if (item.excludedIngredientNames.isNotEmpty()) {
        builder.bold(true)
        builder.textLine("   >>> ATENCION MODIFICADO:")
        for (excluded in item.excludedIngredientNames) {
          builder.textLine("   [-] SIN ${excluded.uppercase()}")
        }
        builder.bold(false)
      }

      if (item.specialInstructions.isNotBlank()) {
        builder.textLine("   [!] NOTA: ${item.specialInstructions.uppercase()}")
      }
      builder.divider('-')
    }

    if (order.notes.isNotBlank()) {
      builder.bold(true).textLine("OBSERVACION GENERAL:").bold(false)
      builder.textLine(order.notes)
      builder.divider('-')
    }

    builder.centerLine("DESPACHO RAPIDO LA PARRILLA")
    builder.divider('*')

    builder.cut()
    return builder.build()
  }

  /**
   * Genera el flujo binario ESC/POS para el cierre de caja.
   */
  fun buildClosureReceiptBytes(
    closure: ClosureDoc,
    config: BusinessConfigDoc,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): ByteArray {
    val builder = EscPosBuilder(paperWidth)
    val dateStr = dateFormat.format(Date(closure.timestamp))
    val startStr = dateFormat.format(Date(closure.startDate))
    val endStr = dateFormat.format(Date(closure.endDate))
    val businessName = config.businessName.ifBlank { "LA PARRILLA 200" }

    builder.divider('=')
    builder.align(EscAlign.CENTER)
    builder.bold(true).doubleSize(true).textLine(businessName)
    builder.doubleSize(false)
    builder.textLine("CIERRE DE CAJA ${closure.closureType}")
    builder.bold(false)
    builder.divider('=')

    builder.row("CIERRE NRO:", "#${String.format(Locale.US, "%04d", closure.closureNumber)}")
    builder.row("EMISION:", dateStr)
    builder.row("DESDE:", startStr)
    builder.row("HASTA:", endStr)
    builder.row("FACTURAS EMIT.:", "${closure.orderCount}")
    if (closure.lastOrderNumber > 0) {
      val firstNum = if (closure.firstOrderNumber > 0) closure.firstOrderNumber else 1
      builder.row(
        "RANGO FACTURAS:",
        "#${String.format(Locale.US, "%04d", firstNum)} - #${String.format(Locale.US, "%04d", closure.lastOrderNumber)}"
      )
    }
    if (closure.closedBy.isNotBlank()) {
      builder.row("RESPONSABLE:", closure.closedBy.take(18))
    }

    builder.divider('-')
    builder.centerLine("DESGLOSE POR METODO DE PAGO")
    builder.divider('-')

    builder.row("USD / DIVISA EFECT.:", String.format(Locale.US, "$%.2f", closure.totalUsdCash))
    builder.row("PAGO MOVIL (Bs):", String.format(Locale.US, "%.2f Bs", closure.totalPagoMovilBs))
    builder.row("PUNTO DE VENTA (Bs):", String.format(Locale.US, "%.2f Bs", closure.totalPuntoVentaBs))
    if (closure.totalTransferBs > 0) {
      builder.row("TRANSFERENCIA (Bs):", String.format(Locale.US, "%.2f Bs", closure.totalTransferBs))
    }
    if (closure.totalOtherCurrencySummary.isNotBlank()) {
      builder.textLine("OTRAS DIVISAS: ${closure.totalOtherCurrencySummary}")
    }

    builder.divider('-')
    val totalDigital = closure.totalPagoMovilBs + closure.totalPuntoVentaBs + closure.totalTransferBs
    val netSalesUsd = if (closure.netSalesUsd > 0 || closure.totalTipsUsd > 0) closure.netSalesUsd else closure.totalSalesUsd
    val netSalesBs = if (closure.netSalesBs > 0 || closure.totalTipsBs > 0) closure.netSalesBs else closure.totalSalesBs

    builder.row("TOTAL BS DIGITAL:", String.format(Locale.US, "%.2f Bs", totalDigital))
    builder.divider('-')
    builder.centerLine("VENTAS Y PROPINAS (SEPARADAS)")
    builder.row("VENTAS NETAS USD:", String.format(Locale.US, "$%.2f", netSalesUsd))
    builder.row("VENTAS NETAS BS:", String.format(Locale.US, "%.2f Bs", netSalesBs))
    builder.row("PROPINAS USD:", String.format(Locale.US, "$%.2f", closure.totalTipsUsd))
    builder.row("PROPINAS BS:", String.format(Locale.US, "%.2f Bs", closure.totalTipsBs))
    builder.divider('-')

    builder.bold(true)
    builder.row("TOTAL COBRADO BS:", String.format(Locale.US, "%.2f Bs", closure.totalSalesBs))
    builder.row("TOTAL COBRADO USD:", String.format(Locale.US, "$%.2f", closure.totalSalesUsd))
    builder.bold(false)

    if (closure.tableBreakdownJson.isNotBlank()) {
      try {
        val arr = org.json.JSONArray(closure.tableBreakdownJson)
        if (arr.length() > 0) {
          builder.divider('-')
          builder.centerLine("DETALLE POR MESA (UNA POR UNA)")
          builder.divider('-')
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val ordNum = obj.optInt("orderNumber", 0)
            val table = obj.optString("tableOrDestination", "Mesa")
            val totalUsd = obj.optDouble("totalPaidUsd", 0.0)
            val method = obj.optString("paymentMethod", "").replace("_", " ").take(8)
            val statusTag = if (obj.optBoolean("isPaid", true)) "PAG" else "PEN"
            val left = "#$ordNum ${table.take(11)} $statusTag"
            val right = String.format(Locale.US, "$%.2f %s", totalUsd, method)
            builder.row(left, right)
          }
        }
      } catch (_: Exception) {}
    }

    builder.divider('=')

    if (closure.notes.isNotBlank()) {
      builder.textLine("OBSERVACIONES:")
      builder.textLine(closure.notes)
      builder.divider('-')
    }

    builder.feed(2)
    builder.centerLine("____________________________")
    builder.centerLine("FIRMA RESPONSABLE / ADMIN")
    builder.centerLine("AUDITORIA CONFORME")
    builder.divider('=')

    builder.cut()
    return builder.build()
  }
}
