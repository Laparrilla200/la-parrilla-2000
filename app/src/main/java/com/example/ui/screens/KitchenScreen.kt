package com.example.ui.screens

import android.content.Intent
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CartOrderItem
import com.example.data.model.OrderDoc
import com.example.data.model.TvBgMusicTrack
import com.example.data.model.TvCardScale
import com.example.data.notification.KitchenAlertTone
import com.example.data.notification.KitchenNewOrderPlayer
import com.example.data.notification.KitchenTvBgMusicPlayer
import com.example.data.printer.ThermalTicketHelper
import com.example.printer.PaperWidth
import com.example.printer.ThermalPrinterManager
import com.example.ui.components.KitchenOrderCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.ParrillaViewModel
import com.example.util.isAndroidTvDevice
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KitchenScreen(viewModel: ParrillaViewModel) {
  val context = LocalContext.current
  val palette = LocalParrillaColors.current
  val activeKitchenOrders by viewModel.activeKitchenOrders.collectAsState()
  val recentOrders by viewModel.orders.collectAsState()
  val isCleanViewMode by viewModel.isCleanViewMode.collectAsState()
  val isHeaderCollapsed by viewModel.isHeaderCollapsedByScroll.collectAsState()
  val isNetworkOnline by viewModel.isNetworkOnline.collectAsState()
  val syncStatus by viewModel.syncStatus.collectAsState()
  val selectedKitchenTone by viewModel.selectedKitchenTone.collectAsState()
  val tvCardScale by viewModel.tvCardScale.collectAsState()
  val hideKitchenSoundBar by viewModel.hideKitchenSoundBar.collectAsState()
  val tvBgMusicEnabled by viewModel.tvBgMusicEnabled.collectAsState()
  val tvBgMusicTrack by viewModel.tvBgMusicTrack.collectAsState()
  val tvBgMusicVolume by viewModel.tvBgMusicVolume.collectAsState()
  val tvCustomMusicUri by viewModel.tvCustomMusicUri.collectAsState()
  val tvCustomMusicName by viewModel.tvCustomMusicName.collectAsState()

  var showToneMenu by remember { mutableStateOf(false) }
  var showBgMusicMenu by remember { mutableStateOf(false) }

  val customMusicPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      } catch (_: Exception) {
      }
      val displayName = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
          if (c.moveToFirst()) c.getString(0) else null
        }
      } catch (_: Exception) {
        null
      } ?: (uri.lastPathSegment ?: "Audio propio")
      viewModel.setTvCustomMusic(uri.toString(), displayName)
    }
  }

  val isSystemTv = remember(context) { context.isAndroidTvDevice() }
  var filterStatus by remember { mutableStateOf("PENDIENTES") }
  var selectedPaperWidth by remember {
    mutableStateOf(ThermalPrinterManager.getPaperWidth(context))
  }
  var displayMode by remember { mutableStateOf(if (isSystemTv) "TV" else "PHONE") }
  val isTabletMode = displayMode == "KDS"
  val isTvMode = displayMode == "TV"
  val isGridLayout = isTabletMode || isTvMode

  var selectedOrderForDetail by remember { mutableStateOf<OrderDoc?>(null) }
  var orderToCancel by remember { mutableStateOf<OrderDoc?>(null) }
  var lastFocusedIndex by remember { mutableIntStateOf(0) }
  var lastFocusedOrderKey by remember { mutableStateOf<String?>(null) }
  val cardFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }

  val screenEnteredAtMs = remember { System.currentTimeMillis() }
  var isTvSoundEnabled by remember { mutableStateOf(true) }
  var newlyArrivedOrderAlert by remember { mutableStateOf<OrderDoc?>(null) }
  var knownPendingOrderIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  var hasSeenNonEmptyOrSettled by remember { mutableStateOf(false) }

  // Actualiza reloj de tiempos transcurridos cada 30s sin esperar mutaciones en Firestore
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    delay(2_500L)
    hasSeenNonEmptyOrSettled = true
    while (true) {
      delay(27_500L)
      nowMs = System.currentTimeMillis()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      viewModel.setHeaderCollapsedByScroll(false)
      KitchenNewOrderPlayer.stop()
      KitchenTvBgMusicPlayer.stop()
    }
  }

  DisposableEffect(isTvSoundEnabled) {
    if (!isTvSoundEnabled) {
      KitchenNewOrderPlayer.stop()
    }
    onDispose {}
  }

  val pendingCount by remember(activeKitchenOrders) {
    derivedStateOf { activeKitchenOrders.count { it.status == "EN_COCINA" } }
  }
  val readyCount by remember(activeKitchenOrders) {
    derivedStateOf { activeKitchenOrders.count { it.status == "LISTO" } }
  }
  val recentVisibleCount by remember(recentOrders) {
    derivedStateOf { recentOrders.count { it.status != "CANCELADO" } }
  }

  val pendingOrdersList by remember(activeKitchenOrders) {
    derivedStateOf { activeKitchenOrders.filter { it.status == "EN_COCINA" } }
  }

  // Música ambiental en Smart TV SOLO cuando NO hay pedidos pendientes y no hay alerta activa
  LaunchedEffect(
    isTvMode,
    tvBgMusicEnabled,
    tvBgMusicTrack,
    tvCustomMusicUri,
    tvBgMusicVolume,
    pendingCount,
    newlyArrivedOrderAlert
  ) {
    val shouldPlayAmbient = isTvMode &&
      tvBgMusicEnabled &&
      tvBgMusicTrack != TvBgMusicTrack.NONE &&
      pendingCount == 0 &&
      newlyArrivedOrderAlert == null
    if (!shouldPlayAmbient) {
      KitchenTvBgMusicPlayer.stop()
    } else {
      while (KitchenNewOrderPlayer.isPlaying()) {
        delay(500L)
      }
      KitchenTvBgMusicPlayer.start(
        context = context,
        track = tvBgMusicTrack,
        volume = tvBgMusicVolume,
        customUri = tvCustomMusicUri
      )
    }
  }

  // Detectar nuevos pedidos que llegan a cocina y reproducir alerta intensa de 15s (según tono seleccionado)
  LaunchedEffect(pendingOrdersList, isTvMode, isTvSoundEnabled, selectedKitchenTone) {
    val currentIds = pendingOrdersList
      .map { it.id.ifBlank { "${it.orderNumber}_${it.timestamp}" } }
      .toSet()

    if (!hasSeenNonEmptyOrSettled && pendingOrdersList.isEmpty()) {
      return@LaunchedEffect
    }

    val isFirstNonEmptyLoad = !hasSeenNonEmptyOrSettled
    if (isFirstNonEmptyLoad) {
      hasSeenNonEmptyOrSettled = true
    }

    val newOrders = pendingOrdersList.filter { order ->
      val key = order.id.ifBlank { "${order.orderNumber}_${order.timestamp}" }
      val isUnknown = key !in knownPendingOrderIds
      if (!isUnknown) {
        false
      } else if (isFirstNonEmptyLoad) {
        // En carga inicial fría, solo sonar si el pedido acaba de llegar en los últimos 10s
        order.timestamp >= (screenEnteredAtMs - 10_000L)
      } else {
        true
      }
    }
    knownPendingOrderIds = currentIds

    if (newOrders.isNotEmpty()) {
      KitchenTvBgMusicPlayer.stop()
      newlyArrivedOrderAlert = newOrders.first()
      if (isTvSoundEnabled) {
        KitchenNewOrderPlayer.playNewOrderSong(context, isTvMode = isTvMode, tone = selectedKitchenTone)
      }
    }
  }

  LaunchedEffect(newlyArrivedOrderAlert?.id, newlyArrivedOrderAlert?.orderNumber) {
    if (newlyArrivedOrderAlert != null) {
      delay(15_000L)
      newlyArrivedOrderAlert = null
    }
  }

  val filteredOrders by remember(filterStatus, activeKitchenOrders, recentOrders) {
    derivedStateOf {
      when (filterStatus) {
        "PENDIENTES" -> activeKitchenOrders.filter { it.status == "EN_COCINA" }
        "LISTOS" -> activeKitchenOrders.filter { it.status == "LISTO" }
        else -> recentOrders.filter { it.status != "CANCELADO" }
      }
    }
  }

  // En modo Smart TV, si la comanda enfocada desaparece al liberarla, enfocar automáticamente la siguiente
  LaunchedEffect(isTvMode, filteredOrders, selectedOrderForDetail, orderToCancel) {
    if (!isTvMode || filteredOrders.isEmpty() || selectedOrderForDetail != null || orderToCancel != null) {
      return@LaunchedEffect
    }
    val keys = filteredOrders.map { it.id.ifBlank { "${it.orderNumber}_${it.timestamp}" } }
    val stillExists = lastFocusedOrderKey != null && keys.contains(lastFocusedOrderKey)
    if (!stillExists) {
      val nextIdx = lastFocusedIndex.coerceIn(0, keys.lastIndex)
      val nextKey = keys[nextIdx]
      lastFocusedOrderKey = nextKey
      delay(60L)
      try {
        cardFocusRequesters[nextKey]?.requestFocus()
      } catch (_: Exception) {
      }
    }
  }

  val listState = rememberLazyListState()
  val gridState = rememberLazyGridState()

  // Si está en el tope absoluto de la lista, restaurar encabezado suavemente
  LaunchedEffect(
    isGridLayout,
    listState.firstVisibleItemIndex,
    listState.firstVisibleItemScrollOffset,
    gridState.firstVisibleItemIndex,
    gridState.firstVisibleItemScrollOffset
  ) {
    val atTop = if (isGridLayout) {
      gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 20
    } else {
      listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 20
    }
    if (atTop && isHeaderCollapsed && !isTvMode) {
      viewModel.setHeaderCollapsedByScroll(false)
    }
  }

  val scrollCollapseConnection = remember(isGridLayout) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if (dy < -8f) {
          val pastTop = if (isGridLayout) {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 28
          } else {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 28
          }
          if (pastTop) {
            viewModel.setHeaderCollapsedByScroll(true)
          }
        } else if (dy > 12f) {
          viewModel.setHeaderCollapsedByScroll(false)
        }
        return Offset.Zero
      }
    }
  }

  val isLiveOk = isNetworkOnline && syncStatus.lastError == null && !syncStatus.isFromCache

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgBase)
      .nestedScroll(scrollCollapseConnection)
      .padding(horizontal = 10.dp, vertical = 4.dp)
      .testTag("kitchen_screen")
  ) {
    // Cabecera compacta sticky (sin bloques vacíos arriba)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
          imageVector = Icons.Default.Restaurant,
          contentDescription = null,
          tint = GrillFireRed,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = "Comandas de Cocina",
          fontWeight = FontWeight.ExtraBold,
          fontSize = 15.5.sp,
          color = palette.textPrimary
        )
        Surface(
          onClick = { viewModel.reconnectCloud() },
          color = if (isLiveOk) palette.bgBannerGreen else palette.bgBannerAmber,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, if (isLiveOk) Color(0xFF22C55E).copy(alpha = 0.6f) else AmberWarning.copy(alpha = 0.6f))
        ) {
          Text(
            text = if (isLiveOk) "● En vivo" else "● Caché",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isLiveOk) palette.accentGreenText else palette.accentAmberText,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        var phoneFocused by remember { mutableStateOf(false) }
        Surface(
          color = if (displayMode == "PHONE") GrillCrimson else palette.bgChip,
          shape = RoundedCornerShape(7.dp),
          border = BorderStroke(
            width = if (phoneFocused) 2.dp else 1.dp,
            color = if (phoneFocused) AmberWarning else if (displayMode == "PHONE") GrillFireRed else palette.borderStrong
          ),
          modifier = Modifier
            .onFocusChanged { phoneFocused = it.isFocused }
            .clickable { displayMode = "PHONE" }
            .testTag("toggle_kitchen_phone_mode")
        ) {
          Text(
            text = "Tel",
            color = if (displayMode == "PHONE") Color.White else palette.textPrimary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
          )
        }

        var kdsFocused by remember { mutableStateOf(false) }
        Surface(
          color = if (displayMode == "KDS") Color(0xFF0284C7) else palette.bgChip,
          shape = RoundedCornerShape(7.dp),
          border = BorderStroke(
            width = if (kdsFocused) 2.dp else 1.dp,
            color = if (kdsFocused) AmberWarning else if (displayMode == "KDS") Color(0xFF38BDF8) else palette.borderStrong
          ),
          modifier = Modifier
            .onFocusChanged { kdsFocused = it.isFocused }
            .clickable { displayMode = "KDS" }
            .testTag("toggle_kitchen_tablet_mode")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.TabletAndroid, contentDescription = null, tint = if (displayMode == "KDS") Color.White else palette.textPrimary, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("KDS", color = if (displayMode == "KDS") Color.White else palette.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
          }
        }

        var tvFocused by remember { mutableStateOf(false) }
        Surface(
          color = if (isTvMode) Color(0xFFB45309) else palette.bgChip,
          shape = RoundedCornerShape(7.dp),
          border = BorderStroke(
            width = if (tvFocused) 2.dp else 1.dp,
            color = if (tvFocused) Color(0xFFFFD54F) else if (isTvMode) Color(0xFFF59E0B) else palette.borderStrong
          ),
          modifier = Modifier
            .onFocusChanged { tvFocused = it.isFocused }
            .clickable {
              displayMode = if (isTvMode) "KDS" else "TV"
              if (displayMode == "TV") {
                viewModel.setHeaderCollapsedByScroll(true)
              }
            }
            .testTag("toggle_kitchen_tv_mode")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Tv, contentDescription = "Modo Smart TV", tint = if (isTvMode) Color.White else palette.textPrimary, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("TV", color = if (isTvMode) Color.White else palette.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
          }
        }

        Surface(
          color = if (isCleanViewMode || isHeaderCollapsed) Color(0xFF0F766E) else palette.bgChip,
          shape = RoundedCornerShape(7.dp),
          border = BorderStroke(1.dp, if (isCleanViewMode || isHeaderCollapsed) Color(0xFF2DD4BF) else palette.borderStrong),
          modifier = Modifier
            .clickable {
              if (isHeaderCollapsed && !isCleanViewMode) {
                viewModel.setHeaderCollapsedByScroll(false)
              } else {
                viewModel.toggleCleanViewMode()
              }
            }
            .testTag("toggle_kitchen_clean_view")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = if (isHeaderCollapsed || isCleanViewMode) Icons.Default.Visibility else Icons.Default.Fullscreen,
              contentDescription = "Alternar barra superior",
              tint = if (isCleanViewMode || isHeaderCollapsed) Color.White else palette.textPrimary,
              modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = if (isHeaderCollapsed || isCleanViewMode) "Barra" else "Ocultar",
              color = if (isCleanViewMode || isHeaderCollapsed) Color.White else palette.textPrimary,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }

    // Barra compacta de filtros + escala TV 4+ + ocultar sonido + ancho térmico 58mm/80mm
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(top = 4.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        CompactKitchenFilterPill(
          label = "Pendientes ($pendingCount)",
          selected = filterStatus == "PENDIENTES",
          selectedColor = GrillCrimson,
          tag = "filter_pendientes",
          onClick = { filterStatus = "PENDIENTES" }
        )
        CompactKitchenFilterPill(
          label = "Listos ($readyCount)",
          selected = filterStatus == "LISTOS",
          selectedColor = GreenSuccess,
          tag = "filter_listos",
          onClick = { filterStatus = "LISTOS" }
        )
        CompactKitchenFilterPill(
          label = "Todos ($recentVisibleCount)",
          selected = filterStatus == "TODOS",
          selectedColor = Color(0xFF455A64),
          tag = "filter_todos",
          onClick = { filterStatus = "TODOS" }
        )
      }

      if (isTvMode) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          TvCardScale.entries.forEach { scale ->
            val selected = tvCardScale == scale
            Surface(
              color = if (selected) Color(0xFF0284C7) else palette.bgChip,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, if (selected) Color(0xFF38BDF8) else palette.borderStrong),
              modifier = Modifier
                .clickable { viewModel.setTvCardScale(scale) }
                .testTag("tv_scale_${scale.id.lowercase()}")
            ) {
              Text(
                text = scale.shortLabel,
                color = if (selected) Color.White else palette.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }
        }
      }

      // Botón para ocultar/mostrar la barra de sonido y tener mayor visión de los pedidos
      Surface(
        color = if (hideKitchenSoundBar) palette.bgBannerAmber else palette.bgChip,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (hideKitchenSoundBar) AmberWarning else palette.borderStrong),
        modifier = Modifier
          .clickable { viewModel.setHideKitchenSoundBar(!hideKitchenSoundBar) }
          .testTag("toggle_hide_kitchen_sound_bar")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = if (hideKitchenSoundBar) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
            contentDescription = if (hideKitchenSoundBar) "Mostrar barra de sonido" else "Ocultar barra de sonido",
            tint = if (hideKitchenSoundBar) palette.accentAmberText else palette.textSecondary,
            modifier = Modifier.size(13.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (hideKitchenSoundBar) "Mostrar Sonido" else "Ocultar Sonido",
            color = if (hideKitchenSoundBar) palette.accentAmberText else palette.textSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Icon(Icons.Default.Print, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(12.dp))
        PaperWidthToggleChip(
          label = "58m",
          selected = selectedPaperWidth == PaperWidth.WIDTH_58MM,
          tag = "kitchen_toggle_printer_58mm"
        ) {
          selectedPaperWidth = PaperWidth.WIDTH_58MM
          ThermalPrinterManager.savePaperWidth(context, PaperWidth.WIDTH_58MM)
        }
        PaperWidthToggleChip(
          label = "80m",
          selected = selectedPaperWidth == PaperWidth.WIDTH_80MM,
          tag = "kitchen_toggle_printer_80mm"
        ) {
          selectedPaperWidth = PaperWidth.WIDTH_80MM
          ThermalPrinterManager.savePaperWidth(context, PaperWidth.WIDTH_80MM)
        }
      }
    }

    if (!isTvMode && !hideKitchenSoundBar) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          color = if (isTvSoundEnabled) Color(0xFF14532D) else Color(0xFF7F1D1D),
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, if (isTvSoundEnabled) Color(0xFF22C55E) else Color(0xFFEF4444)),
          modifier = Modifier
            .clickable {
              isTvSoundEnabled = !isTvSoundEnabled
              if (!isTvSoundEnabled) KitchenNewOrderPlayer.stop()
            }
            .testTag("toggle_kitchen_sound")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = if (isTvSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
              contentDescription = if (isTvSoundEnabled) "Alerta sonora activada" else "Alerta sonora silenciada",
              tint = Color.White,
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (isTvSoundEnabled) "Sonido 15s ON" else "Silencio",
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Box {
          Surface(
            color = palette.bgChip,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, palette.borderStrong),
            modifier = Modifier
              .clickable { showToneMenu = true }
              .testTag("kitchen_tone_selector")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = "Seleccionar tono de notificación",
                tint = palette.accentBlueText,
                modifier = Modifier.size(14.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Tono: ${selectedKitchenTone.shortLabel} ▾",
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
          DropdownMenu(
            expanded = showToneMenu,
            onDismissRequest = { showToneMenu = false },
            containerColor = palette.bgCard
          ) {
            KitchenAlertTone.entries.forEach { tone ->
              DropdownMenuItem(
                text = {
                  Column {
                    Text(
                      text = if (tone == selectedKitchenTone) "✓ ${tone.label}" else tone.label,
                      color = if (tone == selectedKitchenTone) palette.accentAmberText else palette.textPrimary,
                      fontWeight = if (tone == selectedKitchenTone) FontWeight.Bold else FontWeight.Medium,
                      fontSize = 13.sp
                    )
                    Text(
                      text = tone.description,
                      color = palette.textMuted,
                      fontSize = 10.5.sp
                    )
                  }
                },
                onClick = {
                  viewModel.setKitchenAlertTone(tone)
                  showToneMenu = false
                  if (isTvSoundEnabled) {
                    viewModel.testKitchenAlertTone(isTvMode = false, toneOverride = tone)
                  }
                }
              )
            }
          }
        }

        Surface(
          color = palette.bgChip,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, palette.borderStrong),
          modifier = Modifier
            .clickable {
              viewModel.testKitchenAlertTone(isTvMode = false)
              Toast.makeText(context, "Probando tono ${selectedKitchenTone.shortLabel} (15s)...", Toast.LENGTH_SHORT).show()
            }
            .testTag("test_kitchen_mobile_sound")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.MusicNote,
              contentDescription = "Probar sonido 15s",
              tint = palette.accentAmberText,
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Probar 15s",
              color = palette.textPrimary,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
    }

    if (newlyArrivedOrderAlert != null) {
      val alertOrder = newlyArrivedOrderAlert!!
      Surface(
        color = Color(0xFF7F1D1D),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, Color(0xFFFFD54F)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .testTag("tv_new_order_alert_banner")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = Icons.Default.NotificationsActive,
              contentDescription = "Alerta de nuevo pedido en cocina",
              tint = Color(0xFFFFD54F),
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "¡NUEVO PEDIDO #${String.format(Locale.US, "%03d", alertOrder.orderNumber)} EN COCINA! • ${alertOrder.tableOrDestination.ifBlank { "General" }} (${alertOrder.customerName.ifBlank { "Cliente" }})",
              color = Color.White,
              fontSize = 15.sp,
              fontWeight = FontWeight.Black
            )
          }
          Surface(
            color = Color(0xFF1F2937),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .clickable {
                KitchenNewOrderPlayer.stop()
                newlyArrivedOrderAlert = null
              }
              .padding(start = 8.dp)
          ) {
            Text(
              text = "OK",
              color = Color(0xFFFFD54F),
              fontSize = 12.sp,
              fontWeight = FontWeight.Black,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
          }
        }
      }
    }

    if (filteredOrders.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentAlignment = Alignment.Center
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = GreenSuccess,
            modifier = Modifier.size(48.dp)
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "¡Todo al día en cocina!",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
          )
          Text(
            text = when (filterStatus) {
              "PENDIENTES" -> "No hay comandas pendientes de preparación"
              "LISTOS" -> "No hay pedidos esperando despacho"
              else -> "No hay pedidos recientes registrados"
            },
            fontSize = 12.sp,
            color = palette.textMuted
          )
          if (isTvMode && tvBgMusicEnabled && tvBgMusicTrack != TvBgMusicTrack.NONE && pendingCount == 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = palette.bgBannerGreen,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.5f))
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val trackText = if (tvBgMusicTrack == TvBgMusicTrack.CUSTOM_FILE && tvCustomMusicName.isNotBlank()) {
                  tvCustomMusicName
                } else tvBgMusicTrack.label
                Text(
                  text = "🎵 Música ambiental activa: $trackText",
                  color = palette.accentGreenText,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }
      }
    } else if (isGridLayout) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
      ) {
        val columns = if (isTvMode) {
          when (tvCardScale) {
            TvCardScale.COMPACT -> (maxWidth / 195.dp).toInt().coerceIn(2, 6)
            TvCardScale.NORMAL -> if (maxWidth >= 760.dp) (maxWidth / 225.dp).toInt().coerceIn(4, 6) else (maxWidth / 210.dp).toInt().coerceAtLeast(1)
            TvCardScale.LARGE -> if (maxWidth >= 760.dp) (maxWidth / 340.dp).toInt().coerceIn(2, 3) else 1
          }
        } else {
          (maxWidth / 310.dp).toInt().coerceAtLeast(1)
        }
        val gridSpacing = if (isTvMode) {
          when (tvCardScale) {
            TvCardScale.COMPACT -> 8.dp
            TvCardScale.NORMAL -> 10.dp
            TvCardScale.LARGE -> 14.dp
          }
        } else 10.dp

        LazyVerticalGrid(
          state = gridState,
          columns = GridCells.Fixed(columns),
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(gridSpacing),
          verticalArrangement = Arrangement.spacedBy(gridSpacing)
        ) {
          items(
            count = filteredOrders.size,
            key = { idx ->
              val order = filteredOrders[idx]
              order.id.ifBlank { "${order.orderNumber}_${order.timestamp}" }
            }
          ) { idx ->
            val order = filteredOrders[idx]
            val orderKey = order.id.ifBlank { "${order.orderNumber}_${order.timestamp}" }
            val focusRequester = remember(orderKey) {
              cardFocusRequesters.getOrPut(orderKey) { FocusRequester() }
            }
            val items = remember(order.itemsJson) {
              try {
                viewModel.parseCartItems(order.itemsJson)
              } catch (_: Exception) {
                emptyList()
              }
            }
            KitchenOrderCard(
              order = order,
              items = items,
              paperWidth = selectedPaperWidth,
              nowMs = nowMs,
              isTabletMode = isTabletMode,
              isTvMode = isTvMode,
              tvCardScale = tvCardScale,
              modifier = if (isTvMode) Modifier.focusRequester(focusRequester) else Modifier,
              onFocused = {
                lastFocusedIndex = idx
                lastFocusedOrderKey = orderKey
              },
              onClickCard = { selectedOrderForDetail = order },
              onUpdateStatus = { nextStatus ->
                viewModel.updateOrderStatus(order.id, nextStatus)
                if (isTvMode) {
                  val label = when (nextStatus) {
                    "LISTO" -> "✅ Pedido #${order.orderNumber} LIBERADO (LISTO)"
                    "ENTREGADO" -> "✓ Pedido #${order.orderNumber} DESPACHADO"
                    else -> "Estado #${order.orderNumber} actualizado"
                  }
                  Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
                }
              },
              onPrintKitchenTicket = {
                try {
                  val ticket = ThermalTicketHelper.generateKitchenTicketText(order, items, selectedPaperWidth)
                  ThermalTicketHelper.printTicketViaPrintManager(
                    context = context,
                    title = "Comanda #${order.orderNumber}",
                    ticketText = ticket,
                    paperWidth = selectedPaperWidth
                  )
                  viewModel.showOrderKitchenTicket(order, selectedPaperWidth)
                } catch (e: Exception) {
                  Toast.makeText(context, "Error al imprimir: ${e.message}", Toast.LENGTH_SHORT).show()
                }
              },
              onPrintToPc = {
                viewModel.sendKitchenTicketToPc(order, selectedPaperWidth)
              },
              onPrintClientTicket = {
                try {
                  viewModel.showOrderReceiptTicket(order, selectedPaperWidth)
                } catch (e: Exception) {
                  Toast.makeText(context, "Error al visualizar factura: ${e.message}", Toast.LENGTH_SHORT).show()
                }
              },
              onRequestCancel = { orderToCancel = order }
            )
          }
        }
      }
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentPadding = PaddingValues(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        items(
          items = filteredOrders,
          key = { it.id.ifBlank { "${it.orderNumber}_${it.timestamp}" } }
        ) { order ->
          val items = remember(order.itemsJson) {
            try {
              viewModel.parseCartItems(order.itemsJson)
            } catch (_: Exception) {
              emptyList()
            }
          }
          KitchenOrderCard(
            order = order,
            items = items,
            paperWidth = selectedPaperWidth,
            nowMs = nowMs,
            isTabletMode = false,
            onClickCard = { selectedOrderForDetail = order },
            onUpdateStatus = { nextStatus ->
              viewModel.updateOrderStatus(order.id, nextStatus)
            },
            onPrintKitchenTicket = {
              try {
                val ticket = ThermalTicketHelper.generateKitchenTicketText(order, items, selectedPaperWidth)
                ThermalTicketHelper.printTicketViaPrintManager(
                  context = context,
                  title = "Comanda #${order.orderNumber}",
                  ticketText = ticket,
                  paperWidth = selectedPaperWidth
                )
                viewModel.showOrderKitchenTicket(order, selectedPaperWidth)
              } catch (e: Exception) {
                Toast.makeText(context, "Error al imprimir: ${e.message}", Toast.LENGTH_SHORT).show()
              }
            },
            onPrintToPc = {
              viewModel.sendKitchenTicketToPc(order, selectedPaperWidth)
            },
            onPrintClientTicket = {
              try {
                viewModel.showOrderReceiptTicket(order, selectedPaperWidth)
              } catch (e: Exception) {
                Toast.makeText(context, "Error al visualizar factura: ${e.message}", Toast.LENGTH_SHORT).show()
              }
            },
            onRequestCancel = { orderToCancel = order }
          )
        }
      }
    }

    // Diálogo ampliado para Tablet KDS
    selectedOrderForDetail?.let { order ->
      val detailItems = remember(order.itemsJson) {
        try {
          viewModel.parseCartItems(order.itemsJson)
        } catch (_: Exception) {
          emptyList()
        }
      }
      KitchenTabletDetailDialog(
        order = order,
        items = detailItems,
        paperWidth = selectedPaperWidth,
        nowMs = nowMs,
        onDismiss = { selectedOrderForDetail = null },
        onUpdateStatus = { nextStatus ->
          viewModel.updateOrderStatus(order.id, nextStatus)
          selectedOrderForDetail = null
        },
        onPrintKitchenComanda = {
          try {
            val ticket = ThermalTicketHelper.generateKitchenTicketText(order, detailItems, selectedPaperWidth)
            ThermalTicketHelper.printTicketViaPrintManager(
              context = context,
              title = "Comanda #${order.orderNumber}",
              ticketText = ticket,
              paperWidth = selectedPaperWidth
            )
            viewModel.showOrderKitchenTicket(order, selectedPaperWidth)
          } catch (e: Exception) {
            Toast.makeText(context, "Error al imprimir: ${e.message}", Toast.LENGTH_SHORT).show()
          }
        },
        onPrintToPc = {
          viewModel.sendKitchenTicketToPc(order, selectedPaperWidth)
        },
        onRequestCancel = {
          orderToCancel = order
          selectedOrderForDetail = null
        }
      )
    }

    // Confirmación de cancelación (restaura stock)
    orderToCancel?.let { order ->
      AlertDialog(
        onDismissRequest = { orderToCancel = null },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = GrillFireRed)
            Spacer(modifier = Modifier.width(8.dp))
            Text("¿Cancelar Pedido #${order.orderNumber}?", fontWeight = FontWeight.Bold, color = palette.textPrimary)
          }
        },
        text = {
          Text(
            text = "Al cancelar este pedido, los ingredientes e insumos descontados se devolverán automáticamente al inventario del sistema.",
            color = palette.textSecondary,
            fontSize = 13.5.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.cancelOrder(order.id, restoreStock = true)
              orderToCancel = null
              Toast.makeText(context, "Pedido #${order.orderNumber} cancelado e inventario restaurado", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = GrillFireRed)
          ) {
            Text("Sí, Cancelar Pedido", fontWeight = FontWeight.Bold, color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { orderToCancel = null }) {
            Text("Volver", color = palette.textPrimary)
          }
        },
        containerColor = palette.bgCard
      )
    }
    if (isTvMode && !hideKitchenSoundBar) {
      Surface(
        color = palette.bgCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp)
          .testTag("tv_sound_and_music_bar")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Tv, contentDescription = null, tint = palette.accentAmberText, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "TV 32\": ▲▼◄► Mover • OK Liberar • 15s Alerta",
                color = palette.accentAmberText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }

            var soundFocused by remember { mutableStateOf(false) }
            Surface(
              color = if (isTvSoundEnabled) Color(0xFF14532D) else Color(0xFF7F1D1D),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(
                width = if (soundFocused) 2.dp else 1.dp,
                color = if (soundFocused) Color(0xFFFFD54F) else if (isTvSoundEnabled) Color(0xFF22C55E) else Color(0xFFEF4444)
              ),
              modifier = Modifier
                .onFocusChanged { soundFocused = it.isFocused }
                .clickable {
                  isTvSoundEnabled = !isTvSoundEnabled
                  if (!isTvSoundEnabled) {
                    KitchenNewOrderPlayer.stop()
                  }
                }
                .testTag("toggle_tv_new_order_sound")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (isTvSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                  contentDescription = if (isTvSoundEnabled) "Sonido Smart TV activado" else "Sonido Smart TV silenciado",
                  tint = Color.White,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (isTvSoundEnabled) "Audio ON" else "Silencio",
                  color = Color.White,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold
                )
              }
            }

            var toneTvFocused by remember { mutableStateOf(false) }
            Box {
              Surface(
                color = palette.bgChip,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                  width = if (toneTvFocused) 2.dp else 1.dp,
                  color = if (toneTvFocused) Color(0xFFFFD54F) else Color(0xFF38BDF8)
                ),
                modifier = Modifier
                  .onFocusChanged { toneTvFocused = it.isFocused }
                  .clickable { showToneMenu = true }
                  .testTag("tv_kitchen_tone_selector")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = "Cambiar tono en Smart TV",
                    tint = palette.accentBlueText,
                    modifier = Modifier.size(14.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Tono: ${selectedKitchenTone.shortLabel} ▾",
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                  )
                }
              }
              DropdownMenu(
                expanded = showToneMenu,
                onDismissRequest = { showToneMenu = false },
                containerColor = palette.bgCard
              ) {
                KitchenAlertTone.entries.forEach { tone ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = if (tone == selectedKitchenTone) "✓ ${tone.label}" else tone.label,
                        color = if (tone == selectedKitchenTone) palette.accentAmberText else palette.textPrimary,
                        fontWeight = if (tone == selectedKitchenTone) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                      )
                    },
                    onClick = {
                      viewModel.setKitchenAlertTone(tone)
                      showToneMenu = false
                      if (isTvSoundEnabled) {
                        viewModel.testKitchenAlertTone(isTvMode = true, toneOverride = tone)
                      }
                    }
                  )
                }
              }
            }

            var testFocused by remember { mutableStateOf(false) }
            Surface(
              color = palette.bgChip,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(
                width = if (testFocused) 2.dp else 1.dp,
                color = if (testFocused) Color(0xFFFFD54F) else palette.borderStrong
              ),
              modifier = Modifier
                .onFocusChanged { testFocused = it.isFocused }
                .clickable {
                  KitchenTvBgMusicPlayer.stop()
                  viewModel.testKitchenAlertTone(isTvMode = true)
                  Toast.makeText(context, "Probando tono ${selectedKitchenTone.shortLabel} (15s)...", Toast.LENGTH_SHORT).show()
                }
                .testTag("test_tv_new_order_sound")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.MusicNote,
                  contentDescription = "Probar alerta sonora de nuevo pedido",
                  tint = palette.accentAmberText,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Probar 15s",
                  color = palette.textPrimary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold
                )
              }
            }

            // Música de fondo ambiental cuando NO hay pedidos pendientes
            Surface(
              color = if (tvBgMusicEnabled) Color(0xFF0F766E) else palette.bgChip,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, if (tvBgMusicEnabled) Color(0xFF2DD4BF) else palette.borderStrong),
              modifier = Modifier
                .clickable { viewModel.setTvBgMusicEnabled(!tvBgMusicEnabled) }
                .testTag("toggle_tv_bg_music")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (tvBgMusicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                  contentDescription = "Música ambiental cuando no haya pedidos",
                  tint = if (tvBgMusicEnabled) Color.White else palette.textSecondary,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (tvBgMusicEnabled) "Música Fondo ON" else "Música Fondo OFF",
                  color = if (tvBgMusicEnabled) Color.White else palette.textSecondary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold
                )
              }
            }

            Box {
              Surface(
                color = palette.bgChip,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.borderStrong),
                modifier = Modifier
                  .clickable { showBgMusicMenu = true }
                  .testTag("tv_bg_music_track_selector")
              ) {
                val trackLabel = if (tvBgMusicTrack == TvBgMusicTrack.CUSTOM_FILE && tvCustomMusicName.isNotBlank()) {
                  tvCustomMusicName.take(16)
                } else tvBgMusicTrack.label
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "Pista: $trackLabel ▾",
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                }
              }
              DropdownMenu(
                expanded = showBgMusicMenu,
                onDismissRequest = { showBgMusicMenu = false },
                containerColor = palette.bgCard
              ) {
                TvBgMusicTrack.entries.forEach { track ->
                  DropdownMenuItem(
                    text = {
                      Column {
                        Text(
                          text = if (track == tvBgMusicTrack) "✓ ${track.label}" else track.label,
                          color = if (track == tvBgMusicTrack) palette.accentAmberText else palette.textPrimary,
                          fontWeight = if (track == tvBgMusicTrack) FontWeight.Bold else FontWeight.Medium,
                          fontSize = 13.sp
                        )
                        Text(
                          text = track.description,
                          color = palette.textMuted,
                          fontSize = 10.5.sp
                        )
                      }
                    },
                    onClick = {
                      viewModel.setTvBgMusicTrack(track)
                      showBgMusicMenu = false
                      if (track == TvBgMusicTrack.CUSTOM_FILE && tvCustomMusicUri.isBlank()) {
                        customMusicPicker.launch(arrayOf("audio/*"))
                      }
                    }
                  )
                }
              }
            }

            Surface(
              color = palette.bgChip,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, palette.borderStrong),
              modifier = Modifier
                .clickable { customMusicPicker.launch(arrayOf("audio/*")) }
                .testTag("pick_tv_custom_music_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.AudioFile, contentDescription = "Elegir archivo de audio propio", tint = palette.accentAmberText, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Elegir Audio", color = palette.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
              }
            }

            if (tvBgMusicEnabled) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.width(120.dp)
              ) {
                Text("Vol", color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Slider(
                  value = tvBgMusicVolume,
                  onValueChange = { viewModel.setTvBgMusicVolume(it) },
                  valueRange = 0.05f..1.0f,
                  colors = SliderDefaults.colors(
                    thumbColor = AmberWarning,
                    activeTrackColor = AmberWarning
                  ),
                  modifier = Modifier.height(24.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompactKitchenFilterPill(
  label: String,
  selected: Boolean,
  selectedColor: Color,
  tag: String,
  onClick: () -> Unit
) {
  val palette = LocalParrillaColors.current
  var isFocused by remember { mutableStateOf(false) }
  Surface(
    color = if (selected) selectedColor else palette.bgChip,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(
      width = if (isFocused) 2.dp else 1.dp,
      color = if (isFocused) AmberWarning else if (selected) selectedColor else palette.borderStrong
    ),
    modifier = Modifier
      .onFocusChanged { isFocused = it.isFocused }
      .clickable(onClick = onClick)
      .testTag(tag)
  ) {
    Text(
      text = label,
      color = if (selected) Color.White else palette.textSecondary,
      fontSize = 11.sp,
      fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
    )
  }
}

@Composable
private fun PaperWidthToggleChip(
  label: String,
  selected: Boolean,
  tag: String,
  onClick: () -> Unit
) {
  val palette = LocalParrillaColors.current
  Surface(
    color = if (selected) GrillCrimson else palette.bgChip,
    shape = RoundedCornerShape(7.dp),
    border = BorderStroke(1.dp, if (selected) GrillFireRed else palette.borderStrong),
    modifier = Modifier
      .clickable(onClick = onClick)
      .testTag(tag)
  ) {
    Text(
      text = label,
      fontSize = 10.sp,
      color = if (selected) Color.White else palette.textPrimary,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
    )
  }
}

@Composable
private fun KitchenTabletDetailDialog(
  order: OrderDoc,
  items: List<CartOrderItem>,
  paperWidth: PaperWidth,
  nowMs: Long,
  onDismiss: () -> Unit,
  onUpdateStatus: (String) -> Unit,
  onPrintKitchenComanda: () -> Unit,
  onPrintToPc: (() -> Unit)? = null,
  onRequestCancel: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val checkedItems = remember(order.id) { mutableStateListOf<Int>() }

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

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.92f),
      shape = RoundedCornerShape(20.dp),
      color = palette.bgCard,
      border = BorderStroke(2.dp, GrillFireRed)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(18.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(color = GrillCrimson, shape = RoundedCornerShape(10.dp)) {
              Text(
                text = "COMANDA #${String.format(Locale.US, "%03d", order.orderNumber)}",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = order.tableOrDestination.ifBlank { "Mesa" },
                color = palette.accentAmberText,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp
              )
              val phoneSuffix = if (order.customerPhone.isNotBlank()) " · Tel: ${order.customerPhone}" else ""
              Text(
                text = "${order.customerName.ifBlank { "General" }}$phoneSuffix",
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
              color = if (order.isPaid) palette.bgBannerGreen else palette.bgBannerAmber,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(
                1.dp,
                if (order.isPaid) Color(0xFF22C55E) else Color(0xFFF59E0B)
              )
            ) {
              Text(
                text = if (order.isPaid) {
                  "✅ PAGADA • ${order.paymentMethod.ifBlank { "COBRADA" }.replace("_", " ")}"
                } else {
                  "⏳ POR COBRAR"
                },
                color = if (order.isPaid) palette.accentGreenText else palette.accentAmberText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
            Surface(color = palette.bgChip, shape = RoundedCornerShape(10.dp)) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = palette.accentAmberText, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = "$orderTime (${elapsedMinutes}m)",
                  color = palette.textPrimary,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .size(44.dp)
                .background(palette.bgChip, CircleShape)
            ) {
              Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(items.size) { index ->
            val item = items[index]
            val isChecked = checkedItems.contains(index)

            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (isChecked) checkedItems.remove(index) else checkedItems.add(index)
                },
              color = if (isChecked) palette.bgBannerGreen else palette.bgCardElevated,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(
                width = if (isChecked) 2.dp else 1.dp,
                color = if (isChecked) GreenSuccess else palette.borderSubtle
              )
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Checkbox(
                  checked = isChecked,
                  onCheckedChange = {
                    if (isChecked) checkedItems.remove(index) else checkedItems.add(index)
                  },
                  colors = CheckboxDefaults.colors(
                    checkedColor = GreenSuccess,
                    uncheckedColor = palette.textMuted
                  ),
                  modifier = Modifier.size(30.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                  color = if (isChecked) GreenSuccess else GrillFireRed,
                  shape = CircleShape,
                  modifier = Modifier.size(40.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = "${item.quantity}",
                      color = Color.White,
                      fontWeight = FontWeight.Black,
                      fontSize = 20.sp
                    )
                  }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                  val activeFlavors = item.selectedFlavors.filter { it.count > 0 }
                  val flavorUdsLabel = if (item.requiredFlavorUnits > 0 && activeFlavors.isNotEmpty()) {
                    " (${item.requiredFlavorUnits} UDS)"
                  } else ""
                  Text(
                    text = item.dishName.uppercase(Locale.getDefault()) + flavorUdsLabel,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isChecked) palette.accentGreenText else palette.textPrimary
                  )

                  if (activeFlavors.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                      color = palette.bgBannerAmber,
                      shape = RoundedCornerShape(8.dp),
                      border = BorderStroke(1.5.dp, AmberWarning)
                    ) {
                      Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        activeFlavors.forEach { fl ->
                          Text(
                            text = "• ${fl.count} ${fl.name.uppercase(Locale.getDefault())}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                          )
                        }
                      }
                    }
                  }

                  if (item.excludedIngredientNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                      color = palette.bgBannerRed,
                      shape = RoundedCornerShape(8.dp),
                      border = BorderStroke(1.dp, Color(0xFFEF4444))
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = palette.accentRedText, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = item.excludedIngredientNames.joinToString(" • ") { "SIN ${it.uppercase(Locale.getDefault())}" },
                          fontSize = 15.sp,
                          fontWeight = FontWeight.Black,
                          color = palette.accentRedText
                        )
                      }
                    }
                  }

                  if (item.selectedExtras.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Surface(
                      color = palette.bgBannerBlue,
                      shape = RoundedCornerShape(8.dp),
                      border = BorderStroke(1.dp, Color(0xFF38BDF8))
                    ) {
                      Text(
                        text = "EXTRAS: ${item.selectedExtras.joinToString(", ") { "+ ${it.name.uppercase(Locale.getDefault())}" }}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accentBlueText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                      )
                    }
                  }

                  if (item.specialInstructions.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                      text = "👉 NOTA: ${item.specialInstructions}",
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Bold,
                      color = palette.accentAmberText
                    )
                  }
                }
              }
            }
          }
        }

        if (order.notes.isNotBlank()) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            color = palette.bgBannerAmber,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Observación general: ${order.notes}",
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.accentAmberText,
              modifier = Modifier.padding(12.dp)
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Button(
            onClick = onPrintKitchenComanda,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E3440)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(52.dp)
          ) {
            Icon(Icons.Default.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Imprimir (${paperWidth.label.take(4)})", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }

          if (onPrintToPc != null) {
            Button(
              onClick = onPrintToPc,
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .height(52.dp)
                .testTag("kitchen_detail_print_pc")
            ) {
              Icon(Icons.Default.CloudUpload, contentDescription = "Imprimir vía PC 15tu2", tint = Color.White, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("PC 15T2U", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
          }

          OutlinedButton(
            onClick = onRequestCancel,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF6B6B)),
            border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(52.dp)
          ) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Cancelar", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
          }

          if (order.status == "EN_COCINA") {
            Button(
              onClick = { onUpdateStatus("LISTO") },
              colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(52.dp)
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Marcar Listo", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color.White)
            }
          } else {
            Button(
              onClick = { onUpdateStatus("EN_COCINA") },
              colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(52.dp)
            ) {
              Icon(Icons.Default.Replay, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Reabrir en Cocina", fontSize = 14.5.sp, fontWeight = FontWeight.Black, color = Color.Black)
            }
          }
        }
      }
    }
  }
}
