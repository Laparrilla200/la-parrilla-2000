package com.example.printer

import com.example.data.model.BusinessConfigDoc
import com.example.data.model.CartOrderItem
import com.example.data.model.ClosureDoc
import com.example.data.model.InternalConsumptionDoc
import com.example.data.model.InternalConsumptionItem
import com.example.data.model.OrderDoc
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generador de tickets HTML con inyección de CSS `@media print` optimizado para impresoras
 * térmicas de 58mm y 80mm, eliminando márgenes de navegador, barras y ajustando ancho fijo.
 */
object HtmlTicketGenerator {

  private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

  /**
   * Genera el HTML completo para un ticket de venta de cliente.
   */
  fun generateOrderReceiptHtml(
    order: OrderDoc,
    items: List<CartOrderItem>,
    config: BusinessConfigDoc,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): String {
    val dateStr = dateFormat.format(Date(order.timestamp))
    val widthMm = paperWidth.mmWidth
    val printableMm = paperWidth.printWidthMm
    val fontSize = if (paperWidth == PaperWidth.WIDTH_58MM) "8.5pt" else "10pt"
    val businessName = config.businessName.ifBlank { "LA PARRILLA 200" }

    val itemsHtml = buildString {
      for (item in items) {
        val itemTotal = item.priceUsd * item.quantity
        val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
        val unitSuffix = if (item.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) " (${item.requiredFlavorUnits} uds)" else ""
        append("""
          <tr>
            <td class="col-qty">${item.quantity}x</td>
            <td class="col-desc">
              <span class="bold">${escape(item.dishName + unitSuffix)}</span>
        """)
        if (activeFlavors.isNotEmpty()) {
          append("""<div class="tag-flavor">${activeFlavors.joinToString("<br>") { "• ${it.count} " + escape(it.name.uppercase()) }}</div>""")
        }
        if (item.excludedIngredientNames.isNotEmpty()) {
          append("""<div class="tag-mod">[-] SIN: ${escape(item.excludedIngredientNames.joinToString(", "))}</div>""")
        }
        if (item.specialInstructions.isNotBlank()) {
          append("""<div class="tag-note">Nota: ${escape(item.specialInstructions)}</div>""")
        }
        append("""
            </td>
            <td class="col-price">$${String.format(Locale.US, "%.2f", itemTotal)}</td>
          </tr>
        """)
      }
    }

    val paymentMethodName = when (order.paymentMethod) {
      "USD_EFECTIVO" -> "Efectivo"
      "PAGO_MOVIL" -> "Pago Movil (Bs)"
      "PUNTO_VENTA" -> "Punto de Venta (Bs)"
      "TRANSFERENCIA" -> "Transferencia"
      "ZELLE" -> "Zelle / Digital"
      "OTRA_DIVISA" -> "Otra Divisa"
      "MIXTO" -> "Pago Mixto"
      else -> "Pendiente"
    }
    val grandTotalUsd = order.totalUsd + order.tipUsd
    val grandTotalBs = order.totalBs + order.tipBs
    val tipDisplay = when {
      order.noTip -> "No dejo propina"
      order.tipUsd > 0 -> "$" + String.format(Locale.US, "%.2f", order.tipUsd) +
        if (order.tipPercent > 0) " (${String.format(Locale.US, "%.0f", order.tipPercent)}%)" else ""
      else -> "$0.00"
    }

    val paymentDetailsHtml = buildString {
      append("""<div class="row"><span>Metodo:</span><span class="bold">$paymentMethodName</span></div>""")
      if (order.paymentCurrency.isNotBlank()) {
        append("""<div class="row"><span>Moneda:</span><span class="bold">${escape(order.paymentCurrency)}</span></div>""")
      }
      if (order.amountUsdPaid > 0) {
        append("""<div class="row"><span>USD Efectivo:</span><span>$${String.format(Locale.US, "%.2f", order.amountUsdPaid)}</span></div>""")
      }
      if (order.amountPagoMovilBs > 0) {
        append("""<div class="row"><span>Pago Movil:</span><span>${String.format(Locale.US, "%.2f", order.amountPagoMovilBs)} Bs</span></div>""")
      }
      if (order.amountPuntoVentaBs > 0) {
        append("""<div class="row"><span>Punto de Venta:</span><span>${String.format(Locale.US, "%.2f", order.amountPuntoVentaBs)} Bs</span></div>""")
      }
      if (order.amountTransferBs > 0) {
        append("""<div class="row"><span>Transferencia:</span><span>${String.format(Locale.US, "%.2f", order.amountTransferBs)} Bs</span></div>""")
      }
      if (order.amountOtherCurrency > 0) {
        val code = order.otherCurrencyCode.ifBlank { order.paymentCurrency }.ifBlank { "DIV" }
        append("""<div class="row"><span>${escape(code)}:</span><span>${String.format(Locale.US, "%.2f", order.amountOtherCurrency)} ${escape(code)}</span></div>""")
      }
      if (order.referenceCode.isNotBlank()) {
        append("""<div class="row"><span>Ref / Lote:</span><span class="bold">${escape(order.referenceCode)}</span></div>""")
      }
      append("""<div class="row"><span>Estado:</span><span class="bold">${if (order.isPaid) "PAGADO" else "POR COBRAR"}</span></div>""")
    }

    return """
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Ticket #${String.format(Locale.US, "%04d", order.orderNumber)}</title>
        <style>
          ${buildPrintCss(widthMm, printableMm, fontSize)}
        </style>
      </head>
      <body>
        <div class="ticket">
          <div class="header">
            <div class="title bold">${escape(businessName)}</div>
            ${if (config.rif.isNotBlank()) "<div>RIF: ${escape(config.rif)}</div>" else ""}
            ${if (config.phone.isNotBlank()) "<div>Telf: ${escape(config.phone)}</div>" else ""}
            ${if (config.address.isNotBlank()) "<div>${escape(config.address)}</div>" else ""}
          </div>

          <div class="divider-double"></div>

          <div class="meta-info">
            <div class="row"><span class="bold">TICKET: #${String.format(Locale.US, "%04d", order.orderNumber)}</span><span class="bold">${escape(order.tableOrDestination)}</span></div>
            <div class="row"><span>Cliente: ${escape(order.customerName)}</span></div>
            ${if (order.customerPhone.isNotBlank()) """<div class="row"><span>Telf: ${escape(order.customerPhone)}</span></div>""" else ""}
            <div class="row"><span>Fecha: $dateStr</span></div>
            ${if (order.createdBy.isNotBlank()) """<div class="row"><span>Atendido por: ${escape(order.createdBy)}</span></div>""" else ""}
          </div>

          <div class="divider-dashed"></div>

          <table class="items-table">
            <thead>
              <tr>
                <th class="col-qty">Cant</th>
                <th class="col-desc">Descripcion</th>
                <th class="col-price">Total</th>
              </tr>
            </thead>
            <tbody>
              $itemsHtml
            </tbody>
          </table>

          <div class="divider-dashed"></div>

          <div class="totals-section">
            <div class="row"><span>Consumo Neto ($):</span><span class="bold">$${String.format(Locale.US, "%.2f", order.totalUsd)}</span></div>
            <div class="row"><span>Propina:</span><span class="bold">${escape(tipDisplay)}</span></div>
            <div class="row total-row"><span class="bold">TOTAL COBRADO ($):</span><span class="bold double-text">$${String.format(Locale.US, "%.2f", grandTotalUsd)}</span></div>
            <div class="row"><span>Tasa del dia:</span><span>${String.format(Locale.US, "%.2f", order.exchangeRate)} Bs/$</span></div>
            <div class="row"><span class="bold">TOTAL COBRADO BS:</span><span class="bold">${String.format(Locale.US, "%.2f", grandTotalBs)} Bs</span></div>
          </div>

          <div class="divider-dashed"></div>

          <div class="payment-section">
            <div class="center-text bold" style="margin-bottom: 2px;">DETALLE DE PAGO</div>
            $paymentDetailsHtml
          </div>

          <div class="divider-double"></div>

          <div class="footer">
            ${if (config.ticketFooter.isNotBlank()) "<div>${escape(config.ticketFooter)}</div>" else "<div>Gracias por su preferencia</div>"}
            <div style="margin-top: 4px; font-size: 0.8em; color: #555;">*** TICKET TERMICO ${paperWidth.label.take(4)} ***</div>
          </div>
        </div>
      </body>
      </html>
    """.trimIndent()
  }

  /**
   * Genera el HTML de la comanda para cocina.
   */
  fun generateKitchenTicketHtml(
    order: OrderDoc,
    items: List<CartOrderItem>,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): String {
    val dateStr = dateFormat.format(Date(order.timestamp))
    val widthMm = paperWidth.mmWidth
    val printableMm = paperWidth.printWidthMm
    val fontSize = if (paperWidth == PaperWidth.WIDTH_58MM) "9pt" else "11pt"

    val itemsHtml = buildString {
      for (item in items) {
        val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
        val unitSuffix = if (item.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) " (${item.requiredFlavorUnits} UDS)" else ""
        append("""
          <div class="kitchen-item">
            <div class="row">
              <span class="kitchen-qty bold">[ ${item.quantity}x ]</span>
              <span class="kitchen-name bold">${escape(item.dishName.uppercase() + unitSuffix)}</span>
            </div>
        """)
        if (activeFlavors.isNotEmpty()) {
          append("""
            <div class="kitchen-flavors bold">
              ${activeFlavors.joinToString("<br>") { "• ${it.count} " + escape(it.name.uppercase()) }}
            </div>
          """)
        }
        if (item.excludedIngredientNames.isNotEmpty()) {
          append("""
            <div class="kitchen-alert bold">
              >>> ATENCION MODIFICADO:<br>
              ${item.excludedIngredientNames.joinToString("<br>") { "[-] SIN " + escape(it.uppercase()) }}
            </div>
          """)
        }
        if (item.specialInstructions.isNotBlank()) {
          append("""<div class="kitchen-note bold">[!] NOTA: ${escape(item.specialInstructions.uppercase())}</div>""")
        }
        append("""<div class="divider-dashed"></div></div>""")
      }
    }

    return """
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Comanda #${String.format(Locale.US, "%04d", order.orderNumber)}</title>
        <style>
          ${buildPrintCss(widthMm, printableMm, fontSize)}
          .kitchen-item { margin: 6px 0; }
          .kitchen-qty { font-size: 1.25em; margin-right: 4px; }
          .kitchen-name { font-size: 1.15em; }
          .kitchen-flavors { padding: 2px 6px; margin: 3px 0; font-size: 1.0em; border-left: 3px solid #000; }
          .kitchen-alert { background: #eee; padding: 2px 4px; margin: 3px 0; font-size: 0.95em; border-left: 3px solid #000; }
          .kitchen-note { padding: 2px 4px; margin: 2px 0; font-size: 0.9em; font-style: italic; }
        </style>
      </head>
      <body>
        <div class="ticket">
          <div class="header">
            <div class="title bold double-text">*** COMANDA COCINA ***</div>
            <div class="row" style="margin-top: 4px;"><span class="bold double-text">#${String.format(Locale.US, "%04d", order.orderNumber)}</span><span class="bold double-text">${escape(order.tableOrDestination)}</span></div>
            <div class="row"><span>Hora: $dateStr</span></div>
            ${if (order.customerName.isNotBlank()) """<div class="row"><span>Cliente: ${escape(order.customerName)}</span></div>""" else ""}
            ${if (order.customerPhone.isNotBlank()) """<div class="row"><span>Telf: ${escape(order.customerPhone)}</span></div>""" else ""}
          </div>

          <div class="divider-double"></div>

          <div class="items-list">
            $itemsHtml
          </div>

          ${if (order.notes.isNotBlank()) """
            <div class="divider-dashed"></div>
            <div class="bold">OBSERVACION GENERAL:</div>
            <div>${escape(order.notes)}</div>
          """ else ""}

          <div class="divider-double"></div>
          <div class="center-text bold">LA PARRILLA 200 - DESPACHO RAPIDO</div>
        </div>
      </body>
      </html>
    """.trimIndent()
  }

  /**
   * Genera el HTML del reporte de Cierre de Caja.
   */
  fun generateClosureReceiptHtml(
    closure: ClosureDoc,
    config: BusinessConfigDoc,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): String {
    val dateStr = dateFormat.format(Date(closure.timestamp))
    val startStr = dateFormat.format(Date(closure.startDate))
    val endStr = dateFormat.format(Date(closure.endDate))
    val widthMm = paperWidth.mmWidth
    val printableMm = paperWidth.printWidthMm
    val fontSize = if (paperWidth == PaperWidth.WIDTH_58MM) "8.5pt" else "10pt"
    val businessName = config.businessName.ifBlank { "LA PARRILLA 200" }

    val totalDigitalBs = closure.totalPagoMovilBs + closure.totalPuntoVentaBs + closure.totalTransferBs
    val netSalesUsd = if (closure.netSalesUsd > 0 || closure.totalTipsUsd > 0) closure.netSalesUsd else closure.totalSalesUsd
    val netSalesBs = if (closure.netSalesBs > 0 || closure.totalTipsBs > 0) closure.netSalesBs else closure.totalSalesBs

    return """
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Cierre #${String.format(Locale.US, "%04d", closure.closureNumber)}</title>
        <style>
          ${buildPrintCss(widthMm, printableMm, fontSize)}
        </style>
      </head>
      <body>
        <div class="ticket">
          <div class="header">
            <div class="title bold">${escape(businessName)}</div>
            <div class="bold double-text">CIERRE DE CAJA ${closure.closureType}</div>
            <div class="row"><span>Cierre Nro: #${String.format(Locale.US, "%04d", closure.closureNumber)}</span></div>
            <div class="row"><span>Emision: $dateStr</span></div>
            <div class="row"><span>Desde: $startStr</span></div>
            <div class="row"><span>Hasta: $endStr</span></div>
            <div class="row"><span>Facturas Emitidas: ${closure.orderCount}</span></div>
            ${if (closure.lastOrderNumber > 0) """<div class="row"><span>Rango Facturas: #${String.format(Locale.US, "%04d", if (closure.firstOrderNumber > 0) closure.firstOrderNumber else 1)} - #${String.format(Locale.US, "%04d", closure.lastOrderNumber)}</span></div>""" else ""}
            ${if (closure.closedBy.isNotBlank()) """<div class="row"><span>Responsable: ${escape(closure.closedBy)}</span></div>""" else ""}
          </div>

          <div class="divider-double"></div>
          <div class="center-text bold">DESGLOSE POR METODO DE PAGO</div>
          <div class="divider-dashed"></div>

          <div class="row"><span>USD / Divisa Efectivo:</span><span class="bold">$${String.format(Locale.US, "%.2f", closure.totalUsdCash)}</span></div>
          <div class="row"><span>Pago Movil (Bs):</span><span class="bold">${String.format(Locale.US, "%.2f", closure.totalPagoMovilBs)} Bs</span></div>
          <div class="row"><span>Punto de Venta (Bs):</span><span class="bold">${String.format(Locale.US, "%.2f", closure.totalPuntoVentaBs)} Bs</span></div>
          ${if (closure.totalTransferBs > 0) """<div class="row"><span>Transferencia (Bs):</span><span class="bold">${String.format(Locale.US, "%.2f", closure.totalTransferBs)} Bs</span></div>""" else ""}
          ${if (closure.totalOtherCurrencySummary.isNotBlank()) """<div class="row"><span>Otras Divisas:</span><span class="bold">${escape(closure.totalOtherCurrencySummary)}</span></div>""" else ""}
          <div class="row"><span>Total Bs (Digital):</span><span class="bold">${String.format(Locale.US, "%.2f", totalDigitalBs)} Bs</span></div>

          <div class="divider-dashed"></div>
          <div class="center-text bold">VENTAS Y PROPINAS (SEPARADAS)</div>
          <div class="row"><span>Ventas Netas USD:</span><span class="bold">$${String.format(Locale.US, "%.2f", netSalesUsd)}</span></div>
          <div class="row"><span>Ventas Netas Bs:</span><span class="bold">${String.format(Locale.US, "%.2f", netSalesBs)} Bs</span></div>
          <div class="row"><span>Propinas USD:</span><span class="bold">$${String.format(Locale.US, "%.2f", closure.totalTipsUsd)}</span></div>
          <div class="row"><span>Propinas Bs:</span><span class="bold">${String.format(Locale.US, "%.2f", closure.totalTipsBs)} Bs</span></div>

          <div class="divider-dashed"></div>

          <div class="row total-row"><span class="bold">TOTAL COBRADO BS:</span><span class="bold">${String.format(Locale.US, "%.2f", closure.totalSalesBs)} Bs</span></div>
          <div class="row total-row"><span class="bold">TOTAL COBRADO USD:</span><span class="bold double-text">$${String.format(Locale.US, "%.2f", closure.totalSalesUsd)}</span></div>

          ${buildTableBreakdownHtml(closure.tableBreakdownJson)}

          <div class="divider-double"></div>

          ${if (closure.notes.isNotBlank()) """
            <div>Observaciones: ${escape(closure.notes)}</div>
            <div class="divider-dashed"></div>
          """ else ""}

          <div style="margin-top: 25px; text-align: center;">
            <div style="border-bottom: 1px solid #000; width: 70%; margin: 0 auto 5px auto;"></div>
            <div>FIRMA RESPONSABLE / ADMIN</div>
            <div style="font-size: 0.8em; color: #555;">Auditoria Conforme</div>
          </div>
        </div>
      </body>
      </html>
    """.trimIndent()
  }

  private fun buildTableBreakdownHtml(json: String): String {
    if (json.isBlank()) return ""
    return try {
      val arr = org.json.JSONArray(json)
      if (arr.length() == 0) return ""
      buildString {
        append("""<div class="divider-dashed"></div>""")
        append("""<div class="center-text bold">MESAS / CUENTAS (UNA POR UNA)</div>""")
        append("""<div class="divider-dashed"></div>""")
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val ordNum = obj.optInt("orderNumber", 0)
          val table = escape(obj.optString("tableOrDestination", "Mesa"))
          val customer = escape(obj.optString("customerName", ""))
          val totalUsd = obj.optDouble("totalPaidUsd", 0.0)
          val paidStr = if (obj.optBoolean("isPaid", true)) "PAGADA" else "PEND."
          append("""<div class="row"><span class="bold">#$ordNum $table ($paidStr)</span><span class="bold">$${String.format(Locale.US, "%.2f", totalUsd)}</span></div>""")
          if (customer.isNotBlank()) {
            append("""<div style="font-size:0.85em;">Cliente: $customer</div>""")
          }
        }
      }
    } catch (_: Exception) {
      ""
    }
  }

  fun generateSpecialSheetHtml(
    bitmapBase64Png: String,
    customerName: String,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): String {
    val widthMm = paperWidth.mmWidth
    val printableMm = paperWidth.printWidthMm
    return """
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Hoja Especial - ${escape(customerName)}</title>
        <style>
          ${buildPrintCss(widthMm, printableMm, "9pt")}
          img.sheet-art { width: 100%; height: auto; display: block; margin: 0 auto; }
        </style>
      </head>
      <body>
        <div class="ticket">
          <img class="sheet-art" src="data:image/png;base64,$bitmapBase64Png" alt="Hoja Especial" />
        </div>
      </body>
      </html>
    """.trimIndent()
  }

  /**
   * Genera el HTML del recibo de consumo interno / cuenta de empleado (Total, Descontado y Falta por Pagar).
   */
  fun generateInternalConsumptionReceiptHtml(
    entry: InternalConsumptionDoc,
    items: List<InternalConsumptionItem>,
    config: BusinessConfigDoc,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): String {
    val dateStr = dateFormat.format(Date(entry.timestamp))
    val widthMm = paperWidth.mmWidth
    val printableMm = paperWidth.printWidthMm
    val fontSize = if (paperWidth == PaperWidth.WIDTH_58MM) "8.5pt" else "10pt"
    val businessName = config.businessName.ifBlank { "LA PARRILLA 200" }
    val effRate = if (config.exchangeRateUsdToBs > 0) config.exchangeRateUsdToBs else if (entry.exchangeRate > 0) entry.exchangeRate else 65.0
    val remainingUsd = entry.remainingUsd
    val remainingBs = remainingUsd * effRate
    val paidUsd = entry.paidUsd.coerceAtLeast(0.0)
    val paidBs = if (entry.paidBs > 0) entry.paidBs else paidUsd * effRate
    val payments = entry.parsePayments()

    val itemsHtml = if (items.isNotEmpty()) {
      buildString {
        for (it in items) {
          val qtyStr = if (it.quantity % 1.0 == 0.0) "${it.quantity.toInt()}" else String.format(Locale.US, "%.2f", it.quantity)
          val activeFlavors = it.selectedFlavors.filter { f -> f.count > 0 }
          val unitSuffix = if (it.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) " (${it.requiredFlavorUnits} uds)" else ""
          val flavorsHtml = if (activeFlavors.isNotEmpty()) {
            """<div class="tag-flavor">${activeFlavors.joinToString("<br>") { f -> "• ${f.count} " + escape(f.name.uppercase()) }}</div>"""
          } else ""
          append("""
            <tr>
              <td class="col-qty">$qtyStr ${escape(it.unit)}</td>
              <td class="col-desc"><span class="bold">${escape(it.name + unitSuffix)}</span>$flavorsHtml</td>
              <td class="col-price">$${String.format(Locale.US, "%.2f", it.totalValueUsd)}</td>
            </tr>
          """)
        }
      }
    } else {
      """
        <tr>
          <td class="col-qty">1x</td>
          <td class="col-desc"><span class="bold">${escape(entry.itemsSummary.ifBlank { "Consumo interno" })}</span></td>
          <td class="col-price">$${String.format(Locale.US, "%.2f", entry.totalValueUsd)}</td>
        </tr>
      """.trimIndent()
    }

    val paymentsHtml = if (payments.isEmpty()) "" else buildString {
      append("""<div class="divider-dashed"></div>""")
      append("""<div class="center-text bold">ABONOS / DESCUENTOS REGISTRADOS</div>""")
      for (p in payments) {
        val pTime = dateFormat.format(Date(p.timestamp))
        append("""<div class="row"><span>${escape(p.method.replace("_", " "))}</span><span class="bold">-$${String.format(Locale.US, "%.2f", p.amountUsd)}</span></div>""")
        append("""<div style="font-size:0.85em;">$pTime${if (p.note.isNotBlank()) " • ${escape(p.note)}" else ""}</div>""")
      }
    }

    return """
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Consumo - ${escape(entry.consumerName)}</title>
        <style>
          ${buildPrintCss(widthMm, printableMm, fontSize)}
        </style>
      </head>
      <body>
        <div class="ticket">
          <div class="header">
            <div class="title bold">${escape(businessName)}</div>
            <div class="bold double-text">COMPROBANTE CONSUMO INTERNO</div>
            <div>Grupo: ${escape(entry.consumerGroup)}</div>
          </div>

          <div class="divider-double"></div>

          <div class="meta-info">
            <div class="row"><span class="bold">Persona: ${escape(entry.consumerName)}</span></div>
            <div class="row"><span>Fecha: $dateStr</span></div>
            ${if (entry.recordedBy.isNotBlank()) """<div class="row"><span>Registró: ${escape(entry.recordedBy)}</span></div>""" else ""}
          </div>

          <div class="divider-dashed"></div>

          <table class="items-table">
            <thead>
              <tr>
                <th class="col-qty">Cant</th>
                <th class="col-desc">Detalle</th>
                <th class="col-price">Valor</th>
              </tr>
            </thead>
            <tbody>
              $itemsHtml
            </tbody>
          </table>

          <div class="divider-dashed"></div>

          <div class="totals-section">
            <div class="row"><span>Total Consumido ($):</span><span class="bold">$${String.format(Locale.US, "%.2f", entry.totalValueUsd)}</span></div>
            <div class="row"><span>Descontado / Abonado ($):</span><span class="bold">-$${String.format(Locale.US, "%.2f", paidUsd)}</span></div>
            <div class="row"><span>Descontado (Bs):</span><span>${String.format(Locale.US, "%.2f", paidBs)} Bs</span></div>
            <div class="row total-row"><span class="bold">FALTA POR PAGAR ($):</span><span class="bold double-text">$${String.format(Locale.US, "%.2f", remainingUsd)}</span></div>
            <div class="row"><span class="bold">FALTA POR PAGAR (BS):</span><span class="bold">${String.format(Locale.US, "%.2f", remainingBs)} Bs</span></div>
            <div class="row"><span>Estado:</span><span class="bold">${if (entry.isFullySettled) "SALDADO" else "PENDIENTE"}</span></div>
          </div>

          $paymentsHtml

          ${if (entry.notes.isNotBlank()) """
            <div class="divider-dashed"></div>
            <div>Nota: ${escape(entry.notes)}</div>
          """ else ""}

          <div class="divider-double"></div>
          <div class="center-text" style="margin-top:16px;">
            <div style="border-bottom: 1px solid #000; width: 70%; margin: 0 auto 4px auto;"></div>
            <div>FIRMA CONFORME</div>
          </div>
        </div>
      </body>
      </html>
    """.trimIndent()
  }

  /**
   * Envuelve un ticket en texto plano en un HTML térmico limpio para impresión en PC / 15T2U.
   */
  fun generatePlainTextTicketHtml(
    title: String,
    ticketText: String,
    paperWidth: PaperWidth = PaperWidth.WIDTH_58MM
  ): String {
    val widthMm = paperWidth.mmWidth
    val printableMm = paperWidth.printWidthMm
    val fontSize = if (paperWidth == PaperWidth.WIDTH_58MM) "11pt" else "12.5pt"
    return """
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>${escape(title)}</title>
        <style>
          ${buildPrintCss(widthMm, printableMm, fontSize)}
          .plain-ticket {
            white-space: pre-wrap;
            word-break: break-word;
            font-weight: 900;
            line-height: 1.25;
          }
        </style>
      </head>
      <body>
        <div class="ticket">
          <div class="plain-ticket">${escape(ticketText)}</div>
        </div>
      </body>
      </html>
    """.trimIndent()
  }

  /**
   * Construye el CSS inyectado con @media print que elimina encabezados, márgenes, barras
   * y ajusta con precisión el ancho térmico fijo al ticket.
   */
  private fun buildPrintCss(widthMm: Int, printableMm: Int, fontSize: String): String {
    return """
      @page {
        size: ${widthMm}mm auto;
        margin: 0mm !important;
      }

      @media print {
        html, body {
          width: ${widthMm}mm !important;
          max-width: ${widthMm}mm !important;
          margin: 0 !important;
          padding: 0 !important;
          background: #ffffff !important;
          color: #000000 !important;
          -webkit-print-color-adjust: exact !important;
          print-color-adjust: exact !important;
        }
        .ticket {
          width: ${printableMm}mm !important;
          max-width: ${printableMm}mm !important;
          margin: 0 !important;
          padding: 0 !important;
        }
        ::-webkit-scrollbar {
          display: none !important;
        }
        .no-print {
          display: none !important;
        }
      }

      * {
        box-sizing: border-box;
        margin: 0;
        padding: 0;
      }

      html, body {
        margin: 0;
        padding: 0;
        background-color: #ffffff;
        font-family: 'Courier New', Courier, monospace;
        font-size: $fontSize;
        line-height: 1.2;
        color: #000000;
        -webkit-text-size-adjust: 100%;
      }

      .ticket {
        width: ${printableMm}mm;
        max-width: ${printableMm}mm;
        margin: 0;
        padding: 0;
        background-color: #ffffff;
        color: #000000;
      }

      .header {
        text-align: center;
        margin-bottom: 3px;
        padding: 0;
      }

      .title {
        font-size: 1.25em;
        font-weight: 900;
        text-transform: uppercase;
      }

      .bold {
        font-weight: 900;
      }

      .double-text {
        font-size: 1.2em;
        font-weight: 900;
      }

      .row {
        display: flex;
        justify-content: space-between;
        align-items: flex-start;
        width: 100%;
        margin: 1px 0;
      }

      .divider-double {
        border-top: 2px solid #000000;
        margin: 3px 0;
      }

      .divider-dashed {
        border-top: 1px dashed #000000;
        margin: 3px 0;
      }

      .items-table {
        width: 100%;
        border-collapse: collapse;
        margin: 2px 0;
      }

      .items-table th {
        border-top: 1px dashed #000000;
        border-bottom: 1px dashed #000000;
        padding: 2px 0;
        font-weight: 900;
        text-align: left;
      }

      .items-table td {
        padding: 2px 0;
        vertical-align: top;
      }

      .col-qty {
        width: 15%;
        text-align: left;
        font-weight: 900;
      }

      .col-desc {
        width: 60%;
        text-align: left;
        word-break: break-word;
      }

      .col-price {
        width: 25%;
        text-align: right;
        white-space: nowrap;
        font-weight: 900;
      }

      .tag-flavor {
        font-size: 0.92em;
        font-weight: 900;
        padding-left: 4px;
        border-left: 2px solid #000000;
        margin-top: 2px;
      }

      .tag-mod {
        font-size: 0.9em;
        font-weight: 900;
        margin-top: 1px;
      }

      .tag-note {
        font-size: 0.9em;
        font-weight: 900;
        margin-top: 1px;
      }

      .total-row {
        font-size: 1.15em;
        font-weight: 900;
        margin: 2px 0;
      }

      .center-text {
        text-align: center;
      }

      .footer {
        text-align: center;
        margin-top: 4px;
      }
    """.trimIndent()
  }

  private fun escape(text: String): String {
    return text.replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&#39;")
  }
}
