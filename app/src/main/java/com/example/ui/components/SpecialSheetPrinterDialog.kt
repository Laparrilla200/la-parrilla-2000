package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.filled.CloudUpload
import com.example.data.model.BusinessConfigDoc
import com.example.printer.EscPosBuilder
import com.example.printer.HtmlTicketGenerator
import com.example.printer.PaperWidth
import com.example.printer.ThermalPrinterManager
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.LocalParrillaColors
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

private enum class SheetStamp(val id: String, val label: String) {
  CAKE("CAKE", "🎂 Pastel"),
  HEARTS("HEARTS", "❤️ Corazones"),
  GRILL("GRILL", "🔥 Parrilla"),
  STARS("STARS", "⭐ Estrellas"),
  GIFT("GIFT", "🎁 Regalo"),
  NONE("NONE", "Solo Dibujo")
}

private data class DrawStroke(val points: List<Offset>)

@Composable
fun SpecialSheetPrinterDialog(
  initialCustomerName: String,
  config: BusinessConfigDoc,
  initialPaperWidth: PaperWidth,
  onSendToPc: ((customerName: String, html: String, paperWidth: PaperWidth) -> Unit)? = null,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val palette = LocalParrillaColors.current

  var customerName by remember {
    mutableStateOf(if (initialCustomerName.equals("Cliente", ignoreCase = true)) "" else initialCustomerName)
  }
  var occasionTitle by remember { mutableStateOf("¡Feliz Cumpleaños!") }
  var messageText by remember { mutableStateOf("Gracias por celebrar con nosotros en La Parrilla 200. ¡Te deseamos lo mejor!") }
  var selectedStamp by remember { mutableStateOf(SheetStamp.CAKE) }
  var paperWidth by remember { mutableStateOf(initialPaperWidth) }
  var printerMode by remember { mutableStateOf(ThermalPrinterManager.getPrinterMode(context)) }
  var isPrinting by remember { mutableStateOf(false) }

  val strokes = remember { mutableStateListOf<DrawStroke>() }
  val activePoints = remember { mutableStateListOf<Offset>() }
  var canvasSize by remember { mutableStateOf(IntSize(320, 180)) }

  val occasionPresets = listOf("¡Feliz Cumpleaños!", "¡Felicidades!", "¡Te Queremos!", "Nota Especial", "¡Buen Provecho!")

  Dialog(onDismissRequest = { if (!isPrinting) onDismiss() }) {
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgCard),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 650.dp)
        .testTag("special_sheet_printer_dialog")
    ) {
      Column(
        modifier = Modifier
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Brush, contentDescription = null, tint = palette.accentAmberText, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Hoja Especial con Dibujos", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
              Text("Impresora: ${ThermalPrinterManager.getRegisteredPrinterSummary(context)}", color = palette.accentBlueText, fontSize = 10.5.sp)
            }
          }
          IconButton(onClick = onDismiss, enabled = !isPrinting) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary)
          }
        }

        // Destinatario y Título
        OutlinedTextField(
          value = customerName,
          onValueChange = { customerName = it },
          label = { Text("Para (Nombre del Cliente)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("special_sheet_customer_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
          )
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(occasionPresets) { preset ->
            FilterChip(
              selected = occasionTitle == preset,
              onClick = { occasionTitle = preset },
              label = { Text(preset, fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GrillCrimson, selectedLabelColor = Color.White)
            )
          }
        }

        OutlinedTextField(
          value = occasionTitle,
          onValueChange = { occasionTitle = it },
          label = { Text("Título / Ocasión") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
          )
        )

        OutlinedTextField(
          value = messageText,
          onValueChange = { messageText = it },
          label = { Text("Mensaje Especial para el Cliente") },
          minLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("special_sheet_message_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
          )
        )

        // Selector de dibujo / sello gráfico vectorizado
        Text("Dibujo / Decoración en Hoja:", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(SheetStamp.entries) { stamp ->
            FilterChip(
              selected = selectedStamp == stamp,
              onClick = { selectedStamp = stamp },
              label = { Text(stamp.label, fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF2E7D32), selectedLabelColor = Color.White)
            )
          }
        }

        // Lienzo interactivo para dibujar con el dedo
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("✏️ Dibuja o Firma con tu Dedo:", color = palette.accentAmberText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(
              onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
              enabled = strokes.isNotEmpty()
            ) {
              Icon(Icons.Default.Undo, contentDescription = "Deshacer", modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Deshacer", fontSize = 10.5.sp)
            }
            OutlinedButton(
              onClick = {
                strokes.clear()
                activePoints.clear()
              },
              enabled = strokes.isNotEmpty()
            ) {
              Icon(Icons.Default.Clear, contentDescription = "Limpiar", modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Limpiar", fontSize = 10.5.sp)
            }
          }
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .border(2.dp, Color(0xFF555566), RoundedCornerShape(10.dp))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
              detectDragGestures(
                onDragStart = { offset ->
                  activePoints.clear()
                  activePoints.add(offset)
                },
                onDrag = { change, _ ->
                  change.consume()
                  activePoints.add(change.position)
                },
                onDragEnd = {
                  if (activePoints.isNotEmpty()) {
                    strokes.add(DrawStroke(activePoints.toList()))
                    activePoints.clear()
                  }
                },
                onDragCancel = {
                  activePoints.clear()
                }
              )
            }
            .testTag("special_sheet_drawing_canvas")
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            fun drawPoints(pts: List<Offset>) {
              if (pts.size == 1) {
                drawCircle(color = Color.Black, radius = 3.5f, center = pts.first())
              } else if (pts.size > 1) {
                val p = Path().apply {
                  moveTo(pts.first().x, pts.first().y)
                  for (i in 1 until pts.size) {
                    lineTo(pts[i].x, pts[i].y)
                  }
                }
                drawPath(
                  path = p,
                  color = Color.Black,
                  style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
              }
            }
            strokes.forEach { drawPoints(it.points) }
            if (activePoints.isNotEmpty()) drawPoints(activePoints)
          }
          if (strokes.isEmpty() && activePoints.isEmpty()) {
            Text(
              text = "Dibuja corazones, estrellas o tu firma aquí...",
              color = Color(0xFF888888),
              fontSize = 11.5.sp,
              modifier = Modifier
                .align(Alignment.Center)
                .padding(12.dp)
            )
          }
        }

        // Modo de impresora registrada + tamaño rollo
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf("BLUETOOTH" to "Bluetooth", "NETWORK" to "Red IP", "SYSTEM" to "Sistema/PDF").forEach { (mKey, mLabel) ->
            FilterChip(
              selected = printerMode == mKey,
              onClick = {
                printerMode = mKey
                ThermalPrinterManager.savePrinterMode(context, mKey)
              },
              label = { Text(mLabel, fontSize = 10.5.sp) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GrillCrimson, selectedLabelColor = Color.White),
              modifier = Modifier.weight(1f)
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          FilterChip(
            selected = paperWidth == PaperWidth.WIDTH_58MM,
            onClick = {
              paperWidth = PaperWidth.WIDTH_58MM
              ThermalPrinterManager.savePaperWidth(context, PaperWidth.WIDTH_58MM)
            },
            label = { Text("Rollo 58mm", fontSize = 11.sp) },
            modifier = Modifier.weight(1f)
          )
          FilterChip(
            selected = paperWidth == PaperWidth.WIDTH_80MM,
            onClick = {
              paperWidth = PaperWidth.WIDTH_80MM
              ThermalPrinterManager.savePaperWidth(context, PaperWidth.WIDTH_80MM)
            },
            label = { Text("Rollo 80mm", fontSize = 11.sp) },
            modifier = Modifier.weight(1f)
          )
        }

        if (onSendToPc != null) {
          Button(
            onClick = {
              if (messageText.isBlank() && strokes.isEmpty()) {
                Toast.makeText(context, "Escribe un mensaje o realiza un dibujo primero", Toast.LENGTH_SHORT).show()
                return@Button
              }
              val bmp = renderSpecialSheetBitmap(
                widthPx = if (paperWidth == PaperWidth.WIDTH_80MM) 576 else 384,
                businessName = config.businessName.ifBlank { "LA PARRILLA 200" },
                customerName = customerName.ifBlank { "Cliente Especial" },
                occasionTitle = occasionTitle.ifBlank { "Nota Especial" },
                message = messageText.trim(),
                stamp = selectedStamp,
                strokes = strokes.toList(),
                sourceCanvasSize = canvasSize
              )
              val baos = ByteArrayOutputStream()
              bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
              val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
              val targetCustomer = customerName.ifBlank { "Cliente Especial" }
              val html = HtmlTicketGenerator.generateSpecialSheetHtml(b64, targetCustomer, paperWidth)
              onSendToPc(targetCustomer, html, paperWidth)
              onDismiss()
            },
            enabled = !isPrinting,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("special_sheet_print_pc_button")
          ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Imprimir (vía PC / 15tu2)", color = Color.White, fontWeight = FontWeight.ExtraBold)
          }
        }

        Button(
          onClick = {
            if (messageText.isBlank() && strokes.isEmpty()) {
              Toast.makeText(context, "Escribe un mensaje o realiza un dibujo primero", Toast.LENGTH_SHORT).show()
              return@Button
            }
            isPrinting = true
            coroutineScope.launch {
              val bmp = renderSpecialSheetBitmap(
                widthPx = if (paperWidth == PaperWidth.WIDTH_80MM) 576 else 384,
                businessName = config.businessName.ifBlank { "LA PARRILLA 200" },
                customerName = customerName.ifBlank { "Cliente Especial" },
                occasionTitle = occasionTitle.ifBlank { "Nota Especial" },
                message = messageText.trim(),
                stamp = selectedStamp,
                strokes = strokes.toList(),
                sourceCanvasSize = canvasSize
              )
              val mode = printerMode
              if (mode == "BLUETOOTH") {
                var mac = ThermalPrinterManager.getBluetoothAddress(context)
                if (mac.isBlank()) {
                  mac = ThermalPrinterManager.getPairedBluetoothPrinters().firstOrNull()?.second ?: ""
                }
                if (mac.isBlank()) {
                  isPrinting = false
                  Toast.makeText(context, "No hay impresora Bluetooth vinculada. Usando impresión del sistema.", Toast.LENGTH_LONG).show()
                  printSheetViaSystem(context, bmp, customerName, paperWidth)
                  onDismiss()
                } else {
                  val bytes = EscPosBuilder(paperWidth).bitmap(bmp).cut().build()
                  val res = ThermalPrinterManager.printViaBluetooth(mac, bytes)
                  isPrinting = false
                  res.onSuccess {
                    Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                    onDismiss()
                  }.onFailure { err ->
                    Toast.makeText(context, "Bluetooth falló (${err.message}), abriendo sistema...", Toast.LENGTH_LONG).show()
                    printSheetViaSystem(context, bmp, customerName, paperWidth)
                  }
                }
              } else if (mode == "NETWORK") {
                val ip = ThermalPrinterManager.getPrinterIp(context)
                val port = ThermalPrinterManager.getPrinterPort(context)
                val bytes = EscPosBuilder(paperWidth).bitmap(bmp).cut().build()
                val res = ThermalPrinterManager.printViaNetwork(ip, port, bytes)
                isPrinting = false
                res.onSuccess {
                  Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                  onDismiss()
                }.onFailure { err ->
                  Toast.makeText(context, "Red falló (${err.message}), abriendo sistema...", Toast.LENGTH_LONG).show()
                  printSheetViaSystem(context, bmp, customerName, paperWidth)
                }
              } else {
                isPrinting = false
                printSheetViaSystem(context, bmp, customerName, paperWidth)
                onDismiss()
              }
            }
          },
          enabled = !isPrinting,
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("print_special_sheet_button")
        ) {
          if (isPrinting) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Imprimiendo Hoja Especial...", color = Color.White, fontWeight = FontWeight.Bold)
          } else {
            Icon(Icons.Default.Print, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Imprimir en Impresora Registrada", color = Color.White, fontWeight = FontWeight.ExtraBold)
          }
        }
      }
    }
  }
}

private fun printSheetViaSystem(
  context: android.content.Context,
  bmp: Bitmap,
  customerName: String,
  paperWidth: PaperWidth
) {
  val baos = ByteArrayOutputStream()
  bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
  val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
  val html = HtmlTicketGenerator.generateSpecialSheetHtml(b64, customerName.ifBlank { "Cliente" }, paperWidth)
  ThermalPrinterManager.printHtmlTicket(context, "Hoja Especial - ${customerName.ifBlank { "Cliente" }}", html, paperWidth)
}

private fun renderSpecialSheetBitmap(
  widthPx: Int,
  businessName: String,
  customerName: String,
  occasionTitle: String,
  message: String,
  stamp: SheetStamp,
  strokes: List<DrawStroke>,
  sourceCanvasSize: IntSize
): Bitmap {
  val padding = (widthPx * 0.055f).toInt()
  val contentWidth = widthPx - padding * 2
  val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.BLACK
    textSize = if (widthPx >= 500) 28f else 22f
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
  }

  val messageLayout = StaticLayout.Builder.obtain(
    message.ifBlank { "¡Con todo nuestro cariño!" },
    0,
    message.ifBlank { "¡Con todo nuestro cariño!" }.length,
    textPaint,
    contentWidth
  ).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(4f, 1.15f).build()

  val headerH = 95
  val stampH = if (stamp != SheetStamp.NONE) 130 else 16
  val customerH = 56
  val msgH = messageLayout.height + 24
  val drawAreaH = if (strokes.isNotEmpty()) (contentWidth * 0.56f).toInt() else 12
  val footerH = 60
  val totalH = headerH + stampH + customerH + msgH + drawAreaH + footerH + padding * 2

  val bmp = Bitmap.createBitmap(widthPx, totalH, Bitmap.Config.ARGB_8888)
  val canvas = AndroidCanvas(bmp)
  canvas.drawColor(AndroidColor.WHITE)

  val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.BLACK
    style = Paint.Style.STROKE
    strokeWidth = 4f
  }
  canvas.drawRoundRect(
    RectF(8f, 8f, widthPx - 8f, totalH - 8f),
    16f,
    16f,
    borderPaint
  )

  val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.BLACK
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
  }

  var cursorY = padding.toFloat() + 26f
  titlePaint.textSize = if (widthPx >= 500) 24f else 18f
  canvas.drawText(businessName.uppercase(), widthPx / 2f, cursorY, titlePaint)
  cursorY += 32f
  titlePaint.textSize = if (widthPx >= 500) 34f else 26f
  canvas.drawText(occasionTitle, widthPx / 2f, cursorY, titlePaint)
  cursorY += 18f
  canvas.drawLine(padding.toFloat(), cursorY, (widthPx - padding).toFloat(), cursorY, borderPaint)
  cursorY += 16f

  // Sello gráfico vectorizado en blanco y negro térmico de alto contraste
  if (stamp != SheetStamp.NONE) {
    drawThermalStamp(canvas, stamp, widthPx / 2f, cursorY + 55f, if (widthPx >= 500) 50f else 42f)
    cursorY += 120f
  }

  // Nombre del cliente destacado
  titlePaint.textSize = if (widthPx >= 500) 30f else 24f
  canvas.drawText("Para: $customerName", widthPx / 2f, cursorY + 26f, titlePaint)
  cursorY += 50f

  // Mensaje envuelto centrado
  canvas.save()
  canvas.translate(padding.toFloat(), cursorY)
  messageLayout.draw(canvas)
  canvas.restore()
  cursorY += messageLayout.height + 22f

  // Dibujo a mano alzada escalado desde el lienzo Compose
  if (strokes.isNotEmpty() && sourceCanvasSize.width > 0 && sourceCanvasSize.height > 0) {
    val drawW = contentWidth.toFloat()
    val drawH = drawAreaH.toFloat()
    val scaleX = drawW / sourceCanvasSize.width.toFloat()
    val scaleY = drawH / sourceCanvasSize.height.toFloat()
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = AndroidColor.BLACK
      style = Paint.Style.STROKE
      strokeWidth = if (widthPx >= 500) 7f else 5f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    canvas.save()
    canvas.translate(padding.toFloat(), cursorY)
    for (s in strokes) {
      if (s.points.size == 1) {
        canvas.drawCircle(s.points.first().x * scaleX, s.points.first().y * scaleY, 4f, strokePaint)
      } else if (s.points.size > 1) {
        val path = AndroidPath()
        path.moveTo(s.points.first().x * scaleX, s.points.first().y * scaleY)
        for (i in 1 until s.points.size) {
          path.lineTo(s.points[i].x * scaleX, s.points[i].y * scaleY)
        }
        canvas.drawPath(path, strokePaint)
      }
    }
    canvas.restore()
    cursorY += drawAreaH + 12f
  }

  titlePaint.textSize = if (widthPx >= 500) 20f else 16f
  canvas.drawLine(padding.toFloat(), cursorY, (widthPx - padding).toFloat(), cursorY, borderPaint)
  cursorY += 28f
  canvas.drawText("*** Con el cariño de ${businessName} ***", widthPx / 2f, cursorY, titlePaint)

  return bmp
}

private fun drawThermalStamp(canvas: AndroidCanvas, stamp: SheetStamp, cx: Float, cy: Float, radius: Float) {
  val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.BLACK
    style = Paint.Style.STROKE
    strokeWidth = 4.5f
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.BLACK
    style = Paint.Style.FILL
  }
  when (stamp) {
    SheetStamp.CAKE -> {
      // Pastel de 2 pisos con 3 velas
      canvas.drawRect(cx - radius, cy + 8f, cx + radius, cy + radius * 0.85f, stroke)
      canvas.drawRect(cx - radius * 0.65f, cy - radius * 0.35f, cx + radius * 0.65f, cy + 8f, stroke)
      listOf(-radius * 0.35f, 0f, radius * 0.35f).forEach { ox ->
        canvas.drawLine(cx + ox, cy - radius * 0.35f, cx + ox, cy - radius * 0.75f, stroke)
        canvas.drawCircle(cx + ox, cy - radius * 0.9f, 5f, fill)
      }
    }
    SheetStamp.HEARTS -> {
      fun drawHeart(hx: Float, hy: Float, s: Float) {
        val p = AndroidPath().apply {
          moveTo(hx, hy + s * 0.7f)
          cubicTo(hx - s * 1.2f, hy, hx - s * 0.7f, hy - s * 0.9f, hx, hy - s * 0.25f)
          cubicTo(hx + s * 0.7f, hy - s * 0.9f, hx + s * 1.2f, hy, hx, hy + s * 0.7f)
        }
        canvas.drawPath(p, stroke)
      }
      drawHeart(cx, cy + 4f, radius * 0.8f)
      drawHeart(cx - radius * 0.9f, cy - 8f, radius * 0.38f)
      drawHeart(cx + radius * 0.9f, cy - 8f, radius * 0.38f)
    }
    SheetStamp.GRILL -> {
      // Llamas de parrilla y parrilla circular
      canvas.drawCircle(cx, cy + 6f, radius * 0.82f, stroke)
      for (dx in -2..2) {
        val x = cx + dx * (radius * 0.28f)
        canvas.drawLine(x, cy - radius * 0.55f, x, cy + radius * 0.7f, stroke)
      }
      canvas.drawLine(cx - radius * 0.72f, cy + 6f, cx + radius * 0.72f, cy + 6f, stroke)
    }
    SheetStamp.STARS -> {
      fun drawStar(sx: Float, sy: Float, r: Float) {
        val p = AndroidPath()
        for (i in 0 until 10) {
          val rad = if (i % 2 == 0) r else r * 0.42f
          val angle = Math.toRadians((i * 36 - 90).toDouble())
          val px = sx + (rad * Math.cos(angle)).toFloat()
          val py = sy + (rad * Math.sin(angle)).toFloat()
          if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        canvas.drawPath(p, stroke)
      }
      drawStar(cx, cy, radius * 0.85f)
      drawStar(cx - radius * 1.05f, cy + 6f, radius * 0.42f)
      drawStar(cx + radius * 1.05f, cy + 6f, radius * 0.42f)
    }
    SheetStamp.GIFT -> {
      canvas.drawRect(cx - radius * 0.85f, cy - radius * 0.25f, cx + radius * 0.85f, cy + radius * 0.8f, stroke)
      canvas.drawLine(cx, cy - radius * 0.25f, cx, cy + radius * 0.8f, stroke)
      canvas.drawLine(cx - radius * 0.85f, cy + radius * 0.25f, cx + radius * 0.85f, cy + radius * 0.25f, stroke)
      canvas.drawOval(RectF(cx - radius * 0.55f, cy - radius * 0.7f, cx, cy - radius * 0.25f), stroke)
      canvas.drawOval(RectF(cx, cy - radius * 0.7f, cx + radius * 0.55f, cy - radius * 0.25f), stroke)
    }
    SheetStamp.NONE -> Unit
  }
}
