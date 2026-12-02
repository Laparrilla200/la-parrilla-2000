package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.model.SelectedFlavorOption
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.InternalConsumptionDoc
import com.example.data.model.InternalConsumptionItem
import com.example.data.model.MenuItemDoc
import com.example.data.model.SupplyDoc
import com.example.ui.theme.AmberWarning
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
fun HouseConsumptionSection(viewModel: ParrillaViewModel) {
  val consumptions by viewModel.internalConsumptions.collectAsState()
  val menuItems by viewModel.menuItems.collectAsState()
  val supplies by viewModel.supplies.collectAsState()
  val systemUsers by viewModel.systemUsers.collectAsState()
  val config by viewModel.config.collectAsState()

  var periodFilter by remember { mutableStateOf("MES") } // HOY, SEMANA, MES, TODO
  var groupFilter by remember { mutableStateOf("TODOS") } // TODOS, JEFES, FAMILIARES, TRABAJADORES
  var historySearch by remember { mutableStateOf("") }

  // Formulario de nuevo descuento interno
  var showFormExpanded by remember { mutableStateOf(true) }
  var consumerGroup by remember { mutableStateOf("JEFES") }
  var consumerName by remember { mutableStateOf("") }
  var pickerMode by remember { mutableStateOf("MENU") } // MENU | SUPPLY
  var catalogSearch by remember { mutableStateOf("") }
  val draftItems = remember { mutableStateListOf<InternalConsumptionItem>() }
  var manualTotalUsdText by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  var dishToCustomize by remember { mutableStateOf<MenuItemDoc?>(null) }
  var supplyToAdd by remember { mutableStateOf<SupplyDoc?>(null) }
  var entryToDelete by remember { mutableStateOf<InternalConsumptionDoc?>(null) }
  var entryToPay by remember { mutableStateOf<InternalConsumptionDoc?>(null) }

  val palette = LocalParrillaColors.current
  val rate = config.exchangeRateUsdToBs

  val periodStartMs = remember(periodFilter) {
    val cal = Calendar.getInstance()
    when (periodFilter) {
      "HOY" -> {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
      }
      "SEMANA" -> {
        cal.add(Calendar.DAY_OF_YEAR, -7)
        cal.timeInMillis
      }
      "MES" -> {
        cal.add(Calendar.DAY_OF_YEAR, -30)
        cal.timeInMillis
      }
      else -> 0L
    }
  }

  val periodEntries = remember(consumptions, periodStartMs) {
    consumptions.filter { it.timestamp >= periodStartMs }
  }

  val jefesTotalUsd = remember(periodEntries) {
    periodEntries.filter { it.consumerGroup == "JEFES" }.sumOf { it.totalValueUsd }
  }
  val familiaresTotalUsd = remember(periodEntries) {
    periodEntries.filter { it.consumerGroup == "FAMILIARES" }.sumOf { it.totalValueUsd }
  }
  val trabajadoresTotalUsd = remember(periodEntries) {
    periodEntries.filter { it.consumerGroup == "TRABAJADORES" }.sumOf { it.totalValueUsd }
  }
  val houseTotalUsd = jefesTotalUsd + familiaresTotalUsd + trabajadoresTotalUsd

  val filteredHistory = remember(periodEntries, groupFilter, historySearch) {
    val q = historySearch.trim().lowercase()
    periodEntries.filter { entry ->
      val groupOk = groupFilter == "TODOS" || entry.consumerGroup == groupFilter
      val searchOk = q.isEmpty() ||
        entry.consumerName.lowercase().contains(q) ||
        entry.itemsSummary.lowercase().contains(q) ||
        entry.notes.lowercase().contains(q)
      groupOk && searchOk
    }
  }

  val draftCalculatedUsd = draftItems.sumOf { it.totalValueUsd }
  val finalDraftUsd = manualTotalUsdText.replace(',', '.').toDoubleOrNull() ?: draftCalculatedUsd

  val filteredMenu = remember(menuItems, catalogSearch) {
    val q = catalogSearch.trim().lowercase()
    menuItems.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.category.lowercase().contains(q) }
  }
  val filteredSupplies = remember(supplies, catalogSearch) {
    val q = catalogSearch.trim().lowercase()
    supplies.filter { q.isEmpty() || it.name.lowercase().contains(q) }
  }

  // Resumen por Empleado / Persona (Descuento y Saldo Pendiente)
  val personSummaries = remember(periodEntries) {
    periodEntries
      .groupBy { it.consumerName.trim().ifBlank { "Sin Nombre" }.lowercase() }
      .values
      .map { groupEntries ->
        val displayName = groupEntries.firstOrNull()?.consumerName?.trim()?.ifBlank { "Sin Nombre" } ?: "Sin Nombre"
        val totalUsd = groupEntries.sumOf { it.totalValueUsd }
        val paidUsd = groupEntries.sumOf { it.paidUsd.coerceAtMost(it.totalValueUsd) }
        val remainingUsd = groupEntries.sumOf { it.remainingUsd }
        val pendingCount = groupEntries.count { !it.isFullySettled }
        PersonConsumptionSummary(
          normKey = displayName.lowercase().replace(" ", "_"),
          displayName = displayName,
          consumerGroup = groupEntries.firstOrNull()?.consumerGroup ?: "TRABAJADORES",
          entries = groupEntries,
          totalUsd = totalUsd,
          paidUsd = paidUsd,
          remainingUsd = remainingUsd,
          pendingCount = pendingCount
        )
      }
      .sortedWith(compareByDescending<PersonConsumptionSummary> { it.remainingUsd }.thenByDescending { it.totalUsd })
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("house_consumption_section"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // Banner explicativo: Control Aparte (No suma a ventas)
    item {
      Surface(
        color = palette.bgBannerAmber,
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Default.Home, contentDescription = null, tint = palette.accentAmberText, modifier = Modifier.size(22.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Control Aparte: Consumo Casa, Jefes & Personal",
              color = palette.textPrimary,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 13.5.sp
            )
            Text(
              text = "Descuenta platos o insumos del inventario directamente. NO suma a ventas ni altera cierres de caja.",
              color = palette.textSecondary,
              fontSize = 11.sp
            )
          }
        }
      }
    }

    // Selector de Período
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        listOf("HOY" to "Hoy", "SEMANA" to "7 Días", "MES" to "30 Días", "TODO" to "Todo").forEach { (key, label) ->
          FilterChip(
            selected = periodFilter == key,
            onClick = { periodFilter = key },
            label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = GrillCrimson,
              selectedLabelColor = Color.White,
              containerColor = palette.bgSurface,
              labelColor = palette.textSecondary
            )
          )
        }
      }
    }

    // 4 Tarjetas KPI (2 filas de 2)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          KpiMiniCard("👔 Jefes", jefesTotalUsd, rate, palette.accentBlueText, Modifier.weight(1f))
          KpiMiniCard("🏡 Familiares", familiaresTotalUsd, rate, if (palette.isLight) Color(0xFF7E22CE) else Color(0xFFCE93D8), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          KpiMiniCard("👷 Trabajadores", trabajadoresTotalUsd, rate, palette.accentAmberText, Modifier.weight(1f))
          KpiMiniCard("💸 Total Casa", houseTotalUsd, rate, palette.accentRedText, Modifier.weight(1f))
        }
      }
    }

    // Tarjeta Formulario para Descontar Consumo Interno
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, GrillCrimson.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showFormExpanded = !showFormExpanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "➖ Registrar Descuento Interno",
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 14.5.sp
            )
            Text(
              text = if (showFormExpanded) "Ocultar" else "Abrir",
              color = palette.accentAmberText,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }

          if (showFormExpanded) {
            Spacer(modifier = Modifier.height(10.dp))

            // Grupo
            Text("¿Quién consume / utiliza?", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("JEFES" to "Jefes", "FAMILIARES" to "Familiares", "TRABAJADORES" to "Trabajadores").forEach { (grp, lbl) ->
                val selected = consumerGroup == grp
                Surface(
                  color = if (selected) GrillCrimson else palette.bgChip,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .clickable { consumerGroup = grp }
                    .testTag("group_btn_$grp")
                ) {
                  Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(lbl, color = if (selected) Color.White else palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Chips rápidos de nombres + usuarios del sistema
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              val presets = listOf("Jefe / Dueño", "Familiar", "Personal Cocina", "Mesero") +
                systemUsers.take(5).map { it.displayName.ifBlank { it.username } }
              presets.distinct().forEach { nameOpt ->
                FilterChip(
                  selected = consumerName.equals(nameOpt, ignoreCase = true),
                  onClick = { consumerName = nameOpt },
                  label = { Text(nameOpt, fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = if (palette.isLight) Color(0xFF1E3A8A) else Color(0xFF2E3B4E),
                    selectedLabelColor = Color.White,
                    containerColor = palette.bgCardElevated,
                    labelColor = palette.textSecondary
                  )
                )
              }
            }

            OutlinedTextField(
              value = consumerName,
              onValueChange = { consumerName = it },
              label = { Text("Nombre de la persona (Jefe / Familiar / Trabajador)") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("house_consumer_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Selector Origen: Platos del Menú vs Insumos Directos
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { pickerMode = "MENU" },
                modifier = Modifier.weight(1f).testTag("btn_mode_menu"),
                colors = ButtonDefaults.buttonColors(
                  containerColor = if (pickerMode == "MENU") GrillCrimson else palette.bgChip
                ),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(
                  Icons.Default.RestaurantMenu,
                  contentDescription = null,
                  tint = if (pickerMode == "MENU") Color.White else palette.textPrimary,
                  modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  "Platos Menú",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (pickerMode == "MENU") Color.White else palette.textPrimary
                )
              }
              Button(
                onClick = { pickerMode = "SUPPLY" },
                modifier = Modifier.weight(1f).testTag("btn_mode_supply"),
                colors = ButtonDefaults.buttonColors(
                  containerColor = if (pickerMode == "SUPPLY") AmberWarning else palette.bgChip
                ),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(
                  Icons.Default.Inventory2,
                  contentDescription = null,
                  tint = if (pickerMode == "SUPPLY") Color.Black else palette.textPrimary,
                  modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  "Insumos Directos",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (pickerMode == "SUPPLY") Color.Black else palette.textPrimary
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
              value = catalogSearch,
              onValueChange = { catalogSearch = it },
              label = { Text(if (pickerMode == "MENU") "Buscar plato del menú..." else "Buscar insumo en inventario...") },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) },
              trailingIcon = {
                if (catalogSearch.isNotEmpty()) {
                  IconButton(onClick = { catalogSearch = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda", tint = palette.textMuted)
                  }
                }
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("house_catalog_search_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Lista rápida seleccionable
            if (pickerMode == "MENU") {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredMenu.take(12).forEach { dish ->
                  Surface(
                    color = palette.bgCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(dish.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                          text = String.format(Locale.US, "%s • Ref $%.2f", dish.category, dish.priceUsd),
                          color = palette.textMuted,
                          fontSize = 11.sp
                        )
                      }
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                          onClick = { dishToCustomize = dish },
                          border = BorderStroke(1.dp, palette.accentAmberText),
                          shape = RoundedCornerShape(8.dp)
                        ) {
                          Text("Quitar/Extras", color = palette.accentAmberText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                          onClick = {
                            if (dish.isConfigurableOptions) {
                              dishToCustomize = dish
                            } else {
                              draftItems.add(
                                InternalConsumptionItem(
                                  kind = "MENU",
                                  id = dish.id,
                                  name = dish.name,
                                  quantity = 1.0,
                                  unit = "ud",
                                  unitValueUsd = dish.priceUsd,
                                  totalValueUsd = dish.priceUsd
                                )
                              )
                            }
                          },
                          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
                          shape = RoundedCornerShape(8.dp)
                        ) {
                          Icon(Icons.Default.Add, contentDescription = "Agregar plato", modifier = Modifier.size(16.dp), tint = Color.White)
                        }
                      }
                    }
                  }
                }
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredSupplies.take(14).forEach { sup ->
                  Surface(
                    color = palette.bgCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, palette.borderSubtle),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable { supplyToAdd = sup }
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(sup.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                          text = String.format(
                            Locale.US,
                            "Stock: %.2f %s • Costo $%.2f/%s",
                            sup.currentStock,
                            sup.unit,
                            sup.costUsd,
                            sup.unit
                          ),
                          color = palette.textMuted,
                          fontSize = 11.sp
                        )
                      }
                      Button(
                        onClick = { supplyToAdd = sup },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        shape = RoundedCornerShape(8.dp)
                      ) {
                        Text("+ Descontar", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }
            }

            // Canasta de Ítems a descontar
            if (draftItems.isNotEmpty()) {
              Spacer(modifier = Modifier.height(12.dp))
              Surface(
                color = palette.bgBannerGreen,
                border = BorderStroke(1.dp, GreenSuccess.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "Por Descontar del Inventario (${draftItems.size}):",
                    color = palette.accentGreenText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                  )
                  draftItems.forEachIndexed { idx, item ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        val qtyStr = String.format(Locale.US, "%.2f", item.quantity).trimEnd('0').trimEnd('.')
                        val unitStr = if (item.kind == "SUPPLY") item.unit else "x"
                        Text(
                          text = "$qtyStr$unitStr ${item.name}",
                          color = palette.textPrimary,
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 12.5.sp
                        )
                        if (item.selectedFlavors.any { it.count > 0 }) {
                          Text(
                            text = item.selectedFlavors.filter { it.count > 0 }.joinToString(" • ") { "${it.count} ${it.name}" },
                            color = palette.accentAmberText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                          )
                        }
                        if (item.excludedIngredientNames.isNotEmpty()) {
                          Text(
                            text = "Sin: ${item.excludedIngredientNames.joinToString(", ")}",
                            color = palette.accentRedText,
                            fontSize = 10.5.sp
                          )
                        }
                      }
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = String.format(Locale.US, "$%.2f", item.totalValueUsd),
                          color = palette.accentAmberText,
                          fontWeight = FontWeight.Bold,
                          fontSize = 12.sp
                        )
                        IconButton(
                          onClick = { draftItems.removeAt(idx) },
                          modifier = Modifier.size(32.dp)
                        ) {
                          Icon(Icons.Default.Close, contentDescription = "Quitar", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
                        }
                      }
                    }
                  }

                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = manualTotalUsdText,
                      onValueChange = { manualTotalUsdText = it },
                      label = { Text(String.format(Locale.US, "Valor $ (auto $%.2f)", draftCalculatedUsd)) },
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                      colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberWarning,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.bgInput,
                        unfocusedContainerColor = palette.bgInput
                      )
                    )
                    OutlinedTextField(
                      value = notes,
                      onValueChange = { notes = it },
                      label = { Text("Nota / Motivo") },
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                      colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GrillCrimson,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.bgInput,
                        unfocusedContainerColor = palette.bgInput
                      )
                    )
                  }

                  Button(
                    onClick = {
                      viewModel.recordInternalConsumption(
                        consumerGroup = consumerGroup,
                        consumerName = consumerName,
                        items = draftItems.toList(),
                        totalValueUsd = finalDraftUsd,
                        notes = notes
                      )
                      draftItems.clear()
                      manualTotalUsdText = ""
                      notes = ""
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("confirm_house_consumption_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
                    shape = RoundedCornerShape(10.dp)
                  ) {
                    Text(
                      text = String.format(Locale.US, "DESCONTAR INVENTARIO ($%.2f / %.0f Bs)", finalDraftUsd, finalDraftUsd * rate),
                      fontWeight = FontWeight.ExtraBold,
                      color = Color.White,
                      fontSize = 12.5.sp
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    if (personSummaries.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .testTag("employee_consumption_summary_card"),
          colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Resumen por Empleado / Persona",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
              )
              val totalPendingAll = personSummaries.sumOf { it.remainingUsd }
              Text(
                text = String.format(Locale.US, "Falta total: $%.2f", totalPendingAll),
                color = if (totalPendingAll > 0.01) palette.accentAmberText else palette.accentGreenText,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp
              )
            }

            personSummaries.forEach { summary ->
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                  0.8.dp,
                  if (summary.remainingUsd > 0.009) AmberWarning.copy(alpha = 0.45f) else GreenSuccess.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text(
                        text = summary.displayName,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                      )
                      Text(
                        text = "(${summary.entries.size} fact.)",
                        color = palette.textMuted,
                        fontSize = 10.5.sp
                      )
                    }
                    Text(
                      text = String.format(
                        Locale.US,
                        "Consumido: $%.2f • Desc: $%.2f",
                        summary.totalUsd,
                        summary.paidUsd
                      ),
                      color = palette.textSecondary,
                      fontSize = 11.sp
                    )
                    Text(
                      text = if (summary.remainingUsd > 0.009) {
                        String.format(
                          Locale.US,
                          "Falta por pagar: $%.2f (%.0f Bs) • %d pend.",
                          summary.remainingUsd,
                          summary.remainingUsd * rate,
                          summary.pendingCount
                        )
                      } else {
                        "✓ Saldado por completo"
                      },
                      color = if (summary.remainingUsd > 0.009) palette.accentAmberText else palette.accentGreenText,
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.5.sp
                    )
                  }

                  if (summary.remainingUsd > 0.009) {
                    Button(
                      onClick = {
                        viewModel.settleEmployeeConsumptions(
                          consumerName = summary.displayName,
                          entries = summary.entries,
                          method = "DESCUENTO_NOMINA",
                          note = "Liquidación total de consumos"
                        )
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
                      shape = RoundedCornerShape(8.dp),
                      modifier = Modifier.testTag("settle_employee_${summary.normKey}")
                    ) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Descontar Todo", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Filtros de Historial
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Historial de Consumo Casa & Personal (${filteredHistory.size})",
          color = palette.textPrimary,
          fontWeight = FontWeight.Bold,
          fontSize = 14.5.sp
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf("TODOS" to "Todos", "JEFES" to "Jefes", "FAMILIARES" to "Familiares", "TRABAJADORES" to "Trabajadores").forEach { (k, lbl) ->
            FilterChip(
              selected = groupFilter == k,
              onClick = { groupFilter = k },
              label = { Text(lbl, fontSize = 11.5.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = GrillCrimson,
                selectedLabelColor = Color.White,
                containerColor = palette.bgSurface,
                labelColor = palette.textSecondary
              )
            )
          }
        }
        OutlinedTextField(
          value = historySearch,
          onValueChange = { historySearch = it },
          label = { Text("Buscar por nombre, producto o nota...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) },
          trailingIcon = {
            if (historySearch.isNotEmpty()) {
              IconButton(onClick = { historySearch = "" }) {
                Icon(Icons.Default.Close, contentDescription = "Limpiar historial", tint = palette.textMuted)
              }
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("house_history_search_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          )
        )
      }
    }

    if (filteredHistory.isEmpty()) {
      item {
        Surface(
          color = palette.bgSurface,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            Text("No hay consumos internos registrados en este período.", color = palette.textMuted, fontSize = 13.sp)
          }
        }
      }
    } else {
      items(filteredHistory, key = { it.id }) { entry ->
        InternalConsumptionHistoryCard(
          entry = entry,
          exchangeRate = rate,
          onAbonarClick = { entryToPay = entry },
          onQuickSettleClick = {
            viewModel.recordInternalConsumptionPayment(
              entry = entry,
              amountUsd = entry.remainingUsd,
              method = "DESCUENTO_NOMINA",
              note = "Saldo completo"
            )
          },
          onShowTicketClick = { viewModel.showConsumptionTicket(entry) },
          onSendToPcClick = { viewModel.sendConsumptionToPc(entry) },
          onDeleteRequest = { entryToDelete = entry }
        )
      }
    }
  }

  // Modal para personalizar ingredientes y sabores al descontar plato del menú para casa/personal
  dishToCustomize?.let { dish ->
    val recipe = remember(dish.ingredientsJson) { viewModel.parseIngredients(dish.ingredientsJson) }
    val extras = remember(dish.extrasJson) { viewModel.parseExtras(dish.extrasJson) }
    val flavorAvail = remember(dish, supplies) { viewModel.getFlavorAvailabilityList(dish, supplies) }
    val availFlavors = remember(flavorAvail) { flavorAvail.filter { it.isAvailable } }
    val excluded = remember { mutableStateListOf<String>() }
    val selectedExtrasIndices = remember { mutableStateListOf<Int>() }
    val flavorCounts = remember(dish.id) { mutableStateMapOf<String, Int>() }
    var qty by remember { mutableStateOf("1") }

    val isConfigurable = dish.isConfigurableOptions && dish.requiredOptionUnits > 0
    val reqUnits = if (isConfigurable) dish.requiredOptionUnits.coerceAtLeast(1) else 0
    val selSum = availFlavors.sumOf { flavorCounts[it.option.name] ?: 0 }
    val remUnits = (reqUnits - selSum).coerceAtLeast(0)
    val canConfirm = !isConfigurable || (availFlavors.isNotEmpty() && selSum == reqUnits)

    Dialog(onDismissRequest = { dishToCustomize = null }) {
      Card(
        colors = CardDefaults.cardColors(containerColor = palette.bgCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Personalizar Descuento: ${dish.name}", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)

          if (isConfigurable) {
            Surface(
              color = if (selSum == reqUnits) palette.bgBannerGreen else palette.bgBannerAmber,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, if (selSum == reqUnits) GreenSuccess else AmberWarning),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "Elige $reqUnits unidades: $selSum/$reqUnits" + if (remUnits > 0) " (Faltan $remUnits)" else " ✓",
                color = if (selSum == reqUnits) palette.accentGreenText else palette.accentAmberText,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.padding(8.dp)
              )
            }
            availFlavors.forEach { av ->
              val cur = flavorCounts[av.option.name] ?: 0
              val canPlus = remUnits > 0 && (av.maxUnits == Int.MAX_VALUE || cur < av.maxUnits)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(av.option.name, color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  IconButton(
                    onClick = { if (cur > 0) flavorCounts[av.option.name] = cur - 1 },
                    enabled = cur > 0,
                    modifier = Modifier.size(32.dp)
                  ) {
                    Icon(Icons.Default.Remove, contentDescription = "Restar ${av.option.name}", tint = palette.textPrimary, modifier = Modifier.size(15.dp))
                  }
                  Text("$cur", color = palette.accentAmberText, fontWeight = FontWeight.Black, fontSize = 14.sp)
                  IconButton(
                    onClick = { if (canPlus) flavorCounts[av.option.name] = cur + 1 },
                    enabled = canPlus,
                    modifier = Modifier.size(32.dp)
                  ) {
                    Icon(Icons.Default.Add, contentDescription = "Sumar ${av.option.name}", tint = palette.textPrimary, modifier = Modifier.size(15.dp))
                  }
                }
              }
            }
          }

          Text("Desmarca lo que NO se preparó para no descontarlo del stock.", color = palette.textSecondary, fontSize = 11.5.sp)

          recipe.forEach { ing ->
            val included = !excluded.contains(ing.supplyName)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (included) excluded.add(ing.supplyName) else excluded.remove(ing.supplyName)
                },
              verticalAlignment = Alignment.CenterVertically
            ) {
              Checkbox(
                checked = included,
                onCheckedChange = { c ->
                  if (!c) excluded.add(ing.supplyName) else excluded.remove(ing.supplyName)
                },
                colors = CheckboxDefaults.colors(checkedColor = GrillCrimson)
              )
              Text(
                text = if (included) "${ing.supplyName} (${ing.quantityRequired} ${ing.unit})" else "SIN ${ing.supplyName.uppercase()}",
                color = if (included) palette.textPrimary else palette.accentRedText,
                fontSize = 12.5.sp
              )
            }
          }

          if (extras.isNotEmpty()) {
            Text("Extras a descontar:", color = palette.accentAmberText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            extras.forEachIndexed { idx, ex ->
              val sel = selectedExtrasIndices.contains(idx)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    if (sel) selectedExtrasIndices.remove(idx) else selectedExtrasIndices.add(idx)
                  },
                verticalAlignment = Alignment.CenterVertically
              ) {
                Checkbox(
                  checked = sel,
                  onCheckedChange = { c ->
                    if (c && !selectedExtrasIndices.contains(idx)) selectedExtrasIndices.add(idx)
                    else if (!c) selectedExtrasIndices.remove(idx)
                  },
                  colors = CheckboxDefaults.colors(checkedColor = AmberWarning)
                )
                Text("+ ${ex.name} ($${String.format(Locale.US, "%.2f", ex.priceUsd)})", color = palette.textPrimary, fontSize = 12.5.sp)
              }
            }
          }

          OutlinedTextField(
            value = qty,
            onValueChange = { qty = it },
            label = { Text("Cantidad de platos") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            )
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { dishToCustomize = null }) {
              Text("Cancelar", color = palette.textMuted)
            }
            Button(
              enabled = canConfirm,
              onClick = {
                val nQty = (qty.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
                val chosenExtras = selectedExtrasIndices.mapNotNull { extras.getOrNull(it) }
                val chosenFlavors = availFlavors.mapNotNull { av ->
                  val c = flavorCounts[av.option.name] ?: 0
                  if (c > 0) SelectedFlavorOption(
                    name = av.option.name,
                    count = c,
                    supplyId = av.option.supplyId,
                    supplyName = av.option.supplyName,
                    quantityRequired = av.option.quantityRequired,
                    unit = av.option.unit
                  ) else null
                }
                val unitPrice = dish.priceUsd + chosenExtras.sumOf { it.priceUsd }
                val label = if (chosenExtras.isNotEmpty()) "${dish.name} (+ ${chosenExtras.joinToString(", ") { it.name }})" else dish.name
                draftItems.add(
                  InternalConsumptionItem(
                    kind = "MENU",
                    id = dish.id,
                    name = label,
                    quantity = nQty,
                    unit = "ud",
                    excludedIngredientNames = excluded.toList(),
                    selectedExtras = chosenExtras,
                    selectedFlavors = chosenFlavors,
                    requiredFlavorUnits = if (chosenFlavors.isNotEmpty()) reqUnits else 0,
                    unitValueUsd = unitPrice,
                    totalValueUsd = unitPrice * nQty
                  )
                )
                dishToCustomize = null
              },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
            ) {
              Text("Agregar", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }

  // Modal para elegir cantidad decimal de insumo directo
  supplyToAdd?.let { sup ->
    var qtyText by remember { mutableStateOf("1") }
    AlertDialog(
      onDismissRequest = { supplyToAdd = null },
      containerColor = palette.bgCard,
      title = { Text("Descontar ${sup.name}", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = String.format(Locale.US, "Disponible: %.2f %s • Costo ref: $%.2f/%s", sup.currentStock, sup.unit, sup.costUsd, sup.unit),
            color = palette.textSecondary,
            fontSize = 12.sp
          )
          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it },
            label = { Text("Cantidad en ${sup.unit} (ej: 0.5, 1, 2)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = AmberWarning,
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
            val q = (qtyText.replace(',', '.').toDoubleOrNull() ?: 1.0).coerceAtLeast(0.01)
            draftItems.add(
              InternalConsumptionItem(
                kind = "SUPPLY",
                id = sup.id,
                name = sup.name,
                quantity = q,
                unit = sup.unit,
                unitValueUsd = sup.costUsd,
                totalValueUsd = sup.costUsd * q
              )
            )
            supplyToAdd = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AmberWarning)
        ) {
          Text("Agregar", color = Color.Black, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { supplyToAdd = null }) {
          Text("Cancelar", color = palette.textMuted)
        }
      }
    )
  }

  // Modal para Descontar / Abonar a una factura de consumo interno
  entryToPay?.let { targetEntry ->
    var amountText by remember(targetEntry.id) {
      mutableStateOf(String.format(Locale.US, "%.2f", targetEntry.remainingUsd))
    }
    var selectedMethod by remember(targetEntry.id) { mutableStateOf("DESCUENTO_NOMINA") }
    var paymentNote by remember(targetEntry.id) { mutableStateOf("") }
    val parsedUsd = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val effRate = if (rate > 0.0) rate else targetEntry.exchangeRate

    Dialog(onDismissRequest = { entryToPay = null }) {
      Card(
        colors = CardDefaults.cardColors(containerColor = palette.bgCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("abonar_consumption_dialog")
      ) {
        Column(
          modifier = Modifier
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "Descontar / Abonar Consumo",
            color = palette.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp
          )
          Text(
            text = "${targetEntry.consumerName} • ${targetEntry.itemsSummary}",
            color = palette.textSecondary,
            fontSize = 12.sp
          )

          Surface(
            color = palette.bgBannerAmber,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Text("Total Factura", color = palette.textMuted, fontSize = 10.sp)
                Text(String.format(Locale.US, "$%.2f", targetEntry.totalValueUsd), color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Descontado", color = palette.textMuted, fontSize = 10.sp)
                Text(String.format(Locale.US, "$%.2f", targetEntry.paidUsd), color = palette.accentGreenText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Falta por Pagar", color = palette.textMuted, fontSize = 10.sp)
                Text(String.format(Locale.US, "$%.2f", targetEntry.remainingUsd), color = palette.accentAmberText, fontWeight = FontWeight.Black, fontSize = 13.5.sp)
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = amountText,
              onValueChange = { amountText = it },
              label = { Text("Monto a descontar ($ USD)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("abonar_amount_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GreenSuccess,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
            OutlinedButton(
              onClick = { amountText = String.format(Locale.US, "%.2f", targetEntry.remainingUsd) },
              border = BorderStroke(1.dp, GreenSuccess),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.testTag("abonar_full_balance_btn")
            ) {
              Text("Saldo\ncompleto", color = palette.accentGreenText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
          }

          Text(
            text = String.format(Locale.US, "Equivalente en Bs: %.2f Bs (Tasa %.2f)", parsedUsd * effRate, effRate),
            color = palette.accentAmberText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
          )

          Text("Método de descuento / pago:", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf(
              "DESCUENTO_NOMINA" to "Nómina",
              "EFECTIVO_USD" to "Efectivo $",
              "PAGO_MOVIL" to "Pago Móvil",
              "OTRO" to "Otro"
            ).forEach { (code, lbl) ->
              FilterChip(
                selected = selectedMethod == code,
                onClick = { selectedMethod = code },
                label = { Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = GreenSuccess,
                  selectedLabelColor = Color.White,
                  containerColor = palette.bgChip,
                  labelColor = palette.textSecondary
                )
              )
            }
          }

          OutlinedTextField(
            value = paymentNote,
            onValueChange = { paymentNote = it },
            label = { Text("Nota / Quincena / Referencia (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("abonar_note_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            )
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { entryToPay = null }) {
              Text("Cancelar", color = palette.textMuted)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
              enabled = parsedUsd > 0.0,
              onClick = {
                viewModel.recordInternalConsumptionPayment(
                  entry = targetEntry,
                  amountUsd = parsedUsd,
                  method = selectedMethod,
                  note = paymentNote
                )
                entryToPay = null
              },
              colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
              modifier = Modifier.testTag("confirm_abonar_consumption_button")
            ) {
              Text("Aplicar Descuento", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }

  // Confirmación para borrar registro y devolver stock
  entryToDelete?.let { entry ->
    AlertDialog(
      onDismissRequest = { entryToDelete = null },
      containerColor = palette.bgCard,
      title = { Text("Eliminar Registro Interno", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "¿Deseas eliminar este consumo de ${entry.consumerName} ($${String.format(Locale.US, "%.2f", entry.totalValueUsd)}) y devolver los insumos descontados al inventario?",
          color = palette.textSecondary,
          fontSize = 13.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteInternalConsumption(entry, restoreStock = true)
            entryToDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess)
        ) {
          Text("Borrar y Devolver Stock", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        Row {
          TextButton(
            onClick = {
              viewModel.deleteInternalConsumption(entry, restoreStock = false)
              entryToDelete = null
            }
          ) {
            Text("Solo Borrar", color = palette.accentRedText)
          }
          TextButton(onClick = { entryToDelete = null }) {
            Text("Cancelar", color = palette.textMuted)
          }
        }
      }
    )
  }
}

private data class PersonConsumptionSummary(
  val normKey: String,
  val displayName: String,
  val consumerGroup: String,
  val entries: List<InternalConsumptionDoc>,
  val totalUsd: Double,
  val paidUsd: Double,
  val remainingUsd: Double,
  val pendingCount: Int
)

@Composable
private fun KpiMiniCard(
  title: String,
  usd: Double,
  rate: Double,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  val palette = LocalParrillaColors.current
  Surface(
    color = palette.bgSurface,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(title, color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
      Text(
        text = String.format(Locale.US, "$%.2f", usd),
        color = accentColor,
        fontWeight = FontWeight.Black,
        fontSize = 17.sp
      )
      Text(
        text = String.format(Locale.US, "%.0f Bs", usd * rate),
        color = palette.textMuted,
        fontSize = 10.5.sp
      )
    }
  }
}

@Composable
private fun InternalConsumptionHistoryCard(
  entry: InternalConsumptionDoc,
  exchangeRate: Double,
  onAbonarClick: () -> Unit,
  onQuickSettleClick: () -> Unit,
  onShowTicketClick: () -> Unit,
  onSendToPcClick: () -> Unit,
  onDeleteRequest: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val dateStr = remember(entry.timestamp) {
    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(entry.timestamp))
  }
  val paymentFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
  val payments = remember(entry.paymentsJson) { entry.parsePayments() }
  val isSettled = entry.isFullySettled
  val remainingUsd = entry.remainingUsd
  val remainingBs = entry.remainingBs(exchangeRate)

  val badgeColor = when (entry.consumerGroup) {
    "JEFES" -> Color(0xFF1E88E5)
    "FAMILIARES" -> Color(0xFF8E24AA)
    else -> Color(0xFFEF6C00)
  }
  Card(
    colors = CardDefaults.cardColors(containerColor = palette.bgSurface),
    border = BorderStroke(
      0.8.dp,
      if (isSettled) GreenSuccess.copy(alpha = 0.45f) else AmberWarning.copy(alpha = 0.45f)
    ),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("consumption_card_${entry.id}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
              Text(
                text = entry.consumerGroup,
                color = Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
            Text(entry.consumerName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            Text("• $dateStr", color = palette.textMuted, fontSize = 10.5.sp)
          }
          Text(entry.itemsSummary, color = palette.textSecondary, fontSize = 12.sp)
          if (entry.notes.isNotBlank()) {
            Text("Nota: ${entry.notes}", color = palette.textMuted, fontSize = 11.sp)
          }
        }

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Surface(
            color = if (isSettled) palette.bgBannerGreen else palette.bgBannerAmber,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(0.8.dp, if (isSettled) GreenSuccess else AmberWarning)
          ) {
            Text(
              text = if (isSettled) "SALDADO" else String.format(Locale.US, "PENDIENTE • Falta $%.2f", remainingUsd),
              color = if (isSettled) palette.accentGreenText else palette.accentAmberText,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
          }
          IconButton(onClick = onDeleteRequest, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Delete, contentDescription = "Eliminar registro", tint = palette.accentRedText, modifier = Modifier.size(18.dp))
          }
        }
      }

      // Desglose por factura: Total / Descontado / Falta por Pagar
      Surface(
        color = palette.bgCardElevated,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 7.dp),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column {
            Text("Total", color = palette.textMuted, fontSize = 10.sp)
            Text(
              text = String.format(Locale.US, "$%.2f", entry.totalValueUsd),
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp
            )
            Text(
              text = String.format(Locale.US, "%.0f Bs", entry.totalValueBs),
              color = palette.textMuted,
              fontSize = 9.5.sp
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Descontado", color = palette.textMuted, fontSize = 10.sp)
            Text(
              text = String.format(Locale.US, "$%.2f", entry.paidUsd),
              color = palette.accentGreenText,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp
            )
            Text(
              text = String.format(Locale.US, "%.0f Bs", entry.paidBs),
              color = palette.textMuted,
              fontSize = 9.5.sp
            )
          }
          Column(horizontalAlignment = Alignment.End) {
            Text("Falta por Pagar", color = palette.textMuted, fontSize = 10.sp)
            Text(
              text = String.format(Locale.US, "$%.2f", remainingUsd),
              color = if (isSettled) palette.accentGreenText else palette.accentAmberText,
              fontWeight = FontWeight.Black,
              fontSize = 13.sp
            )
            Text(
              text = String.format(Locale.US, "%.0f Bs", remainingBs),
              color = palette.textMuted,
              fontSize = 9.5.sp
            )
          }
        }
      }

      // Historial de descuentos / abonos aplicados a esta factura
      if (payments.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Abonos / Descuentos (${payments.size}):",
            color = palette.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
          )
          payments.forEach { pay ->
            val pDate = if (pay.timestamp > 0L) paymentFmt.format(Date(pay.timestamp)) else ""
            val notePart = if (pay.note.isNotBlank()) " — ${pay.note}" else ""
            Text(
              text = String.format(
                Locale.US,
                "• %s • %s: $%.2f%s",
                pDate,
                pay.method.replace("_", " "),
                pay.amountUsd,
                notePart
              ),
              color = palette.accentGreenText,
              fontSize = 10.5.sp
            )
          }
        }
      }

      HorizontalDivider(color = palette.borderSubtle, thickness = 0.5.dp)

      // Fila de acciones (Descontar/Abonar, Saldar, Ticket, PC 15T2U)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (!isSettled) {
          Button(
            onClick = onAbonarClick,
            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.testTag("abonar_consumption_${entry.id}")
          ) {
            Icon(Icons.Default.Payments, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Descontar / Abonar", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }

          Button(
            onClick = onQuickSettleClick,
            colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.testTag("saldar_consumption_${entry.id}")
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Saldar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }

        OutlinedButton(
          onClick = onShowTicketClick,
          border = BorderStroke(1.dp, palette.borderStrong),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("ticket_consumption_${entry.id}")
        ) {
          Icon(Icons.Default.ReceiptLong, contentDescription = "Ver ticket", tint = palette.textPrimary, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Ticket", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        Button(
          onClick = onSendToPcClick,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("print_pc_consumption_${entry.id}")
        ) {
          Icon(Icons.Default.CloudUpload, contentDescription = "Imprimir vía PC 15tu2", tint = Color.White, modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("PC 15T2U", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
