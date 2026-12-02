package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ClosureDoc
import com.example.data.model.ClosureTableEntry
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.ParrillaViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ClosuresScreen(viewModel: ParrillaViewModel) {
  val orders by viewModel.orders.collectAsState()
  val activeShiftOrders by viewModel.activeShiftOrders.collectAsState()
  val lastShiftClosureEndMs by viewModel.lastShiftClosureEndMs.collectAsState()
  val nextShiftOrderNumber by viewModel.nextShiftOrderNumber.collectAsState()
  val closures by viewModel.closures.collectAsState()
  val tipPayouts by viewModel.tipPayouts.collectAsState()
  val accumulatedTipsUsd by viewModel.totalAccumulatedTipsUsd.collectAsState()
  val paidTipsUsd by viewModel.totalTipsPaidUsd.collectAsState()
  val remainingTipsUsd by viewModel.remainingTipsUsd.collectAsState()
  val internalConsumptions by viewModel.internalConsumptions.collectAsState()
  val config by viewModel.config.collectAsState()

  var showConfirmClosureDialog by remember { mutableStateOf<String?>(null) } // "DIARIO", "SEMANAL", "MENSUAL"
  var filterClosureType by remember { mutableStateOf("TODOS") }
  var showTipPayoutDialog by remember { mutableStateOf(false) }

  // Calcular métricas de la jornada abierta en vivo (separada desde el último cierre DIARIO)
  val calendar = Calendar.getInstance()
  calendar.set(Calendar.HOUR_OF_DAY, 0)
  calendar.set(Calendar.MINUTE, 0)
  calendar.set(Calendar.SECOND, 0)
  val startOfToday = calendar.timeInMillis

  val shiftOrders = activeShiftOrders
  val shiftFirstNum = shiftOrders.minOfOrNull { it.orderNumber } ?: 0
  val shiftLastNum = shiftOrders.maxOfOrNull { it.orderNumber } ?: 0
  val shiftStartMs = when {
    lastShiftClosureEndMs > 0L -> lastShiftClosureEndMs
    shiftOrders.isNotEmpty() -> shiftOrders.minOf { it.timestamp }
    else -> startOfToday
  }
  val shiftStartStr = remember(shiftStartMs) {
    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(shiftStartMs))
  }

  val netSalesTodayUsd = shiftOrders.sumOf { it.totalUsd }
  val netSalesTodayBs = shiftOrders.sumOf { it.totalBs }
  val tipsTodayUsd = shiftOrders.sumOf { it.tipUsd }
  val tipsTodayBs = shiftOrders.sumOf { it.tipBs }
  val totalSalesTodayUsd = netSalesTodayUsd + tipsTodayUsd
  val totalSalesTodayBs = netSalesTodayBs + tipsTodayBs
  val usdCashToday = shiftOrders.sumOf { it.amountUsdPaid }
  val pagoMovilBsToday = shiftOrders.sumOf { it.amountPagoMovilBs }
  val puntoVentaBsToday = shiftOrders.sumOf { it.amountPuntoVentaBs }
  val transferBsToday = shiftOrders.sumOf { it.amountTransferBs }

  val startOf30Days = startOfToday - (30L * 24L * 60L * 60L * 1000L)
  val todayHouseUsd = internalConsumptions.filter { it.timestamp >= startOfToday }.sumOf { it.totalValueUsd }
  val monthHouseEntries = internalConsumptions.filter { it.timestamp >= startOf30Days }
  val monthHouseUsd = monthHouseEntries.sumOf { it.totalValueUsd }
  val jefesFamMonthUsd = monthHouseEntries
    .filter { it.consumerGroup == "JEFES" || it.consumerGroup == "FAMILIARES" }
    .sumOf { it.totalValueUsd }
  val trabajadoresMonthUsd = monthHouseEntries
    .filter { it.consumerGroup == "TRABAJADORES" }
    .sumOf { it.totalValueUsd }

  val filteredClosures = if (filterClosureType == "TODOS") {
    closures
  } else {
    closures.filter { it.closureType.equals(filterClosureType, ignoreCase = true) }
  }

  val palette = LocalParrillaColors.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgBase)
      .padding(12.dp)
      .testTag("closures_screen")
  ) {
    // Encabezado
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Assessment, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Cierres de Caja & Finanzas",
          fontWeight = FontWeight.ExtraBold,
          fontSize = 19.sp,
          color = palette.textPrimary
        )
      }

      Surface(
        color = palette.bgChip,
        shape = RoundedCornerShape(8.dp)
      ) {
        Text(
          text = "${shiftOrders.size} facturas • Próx: #${String.format(Locale.US, "%04d", nextShiftOrderNumber)}",
          fontSize = 11.5.sp,
          color = palette.accentAmberText,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // 1. Tarjeta de Jornada Actual en Vivo (Separada por Cierres)
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GrillCrimson, RoundedCornerShape(14.dp)),
          colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Jornada Actual (En Vivo)",
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                  color = palette.textPrimary
                )
                Text(
                  text = if (shiftOrders.isNotEmpty()) {
                    "Desde $shiftStartStr • Facturas #${String.format(Locale.US, "%04d", shiftFirstNum)} → #${String.format(Locale.US, "%04d", shiftLastNum)}"
                  } else {
                    "Jornada limpia desde $shiftStartStr • Próx. factura #0001"
                  },
                  color = palette.accentBlueText,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold
                )
              }
              Text(
                text = String.format(Locale.US, "Tasa: %.2f Bs/$", config.exchangeRateUsdToBs),
                color = palette.accentAmberText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
              )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Text("Ventas Netas:", color = palette.textMuted, fontSize = 11.sp)
                Text(
                  text = String.format(Locale.US, "$%.2f", netSalesTodayUsd),
                  fontWeight = FontWeight.Black,
                  fontSize = 19.sp,
                  color = palette.textPrimary
                )
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("💚 Propinas Hoy:", color = palette.accentGreenText, fontSize = 11.sp)
                Text(
                  text = String.format(Locale.US, "$%.2f", tipsTodayUsd),
                  fontWeight = FontWeight.Black,
                  fontSize = 19.sp,
                  color = palette.accentGreenText
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Total Cobrado:", color = palette.textMuted, fontSize = 11.sp)
                Text(
                  text = String.format(Locale.US, "$%.2f", totalSalesTodayUsd),
                  fontWeight = FontWeight.Black,
                  fontSize = 19.sp,
                  color = palette.accentAmberText
                )
                Text(
                  text = String.format(Locale.US, "%.0f Bs", totalSalesTodayBs),
                  fontSize = 11.sp,
                  color = palette.accentAmberText
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
            Spacer(modifier = Modifier.height(10.dp))

            Text("Desglose por Métodos de Pago:", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            PaymentMethodRow(
              icon = Icons.Default.Payments,
              iconColor = palette.accentGreenText,
              label = "Efectivo / Zelle ($):",
              amountText = String.format(Locale.US, "$%.2f", usdCashToday)
            )
            Spacer(modifier = Modifier.height(4.dp))
            PaymentMethodRow(
              icon = Icons.Default.PhoneAndroid,
              iconColor = palette.accentBlueText,
              label = "Pago Móvil (Bs):",
              amountText = String.format(Locale.US, "%.2f Bs", pagoMovilBsToday)
            )
            Spacer(modifier = Modifier.height(4.dp))
            PaymentMethodRow(
              icon = Icons.Default.CreditCard,
              iconColor = palette.accentAmberText,
              label = "Punto de Venta (Bs):",
              amountText = String.format(Locale.US, "%.2f Bs", puntoVentaBsToday)
            )
            Spacer(modifier = Modifier.height(4.dp))
            PaymentMethodRow(
              icon = Icons.Default.SwapHoriz,
              iconColor = if (palette.isLight) Color(0xFF7E22CE) else Color(0xFFCE93D8),
              label = "Transferencia (Bs):",
              amountText = String.format(Locale.US, "%.2f Bs", transferBsToday)
            )

            if (shiftOrders.isNotEmpty()) {
              Spacer(modifier = Modifier.height(10.dp))
              Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Facturas de esta Jornada (Una por Una):",
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
              )
              Spacer(modifier = Modifier.height(6.dp))
              shiftOrders.sortedBy { it.orderNumber }.forEach { ord ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "#${ord.orderNumber} • ${ord.tableOrDestination} (${ord.customerName})",
                      color = palette.textPrimary,
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.SemiBold
                    )
                    Text(
                      text = "${ord.paymentMethod.replace("_", " ")} • ${if (ord.isPaid) "PAGADA" else "PENDIENTE"}",
                      color = if (ord.isPaid) palette.accentGreenText else palette.accentAmberText,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = String.format(Locale.US, "$%.2f", ord.totalUsd + ord.tipUsd),
                      color = if (ord.isPaid) palette.accentAmberText else palette.accentRedText,
                      fontWeight = FontWeight.ExtraBold,
                      fontSize = 12.sp
                    )
                    Text(
                      text = String.format(Locale.US, "%.0f Bs", ord.totalBs + ord.tipBs),
                      color = palette.textMuted,
                      fontSize = 10.sp
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 1.5 Control y Liquidación de Propinas Acumuladas
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GreenSuccess, RoundedCornerShape(14.dp)),
          colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Control de Propinas Acumuladas", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
              }
              Text(
                text = String.format(Locale.US, "Pagadas $%.2f • Falta $%.2f", paidTipsUsd, remainingTipsUsd),
                color = if (remainingTipsUsd > 0.01) palette.accentAmberText else palette.accentGreenText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("Acumuladas", color = palette.textMuted, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", accumulatedTipsUsd), color = palette.textPrimary, fontWeight = FontWeight.Black, fontSize = 15.sp)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Pagadas", color = palette.accentGreenText, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", paidTipsUsd), color = palette.accentGreenText, fontWeight = FontWeight.Black, fontSize = 15.sp)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Falta por Pagar", color = palette.accentAmberText, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", remainingTipsUsd), color = palette.accentAmberText, fontWeight = FontWeight.Black, fontSize = 15.sp)
              }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { showTipPayoutDialog = true },
                modifier = Modifier.weight(1f).testTag("btn_tip_partial_payout"),
                colors = ButtonDefaults.buttonColors(containerColor = palette.bgChip),
                shape = RoundedCornerShape(10.dp)
              ) {
                Text("Registrar Abono", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
              }
              Button(
                enabled = remainingTipsUsd > 0.009,
                onClick = { viewModel.settleAllRemainingTips() },
                modifier = Modifier.weight(1f).testTag("btn_settle_all_tips"),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text(String.format(Locale.US, "Liquidar $%.2f", remainingTipsUsd), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
              }
            }

            if (tipPayouts.isNotEmpty()) {
              Spacer(modifier = Modifier.height(8.dp))
              tipPayouts.take(4).forEach { payout ->
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = String.format(Locale.US, "• $%.2f a %s", payout.amountUsd, payout.paidTo),
                    color = palette.textSecondary,
                    fontSize = 11.sp
                  )
                  IconButton(
                    onClick = { viewModel.deleteTipPayout(payout.id) },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Borrar pago propina", tint = palette.accentRedText, modifier = Modifier.size(14.dp))
                  }
                }
              }
            }
          }
        }
      }

      // 1.75 Control Aparte: Consumo Casa, Jefes & Personal (No suma a ventas)
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.accentAmberText.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
          colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Control Aparte: Consumo Casa, Jefes & Personal",
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.5.sp,
                  color = palette.accentAmberText
                )
                Text(
                  text = "Descontado del inventario — NO suma a ventas ni caja",
                  fontSize = 11.sp,
                  color = palette.textMuted
                )
              }
              OutlinedButton(
                onClick = { viewModel.openHouseConsumptionScreen() },
                border = BorderStroke(1.dp, palette.accentAmberText),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("btn_open_house_consumption")
              ) {
                Text("Abrir / Descontar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.accentAmberText)
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("Hoy Casa", color = palette.textMuted, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", todayHouseUsd), color = palette.textPrimary, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Jefes / Fam (30d)", color = palette.accentBlueText, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", jefesFamMonthUsd), color = palette.accentBlueText, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Trabajadores (30d)", color = palette.accentAmberText, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", trabajadoresMonthUsd), color = palette.accentAmberText, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Total 30d", color = palette.accentRedText, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "$%.2f", monthHouseUsd), color = palette.accentRedText, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
              }
            }
          }
        }
      }

      // 2. Botones de Generación de Cierres (Diario, Semanal, Mensual)
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp)),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "Generar Cierre e Imprimir Ticket Térmico",
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = palette.textPrimary
            )
            Text(
              text = "Calcula ventas netas, propinas separadas y emite ticket térmico",
              fontSize = 11.5.sp,
              color = palette.textMuted
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // Cierre Diario
              Button(
                onClick = { showConfirmClosureDialog = "DIARIO" },
                modifier = Modifier
                  .weight(1f)
                  .testTag("btn_cierre_diario"),
                colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Cierre Diario", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.White)
              }

              // Cierre Semanal
              OutlinedButton(
                onClick = { showConfirmClosureDialog = "SEMANAL" },
                modifier = Modifier
                  .weight(1f)
                  .testTag("btn_cierre_semanal"),
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                shape = RoundedCornerShape(12.dp)
              ) {
                Text("Semanal", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }

              // Cierre Mensual
              OutlinedButton(
                onClick = { showConfirmClosureDialog = "MENSUAL" },
                modifier = Modifier
                  .weight(1f)
                  .testTag("btn_cierre_mensual"),
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                shape = RoundedCornerShape(12.dp)
              ) {
                Text("Mensual", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      // 3. Historial de Cierres
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Historial de Cierres Emitidos",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = palette.textPrimary
          )

          // Filtro
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("TODOS", "DIARIO", "SEMANAL", "MENSUAL").forEach { type ->
              val isSel = filterClosureType == type
              Surface(
                color = if (isSel) GrillCrimson else palette.bgChip,
                border = if (isSel) null else BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                  .clickable { filterClosureType = type }
                  .padding(vertical = 2.dp)
                  .testTag("filter_closure_$type")
              ) {
                Text(
                  text = type,
                  fontSize = 9.5.sp,
                  fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                  color = if (isSel) Color.White else palette.textPrimary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }
        }
      }

      if (filteredClosures.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "No hay registros de cierres guardados aún.",
              color = palette.textMuted,
              fontSize = 12.sp
            )
          }
        }
      } else {
        items(filteredClosures, key = { it.id }) { closure ->
          val breakdown = remember(closure.tableBreakdownJson) {
            viewModel.parseClosureTableBreakdown(closure.tableBreakdownJson)
          }
          ClosureHistoryCard(
            closure = closure,
            tableBreakdown = breakdown,
            onReprintTicket = { viewModel.showClosureTicket(closure) },
            onSendToPc = { viewModel.sendClosureToPc(closure) }
          )
        }
      }
    }

    // Diálogo de Pago Parcial de Propinas
    if (showTipPayoutDialog) {
      var amtText by remember { mutableStateOf(String.format(Locale.US, "%.2f", remainingTipsUsd)) }
      var recipientText by remember { mutableStateOf("Personal de Turno") }
      var notesText by remember { mutableStateOf("") }

      AlertDialog(
        onDismissRequest = { showTipPayoutDialog = false },
        containerColor = palette.bgSurface,
        title = { Text("Registrar Pago de Propinas", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = String.format(Locale.US, "Faltante por pagar: $%.2f USD", remainingTipsUsd),
              color = palette.accentGreenText,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp
            )
            OutlinedTextField(
              value = amtText,
              onValueChange = { amtText = it },
              label = { Text("Monto a entregar ($ USD)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GreenSuccess,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
            OutlinedTextField(
              value = recipientText,
              onValueChange = { recipientText = it },
              label = { Text("Entregado a") },
              singleLine = true,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GreenSuccess,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
            OutlinedTextField(
              value = notesText,
              onValueChange = { notesText = it },
              label = { Text("Nota (opcional)") },
              singleLine = true,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GreenSuccess,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              val amt = amtText.toDoubleOrNull() ?: 0.0
              if (amt > 0.0) {
                viewModel.recordTipPayout(
                  amountUsd = amt,
                  paidTo = recipientText,
                  notes = notesText,
                  isFullSettlement = amt >= remainingTipsUsd - 0.01
                )
              }
              showTipPayoutDialog = false
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
          ) {
            Text("Guardar Pago", color = Color.White, fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { showTipPayoutDialog = false }) {
            Text("Cancelar", color = palette.textMuted)
          }
        }
      )
    }

    // Diálogo de Confirmación de Cierre
    showConfirmClosureDialog?.let { closureType ->
      val isDailyShift = closureType.equals("DIARIO", ignoreCase = true)
      val nowDialog = System.currentTimeMillis()
      val periodOrders = if (isDailyShift) {
        shiftOrders
      } else {
        val daysBack = if (closureType == "SEMANAL") 7L else 30L
        val sinceMs = nowDialog - (daysBack * 24L * 60L * 60L * 1000L)
        orders.filter { it.timestamp in sinceMs..nowDialog && it.status != "CANCELADO" }
      }
      val previewNetUsd = periodOrders.sumOf { it.totalUsd }
      val previewTipsUsd = periodOrders.sumOf { it.tipUsd }
      val previewFirst = periodOrders.minOfOrNull { it.orderNumber } ?: 0
      val previewLast = periodOrders.maxOfOrNull { it.orderNumber } ?: 0

      AlertDialog(
        onDismissRequest = { showConfirmClosureDialog = null },
        containerColor = palette.bgSurface,
        title = {
          Text("¿Generar Cierre $closureType?", fontWeight = FontWeight.Bold, color = palette.textPrimary)
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = if (isDailyShift) {
                "Se cerrará la jornada actual con ${periodOrders.size} factura(s). Después de cerrar, la próxima factura volverá a iniciar en #1."
              } else {
                "Esta acción totalizará las ventas netas del período ($closureType), desglosará las propinas y emitirá el comprobante térmico."
              },
              color = palette.textSecondary,
              fontSize = 13.sp
            )
            if (previewLast > 0) {
              Text(
                text = "Rango de facturas: Del #${String.format(Locale.US, "%04d", if (previewFirst > 0) previewFirst else 1)} al #${String.format(Locale.US, "%04d", previewLast)}",
                color = palette.accentBlueText,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
            Text(
              "Ventas netas: $${String.format(Locale.US, "%.2f", previewNetUsd)} • Propinas: $${String.format(Locale.US, "%.2f", previewTipsUsd)}",
              color = palette.accentAmberText,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.generateCashClosure(closureType)
              showConfirmClosureDialog = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
            modifier = Modifier.testTag("confirm_generate_closure_button")
          ) {
            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Generar e Imprimir", fontWeight = FontWeight.Bold, color = Color.White)
          }
        },
        dismissButton = {
          OutlinedButton(
            onClick = { showConfirmClosureDialog = null },
            border = BorderStroke(1.dp, palette.borderSubtle)
          ) {
            Text("Cancelar", color = palette.textPrimary)
          }
        }
      )
    }
  }
}

@Composable
private fun PaymentMethodRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  iconColor: Color,
  label: String,
  amountText: String
) {
  val palette = LocalParrillaColors.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(label, color = palette.textMuted, fontSize = 12.sp)
    }
    Text(amountText, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
  }
}

@Composable
private fun ClosureHistoryCard(
  closure: ClosureDoc,
  tableBreakdown: List<ClosureTableEntry>,
  onReprintTicket: () -> Unit,
  onSendToPc: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
  val dateStr = dateFormat.format(Date(closure.timestamp))
  var showTables by remember(closure.id) { mutableStateOf(false) }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
      .testTag("closure_card_${closure.id}"),
    shape = RoundedCornerShape(10.dp),
    colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              color = GrillCrimson,
              shape = RoundedCornerShape(4.dp)
            ) {
              Text(
                text = closure.closureType,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Cierre #${String.format(Locale.US, "%04d", closure.closureNumber)}",
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = palette.textPrimary
            )
          }

          val shortFmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
          val rangeWindow = "${shortFmt.format(Date(if (closure.startDate > 0L) closure.startDate else closure.timestamp))} → ${shortFmt.format(Date(if (closure.endDate > 0L) closure.endDate else closure.timestamp))}"
          val firstInv = if (closure.firstOrderNumber > 0) closure.firstOrderNumber else tableBreakdown.minOfOrNull { it.orderNumber } ?: 0
          val lastInv = if (closure.lastOrderNumber > 0) closure.lastOrderNumber else tableBreakdown.maxOfOrNull { it.orderNumber } ?: 0

          Spacer(modifier = Modifier.height(2.dp))
          Text(text = "$dateStr ($rangeWindow)", color = palette.textMuted, fontSize = 10.5.sp)
          Text(
            text = if (lastInv > 0) {
              "Facturas: ${closure.orderCount} (Del #${String.format(Locale.US, "%04d", if (firstInv > 0) firstInv else 1)} al #${String.format(Locale.US, "%04d", lastInv)}) • Resp: ${closure.closedBy}"
            } else {
              "Facturas: ${closure.orderCount} • Resp: ${closure.closedBy}"
            },
            color = palette.accentBlueText,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp
          )

          Spacer(modifier = Modifier.height(4.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = String.format(Locale.US, "Ventas: $%.2f", if (closure.netSalesUsd > 0) closure.netSalesUsd else closure.totalSalesUsd),
              fontWeight = FontWeight.ExtraBold,
              fontSize = 13.5.sp,
              color = palette.textPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = String.format(Locale.US, "• Propina: $%.2f", closure.totalTipsUsd),
              fontSize = 12.sp,
              color = palette.accentGreenText,
              fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = String.format(Locale.US, "(%.0f Bs)", closure.totalSalesBs),
              fontSize = 11.5.sp,
              color = palette.accentAmberText,
              fontWeight = FontWeight.Bold
            )
          }
          if (closure.totalTransferBs > 0 || closure.totalOtherCurrencySummary.isNotBlank()) {
            Text(
              text = listOfNotNull(
                closure.totalTransferBs.takeIf { it > 0 }?.let { String.format(Locale.US, "Transf: %.0f Bs", it) },
                closure.totalOtherCurrencySummary.takeIf { it.isNotBlank() }?.let { "Divisas: $it" }
              ).joinToString(" • "),
              fontSize = 10.5.sp,
              color = palette.textMuted
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Surface(
            color = Color(0xFF0284C7),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .clickable(onClick = onSendToPc)
              .testTag("print_pc_closure_${closure.id}")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.CloudUpload, contentDescription = "Imprimir vía PC 15T2U", tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("PC", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
          }

          IconButton(
            onClick = onReprintTicket,
            modifier = Modifier
              .size(40.dp)
              .background(palette.bgChip, RoundedCornerShape(8.dp))
              .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
              .testTag("reprint_closure_${closure.id}")
          ) {
            Icon(Icons.Default.Print, contentDescription = "Reimprimir", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
          }
        }
      }

      if (tableBreakdown.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
          color = palette.bgChip,
          border = BorderStroke(1.dp, palette.borderSubtle),
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier.clickable { showTables = !showTables }
        ) {
          Text(
            text = if (showTables) "▲ Ocultar detalle mesa por mesa (${tableBreakdown.size})" else "📋 Ver detalle mesa por mesa (${tableBreakdown.size})",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = palette.accentBlueText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }

        if (showTables) {
          Spacer(modifier = Modifier.height(6.dp))
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(palette.bgCardElevated, RoundedCornerShape(8.dp))
              .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
              .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            tableBreakdown.forEach { row ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "#${row.orderNumber} • ${row.tableOrDestination} (${row.customerName})",
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                  )
                  Text(
                    text = "${row.paymentMethod.replace("_", " ")} • ${if (row.isPaid) "PAGADA" else "PENDIENTE"}",
                    color = if (row.isPaid) palette.accentGreenText else palette.accentAmberText,
                    fontSize = 9.5.sp
                  )
                }
                Text(
                  text = String.format(Locale.US, "$%.2f (%.0f Bs)", row.totalPaidUsd, row.totalPaidBs),
                  color = palette.accentAmberText,
                  fontWeight = FontWeight.Bold,
                  fontSize = 11.sp
                )
              }
            }
          }
        }
      }
    }
  }
}
