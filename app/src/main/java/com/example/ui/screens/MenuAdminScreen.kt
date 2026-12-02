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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.IngredientRequirement
import com.example.data.model.MenuItemDoc
import com.example.data.model.MenuItemExtra
import com.example.data.model.MenuItemFlavorOption
import com.example.data.model.SupplyDoc
import com.example.data.model.UserRole
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ParrillaViewModel
import java.util.Locale

@Composable
fun MenuAdminScreen(viewModel: ParrillaViewModel) {
  val palette = LocalParrillaColors.current
  val menuItems by viewModel.menuItems.collectAsState()
  val supplies by viewModel.supplies.collectAsState()
  val config by viewModel.config.collectAsState()
  val role = viewModel.currentEffectiveRole
  val canEditMenu = role == UserRole.ADMIN || viewModel.canUserAccessScreen(AppScreen.MENU_ADMIN)

  var selectedCategory by remember { mutableStateOf("Todas") }
  var dishToEdit by remember { mutableStateOf<MenuItemDoc?>(null) }
  var dishToDelete by remember { mutableStateOf<MenuItemDoc?>(null) }
  var showNewDishDialog by remember { mutableStateOf(false) }

  val isHeaderCollapsed by viewModel.isHeaderCollapsedByScroll.collectAsState()
  val listState = rememberLazyListState()

  DisposableEffect(Unit) {
    onDispose {
      viewModel.setHeaderCollapsedByScroll(false)
    }
  }

  LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
    val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 20
    if (atTop && isHeaderCollapsed) {
      viewModel.setHeaderCollapsedByScroll(false)
    }
  }

  val scrollCollapseConnection = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if (dy < -8f) {
          val pastTop = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 28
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

  val categories = listOf("Todas", "Parrillas", "Pizzas", "Hamburguesas & Pepitos", "Combos", "Entradas & Guarniciones", "Bebidas")
  val filteredDishes = if (selectedCategory == "Todas") {
    menuItems
  } else {
    menuItems.filter { it.category.equals(selectedCategory, ignoreCase = true) }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgBase)
      .nestedScroll(scrollCollapseConnection)
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag("menu_admin_screen")
  ) {
    // Encabezado
    AnimatedVisibility(
      visible = !isHeaderCollapsed,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut()
    ) {
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "Menú, Extras y Recetas",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = palette.textPrimary
              )
              Text(
                text = "${menuItems.size} platos • Extras e inventario automático",
                fontSize = 11.sp,
                color = palette.textMuted
              )
            }
          }

          if (canEditMenu) {
            Button(
              onClick = { showNewDishDialog = true },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.testTag("add_dish_button")
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Nuevo Plato", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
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
          .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(16.dp))
          Text(
            text = "Menú (${filteredDishes.size})",
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          if (canEditMenu) {
            Surface(
              onClick = { showNewDishDialog = true },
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

    // Categorías
    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(categories) { cat ->
        val isSel = selectedCategory == cat
        FilterChip(
          selected = isSel,
          onClick = { selectedCategory = cat },
          label = { Text(cat, fontSize = 12.sp) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = GrillCrimson,
            selectedLabelColor = Color.White,
            containerColor = palette.bgChip,
            labelColor = palette.textSecondary
          )
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Lista de Platos y Recetas
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(filteredDishes, key = { it.id }) { dish ->
        val ingredients = remember(dish.ingredientsJson) { viewModel.parseIngredients(dish.ingredientsJson) }
        val extras = remember(dish.extrasJson) { viewModel.parseExtras(dish.extrasJson) }
        val flavorOptions = remember(dish.flavorOptionsJson) { viewModel.parseFlavorOptions(dish.flavorOptionsJson) }
        DishAdminCard(
          dish = dish,
          ingredients = ingredients,
          extras = extras,
          flavorOptions = flavorOptions,
          exchangeRate = config.exchangeRateUsdToBs,
          canEdit = canEditMenu,
          onToggleAvailability = { isAvail ->
            viewModel.saveMenuItem(dish.copy(isAvailable = isAvail))
          },
          onEdit = { dishToEdit = dish },
          onDelete = { dishToDelete = dish }
        )
      }
    }

    // Diálogo de Edición / Nuevo Plato
    if (showNewDishDialog || dishToEdit != null) {
      val editing = dishToEdit
      EditMenuItemDialog(
        initialDish = editing,
        allSupplies = supplies,
        initialIngredients = if (editing != null) viewModel.parseIngredients(editing.ingredientsJson) else emptyList(),
        initialExtras = if (editing != null) viewModel.parseExtras(editing.extrasJson) else emptyList(),
        initialFlavorOptions = if (editing != null) viewModel.parseFlavorOptions(editing.flavorOptionsJson) else emptyList(),
        onDismiss = {
          showNewDishDialog = false
          dishToEdit = null
        },
        onSave = { dishToSave, ingredientsToSave, extrasToSave, flavorsToSave ->
          val ingredientsJson = viewModel.serializeIngredients(ingredientsToSave)
          val extrasJson = viewModel.serializeExtras(extrasToSave)
          val flavorOptionsJson = viewModel.serializeFlavorOptions(flavorsToSave)
          viewModel.saveMenuItem(
            dishToSave.copy(
              ingredientsJson = ingredientsJson,
              extrasJson = extrasJson,
              flavorOptionsJson = flavorOptionsJson
            )
          )
          showNewDishDialog = false
          dishToEdit = null
        }
      )
    }

    // Confirmación para eliminar plato
    dishToDelete?.let { target ->
      AlertDialog(
        onDismissRequest = { dishToDelete = null },
        containerColor = palette.bgSurface,
        title = { Text("Eliminar Plato", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
          Text(
            "¿Estás seguro de eliminar '${target.name}' del menú? Esta acción no afecta pedidos anteriores.",
            color = palette.textSecondary,
            fontSize = 13.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.deleteMenuItem(target.id)
              dishToDelete = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
          ) {
            Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { dishToDelete = null }) {
            Text("Cancelar", color = palette.textMuted)
          }
        }
      )
    }
  }
}

@Composable
private fun DishAdminCard(
  dish: MenuItemDoc,
  ingredients: List<IngredientRequirement>,
  extras: List<MenuItemExtra>,
  flavorOptions: List<MenuItemFlavorOption>,
  exchangeRate: Double,
  canEdit: Boolean,
  onToggleAvailability: (Boolean) -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val priceBs = dish.priceUsd * exchangeRate

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
      .testTag("admin_dish_card_${dish.id}"),
    colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = dish.name,
            fontWeight = FontWeight.Bold,
            fontSize = 14.5.sp,
            color = palette.textPrimary
          )
          Text(
            text = "${dish.category}  •  ${dish.description.ifBlank { "Sin descripción" }.take(55)}",
            fontSize = 11.5.sp,
            color = palette.textMuted,
            maxLines = 1
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = String.format(Locale.US, "$%.2f", dish.priceUsd),
              fontWeight = FontWeight.Black,
              fontSize = 15.sp,
              color = GrillFireRed
            )
            Text(
              text = String.format(Locale.US, "%.2f Bs", priceBs),
              fontSize = 11.sp,
              color = palette.accentAmberText,
              fontWeight = FontWeight.Bold
            )
          }

          if (canEdit) {
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
              onClick = onEdit,
              modifier = Modifier.size(34.dp).testTag("edit_dish_${dish.id}")
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Editar", tint = palette.accentBlueText, modifier = Modifier.size(18.dp))
            }
            IconButton(
              onClick = onDelete,
              modifier = Modifier.size(34.dp).testTag("delete_dish_${dish.id}")
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = palette.accentRedText, modifier = Modifier.size(18.dp))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Insumos descontados (${ingredients.size}):",
            fontSize = 11.sp,
            color = palette.textSecondary,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = if (ingredients.isEmpty()) "Sin receta vinculada" else ingredients.joinToString(", ") { "${it.quantityRequired} ${it.unit} ${it.supplyName}" },
            fontSize = 10.5.sp,
            color = palette.textMuted,
            maxLines = 2
          )

          if (extras.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Extras disponibles (${extras.size}):",
              fontSize = 11.sp,
              color = palette.accentBlueText,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = extras.joinToString(" • ") { ext ->
                val invLabel = if (ext.supplyName.isNotBlank() && ext.quantityRequired > 0) {
                  " [-${ext.quantityRequired} ${ext.unit} ${ext.supplyName}]"
                } else ""
                "${ext.name} (+$${String.format(Locale.US, "%.2f", ext.priceUsd)})$invLabel"
              },
              fontSize = 10.5.sp,
              color = palette.accentBlueText,
              maxLines = 2
            )
          }

          if (dish.isConfigurableOptions) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Configurable: ${dish.requiredOptionUnits} uds • ${flavorOptions.size} sabores",
              fontSize = 11.sp,
              color = palette.accentAmberText,
              fontWeight = FontWeight.Bold
            )
            if (flavorOptions.isNotEmpty()) {
              Text(
                text = flavorOptions.joinToString(" • ") { opt ->
                  val supLabel = if (opt.supplyName.isNotBlank()) {
                    " [-${opt.quantityRequired} ${opt.unit} ${opt.supplyName}]"
                  } else ""
                  "${opt.name}$supLabel"
                },
                fontSize = 10.5.sp,
                color = palette.accentAmberText,
                maxLines = 2
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = if (dish.isAvailable) "Disponible" else "Agotado",
            fontSize = 10.5.sp,
            color = if (dish.isAvailable) palette.accentGreenText else palette.accentRedText,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.width(6.dp))
          Switch(
            checked = dish.isAvailable,
            onCheckedChange = onToggleAvailability,
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = GreenSuccess,
              uncheckedThumbColor = Color.White,
              uncheckedTrackColor = palette.borderSubtle
            )
          )
        }
      }
    }
  }
}

@Composable
private fun EditMenuItemDialog(
  initialDish: MenuItemDoc?,
  allSupplies: List<SupplyDoc>,
  initialIngredients: List<IngredientRequirement>,
  initialExtras: List<MenuItemExtra>,
  initialFlavorOptions: List<MenuItemFlavorOption>,
  onDismiss: () -> Unit,
  onSave: (MenuItemDoc, List<IngredientRequirement>, List<MenuItemExtra>, List<MenuItemFlavorOption>) -> Unit
) {
  var name by remember { mutableStateOf(initialDish?.name ?: "") }
  var description by remember { mutableStateOf(initialDish?.description ?: "") }
  var category by remember { mutableStateOf(initialDish?.category ?: "Parrillas") }
  var priceText by remember { mutableStateOf(if (initialDish != null) "${initialDish.priceUsd}" else "") }

  val ingredientsList = remember { mutableStateListOf<IngredientRequirement>().apply { addAll(initialIngredients) } }
  val extrasList = remember { mutableStateListOf<MenuItemExtra>().apply { addAll(initialExtras) } }
  val flavorOptionsList = remember { mutableStateListOf<MenuItemFlavorOption>().apply { addAll(initialFlavorOptions) } }

  // Estado selector de insumo para receta base
  var selectedSupplyToAdd by remember(allSupplies) { mutableStateOf(allSupplies.firstOrNull()) }
  var supplyDropdownExpanded by remember { mutableStateOf(false) }
  var amountToAddText by remember { mutableStateOf("0.25") }
  var isRemovable by remember { mutableStateOf(true) }

  // Estado para agregar extra (con vínculo opcional al inventario)
  var newExtraName by remember { mutableStateOf("") }
  var newExtraPriceText by remember { mutableStateOf("1.50") }
  var selectedExtraSupply by remember { mutableStateOf<SupplyDoc?>(null) }
  var extraSupplyDropdownExpanded by remember { mutableStateOf(false) }
  var extraSupplyQtyText by remember { mutableStateOf("0.10") }

  // Estado para plato configurable por sabores / opciones con cantidad exacta
  var isConfigurableOptions by remember { mutableStateOf(initialDish?.isConfigurableOptions ?: false) }
  var requiredOptionUnitsText by remember {
    mutableStateOf((initialDish?.requiredOptionUnits ?: 6).coerceAtLeast(1).toString())
  }
  var newFlavorName by remember { mutableStateOf("") }
  var selectedFlavorSupply by remember(allSupplies) { mutableStateOf(allSupplies.firstOrNull()) }
  var flavorSupplyDropdownExpanded by remember { mutableStateOf(false) }
  var flavorSupplyQtyText by remember { mutableStateOf("1") }

  val categories = listOf("Parrillas", "Pizzas", "Hamburguesas & Pepitos", "Combos", "Entradas & Guarniciones", "Bebidas")
  val palette = LocalParrillaColors.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Card(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .padding(vertical = 16.dp)
        .testTag("edit_menu_item_dialog"),
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, palette.borderSubtle),
      colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
    ) {
      Column(
        modifier = Modifier
          .padding(16.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Text(
          text = if (initialDish == null) "Nuevo Plato al Menú" else "Editar Plato, Receta y Extras",
          fontWeight = FontWeight.ExtraBold,
          fontSize = 17.sp,
          color = palette.textPrimary
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nombre del Plato") },
          modifier = Modifier.fillMaxWidth().testTag("dish_name_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedLabelColor = GrillCrimson,
            unfocusedLabelColor = palette.textMuted,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          ),
          singleLine = true
        )

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Descripción") },
          modifier = Modifier.fillMaxWidth(),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedLabelColor = GrillCrimson,
            unfocusedLabelColor = palette.textMuted,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          ),
          maxLines = 2
        )

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
          value = priceText,
          onValueChange = { priceText = it },
          label = { Text("Precio Base USD ($)") },
          modifier = Modifier.fillMaxWidth().testTag("dish_price_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedLabelColor = GrillCrimson,
            unfocusedLabelColor = palette.textMuted,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          ),
          singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text("Categoría:", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(categories) { cat ->
            FilterChip(
              selected = category.equals(cat, ignoreCase = true),
              onClick = { category = cat },
              label = { Text(cat, fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = GrillCrimson,
                selectedLabelColor = Color.White,
                containerColor = palette.bgChip,
                labelColor = palette.textSecondary
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
        Spacer(modifier = Modifier.height(10.dp))

        // SECCIÓN 1: INSUMOS / RECETA A DESCONTAR
        Text(
          text = "1. Receta / Insumos a Descontar (${ingredientsList.size}):",
          color = palette.accentAmberText,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (ingredientsList.isEmpty()) {
          Text("Sin insumos vinculados aún.", color = palette.textMuted, fontSize = 11.5.sp)
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ingredientsList.forEach { ing ->
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${ing.supplyName}: ${ing.quantityRequired} ${ing.unit}",
                      color = palette.textPrimary,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold
                    )
                    Text(
                      text = if (ing.isRemovable) "Opcional (cliente puede quitarlo)" else "Fijo obligatorio",
                      color = palette.textMuted,
                      fontSize = 10.sp
                    )
                  }
                  IconButton(
                    onClick = { ingredientsList.remove(ing) },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Quitar insumo", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (allSupplies.isNotEmpty()) {
          val activeSupply = selectedSupplyToAdd ?: allSupplies.first()

          Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
              color = palette.bgInput,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, palette.borderSubtle),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { supplyDropdownExpanded = true }
                .testTag("recipe_supply_selector")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Insumo: ${activeSupply.name} (${String.format(Locale.US, "%.2f", activeSupply.currentStock)} ${activeSupply.unit})",
                  color = palette.textPrimary,
                  fontSize = 12.sp,
                  modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Elegir insumo", tint = palette.textPrimary)
              }
            }

            DropdownMenu(
              expanded = supplyDropdownExpanded,
              onDismissRequest = { supplyDropdownExpanded = false },
              modifier = Modifier.background(palette.bgCardElevated)
            ) {
              allSupplies.forEach { sup ->
                DropdownMenuItem(
                  text = {
                    Text(
                      "${sup.name} (${String.format(Locale.US, "%.2f", sup.currentStock)} ${sup.unit})",
                      color = palette.textPrimary,
                      fontSize = 12.5.sp
                    )
                  },
                  onClick = {
                    selectedSupplyToAdd = sup
                    supplyDropdownExpanded = false
                  }
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = amountToAddText,
              onValueChange = { amountToAddText = it },
              label = { Text("Cant (${activeSupply.unit})") },
              modifier = Modifier.width(105.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              ),
              singleLine = true
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f).clickable { isRemovable = !isRemovable }
            ) {
              Checkbox(
                checked = isRemovable,
                onCheckedChange = { isRemovable = it },
                colors = CheckboxDefaults.colors(
                  checkedColor = GrillCrimson,
                  uncheckedColor = palette.borderSubtle,
                  checkmarkColor = Color.White
                )
              )
              Text("Puede quitarse", color = palette.textSecondary, fontSize = 11.5.sp)
            }

            Button(
              onClick = {
                val qty = amountToAddText.toDoubleOrNull() ?: 0.0
                if (qty > 0.0) {
                  val existingIdx = ingredientsList.indexOfFirst { it.supplyId == activeSupply.id }
                  val newReq = IngredientRequirement(
                    supplyId = activeSupply.id,
                    supplyName = activeSupply.name,
                    quantityRequired = qty,
                    unit = activeSupply.unit,
                    isRemovable = isRemovable
                  )
                  if (existingIdx >= 0) {
                    ingredientsList[existingIdx] = newReq
                  } else {
                    ingredientsList.add(newReq)
                  }
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
              shape = RoundedCornerShape(10.dp)
            ) {
              Text("+ Insumo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
        Spacer(modifier = Modifier.height(10.dp))

        // SECCIÓN 2: EXTRAS DEL PLATO (CON DESCUENTO EN INVENTARIO OPCIONAL)
        Text(
          text = "2. Extras Adicionales (${extrasList.size}):",
          color = palette.accentBlueText,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "Agrega extras (ej. Queso extra, Chorizo, Tocineta) y vincula el insumo a descontar del inventario al venderlos.",
          color = palette.textMuted,
          fontSize = 10.5.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (extrasList.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            extrasList.forEachIndexed { idx, extra ->
              Surface(
                color = palette.bgBannerBlue,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.accentBlueText.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${extra.name} (+$${String.format(Locale.US, "%.2f", extra.priceUsd)})",
                      color = palette.textPrimary,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold
                    )
                    Text(
                      text = if (extra.supplyName.isNotBlank() && extra.quantityRequired > 0) {
                        "Descuenta: ${extra.quantityRequired} ${extra.unit} de ${extra.supplyName}"
                      } else {
                        "Solo cargo adicional (sin descuento de insumo)"
                      },
                      color = palette.accentBlueText,
                      fontSize = 10.sp
                    )
                  }
                  IconButton(
                    onClick = { extrasList.removeAt(idx) },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Quitar extra", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = newExtraName,
            onValueChange = { newExtraName = it },
            label = { Text("Nombre del Extra") },
            modifier = Modifier.weight(1.4f).testTag("new_extra_name_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = palette.accentBlueText,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = palette.accentBlueText,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )
          OutlinedTextField(
            value = newExtraPriceText,
            onValueChange = { newExtraPriceText = it },
            label = { Text("Precio $") },
            modifier = Modifier.weight(0.7f).testTag("new_extra_price_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = palette.accentBlueText,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = palette.accentBlueText,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (allSupplies.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(modifier = Modifier.weight(1.4f)) {
              Surface(
                color = palette.bgInput,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { extraSupplyDropdownExpanded = true }
                  .testTag("extra_supply_selector")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = selectedExtraSupply?.let { "Desc: ${it.name}" } ?: "Inventario: Ninguno",
                    color = if (selectedExtraSupply != null) palette.accentBlueText else palette.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                  )
                  Icon(Icons.Default.ArrowDropDown, contentDescription = "Insumo del extra", tint = palette.textPrimary)
                }
              }

              DropdownMenu(
                expanded = extraSupplyDropdownExpanded,
                onDismissRequest = { extraSupplyDropdownExpanded = false },
                modifier = Modifier.background(palette.bgCardElevated)
              ) {
                DropdownMenuItem(
                  text = { Text("Ninguno (no descontar inventario)", color = palette.textSecondary, fontSize = 12.sp) },
                  onClick = {
                    selectedExtraSupply = null
                    extraSupplyDropdownExpanded = false
                  }
                )
                allSupplies.forEach { sup ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        "${sup.name} (${sup.unit})",
                        color = palette.textPrimary,
                        fontSize = 12.sp
                      )
                    },
                    onClick = {
                      selectedExtraSupply = sup
                      extraSupplyDropdownExpanded = false
                    }
                  )
                }
              }
            }

            if (selectedExtraSupply != null) {
              OutlinedTextField(
                value = extraSupplyQtyText,
                onValueChange = { extraSupplyQtyText = it },
                label = { Text("Cant (${selectedExtraSupply?.unit ?: ""})") },
                modifier = Modifier.weight(0.7f),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = palette.accentBlueText,
                  unfocusedBorderColor = palette.borderSubtle,
                  focusedTextColor = palette.textPrimary,
                  unfocusedTextColor = palette.textPrimary,
                  focusedLabelColor = palette.accentBlueText,
                  unfocusedLabelColor = palette.textMuted,
                  focusedContainerColor = palette.bgInput,
                  unfocusedContainerColor = palette.bgInput
                ),
                singleLine = true
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
        }

        Button(
          onClick = {
            val cleanName = newExtraName.trim()
            if (cleanName.isNotBlank()) {
              val price = newExtraPriceText.toDoubleOrNull() ?: 0.0
              val sup = selectedExtraSupply
              val qty = if (sup != null) (extraSupplyQtyText.toDoubleOrNull() ?: 0.0) else 0.0
              extrasList.add(
                MenuItemExtra(
                  name = cleanName,
                  priceUsd = price.coerceAtLeast(0.0),
                  supplyId = sup?.id ?: "",
                  supplyName = sup?.name ?: "",
                  quantityRequired = qty.coerceAtLeast(0.0),
                  unit = sup?.unit ?: ""
                )
              )
              newExtraName = ""
              newExtraPriceText = "1.50"
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("add_extra_button")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Agregar Extra al Plato", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.borderSubtle))
        Spacer(modifier = Modifier.height(10.dp))

        // SECCIÓN 3: PLATO CONFIGURABLE POR SABORES / OPCIONES (CANTIDAD FIJA)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { isConfigurableOptions = !isConfigurableOptions },
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "3. Configurable por Sabores / Opciones",
              color = palette.accentAmberText,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "Para raciones con cantidad fija repartida en sabores (ej. 6 tequeños: queso, guayaba).",
              color = palette.textMuted,
              fontSize = 10.5.sp
            )
          }
          Switch(
            checked = isConfigurableOptions,
            onCheckedChange = { isConfigurableOptions = it },
            modifier = Modifier.testTag("configurable_options_switch"),
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = AmberWarning,
              uncheckedThumbColor = Color.White,
              uncheckedTrackColor = palette.borderSubtle
            )
          )
        }

        if (isConfigurableOptions) {
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = requiredOptionUnitsText,
            onValueChange = { value -> requiredOptionUnitsText = value.filter { it.isDigit() } },
            label = { Text("Cantidad total exacta de unidades (ej. 5, 6, 10, 12)") },
            modifier = Modifier.fillMaxWidth().testTag("required_option_units_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = AmberWarning,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = AmberWarning,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )

          Spacer(modifier = Modifier.height(8.dp))

          if (flavorOptionsList.isEmpty()) {
            Text(
              text = "Agrega los sabores disponibles y vincula cada uno a su insumo del inventario.",
              color = palette.textMuted,
              fontSize = 11.sp
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              flavorOptionsList.forEachIndexed { idx, opt ->
                Surface(
                  color = palette.bgCardElevated,
                  shape = RoundedCornerShape(8.dp),
                  border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = opt.name,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                      )
                      Text(
                        text = if (opt.supplyName.isNotBlank()) {
                          "Descuenta ${opt.quantityRequired} ${opt.unit} de ${opt.supplyName} por unidad"
                        } else {
                          "Sin insumo vinculado (no descuenta inventario)"
                        },
                        color = palette.accentAmberText,
                        fontSize = 10.sp
                      )
                    }
                    IconButton(
                      onClick = { flavorOptionsList.removeAt(idx) },
                      modifier = Modifier.size(28.dp)
                    ) {
                      Icon(Icons.Default.Delete, contentDescription = "Quitar sabor", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          OutlinedTextField(
            value = newFlavorName,
            onValueChange = { newFlavorName = it },
            label = { Text("Nombre del Sabor / Opción (ej. Queso, Guayaba)") },
            modifier = Modifier.fillMaxWidth().testTag("new_flavor_name_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = AmberWarning,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = AmberWarning,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            ),
            singleLine = true
          )

          Spacer(modifier = Modifier.height(6.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(modifier = Modifier.weight(1.4f)) {
              val activeFlSup = selectedFlavorSupply ?: allSupplies.firstOrNull()
              Surface(
                color = palette.bgInput,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { flavorSupplyDropdownExpanded = true }
                  .testTag("flavor_supply_selector")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = activeFlSup?.let { "Insumo: ${it.name}" } ?: "Sin insumos creados",
                    color = if (activeFlSup != null) palette.accentAmberText else palette.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                  )
                  Icon(Icons.Default.ArrowDropDown, contentDescription = "Insumo del sabor", tint = palette.textPrimary)
                }
              }

              DropdownMenu(
                expanded = flavorSupplyDropdownExpanded,
                onDismissRequest = { flavorSupplyDropdownExpanded = false },
                modifier = Modifier.background(palette.bgCardElevated)
              ) {
                DropdownMenuItem(
                  text = { Text("Ninguno (solo informativo)", color = palette.textSecondary, fontSize = 12.sp) },
                  onClick = {
                    selectedFlavorSupply = null
                    flavorSupplyDropdownExpanded = false
                  }
                )
                allSupplies.forEach { sup ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        "${sup.name} (${String.format(Locale.US, "%.2f", sup.currentStock)} ${sup.unit})",
                        color = palette.textPrimary,
                        fontSize = 12.sp
                      )
                    },
                    onClick = {
                      selectedFlavorSupply = sup
                      flavorSupplyDropdownExpanded = false
                    }
                  )
                }
              }
            }

            OutlinedTextField(
              value = flavorSupplyQtyText,
              onValueChange = { flavorSupplyQtyText = it },
              label = { Text("Cant/ud") },
              modifier = Modifier.weight(0.65f),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AmberWarning,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = AmberWarning,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              ),
              singleLine = true
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          Button(
            onClick = {
              val cleanFlavor = newFlavorName.trim()
              if (cleanFlavor.isNotBlank()) {
                val sup = selectedFlavorSupply
                val qty = (flavorSupplyQtyText.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.01)
                val existingIdx = flavorOptionsList.indexOfFirst { it.name.equals(cleanFlavor, ignoreCase = true) }
                val opt = MenuItemFlavorOption(
                  name = cleanFlavor,
                  supplyId = sup?.id ?: "",
                  supplyName = sup?.name ?: "",
                  quantityRequired = qty,
                  unit = sup?.unit ?: "ud"
                )
                if (existingIdx >= 0) {
                  flavorOptionsList[existingIdx] = opt
                } else {
                  flavorOptionsList.add(opt)
                }
                newFlavorName = ""
                flavorSupplyQtyText = "1"
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("add_flavor_option_button")
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Agregar Sabor / Opción", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }
        }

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
              if (name.isNotBlank()) {
                val parsedUnits = (requiredOptionUnitsText.toIntOrNull() ?: 6).coerceAtLeast(1)
                val toSave = MenuItemDoc(
                  id = initialDish?.id ?: "",
                  name = name.trim(),
                  description = description.trim(),
                  category = category.ifBlank { "Parrillas" },
                  priceUsd = priceText.toDoubleOrNull() ?: 10.0,
                  isAvailable = initialDish?.isAvailable ?: true,
                  isConfigurableOptions = isConfigurableOptions,
                  requiredOptionUnits = parsedUnits
                )
                onSave(toSave, ingredientsList.toList(), extrasList.toList(), flavorOptionsList.toList())
              }
            },
            modifier = Modifier.weight(1f).testTag("save_dish_button"),
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
          ) {
            Text("Guardar Plato", fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }
  }
}

