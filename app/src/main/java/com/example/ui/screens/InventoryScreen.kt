package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.SupplyDoc
import com.example.data.model.UserRole
import com.example.ui.components.HouseConsumptionSection
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.ParrillaViewModel
import com.example.ui.viewmodel.RestockItem
import java.util.Locale

@Composable
fun InventoryScreen(viewModel: ParrillaViewModel) {
  val palette = LocalParrillaColors.current
  val supplies by viewModel.supplies.collectAsState()
  val criticalSupplies by viewModel.criticalSupplies.collectAsState()
  val restockRecommendations by viewModel.restockRecommendations.collectAsState()
  val config by viewModel.config.collectAsState()
  val role = viewModel.currentEffectiveRole
  val canManageInventory = role == UserRole.ADMIN || viewModel.canUserAccessScreen(com.example.ui.viewmodel.AppScreen.INVENTORY)

  val initialTab by viewModel.inventoryInitialTab.collectAsState()
  var selectedTab by remember { mutableIntStateOf(initialTab) }
  LaunchedEffect(initialTab) {
    selectedTab = initialTab
  }
  var supplyToRestock by remember { mutableStateOf<SupplyDoc?>(null) }
  var supplyToEdit by remember { mutableStateOf<SupplyDoc?>(null) }
  var supplyToDelete by remember { mutableStateOf<SupplyDoc?>(null) }
  var showNewSupplyDialog by remember { mutableStateOf(false) }

  val isHeaderCollapsed by viewModel.isHeaderCollapsedByScroll.collectAsState()
  val totalEstimatedBudgetUsd = restockRecommendations.sumOf { it.estimatedCostUsd }
  val totalEstimatedBudgetBs = restockRecommendations.sumOf { it.estimatedCostBs }

  val allListState = rememberLazyListState()
  val restockListState = rememberLazyListState()

  DisposableEffect(Unit) {
    onDispose {
      viewModel.setHeaderCollapsedByScroll(false)
    }
  }

  LaunchedEffect(
    selectedTab,
    allListState.firstVisibleItemIndex,
    allListState.firstVisibleItemScrollOffset,
    restockListState.firstVisibleItemIndex,
    restockListState.firstVisibleItemScrollOffset
  ) {
    val atTop = when (selectedTab) {
      0 -> allListState.firstVisibleItemIndex == 0 && allListState.firstVisibleItemScrollOffset < 20
      1 -> restockListState.firstVisibleItemIndex == 0 && restockListState.firstVisibleItemScrollOffset < 20
      else -> false
    }
    if (atTop && isHeaderCollapsed) {
      viewModel.setHeaderCollapsedByScroll(false)
    }
  }

  val scrollCollapseConnection = remember(selectedTab) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if (dy < -8f) {
          val pastTop = when (selectedTab) {
            0 -> allListState.firstVisibleItemIndex > 0 || allListState.firstVisibleItemScrollOffset > 28
            1 -> restockListState.firstVisibleItemIndex > 0 || restockListState.firstVisibleItemScrollOffset > 28
            else -> true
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

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgBase)
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag("inventory_screen")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .nestedScroll(scrollCollapseConnection)
    ) {
      AnimatedVisibility(
        visible = !isHeaderCollapsed,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
      ) {
        Column {
      // Cabecera
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Inventory, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(26.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Inventario e Insumos",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 19.sp,
            color = palette.textPrimary
          )
        }

        if (canManageInventory) {
          Button(
            onClick = { showNewSupplyDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("add_supply_button")
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Nuevo", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Tarjetas de Resumen
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Surface(
          color = palette.bgSurface,
          border = BorderStroke(1.dp, palette.borderSubtle),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f)
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text("Insumos", color = palette.textMuted, fontSize = 11.sp)
            Text("${supplies.size}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = palette.textPrimary)
          }
        }

        Surface(
          color = if (criticalSupplies.isNotEmpty()) palette.bgBannerRed else palette.bgSurface,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, if (criticalSupplies.isNotEmpty()) GrillCrimson else palette.borderSubtle),
          modifier = Modifier.weight(1f)
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text("Punto Crítico", color = if (criticalSupplies.isNotEmpty()) palette.accentRedText else palette.textMuted, fontSize = 11.sp)
            Text(
              text = "${criticalSupplies.size}",
              fontWeight = FontWeight.Black,
              fontSize = 18.sp,
              color = if (criticalSupplies.isNotEmpty()) palette.accentRedText else palette.textPrimary
            )
          }
        }

        Surface(
          color = palette.bgSurface,
          border = BorderStroke(1.dp, palette.borderSubtle),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f)
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text("Presupuesto Sug.", color = palette.textMuted, fontSize = 10.5.sp)
            Text(
              text = String.format(Locale.US, "$%.1f", totalEstimatedBudgetUsd),
              fontWeight = FontWeight.Black,
              fontSize = 16.sp,
              color = palette.accentAmberText
            )
          }
        }
      }

      // Alerta de Stock Crítico Banner
      if (criticalSupplies.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          color = palette.bgBannerRed,
          border = BorderStroke(1.dp, GrillFireRed),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("critical_stock_banner")
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "¡Alerta de Reabastecimiento Crítico!",
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = palette.textPrimary
              )
              Text(
                text = "${criticalSupplies.size} insumos están en o por debajo de su punto de quiebre.",
                fontSize = 11.sp,
                color = palette.accentRedText
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
        }
      }

      AnimatedVisibility(
        visible = isHeaderCollapsed,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Inventory, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(16.dp))
            Text(
              text = "Inventario (${supplies.size})",
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp
            )
            if (criticalSupplies.isNotEmpty()) {
              Surface(color = palette.bgBannerRed, shape = RoundedCornerShape(8.dp)) {
                Text(
                  text = "${criticalSupplies.size} crít.",
                  color = palette.accentRedText,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canManageInventory) {
              Surface(
                onClick = { showNewSupplyDialog = true },
                color = GrillCrimson,
                shape = RoundedCornerShape(8.dp)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text("Nuevo", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
            Surface(
              onClick = { viewModel.setHeaderCollapsedByScroll(false) },
              color = Color(0xFF0F766E),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, Color(0xFF2DD4BF))
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Visibility, contentDescription = "Mostrar barra superior", tint = Color.White, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Barra", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      // Pestañas
      TabRow(
        selectedTabIndex = selectedTab,
        containerColor = palette.bgSurface,
        contentColor = palette.textPrimary,
        indicator = { tabPositions ->
          TabRowDefaults.SecondaryIndicator(
            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
            color = GrillCrimson
          )
        }
      ) {
        Tab(
          selected = selectedTab == 0,
          onClick = {
            selectedTab = 0
            viewModel.setInventoryInitialTab(0)
          },
          text = {
            Text(
              text = "Todos (${supplies.size})",
              fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
              fontSize = 11.5.sp,
              color = palette.textPrimary
            )
          }
        )
        Tab(
          selected = selectedTab == 1,
          onClick = {
            selectedTab = 1
            viewModel.setInventoryInitialTab(1)
          },
          text = {
            Text(
              text = "Sugerencias (${restockRecommendations.size})",
              fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
              fontSize = 11.5.sp,
              color = if (criticalSupplies.isNotEmpty()) palette.accentRedText else palette.textPrimary
            )
          }
        )
        Tab(
          selected = selectedTab == 2,
          onClick = {
            selectedTab = 2
            viewModel.setInventoryInitialTab(2)
          },
          modifier = Modifier.testTag("tab_house_consumption"),
          text = {
            Text(
              text = "Casa / Personal",
              fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
              fontSize = 11.5.sp,
              color = if (selectedTab == 2) palette.accentAmberText else palette.textPrimary
            )
          }
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Contenido de la pestaña
      if (selectedTab == 0) {
        // Lista Completa de Insumos
        LazyColumn(
          state = allListState,
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(supplies, key = { it.id }) { supply ->
            SupplyItemRow(
              supply = supply,
              exchangeRate = config.exchangeRateUsdToBs,
              canEdit = canManageInventory,
              onQuickAdjust = { delta ->
                viewModel.adjustSupplyStock(supply.id, supply.currentStock + delta)
              },
              onToggleOutOfStock = { nextOut ->
                viewModel.setSupplyOutOfStock(supply.id, nextOut)
              },
              onQuickRestock = { supplyToRestock = supply },
              onEdit = { supplyToEdit = supply },
              onDelete = { supplyToDelete = supply }
            )
          }
        }
      } else if (selectedTab == 2) {
        HouseConsumptionSection(viewModel = viewModel)
      } else {
        // Pestaña de Sugerencias de Reabastecimiento Automático
        if (restockRecommendations.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              text = "¡Excelente! Todos los insumos tienen stock saludable.",
              color = palette.accentGreenText,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp
            )
          }
        } else {
          LazyColumn(
            state = restockListState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            item {
              Surface(
                color = palette.bgCardElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text("Presupuesto Total Estimado:", color = palette.textMuted, fontSize = 12.sp)
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = String.format(Locale.US, "$%.2f USD", totalEstimatedBudgetUsd),
                      fontWeight = FontWeight.Bold,
                      color = palette.textPrimary,
                      fontSize = 14.sp
                    )
                    Text(
                      text = String.format(Locale.US, "%.2f Bs", totalEstimatedBudgetBs),
                      fontWeight = FontWeight.Bold,
                      color = palette.accentAmberText,
                      fontSize = 12.sp
                    )
                  }
                }
              }
            }

            items(restockRecommendations) { item ->
              RestockRecommendationCard(
                item = item,
                onRestockRecommended = {
                  viewModel.restockSupply(item.supply.id, item.toBuyAmount)
                },
                onCustomRestock = { supplyToRestock = item.supply }
              )
            }
          }
        }
      }
    }

    // Diálogo de Reabastecer Stock
    supplyToRestock?.let { sup ->
      RestockDialog(
        supply = sup,
        exchangeRate = config.exchangeRateUsdToBs,
        onDismiss = { supplyToRestock = null },
        onConfirm = { amount ->
          viewModel.restockSupply(sup.id, amount)
          supplyToRestock = null
        }
      )
    }

    // Diálogo de Agregar / Editar Insumo
    if (showNewSupplyDialog || supplyToEdit != null) {
      val editing = supplyToEdit
      EditSupplyDialog(
        initialSupply = editing,
        onDismiss = {
          showNewSupplyDialog = false
          supplyToEdit = null
        },
        onSave = { saved ->
          viewModel.saveSupply(saved)
          showNewSupplyDialog = false
          supplyToEdit = null
        }
      )
    }

    supplyToDelete?.let { target ->
      AlertDialog(
        onDismissRequest = { supplyToDelete = null },
        containerColor = palette.bgSurface,
        title = { Text("Eliminar Insumo", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
          Text(
            "¿Eliminar '${target.name}' del inventario? Los platos que lo referencien dejarán de descontarlo.",
            color = palette.textSecondary,
            fontSize = 13.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.deleteSupply(target.id)
              supplyToDelete = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
          ) {
            Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { supplyToDelete = null }) {
            Text("Cancelar", color = palette.textMuted)
          }
        }
      )
    }
  }
}

@Composable
private fun SupplyItemRow(
  supply: SupplyDoc,
  exchangeRate: Double,
  canEdit: Boolean,
  onQuickAdjust: (Double) -> Unit,
  onToggleOutOfStock: (Boolean) -> Unit,
  onQuickRestock: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val isOutOfStock = supply.outOfStock || supply.currentStock <= 0.0
  val isCritical = isOutOfStock || supply.currentStock <= supply.minStockThreshold
  val progress = if (supply.minStockThreshold > 0) {
    (supply.currentStock / (supply.minStockThreshold * 2.0)).toFloat().coerceIn(0f, 1f)
  } else 1f

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = if (isCritical) 1.5.dp else 1.dp,
        color = if (isCritical) GrillCrimson else palette.borderSubtle,
        shape = RoundedCornerShape(10.dp)
      )
      .testTag("supply_row_${supply.id}"),
    colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = supply.name,
              fontWeight = FontWeight.Bold,
              fontSize = 14.5.sp,
              color = palette.textPrimary
            )
            if (isOutOfStock) {
              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                color = palette.bgBannerRed,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, Color(0xFFEF4444))
              ) {
                Text(
                  text = "SIN EXISTENCIA",
                  color = palette.accentRedText,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Black,
                  modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
              }
            } else if (isCritical) {
              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                color = GrillCrimson,
                shape = RoundedCornerShape(4.dp)
              ) {
                Text(
                  text = "CRÍTICO",
                  color = Color.White,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Black,
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
              }
            }
          }
          Text(
            text = "Mínimo: ${supply.minStockThreshold} ${supply.unit}  •  Costo: $${supply.costUsd}/${supply.unit}",
            fontSize = 11.5.sp,
            color = palette.textMuted
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "${String.format(Locale.US, "%.2f", supply.currentStock)} ${supply.unit}",
              fontWeight = FontWeight.ExtraBold,
              fontSize = 16.sp,
              color = if (isCritical) palette.accentRedText else palette.textPrimary
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          if (canEdit) {
            IconButton(
              onClick = { onQuickAdjust(-1.0) },
              modifier = Modifier
                .size(30.dp)
                .background(palette.bgChip, CircleShape)
                .border(1.dp, palette.borderSubtle, CircleShape)
            ) {
              Icon(Icons.Default.Remove, contentDescription = "Restar 1", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(4.dp))
          }
          IconButton(
            onClick = onQuickRestock,
            modifier = Modifier
              .size(30.dp)
              .background(GrillCrimson, CircleShape)
              .testTag("restock_button_${supply.id}")
          ) {
            Icon(Icons.Default.Add, contentDescription = "Reponer", tint = Color.White, modifier = Modifier.size(16.dp))
          }
          if (canEdit) {
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
              Icon(Icons.Default.Edit, contentDescription = "Editar", tint = palette.accentBlueText, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
              Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
        color = if (isCritical) GrillCrimson else GreenSuccess,
        trackColor = palette.bgChip
      )

      if (canEdit) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          Surface(
            color = if (supply.outOfStock) palette.bgBannerGreen else palette.bgBannerRed,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
              1.dp,
              if (supply.outOfStock) GreenSuccess else GrillFireRed
            ),
            modifier = Modifier
              .clickable { onToggleOutOfStock(!supply.outOfStock) }
              .testTag("toggle_out_of_stock_${supply.id}")
          ) {
            Text(
              text = if (supply.outOfStock) "✓ Marcar Disponible" else "⛔ Marcar Sin Existencia",
              color = if (supply.outOfStock) palette.accentGreenText else palette.accentRedText,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RestockRecommendationCard(
  item: RestockItem,
  onRestockRecommended: () -> Unit,
  onCustomRestock: () -> Unit
) {
  val palette = LocalParrillaColors.current
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, AmberWarning, RoundedCornerShape(10.dp)),
    colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.supply.name,
          fontWeight = FontWeight.Bold,
          fontSize = 14.5.sp,
          color = palette.textPrimary
        )
        Text(
          text = "Actual: ${item.supply.currentStock} ${item.supply.unit}  (Faltan: ${String.format(Locale.US, "%.1f", item.shortageAmount)} ${item.supply.unit})",
          fontSize = 11.5.sp,
          color = palette.accentRedText
        )
        Row(modifier = Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Comprar: +${item.toBuyAmount} ${item.supply.unit}",
            fontWeight = FontWeight.Bold,
            color = palette.accentAmberText,
            fontSize = 12.sp
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = String.format(Locale.US, "• Est: $%.2f (%.2f Bs)", item.estimatedCostUsd, item.estimatedCostBs),
            fontSize = 11.sp,
            color = palette.textMuted
          )
        }
      }

      Column(horizontalAlignment = Alignment.End) {
        Button(
          onClick = onRestockRecommended,
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.height(34.dp)
        ) {
          Text("Comprar", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }
  }
}

@Composable
private fun RestockDialog(
  supply: SupplyDoc,
  exchangeRate: Double,
  onDismiss: () -> Unit,
  onConfirm: (Double) -> Unit
) {
  val palette = LocalParrillaColors.current
  var amountText by remember { mutableStateOf("${supply.recommendedRestock}") }

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
        .testTag("restock_dialog"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Text("Reabastecer Insumo", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = palette.textPrimary)
        Text("${supply.name} (Stock actual: ${supply.currentStock} ${supply.unit})", fontSize = 12.sp, color = palette.textMuted)

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it },
          label = { Text("Cantidad a agregar (${supply.unit})") },
          modifier = Modifier.fillMaxWidth().testTag("restock_amount_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          ),
          singleLine = true
        )

        val addVal = amountText.toDoubleOrNull() ?: 0.0
        val costUsd = addVal * supply.costUsd
        val costBs = costUsd * exchangeRate

        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = String.format(Locale.US, "Costo estimado: $%.2f USD  •  %.2f Bs", costUsd, costBs),
          color = palette.accentAmberText,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onDismiss,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.weight(1f)
          ) {
            Text("Cancelar", color = palette.textPrimary)
          }
          Button(
            onClick = {
              if (addVal > 0) onConfirm(addVal)
            },
            modifier = Modifier.weight(1f).testTag("confirm_restock_button"),
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
          ) {
            Text("Registrar", fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }
  }
}

@Composable
private fun EditSupplyDialog(
  initialSupply: SupplyDoc?,
  onDismiss: () -> Unit,
  onSave: (SupplyDoc) -> Unit
) {
  val palette = LocalParrillaColors.current
  var name by remember { mutableStateOf(initialSupply?.name ?: "") }
  var stockText by remember { mutableStateOf("${initialSupply?.currentStock ?: 10.0}") }
  var thresholdText by remember { mutableStateOf("${initialSupply?.minStockThreshold ?: 5.0}") }
  var unit by remember { mutableStateOf(initialSupply?.unit ?: "kg") }
  var costText by remember { mutableStateOf("${initialSupply?.costUsd ?: 2.0}") }
  var recommendedText by remember { mutableStateOf("${initialSupply?.recommendedRestock ?: 10.0}") }
  var outOfStock by remember { mutableStateOf(initialSupply?.outOfStock ?: false) }

  val units = listOf("kg", "g", "ud", "lt", "porc")

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
        .testTag("edit_supply_dialog"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = if (initialSupply == null) "Nuevo Insumo" else "Editar Insumo",
          fontWeight = FontWeight.Bold,
          fontSize = 17.sp,
          color = palette.textPrimary
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nombre del Insumo") },
          modifier = Modifier.fillMaxWidth(),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          ),
          singleLine = true
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = stockText,
            onValueChange = { stockText = it },
            label = { Text("Stock Actual") },
            modifier = Modifier.weight(1f),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )
          OutlinedTextField(
            value = thresholdText,
            onValueChange = { thresholdText = it },
            label = { Text("Punto Crítico") },
            modifier = Modifier.weight(1f),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = costText,
            onValueChange = { costText = it },
            label = { Text("Costo USD ($)") },
            modifier = Modifier.weight(1f),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )
          OutlinedTextField(
            value = recommendedText,
            onValueChange = { recommendedText = it },
            label = { Text("Compra Sug.") },
            modifier = Modifier.weight(1f),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("Unidad de Medida:", color = palette.textMuted, fontSize = 11.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          units.forEach { u ->
            val isSel = unit == u
            Surface(
              color = if (isSel) GrillCrimson else palette.bgChip,
              border = if (isSel) null else BorderStroke(1.dp, palette.borderSubtle),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.clickable { unit = u }
            ) {
              Text(
                text = u,
                color = if (isSel) Color.White else palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { outOfStock = !outOfStock },
          verticalAlignment = Alignment.CenterVertically
        ) {
          Checkbox(
            checked = outOfStock,
            onCheckedChange = { outOfStock = it },
            colors = CheckboxDefaults.colors(checkedColor = GrillCrimson)
          )
          Text(
            text = "Sin existencia (ocultar platos dependientes del menú)",
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onDismiss,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.weight(1f)
          ) {
            Text("Cancelar", color = palette.textPrimary)
          }
          Button(
            onClick = {
              if (name.isNotBlank()) {
                val parsedStock = (stockText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                val toSave = SupplyDoc(
                  id = initialSupply?.id ?: "",
                  name = name,
                  currentStock = parsedStock,
                  minStockThreshold = thresholdText.toDoubleOrNull() ?: 5.0,
                  unit = unit,
                  costUsd = costText.toDoubleOrNull() ?: 0.0,
                  recommendedRestock = recommendedText.toDoubleOrNull() ?: 10.0,
                  outOfStock = outOfStock
                )
                onSave(toSave)
              }
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
          ) {
            Text("Guardar", fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }
  }
}
