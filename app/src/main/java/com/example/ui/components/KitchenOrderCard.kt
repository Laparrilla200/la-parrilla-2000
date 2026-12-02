package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.CloudUpload
import com.example.data.model.CartOrderItem
import com.example.data.model.OrderDoc
import com.example.data.model.TvCardScale
import com.example.printer.PaperWidth
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KitchenOrderCard(
  order: OrderDoc,
  items: List<CartOrderItem>,
  paperWidth: PaperWidth,
  nowMs: Long,
  isTabletMode: Boolean = false,
  isTvMode: Boolean = false,
  tvCardScale: TvCardScale = TvCardScale.NORMAL,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onClickCard: () -> Unit,
  onUpdateStatus: (String) -> Unit,
  onPrintKitchenTicket: () -> Unit,
  onPrintToPc: (() -> Unit)? = null,
  onPrintClientTicket: () -> Unit,
  onRequestCancel: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val largeMode = isTabletMode || isTvMode
  var isCardFocused by remember { mutableStateOf(false) }

  val orderTime = remember(order.timestamp) {
    try {
      SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(order.timestamp))
    } catch (_: Exception) {
      "--:--"
    }
  }
  val elapsedMinutes = remember(order.timestamp, nowMs) {
    ((nowMs - order.timestamp) / 60000L).toInt().coerceAtLeast(0)
  }

  val isUrgent = elapsedMinutes >= 15 && order.status == "EN_COCINA"
  val isWarning = elapsedMinutes in 8..14 && order.status == "EN_COCINA"
  val statusColor = when (order.status) {
    "EN_COCINA" -> if (isUrgent) Color(0xFFEF4444) else AmberWarning
    "LISTO" -> GreenSuccess
    "ENTREGADO" -> Color(0xFF78909C)
    else -> Color(0xFF616161)
  }

  val destinationLower = order.tableOrDestination.lowercase(Locale.ROOT)
  val destinationIcon = when {
    destinationLower.contains("deliv") || destinationLower.contains("domicil") -> Icons.Default.LocalShipping
    destinationLower.contains("tel") || destinationLower.contains("llamar") -> Icons.Default.Phone
    destinationLower.contains("mesa") -> Icons.Default.TableRestaurant
    else -> Icons.Default.Storefront
  }

  val focusHighlightColor = if (order.status == "LISTO") Color(0xFF4ADE80) else Color(0xFFFFB300)
  val borderWidth = if (isTvMode && isCardFocused) 3.5.dp else if (isUrgent) 2.dp else 1.dp
  val borderColor = if (isTvMode && isCardFocused) {
    focusHighlightColor
  } else {
    statusColor.copy(alpha = if (isUrgent) 1f else 0.7f)
  }

  val cardPadding = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 10.dp
      TvCardScale.NORMAL -> 12.dp
      TvCardScale.LARGE -> 16.dp
    }
  } else 12.dp

  val orderNumberSp = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 17.sp
      TvCardScale.NORMAL -> 20.sp
      TvCardScale.LARGE -> 26.sp
    }
  } else if (largeMode) 22.sp else 18.sp

  val destSp = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 15.sp
      TvCardScale.NORMAL -> 18.sp
      TvCardScale.LARGE -> 23.sp
    }
  } else if (largeMode) 19.5.sp else 17.sp

  val customerSp = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 11.5.sp
      TvCardScale.NORMAL -> 13.sp
      TvCardScale.LARGE -> 15.sp
    }
  } else if (largeMode) 13.5.sp else 12.5.sp

  val qtyCircleSize = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 28.dp
      TvCardScale.NORMAL -> 33.dp
      TvCardScale.LARGE -> 42.dp
    }
  } else if (largeMode) 38.dp else 32.dp

  val qtyTextSp = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 15.sp
      TvCardScale.NORMAL -> 17.5.sp
      TvCardScale.LARGE -> 22.sp
    }
  } else if (largeMode) 19.sp else 16.sp

  val dishNameSp = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 15.sp
      TvCardScale.NORMAL -> 17.5.sp
      TvCardScale.LARGE -> 22.sp
    }
  } else if (largeMode) 20.sp else 17.sp

  val dishLineHeightSp = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 18.sp
      TvCardScale.NORMAL -> 21.sp
      TvCardScale.LARGE -> 26.sp
    }
  } else if (largeMode) 24.sp else 20.sp

  val specFontSizeInt = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 12
      TvCardScale.NORMAL -> 14
      TvCardScale.LARGE -> 17
    }
  } else if (largeMode) 15 else 13

  val specStartPadding = if (isTvMode) {
    when (tvCardScale) {
      TvCardScale.COMPACT -> 36.dp
      TvCardScale.NORMAL -> 42.dp
      TvCardScale.LARGE -> 53.dp
    }
  } else if (largeMode) 49.dp else 43.dp

  val cardBgColor = if (isTvMode && isCardFocused) {
    if (palette.isLight) Color(0xFFFFFBEB) else Color(0xFF20222C)
  } else {
    palette.bgCard
  }

  Card(
    modifier = modifier
      .fillMaxWidth()
      .onFocusChanged { state ->
        val focused = state.isFocused || state.hasFocus
        isCardFocused = focused
        if (focused) onFocused()
      }
      .onPreviewKeyEvent { event ->
        if (!isTvMode) return@onPreviewKeyEvent false
        val isSelectKey = event.key == Key.DirectionCenter ||
          event.key == Key.Enter ||
          event.key == Key.NumPadEnter ||
          event.key == Key.Spacebar
        val isMenuKey = event.key == Key.Menu ||
          event.key == Key.Info ||
          event.key == Key.MediaPlayPause
        if (isSelectKey) {
          if (event.type == KeyEventType.KeyUp) {
            when (order.status) {
              "EN_COCINA" -> onUpdateStatus("LISTO")
              "LISTO" -> onUpdateStatus("ENTREGADO")
              else -> onClickCard()
            }
          }
          return@onPreviewKeyEvent true
        }
        if (isMenuKey) {
          if (event.type == KeyEventType.KeyUp) {
            onClickCard()
          }
          return@onPreviewKeyEvent true
        }
        false
      }
      .then(if (isTvMode) Modifier.focusable() else Modifier)
      .clickable { onClickCard() }
      .border(
        width = borderWidth,
        color = borderColor,
        shape = RoundedCornerShape(14.dp)
      )
      .testTag("kitchen_order_card_${order.id}"),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = cardBgColor)
  ) {
    Column(modifier = Modifier.padding(cardPadding)) {
      if (isTvMode && isCardFocused) {
        Surface(
          color = focusHighlightColor,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Tv, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = when (order.status) {
                  "EN_COCINA" -> "SELECCIONADO • OK PARA LIBERAR"
                  "LISTO" -> "SELECCIONADO • OK PARA DESPACHAR"
                  else -> "SELECCIONADO • OK PARA VER"
                },
                color = Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = 10.5.sp
              )
            }
            Text(
              text = "MENÚ = OPCIONES",
              color = Color.Black.copy(alpha = 0.8f),
              fontWeight = FontWeight.Bold,
              fontSize = 9.5.sp
            )
          }
        }
      }
      // Cabecera compacta de la comanda
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Surface(
            color = GrillCrimson,
            shape = RoundedCornerShape(9.dp)
          ) {
            Text(
              text = "#${String.format(Locale.US, "%03d", order.orderNumber)}",
              color = Color.White,
              fontWeight = FontWeight.Black,
              fontSize = orderNumberSp,
              modifier = Modifier.padding(horizontal = if (isTvMode && tvCardScale == TvCardScale.COMPACT) 8.dp else 10.dp, vertical = 4.dp)
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = destinationIcon,
                contentDescription = null,
                tint = if (palette.isLight) Color(0xFFB45309) else Color(0xFFFFD54F),
                modifier = Modifier.size(if (isTvMode && tvCardScale != TvCardScale.LARGE) 17.dp else if (largeMode) 19.dp else 17.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = order.tableOrDestination.ifBlank { "Local" },
                color = palette.textPrimary,
                fontWeight = FontWeight.Black,
                fontSize = destSp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = order.customerName.ifBlank { "Cliente" },
                color = palette.textSecondary,
                fontSize = customerSp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              if (order.customerPhone.isNotBlank()) {
                Surface(
                  color = palette.bgBannerBlue,
                  shape = RoundedCornerShape(5.dp),
                  border = BorderStroke(0.5.dp, Color(0xFF38BDF8).copy(alpha = 0.55f))
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(
                      imageVector = Icons.Default.Phone,
                      contentDescription = null,
                      tint = Color(0xFF38BDF8),
                      modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                      text = order.customerPhone,
                      color = palette.accentBlueText,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.SemiBold
                    )
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Column(horizontalAlignment = Alignment.End) {
            Surface(
              color = when {
                isUrgent -> if (palette.isLight) Color(0xFFFEE2E2) else Color(0xFF7F1D1D)
                isWarning -> palette.bgBannerAmber
                else -> palette.bgChip
              },
              shape = RoundedCornerShape(6.dp),
              border = if (isUrgent) BorderStroke(1.dp, Color(0xFFEF4444)) else null
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.Schedule,
                  contentDescription = null,
                  tint = if (isUrgent) palette.accentRedText else if (isWarning) palette.accentAmberText else palette.textMuted,
                  modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = if (isUrgent) "$orderTime · ${elapsedMinutes}m DEMORADO" else "$orderTime · ${elapsedMinutes}m",
                  color = if (isUrgent) palette.accentRedText else palette.textPrimary,
                  fontSize = if (isTvMode && tvCardScale == TvCardScale.COMPACT) 11.sp else if (isTvMode) 12.5.sp else if (largeMode) 12.5.sp else 11.5.sp,
                  fontWeight = FontWeight.ExtraBold
                )
              }
            }

            Surface(
              color = statusColor.copy(alpha = if (palette.isLight) 0.16f else 0.2f),
              shape = RoundedCornerShape(5.dp),
              modifier = Modifier.padding(top = 3.dp)
            ) {
              Text(
                text = when (order.status) {
                  "EN_COCINA" -> "EN PREPARACIÓN"
                  "LISTO" -> "LISTO"
                  "ENTREGADO" -> "DESPACHADO"
                  else -> order.status
                },
                color = if (palette.isLight && order.status == "EN_COCINA" && !isUrgent) Color(0xFF92400E) else statusColor,
                fontWeight = FontWeight.Black,
                fontSize = if (isTvMode && tvCardScale == TvCardScale.COMPACT) 10.sp else if (isTvMode) 11.sp else 11.sp,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }

            val cleanRef = order.referenceCode.trim()
            val showRef = cleanRef.isNotBlank() &&
              !cleanRef.equals("COBRO_RAPIDO", ignoreCase = true) &&
              !cleanRef.equals("LIQUIDACION_ACUMULADA", ignoreCase = true) &&
              !cleanRef.equals("LIQ_ACUMULADA", ignoreCase = true)
            val paidLabel = if (order.isPaid) {
              val mLabel = order.paymentMethod.ifBlank { "PAGADA" }.replace("_", " ")
              if (showRef) "✅ PAGADA • $mLabel ($cleanRef)" else "✅ PAGADA • $mLabel"
            } else {
              "⏳ POR COBRAR"
            }
            Surface(
              color = if (order.isPaid) palette.bgBannerGreen else palette.bgBannerAmber,
              shape = RoundedCornerShape(5.dp),
              border = BorderStroke(
                1.dp,
                if (order.isPaid) Color(0xFF22C55E) else Color(0xFFF59E0B)
              ),
              modifier = Modifier
                .padding(top = 3.dp)
                .testTag("kitchen_paid_badge_${order.id}")
            ) {
              Text(
                text = paidLabel,
                color = if (order.isPaid) palette.accentGreenText else palette.accentAmberText,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isTvMode && tvCardScale == TvCardScale.COMPACT) 9.5.sp else if (isTvMode) 10.5.sp else 10.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }

          if (!isTvMode) {
            IconButton(
              onClick = onClickCard,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(36.dp)
                .background(palette.bgChip, CircleShape)
                .testTag("expand_kitchen_order_${order.id}")
            ) {
              Icon(
                imageVector = Icons.Default.Fullscreen,
                contentDescription = "Ampliar comanda",
                tint = palette.accentBlueText,
                modifier = Modifier.size(19.dp)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(palette.borderSubtle)
      )
      Spacer(modifier = Modifier.height(6.dp))

      // Platillos y especificaciones con alto contraste
      Column(verticalArrangement = Arrangement.spacedBy(if (isTvMode && tvCardScale == TvCardScale.COMPACT) 5.dp else 7.dp)) {
        for (item in items) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                color = GrillFireRed,
                shape = CircleShape,
                modifier = Modifier.size(qtyCircleSize)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = "${item.quantity}",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = qtyTextSp
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
              val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
              val flavorUdsLabel = if (item.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) {
                " (${item.requiredFlavorUnits} UDS)"
              } else ""
              Text(
                text = item.dishName.uppercase(Locale.getDefault()) + flavorUdsLabel,
                fontWeight = FontWeight.Black,
                fontSize = dishNameSp,
                lineHeight = dishLineHeightSp,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
              )
            }

            // 0. Desglose de sabores / opciones configurables (alta legibilidad para Cocina y Smart TV)
            if (item.selectedFlavors.any { it.count > 0 }) {
              Spacer(modifier = Modifier.height(4.dp))
              SpecCalloutRow(
                modifier = Modifier.padding(start = specStartPadding),
                accentColor = AmberWarning,
                backgroundColor = palette.bgBannerAmber,
                icon = null,
                text = item.selectedFlavors
                  .filter { it.count > 0 }
                  .joinToString("\n") { "• ${it.count} ${it.name.uppercase(Locale.getDefault())}" },
                textColor = palette.textPrimary,
                fontSizeSp = if (isTvMode) specFontSizeInt + 1 else specFontSizeInt
              )
            }

            // 1. Exclusiones ("SIN CEBOLLA", "SIN SALSA", etc.) con borde izquierdo rojo
            if (item.excludedIngredientNames.isNotEmpty()) {
              Spacer(modifier = Modifier.height(4.dp))
              SpecCalloutRow(
                modifier = Modifier.padding(start = specStartPadding),
                accentColor = if (palette.isLight) Color(0xFFDC2626) else Color(0xFFEF4444),
                backgroundColor = palette.bgBannerRed,
                icon = {
                  Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = palette.accentRedText,
                    modifier = Modifier.size(if (largeMode) 16.dp else 15.dp)
                  )
                },
                text = item.excludedIngredientNames.joinToString(" • ") { "SIN ${it.uppercase(Locale.getDefault())}" },
                textColor = palette.accentRedText,
                fontSizeSp = specFontSizeInt
              )
            }

            // 2. Extras seleccionados ("Extra queso", etc.) con borde izquierdo cyan
            if (item.selectedExtras.isNotEmpty()) {
              Spacer(modifier = Modifier.height(4.dp))
              SpecCalloutRow(
                modifier = Modifier.padding(start = specStartPadding),
                accentColor = if (palette.isLight) Color(0xFF0284C7) else Color(0xFF38BDF8),
                backgroundColor = palette.bgBannerBlue,
                icon = {
                  Icon(
                    imageVector = Icons.Default.AddCircleOutline,
                    contentDescription = null,
                    tint = palette.accentBlueText,
                    modifier = Modifier.size(if (largeMode) 16.dp else 15.dp)
                  )
                },
                text = "EXTRAS: ${item.selectedExtras.joinToString(", ") { "+ ${it.name.uppercase(Locale.getDefault())}" }}",
                textColor = palette.accentBlueText,
                fontSizeSp = specFontSizeInt
              )
            }

            // 3. Notas o término por plato ("Bien cocido", "Término medio", etc.) con borde izquierdo ámbar
            if (item.specialInstructions.isNotBlank()) {
              Spacer(modifier = Modifier.height(4.dp))
              SpecCalloutRow(
                modifier = Modifier.padding(start = specStartPadding),
                accentColor = Color(0xFFF59E0B),
                backgroundColor = palette.bgBannerAmber,
                icon = null,
                text = "👉 NOTA: ${item.specialInstructions}",
                textColor = palette.accentAmberText,
                fontSizeSp = specFontSizeInt
              )
            }
          }
        }
      }

      if (order.notes.isNotBlank()) {
        Spacer(modifier = Modifier.height(7.dp))
        SpecCalloutRow(
          modifier = Modifier.fillMaxWidth(),
          accentColor = AmberWarning,
          backgroundColor = palette.bgCardElevated,
          icon = null,
          text = "Observación general: ${order.notes}",
          textColor = palette.textPrimary,
          fontSizeSp = specFontSizeInt
        )
      }

      Spacer(modifier = Modifier.height(9.dp))

      if (isTvMode) {
        val tvBtnHeight = when (tvCardScale) {
          TvCardScale.COMPACT -> 40.dp
          TvCardScale.NORMAL -> 44.dp
          TvCardScale.LARGE -> 50.dp
        }
        val tvBtnFont = when (tvCardScale) {
          TvCardScale.COMPACT -> 12.sp
          TvCardScale.NORMAL -> 13.sp
          TvCardScale.LARGE -> 15.sp
        }
        // En Modo Smart TV la tarjeta completa captura el control remoto (OK/Enter libera al instante)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false },
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          val actionBg = when (order.status) {
            "EN_COCINA" -> GreenSuccess
            "LISTO" -> Color(0xFF0284C7)
            else -> Color(0xFF334155)
          }
          val actionLabel = when (order.status) {
            "EN_COCINA" -> "✓ LIBERAR (OK)"
            "LISTO" -> "✓ DESPACHADO (OK)"
            else -> "VER DETALLE (OK)"
          }
          Button(
            onClick = {
              when (order.status) {
                "EN_COCINA" -> onUpdateStatus("LISTO")
                "LISTO" -> onUpdateStatus("ENTREGADO")
                else -> onClickCard()
              }
            },
            modifier = Modifier
              .weight(1f)
              .height(tvBtnHeight)
              .focusProperties { canFocus = false }
              .testTag("tv_release_order_button_${order.id}"),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            colors = ButtonDefaults.buttonColors(containerColor = actionBg)
          ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = actionLabel,
              fontWeight = FontWeight.Black,
              fontSize = tvBtnFont,
              color = Color.White,
              maxLines = 1
            )
          }
        }
      } else {
        // Acciones rápidas con respuesta optimista inmediata
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedButton(
            onClick = onPrintKitchenTicket,
            modifier = Modifier
              .height(if (largeMode) 48.dp else 40.dp)
              .testTag("print_kitchen_ticket_${order.id}"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
            border = BorderStroke(1.dp, palette.borderStrong)
          ) {
            Icon(
              Icons.Default.Print,
              contentDescription = "Imprimir comanda",
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(paperWidth.label.take(4), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
          }

          if (onPrintToPc != null) {
            OutlinedButton(
              onClick = onPrintToPc,
              modifier = Modifier
                .height(if (largeMode) 48.dp else 40.dp)
                .testTag("print_kitchen_pc_${order.id}"),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentGreenText),
              border = BorderStroke(1.dp, Color(0xFF16A34A))
            ) {
              Icon(
                Icons.Default.CloudUpload,
                contentDescription = "Imprimir comanda vía PC 15tu2",
                modifier = Modifier.size(15.dp)
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text("PC", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
            }
          }

          when (order.status) {
            "EN_COCINA" -> {
              Button(
                onClick = { onUpdateStatus("LISTO") },
                modifier = Modifier
                  .weight(1f)
                  .height(if (largeMode) 48.dp else 40.dp)
                  .testTag("mark_ready_button_${order.id}"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess)
              ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Marcar Listo",
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = if (largeMode) 14.sp else 12.5.sp,
                  color = Color.White
                )
              }
            }

            "LISTO" -> {
              OutlinedButton(
                onClick = { onUpdateStatus("EN_COCINA") },
                modifier = Modifier
                  .height(if (largeMode) 48.dp else 40.dp)
                  .testTag("reopen_kitchen_button_${order.id}"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentAmberText),
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.7f))
              ) {
                Icon(Icons.Default.Replay, contentDescription = "Reabrir en cocina", modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reabrir", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }

              Button(
                onClick = { onUpdateStatus("ENTREGADO") },
                modifier = Modifier
                  .weight(1f)
                  .height(if (largeMode) 48.dp else 40.dp)
                  .testTag("mark_delivered_button_${order.id}"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
              ) {
                Text(
                  text = "Despachado",
                  fontWeight = FontWeight.Bold,
                  fontSize = if (largeMode) 14.sp else 12.5.sp,
                  color = Color.White
                )
              }
            }

            else -> {
              OutlinedButton(
                onClick = { onUpdateStatus("EN_COCINA") },
                modifier = Modifier
                  .height(if (largeMode) 48.dp else 40.dp)
                  .testTag("reopen_kitchen_button_${order.id}"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentAmberText),
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.7f))
              ) {
                Icon(Icons.Default.Replay, contentDescription = "Reabrir en cocina", modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reabrir", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }

              OutlinedButton(
                onClick = onPrintClientTicket,
                modifier = Modifier
                  .weight(1f)
                  .height(if (largeMode) 48.dp else 40.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                border = BorderStroke(1.dp, palette.borderStrong)
              ) {
                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Factura", fontSize = 11.5.sp, color = palette.textPrimary)
              }
            }
          }

          IconButton(
            onClick = onRequestCancel,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(if (largeMode) 44.dp else 38.dp)
              .background(palette.bgBannerRed, CircleShape)
              .testTag("cancel_kitchen_order_${order.id}")
          ) {
            Icon(
              Icons.Default.Delete,
              contentDescription = "Cancelar pedido",
              tint = palette.accentRedText,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SpecCalloutRow(
  modifier: Modifier = Modifier,
  accentColor: Color,
  backgroundColor: Color,
  icon: (@Composable () -> Unit)?,
  text: String,
  textColor: Color,
  fontSizeSp: Int
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Min)
      .clip(RoundedCornerShape(7.dp))
      .background(backgroundColor)
  ) {
    Box(
      modifier = Modifier
        .width(4.dp)
        .fillMaxHeight()
        .background(accentColor)
    )
    Row(
      modifier = Modifier
        .weight(1f)
        .padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (icon != null) {
        icon()
        Spacer(modifier = Modifier.width(5.dp))
      }
      Text(
        text = text,
        color = textColor,
        fontWeight = FontWeight.Bold,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 3).sp
      )
    }
  }
}
