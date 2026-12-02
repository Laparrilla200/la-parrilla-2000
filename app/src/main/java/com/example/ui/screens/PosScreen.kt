package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.model.CustomerDoc
import com.example.data.model.FlavorOptionAvailability
import com.example.data.model.MenuItemExtra
import com.example.data.model.OrderDoc
import com.example.data.model.SelectedFlavorOption
import com.example.data.model.SupplyDoc
import com.example.printer.PaperWidth
import com.example.printer.ThermalPrinterManager
import com.example.ui.components.SpecialSheetPrinterDialog
import com.example.ui.viewmodel.CustomerDebtGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CartOrderItem
import com.example.data.model.IngredientRequirement
import com.example.data.model.MenuItemDoc
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.ParrillaViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PosScreen(viewModel: ParrillaViewModel) {
  val context = LocalContext.current
  val menuItems by viewModel.menuItems.collectAsState()
  val supplies by viewModel.supplies.collectAsState()
  val cart by viewModel.cart.collectAsState()
  val config by viewModel.config.collectAsState()
  val customerName by viewModel.customerName.collectAsState()
  val customerPhone by viewModel.customerPhone.collectAsState()
  val tableOrDestination by viewModel.tableOrDestination.collectAsState()
  val customers by viewModel.customers.collectAsState()
  val unpaidOrders by viewModel.unpaidOrders.collectAsState()
  val todayUnpaidOrders by viewModel.todayUnpaidOrders.collectAsState()
  val previousDaysDebtGroups by viewModel.previousDaysDebtGroups.collectAsState()
  val paidOrders by viewModel.paidOrders.collectAsState()

  var accountsTab by remember { mutableStateOf("PENDING") } // "PENDING", "ACCUMULATED", "PAID"
  var paidOrderToView by remember { mutableStateOf<OrderDoc?>(null) }
  var orderToQuickPayConfirm by remember { mutableStateOf<OrderDoc?>(null) }
  var debtGroupToSettle by remember { mutableStateOf<CustomerDebtGroup?>(null) }
  var showCustomersDialog by remember { mutableStateOf(false) }
  var showSpecialSheetDialog by remember { mutableStateOf(false) }
  val palette = LocalParrillaColors.current
  val canBill = viewModel.canUserBill()

  var selectedCategory by remember { mutableStateOf("Todas") }
  var dishSearchQuery by remember { mutableStateOf("") }
  var customizingItem by remember { mutableStateOf<MenuItemDoc?>(null) }
  var showCartSheet by remember { mutableStateOf(false) }
  var showCheckoutDialog by remember { mutableStateOf(false) }
  var orderToSettle by remember { mutableStateOf<OrderDoc?>(null) }
  var orderToEdit by remember { mutableStateOf<OrderDoc?>(null) }
  var orderToCancel by remember { mutableStateOf<OrderDoc?>(null) }
  var orderToDelete by remember { mutableStateOf<OrderDoc?>(null) }
  var selectedPaperWidth by remember {
    mutableStateOf(ThermalPrinterManager.getPaperWidth(context))
  }

  val categories = listOf("Todas", "Parrillas", "Pizzas", "Hamburguesas & Pepitos", "Combos", "Entradas & Guarniciones", "Bebidas")
  val tablePresets = listOf("Mesa 1", "Mesa 2", "Mesa 3", "Mesa 4", "Mesa 5", "Mesa 6", "Barra", "Para Llevar", "Delivery")

  val availableDishes = remember(menuItems, supplies) {
    menuItems.filter { viewModel.isDishAvailableWithSupplies(it, supplies) }
  }
  val hiddenOutOfStockCount = (menuItems.size - availableDishes.size).coerceAtLeast(0)

  val categoryDishes = if (selectedCategory == "Todas") {
    availableDishes
  } else {
    availableDishes.filter { it.category.equals(selectedCategory, ignoreCase = true) }
  }

  val filteredDishes = remember(categoryDishes, dishSearchQuery) {
    val q = dishSearchQuery.trim().lowercase()
    if (q.isEmpty()) categoryDishes
    else categoryDishes.filter { dish ->
      dish.name.lowercase().contains(q) ||
        dish.description.lowercase().contains(q) ||
        dish.category.lowercase().contains(q)
    }
  }

  val matchingCustomers = remember(customers, customerName, customerPhone) {
    val nameQ = customerName.trim().lowercase()
    val phoneQ = customerPhone.trim().lowercase()
    val hasQuery = (nameQ.isNotEmpty() && nameQ != "cliente") || phoneQ.isNotEmpty()
    if (!hasQuery) emptyList()
    else customers.filter { c ->
      (nameQ.isNotEmpty() && nameQ != "cliente" && c.name.lowercase().contains(nameQ)) ||
        (phoneQ.isNotEmpty() && c.phone.lowercase().contains(phoneQ))
    }.take(5)
  }

  val totalCartUsd = cart.sumOf { it.priceUsd * it.quantity }
  val totalCartBs = totalCartUsd * config.exchangeRateUsdToBs
  val cartCount = cart.sumOf { it.quantity }

  val fieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GrillCrimson,
    unfocusedBorderColor = palette.borderSubtle,
    focusedTextColor = palette.textPrimary,
    unfocusedTextColor = palette.textPrimary,
    focusedLabelColor = palette.accentAmberText,
    unfocusedLabelColor = palette.textMuted,
    focusedContainerColor = palette.bgInput,
    unfocusedContainerColor = palette.bgInput
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgBase)
      .testTag("pos_screen")
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = if (cart.isNotEmpty()) 156.dp else 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      item(key = "pos_customer_bar") {
      // 1. Barra Rápida de Destino / Mesa, Cliente y Teléfono
      Surface(
        color = palette.bgSurface,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = customerName,
              onValueChange = { viewModel.setCustomerName(it) },
              label = { Text("Cliente", fontSize = 12.sp) },
              modifier = Modifier
                .weight(1.1f)
                .testTag("pos_customer_input"),
              colors = fieldColors,
              singleLine = true
            )

            OutlinedTextField(
              value = tableOrDestination,
              onValueChange = { viewModel.setTableOrDestination(it) },
              label = { Text("Mesa / Destino", fontSize = 12.sp) },
              modifier = Modifier
                .weight(0.9f)
                .testTag("pos_table_input"),
              colors = fieldColors,
              singleLine = true
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = customerPhone,
              onValueChange = { viewModel.setCustomerPhone(it) },
              label = { Text("Teléfono del Cliente", fontSize = 12.sp) },
              leadingIcon = {
                Icon(Icons.Default.Phone, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              modifier = Modifier
                .weight(1f)
                .testTag("pos_customer_phone_input"),
              colors = fieldColors,
              singleLine = true
            )

            Surface(
              color = palette.bgChip,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, palette.borderSubtle),
              modifier = Modifier
                .padding(top = 6.dp)
                .heightIn(min = 54.dp)
                .clickable { showCustomersDialog = true }
                .testTag("pos_customers_directory_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(Icons.Default.People, contentDescription = "Buscar Clientes", tint = palette.accentBlueText, modifier = Modifier.size(18.dp))
                Column {
                  Text("Clientes", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                  Text("${customers.size} reg.", fontSize = 10.sp, color = palette.textMuted)
                }
              }
            }
          }

          if (matchingCustomers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(matchingCustomers, key = { it.id }) { cust ->
                Surface(
                  color = palette.bgBannerBlue,
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, palette.accentBlueText.copy(alpha = 0.6f)),
                  modifier = Modifier.clickable { viewModel.selectRegisteredCustomer(cust) }
                ) {
                  Text(
                    text = "👤 ${cust.name} • ${cust.phone.ifBlank { "Sin telf" }} (${cust.effectiveVisits} vis.)",
                    fontSize = 11.sp,
                    color = palette.accentBlueText,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          // Chips rápidos de mesas para seleccionar con un solo toque
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tablePresets) { preset ->
              val isSel = tableOrDestination.equals(preset, ignoreCase = true)
              Surface(
                color = if (isSel) GrillCrimson else palette.bgChip,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .clickable { viewModel.setTableOrDestination(preset) }
                  .testTag("table_chip_$preset")
              ) {
                Text(
                  text = preset,
                  fontSize = 11.sp,
                  color = if (isSel) Color.White else palette.textPrimary,
                  fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          // Barra de Configuración Rápida de Impresora Térmica (58mm / 80mm)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(Icons.Default.Print, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
              Text("Ticket Térmico:", fontSize = 11.sp, color = palette.textMuted)
              Surface(
                color = if (selectedPaperWidth == PaperWidth.WIDTH_58MM) GrillCrimson else palette.bgChip,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (selectedPaperWidth == PaperWidth.WIDTH_58MM) GrillFireRed else palette.borderSubtle),
                modifier = Modifier
                  .clickable {
                    selectedPaperWidth = PaperWidth.WIDTH_58MM
                    ThermalPrinterManager.savePaperWidth(context, PaperWidth.WIDTH_58MM)
                  }
                  .testTag("toggle_printer_58mm")
              ) {
                Text(
                  text = "58mm",
                  fontSize = 11.sp,
                  color = if (selectedPaperWidth == PaperWidth.WIDTH_58MM) Color.White else palette.textPrimary,
                  fontWeight = if (selectedPaperWidth == PaperWidth.WIDTH_58MM) FontWeight.Bold else FontWeight.Normal,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
              }
              Surface(
                color = if (selectedPaperWidth == PaperWidth.WIDTH_80MM) GrillCrimson else palette.bgChip,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (selectedPaperWidth == PaperWidth.WIDTH_80MM) GrillFireRed else palette.borderSubtle),
                modifier = Modifier
                  .clickable {
                    selectedPaperWidth = PaperWidth.WIDTH_80MM
                    ThermalPrinterManager.savePaperWidth(context, PaperWidth.WIDTH_80MM)
                  }
                  .testTag("toggle_printer_80mm")
              ) {
                Text(
                  text = "80mm",
                  fontSize = 11.sp,
                  color = if (selectedPaperWidth == PaperWidth.WIDTH_80MM) Color.White else palette.textPrimary,
                  fontWeight = if (selectedPaperWidth == PaperWidth.WIDTH_80MM) FontWeight.Bold else FontWeight.Normal,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Surface(
                color = if (palette.isLight) Color(0xFFF3E8FF) else Color(0xFF282038),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.7f)),
                modifier = Modifier
                  .clickable { showSpecialSheetDialog = true }
                  .testTag("open_special_sheet_button")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = if (palette.isLight) Color(0xFF7E22CE) else Color(0xFFE9D5FF),
                    modifier = Modifier.size(12.dp)
                  )
                  Text(
                    text = "Hoja Especial",
                    fontSize = 10.5.sp,
                    color = if (palette.isLight) Color(0xFF6B21A8) else Color(0xFFF3E8FF),
                    fontWeight = FontWeight.Bold
                  )
                }
              }

              Text(
                text = "Tasa: ${String.format(Locale.US, "%.2f", config.exchangeRateUsdToBs)} Bs/$",
                color = palette.accentGreenText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
      }

      item(key = "pos_accounts_bar") {
      // 2. Sección de Gestión de Cuentas: HOY / ACUMULADAS / PAGADAS
      Surface(
        color = palette.bgCard,
        border = BorderStroke(
          1.dp,
          when {
            accountsTab == "PENDING" && todayUnpaidOrders.isNotEmpty() -> GrillFireRed.copy(alpha = 0.6f)
            accountsTab == "ACCUMULATED" && previousDaysDebtGroups.isNotEmpty() -> AmberWarning.copy(alpha = 0.7f)
            else -> palette.borderSubtle
          }
        ),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp)
      ) {
        Column(modifier = Modifier.padding(8.dp)) {
          // Selector de Pestañas: Hoy vs Acumuladas vs Pagadas
          LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            item {
              Surface(
                color = if (accountsTab == "PENDING") GrillCrimson else palette.bgChip,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (accountsTab == "PENDING") Color(0xFFFF5252) else palette.borderSubtle),
                modifier = Modifier
                  .clickable { accountsTab = "PENDING" }
                  .testTag("tab_accounts_pending")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    Icons.Default.Receipt,
                    contentDescription = null,
                    tint = if (accountsTab == "PENDING") Color.White else palette.textPrimary,
                    modifier = Modifier.size(13.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "⏳ Hoy (${todayUnpaidOrders.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (accountsTab == "PENDING") Color.White else palette.textPrimary
                  )
                }
              }
            }

            item {
              Surface(
                color = if (accountsTab == "ACCUMULATED") Color(0xFFE65100) else palette.bgChip,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (accountsTab == "ACCUMULATED") AmberWarning else palette.borderSubtle),
                modifier = Modifier
                  .clickable { accountsTab = "ACCUMULATED" }
                  .testTag("tab_accounts_accumulated")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "📒 Acumuladas (${previousDaysDebtGroups.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (accountsTab == "ACCUMULATED") Color.White else palette.textPrimary
                  )
                }
              }
            }

            item {
              Surface(
                color = if (accountsTab == "PAID") Color(0xFF1B5E20) else palette.bgChip,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (accountsTab == "PAID") Color(0xFF4CAF50) else palette.borderSubtle),
                modifier = Modifier
                  .clickable { accountsTab = "PAID" }
                  .testTag("tab_accounts_paid")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (accountsTab == "PAID") Color.White else palette.accentGreenText,
                    modifier = Modifier.size(13.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "✅ Pagadas (${paidOrders.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (accountsTab == "PAID") Color.White else palette.textPrimary
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          if (accountsTab == "PENDING") {
            // LISTA DE CUENTAS PENDIENTES POR COBRAR DE HOY
            if (todayUnpaidOrders.isEmpty()) {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (previousDaysDebtGroups.isNotEmpty())
                      "Cuentas de hoy al día. Hay ${previousDaysDebtGroups.size} cliente(s) en Acumuladas."
                    else
                      "¡Excelente! Todas las cuentas del día están cobradas y al día.",
                    color = palette.textSecondary,
                    fontSize = 11.sp
                  )
                }
              }
            } else {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(todayUnpaidOrders, key = { it.id }) { order ->
                  Surface(
                    color = palette.bgSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.testTag("open_order_chip_${order.orderNumber}")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(
                        modifier = Modifier
                          .clickable { orderToSettle = order }
                          .padding(end = 6.dp)
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Text(
                            text = "#${order.orderNumber} • ${order.tableOrDestination}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = palette.textPrimary
                          )
                        }
                        if (order.customerName.isNotBlank() || order.customerPhone.isNotBlank()) {
                          Text(
                            text = listOfNotNull(
                              order.customerName.takeIf { it.isNotBlank() },
                              order.customerPhone.takeIf { it.isNotBlank() }
                            ).joinToString(" • "),
                            fontSize = 9.5.sp,
                            color = palette.textMuted
                          )
                        }
                        Text(
                          text = String.format(Locale.US, "$%.2f (%.0f Bs)", order.totalUsd, order.totalBs),
                          fontSize = 11.sp,
                          color = palette.accentAmberText,
                          fontWeight = FontWeight.Black
                        )
                      }

                      // Botón Editar / Agregar Ítems a la Cuenta
                      IconButton(
                        onClick = { orderToEdit = order },
                        modifier = Modifier
                          .size(28.dp)
                          .background(palette.bgChip, CircleShape)
                          .testTag("edit_open_order_${order.orderNumber}")
                      ) {
                        Icon(Icons.Default.Edit, contentDescription = "Modificar Pedido", tint = palette.accentBlueText, modifier = Modifier.size(14.dp))
                      }

                      Spacer(modifier = Modifier.width(4.dp))

                      // Botón 1-toque Imprimir Comanda vía PC / 15tu2
                      Surface(
                        color = Color(0xFF0284C7),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                          .clickable { viewModel.sendKitchenTicketToPc(order, selectedPaperWidth) }
                          .testTag("print_pc_open_order_${order.orderNumber}")
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Icon(Icons.Default.CloudUpload, contentDescription = "Imprimir en PC 15tu2", tint = Color.White, modifier = Modifier.size(11.dp))
                          Spacer(modifier = Modifier.width(2.dp))
                          Text("PC", color = Color.White, fontWeight = FontWeight.Black, fontSize = 9.sp)
                        }
                      }

                      Spacer(modifier = Modifier.width(4.dp))

                      // Botón Rápido: PAGADO (Efectivo rápido sin modal pesado)
                      Surface(
                        color = Color(0xFF2E7D32),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                          .clickable(enabled = canBill) {
                            orderToQuickPayConfirm = order
                          }
                          .testTag("quick_pay_button_${order.orderNumber}")
                      ) {
                        Text(
                          text = "⚡ PAGADO",
                          color = Color.White,
                          fontWeight = FontWeight.Black,
                          fontSize = 9.sp,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                      }

                      Spacer(modifier = Modifier.width(4.dp))

                      // Botón COBRAR (Abre modal para punto, pago móvil o mixto)
                      Surface(
                        color = GrillCrimson,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                          .clickable(enabled = canBill) { orderToSettle = order }
                          .testTag("settle_button_${order.orderNumber}")
                      ) {
                        Text(
                          text = "COBRAR",
                          color = Color.White,
                          fontWeight = FontWeight.Bold,
                          fontSize = 9.sp,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                      }

                      Spacer(modifier = Modifier.width(4.dp))

                      // Botón Eliminar Comanda / Prueba
                      IconButton(
                        onClick = { orderToDelete = order },
                        modifier = Modifier
                          .size(26.dp)
                          .background(palette.bgBannerRed, CircleShape)
                          .testTag("delete_open_order_${order.orderNumber}")
                      ) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar Cuenta", tint = palette.accentRedText, modifier = Modifier.size(13.dp))
                      }
                    }
                  }
                }
              }
            }
          } else if (accountsTab == "ACCUMULATED") {
            // CUENTAS ACUMULADAS DE DÍAS ANTERIORES AGRUPADAS POR CLIENTE
            if (previousDaysDebtGroups.isEmpty()) {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Sin cuentas acumuladas de días anteriores por cobrar.", color = palette.textSecondary, fontSize = 11.5.sp)
                }
              }
            } else {
              val dateFmt = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(previousDaysDebtGroups, key = { it.groupKey }) { group ->
                  Surface(
                    color = palette.bgBannerAmber,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.7f)),
                    modifier = Modifier
                      .width(265.dp)
                      .testTag("accumulated_group_${group.groupKey}")
                  ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = "👤 ${group.customerName}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            maxLines = 1
                          )
                          if (group.customerPhone.isNotBlank()) {
                            Text(
                              text = "📞 ${group.customerPhone}",
                              fontSize = 10.sp,
                              color = palette.accentBlueText
                            )
                          }
                        }
                        Surface(
                          color = Color(0xFFE65100),
                          shape = RoundedCornerShape(6.dp)
                        ) {
                          Text(
                            text = "${group.orders.size} cta(s)",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                          )
                        }
                      }

                      Spacer(modifier = Modifier.height(4.dp))
                      Text(
                        text = String.format(Locale.US, "Total Acumulado: $%.2f (%.0f Bs)", group.totalDebtUsd, group.totalDebtBs),
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        color = palette.accentAmberText
                      )

                      Spacer(modifier = Modifier.height(6.dp))
                      group.orders.take(4).forEach { ord ->
                        Row(
                          modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Text(
                            text = "${dateFmt.format(Date(ord.timestamp))} #${ord.orderNumber} ${ord.tableOrDestination}",
                            fontSize = 10.sp,
                            color = palette.textSecondary,
                            modifier = Modifier
                              .weight(1f)
                              .clickable { orderToSettle = ord }
                          )
                          Text(
                            text = String.format(Locale.US, "$%.2f", ord.totalUsd),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentAmberText,
                            modifier = Modifier.padding(horizontal = 4.dp)
                          )
                          IconButton(
                            onClick = { orderToDelete = ord },
                            modifier = Modifier.size(22.dp)
                          ) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = palette.accentRedText, modifier = Modifier.size(12.dp))
                          }
                        }
                      }
                      if (group.orders.size > 4) {
                        Text(
                          text = "+ ${group.orders.size - 4} cuenta(s) más...",
                          fontSize = 9.5.sp,
                          color = palette.textMuted
                        )
                      }

                      Spacer(modifier = Modifier.height(6.dp))
                      Button(
                        onClick = { debtGroupToSettle = group },
                        enabled = canBill,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(34.dp)
                          .testTag("settle_debt_group_${group.groupKey}")
                      ) {
                        Text(
                          text = String.format(Locale.US, "⚡ Liquidar Todo ($%.2f)", group.totalDebtUsd),
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.White
                        )
                      }
                    }
                  }
                }
              }
            }
          } else {
            // LISTA DE CUENTAS YA PAGADAS (Separadas para no volver a cobrar)
            if (paidOrders.isEmpty()) {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.Receipt, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Aún no se han registrado cobros el día de hoy.", color = palette.textMuted, fontSize = 11.5.sp)
                }
              }
            } else {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(paidOrders, key = { it.id }) { order ->
                  Surface(
                    color = palette.bgBannerGreen,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                    modifier = Modifier.testTag("paid_order_chip_${order.orderNumber}")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(
                        modifier = Modifier
                          .clickable { paidOrderToView = order }
                          .padding(end = 6.dp)
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Text(
                            text = "✅ #${order.orderNumber} • ${order.tableOrDestination}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = palette.accentGreenText
                          )
                        }
                        Text(
                          text = String.format(
                            Locale.US,
                            "$%.2f (%.0f Bs) • %s (%s)",
                            order.totalUsd + order.tipUsd,
                            order.totalBs + order.tipBs,
                            order.paymentMethod.replace("_", " "),
                            order.paymentCurrency.ifBlank { "USD" }
                          ),
                          fontSize = 10.sp,
                          color = palette.textPrimary,
                          fontWeight = FontWeight.SemiBold
                        )
                        if (order.tipUsd > 0) {
                          Text(
                            text = String.format(Locale.US, "💚 Propina: $%.2f", order.tipUsd),
                            fontSize = 9.5.sp,
                            color = palette.accentGreenText,
                            fontWeight = FontWeight.Bold
                          )
                        } else if (order.noTip) {
                          Text(
                            text = "Sin propina",
                            fontSize = 9.5.sp,
                            color = palette.textMuted
                          )
                        }
                        if (order.referenceCode.isNotBlank() && order.referenceCode != "COBRO_RAPIDO") {
                          Text(
                            text = "Ref: ${order.referenceCode}",
                            fontSize = 9.5.sp,
                            color = palette.accentBlueText,
                            fontWeight = FontWeight.SemiBold
                          )
                        }
                      }

                      // Botón Re-imprimir Factura Térmica
                      Surface(
                        color = Color(0xFF263238),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color(0xFF455A64)),
                        modifier = Modifier
                          .clickable {
                            viewModel.reprintPaidOrderReceipt(context, order, selectedPaperWidth)
                          }
                          .testTag("reprint_button_${order.orderNumber}")
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Icon(Icons.Default.Print, contentDescription = "Reimprimir", tint = Color(0xFF81D4FA), modifier = Modifier.size(11.dp))
                          Spacer(modifier = Modifier.width(3.dp))
                          Text(
                            text = "Factura",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                          )
                        }
                      }

                      Spacer(modifier = Modifier.width(4.dp))

                      // Botón 1-toque Imprimir Factura vía PC / 15tu2
                      Surface(
                        color = Color(0xFF0284C7),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                          .clickable { viewModel.sendOrderReceiptToPc(order, selectedPaperWidth) }
                          .testTag("print_pc_paid_order_${order.orderNumber}")
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Icon(Icons.Default.CloudUpload, contentDescription = "Imprimir en PC 15tu2", tint = Color.White, modifier = Modifier.size(11.dp))
                          Spacer(modifier = Modifier.width(2.dp))
                          Text("PC", color = Color.White, fontWeight = FontWeight.Black, fontSize = 9.sp)
                        }
                      }

                      Spacer(modifier = Modifier.width(4.dp))

                      // Botón Eliminar Cuenta Pagada (Para limpiar pruebas)
                      IconButton(
                        onClick = { orderToDelete = order },
                        modifier = Modifier
                          .size(26.dp)
                          .background(palette.bgBannerRed, CircleShape)
                          .testTag("delete_paid_order_${order.orderNumber}")
                      ) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar Cuenta", tint = palette.accentRedText, modifier = Modifier.size(13.dp))
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
      }

      stickyHeader(key = "pos_categories_header") {
      // 3. Buscador de Platos por Nombre + Selector de Categorías
      Surface(
        color = palette.bgBase,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
      ) {
      Column(modifier = Modifier.fillMaxWidth()) {
      OutlinedTextField(
        value = dishSearchQuery,
        onValueChange = { dishSearchQuery = it },
        placeholder = { Text("Buscar plato del menú por nombre...", fontSize = 13.sp) },
        leadingIcon = {
          Icon(Icons.Default.Search, contentDescription = "Buscar plato", tint = palette.textMuted, modifier = Modifier.size(18.dp))
        },
        trailingIcon = {
          if (dishSearchQuery.isNotEmpty()) {
            IconButton(
              onClick = { dishSearchQuery = "" },
              modifier = Modifier.testTag("pos_menu_search_clear_btn")
            ) {
              Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda", tint = palette.textMuted, modifier = Modifier.size(18.dp))
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 12.dp, top = 6.dp)
          .testTag("pos_menu_search_input"),
        colors = fieldColors
      )

      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(categories) { category ->
          val isSelected = selectedCategory == category
          FilterChip(
            selected = isSelected,
            onClick = { selectedCategory = category },
            label = {
              Text(
                text = category,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 12.sp
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = GrillCrimson,
              selectedLabelColor = Color.White,
              containerColor = palette.bgChip,
              labelColor = palette.textSecondary
            ),
            modifier = Modifier.testTag("cat_chip_$category")
          )
        }
      }
      if (hiddenOutOfStockCount > 0) {
        Surface(
          color = palette.bgBannerRed,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag("hidden_out_of_stock_banner")
        ) {
          Text(
            text = "⛔ $hiddenOutOfStockCount plato(s) oculto(s) automáticamente por falta de insumos (anti-sobreventa)",
            color = palette.accentRedText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }
      }
      }
      }

      if (filteredDishes.isEmpty()) {
        item(key = "pos_empty_dishes") {
          Surface(
            color = palette.bgSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 6.dp)
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = if (dishSearchQuery.isNotBlank()) "No se encontró ningún plato con \"$dishSearchQuery\"." else "No hay platos disponibles en esta categoría.",
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
              )
              if (dishSearchQuery.isNotBlank() && selectedCategory != "Todas") {
                OutlinedButton(onClick = { selectedCategory = "Todas" }) {
                  Text("Buscar en Todas las categorías", color = GrillCrimson, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      // 4. Catálogo de Platos con Suma/Resta Rápida al Dictar
      items(filteredDishes, key = { it.id }) { dish ->
        val inCartQty = cart.filter { it.menuItemId == dish.id }.sumOf { it.quantity }
        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
          DishPosCard(
            dish = dish,
            exchangeRate = config.exchangeRateUsdToBs,
            quantityInCart = inCartQty,
            onIncrement = {
              if (dish.isConfigurableOptions) {
                customizingItem = dish
              } else {
                viewModel.addToCart(dish)
              }
            },
            onDecrement = {
              val idx = cart.indexOfLast { it.menuItemId == dish.id }
              if (idx >= 0) {
                viewModel.updateCartItemQuantity(idx, cart[idx].quantity - 1)
              }
            },
            onCustomizeAndAdd = { customizingItem = dish }
          )
        }
      }
    }

    // 5. Barra Flotante Inferior del Carrito: Dos acciones rápidas
    if (cart.isNotEmpty()) {
      Surface(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(10.dp)
          .clip(RoundedCornerShape(16.dp))
          .testTag("cart_floating_bar"),
        color = palette.bgSurface,
        tonalElevation = 8.dp,
        shadowElevation = 8.dp
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GrillCrimson, RoundedCornerShape(16.dp))
            .padding(12.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showCartSheet = true },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              BadgedBox(
                badge = {
                  Badge(containerColor = GrillCrimson) {
                    Text("$cartCount", color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
              ) {
                Icon(
                  imageVector = Icons.Default.ShoppingCart,
                  contentDescription = null,
                  tint = palette.textPrimary,
                  modifier = Modifier.size(24.dp)
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "$tableOrDestination • $customerName (Toca para ver detalle)",
                  color = palette.textMuted,
                  fontSize = 11.sp
                )
                Text(
                  text = String.format(Locale.US, "$%.2f  (%.2f Bs)", totalCartUsd, totalCartBs),
                  color = palette.textPrimary,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 15.sp
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Botones de acción ultra-rápidos:
          // Botón 1: ⚡ Enviar a Cocina (imprime comanda auto y deja abierta para cobrar después)
          // Botón 2: 💳 Cobrar Directo (para cuando el cliente paga de una vez)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                viewModel.submitFastOrderToKitchen(context, paperWidth = selectedPaperWidth)
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD84315)),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("fast_send_kitchen_button")
            ) {
              Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("⚡ A Cocina (${selectedPaperWidth.label.take(4)})", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp)
            }

            Button(
              onClick = { showCheckoutDialog = true },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("checkout_floating_button")
            ) {
              Icon(Icons.Default.Payment, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("💳 Cobrar Directo", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // Modal de Personalización de Ingredientes, Sabores y Extras por Plato
    customizingItem?.let { dish ->
      val recipe = remember(dish) { viewModel.parseIngredients(dish.ingredientsJson) }
      val extras = remember(dish) { viewModel.parseExtras(dish.extrasJson) }
      val flavorAvailabilities = remember(dish, supplies) { viewModel.getFlavorAvailabilityList(dish, supplies) }
      ItemCustomizerDialog(
        dish = dish,
        recipe = recipe,
        extras = extras,
        flavorAvailabilities = flavorAvailabilities,
        exchangeRate = config.exchangeRateUsdToBs,
        onDismiss = { customizingItem = null },
        onConfirm = { qty, excluded, selectedExtras, selectedFlavors, notes ->
          viewModel.addToCart(
            menuItem = dish,
            quantity = qty,
            excludedIngredients = excluded,
            specialInstructions = notes,
            selectedExtras = selectedExtras,
            selectedFlavors = selectedFlavors,
            requiredFlavorUnits = if (dish.isConfigurableOptions) dish.requiredOptionUnits else 0
          )
          customizingItem = null
        }
      )
    }

    // BottomSheet con el Detalle del Carrito
    if (showCartSheet) {
      ModalBottomSheet(
        onDismissRequest = { showCartSheet = false },
        containerColor = palette.bgSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      ) {
        CartSheetContent(
          cart = cart,
          exchangeRate = config.exchangeRateUsdToBs,
          customerName = customerName,
          customerPhone = customerPhone,
          tableOrDestination = tableOrDestination,
          onCustomerNameChange = { viewModel.setCustomerName(it) },
          onCustomerPhoneChange = { viewModel.setCustomerPhone(it) },
          onTableChange = { viewModel.setTableOrDestination(it) },
          onOpenCustomers = { showCustomersDialog = true },
          onUpdateQuantity = { idx, q -> viewModel.updateCartItemQuantity(idx, q) },
          onClearCart = { viewModel.clearCart() },
          onSendToKitchenFast = {
            showCartSheet = false
            viewModel.submitFastOrderToKitchen(context, paperWidth = selectedPaperWidth)
          },
          onProceedToCheckout = {
            showCartSheet = false
            showCheckoutDialog = true
          }
        )
      }
    }

    // Modal de Cobro Multimoneda Directo + Propinas
    if (showCheckoutDialog) {
      CheckoutMultiCurrencyDialog(
        totalUsd = totalCartUsd,
        exchangeRate = config.exchangeRateUsdToBs,
        customerName = customerName,
        tableOrDestination = tableOrDestination,
        initialPaperWidth = selectedPaperWidth,
        onDismiss = { showCheckoutDialog = false },
        onConfirmCheckout = { result ->
          try {
            viewModel.submitOrderAndCheckout(
              paymentMethod = result.method,
              amountUsdPaid = result.usdPaid,
              amountPagoMovilBs = result.pagoMovilBs,
              amountPuntoVentaBs = result.puntoVentaBs,
              referenceCode = result.ref,
              isPaid = true,
              notes = result.notes,
              context = context,
              paperWidth = result.paperWidth,
              tipUsd = result.tipUsd,
              tipPercent = result.tipPercent,
              noTip = result.noTip,
              paymentCurrency = result.currency,
              amountTransferBs = result.transferBs
            )
          } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Error al procesar: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
          }
          showCheckoutDialog = false
        }
      )
    }

    // Modal de Cobro de Cuenta Abierta / Comanda Pendiente
    orderToSettle?.let { openOrder ->
      SettlePaymentDialog(
        order = openOrder,
        exchangeRate = config.exchangeRateUsdToBs,
        initialPaperWidth = selectedPaperWidth,
        onDismiss = { orderToSettle = null },
        onEditOrder = {
          orderToEdit = openOrder
          orderToSettle = null
        },
        onRequestCancel = {
          orderToCancel = openOrder
          orderToSettle = null
        },
        onConfirmSettle = { result ->
          try {
            viewModel.settlePaymentAndPrintReceipt(
              context = context,
              order = openOrder,
              paymentMethod = result.method,
              usdPaid = result.usdPaid,
              pagoMovilBs = result.pagoMovilBs,
              puntoVentaBs = result.puntoVentaBs,
              refCode = result.ref,
              notes = result.notes,
              paperWidth = result.paperWidth,
              tipUsd = result.tipUsd,
              tipPercent = result.tipPercent,
              noTip = result.noTip,
              paymentCurrency = result.currency,
              amountTransferBs = result.transferBs
            )
          } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Error al liquidar pago: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
          }
          orderToSettle = null
        }
      )
    }

    // Modal de Modificación de Cuenta Abierta (Agregar bebidas/platos, modificar cantidades)
    orderToEdit?.let { openOrder ->
      EditOpenOrderDialog(
        order = openOrder,
        menuItems = menuItems,
        supplies = supplies,
        exchangeRate = config.exchangeRateUsdToBs,
        parseCartItems = { viewModel.parseCartItems(it) },
        parseIngredients = { viewModel.parseIngredients(it) },
        parseExtras = { viewModel.parseExtras(it) },
        getFlavorAvailabilities = { d -> viewModel.getFlavorAvailabilityList(d, supplies) },
        onDismiss = { orderToEdit = null },
        onSave = { updatedItems, newTotalUsd, newTotalBs, newlyAddedItems, removedItems ->
          viewModel.editOpenOrder(
            orderId = openOrder.id,
            updatedItems = updatedItems,
            newlyAddedItems = newlyAddedItems,
            removedItems = removedItems
          )
          orderToEdit = null
          android.widget.Toast.makeText(context, "Cuenta #${openOrder.orderNumber} actualizada exitosamente", android.widget.Toast.LENGTH_SHORT).show()
        },
        onRequestCancel = {
          orderToCancel = openOrder
          orderToEdit = null
        }
      )
    }

    // Modal de Confirmación para Cancelar Pedido (Restaura Stock)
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
            text = "Se cancelará el pedido #${order.orderNumber} de la ${order.tableOrDestination} y se restaurarán los ingredientes al inventario automáticamente.",
            color = palette.textSecondary,
            fontSize = 13.5.sp
          )
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.cancelOrder(order.id, restoreStock = true)
              orderToCancel = null
              android.widget.Toast.makeText(context, "Pedido #${order.orderNumber} cancelado", android.widget.Toast.LENGTH_SHORT).show()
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

    // Modal de Confirmación Rápida de Pago (Con método rápido, referencia y propina opcional)
    orderToQuickPayConfirm?.let { order ->
      var qpMethod by remember(order.id) { mutableStateOf("USD_EFECTIVO") }
      var qpNoTip by remember(order.id) { mutableStateOf(true) }
      var qpTipPercent by remember(order.id) { mutableIntStateOf(0) }
      var qpReferenceCode by remember(order.id) { mutableStateOf("") }
      val qpTipUsd = if (qpNoTip) 0.0 else (order.totalUsd * qpTipPercent) / 100.0
      val qpGrandUsd = order.totalUsd + qpTipUsd

      AlertDialog(
        onDismissRequest = { orderToQuickPayConfirm = null },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50))
            Spacer(modifier = Modifier.width(8.dp))
            Text("¿Marcar Comanda #${order.orderNumber} Pagada?", fontWeight = FontWeight.Bold, color = palette.textPrimary, fontSize = 16.sp)
          }
        },
        text = {
          Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(
              text = "${order.tableOrDestination} (${order.customerName})",
              color = palette.textPrimary,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Total a cobrar: $${String.format(Locale.US, "%.2f", qpGrandUsd)} USD (${String.format(Locale.US, "%.2f", qpGrandUsd * config.exchangeRateUsdToBs)} Bs)",
              color = palette.accentAmberText,
              fontWeight = FontWeight.Black,
              fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("Método rápido:", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(
                listOf(
                  "USD_EFECTIVO" to "💵 Efectivo $",
                  "PAGO_MOVIL" to "📱 Pago Móvil",
                  "PUNTO_VENTA" to "💳 Punto",
                  "TRANSFERENCIA" to "🏦 Transf.",
                  "ZELLE" to "💠 Zelle"
                )
              ) { (mKey, mLabel) ->
                FilterChip(
                  selected = qpMethod == mKey,
                  onClick = { qpMethod = mKey },
                  label = { Text(mLabel, fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GrillCrimson,
                    selectedLabelColor = Color.White,
                    containerColor = palette.bgChip,
                    labelColor = palette.textPrimary
                  )
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
              value = qpReferenceCode,
              onValueChange = { qpReferenceCode = it },
              label = { Text("Referencia / Comprobante (opcional)", fontSize = 11.5.sp) },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_pay_ref_input"),
              colors = fieldColors,
              singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("Propina (Opcional):", color = palette.accentGreenText, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              item {
                FilterChip(
                  selected = qpNoTip,
                  onClick = {
                    qpNoTip = true
                    qpTipPercent = 0
                  },
                  label = { Text("Sin propina", fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF455A64),
                    selectedLabelColor = Color.White,
                    containerColor = palette.bgChip,
                    labelColor = palette.textPrimary
                  )
                )
              }
              items(listOf(5, 10, 15)) { pct ->
                FilterChip(
                  selected = !qpNoTip && qpTipPercent == pct,
                  onClick = {
                    qpNoTip = false
                    qpTipPercent = pct
                  },
                  label = { Text("+$pct%", fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF2E7D32),
                    selectedLabelColor = Color.White,
                    containerColor = palette.bgChip,
                    labelColor = palette.textPrimary
                  )
                )
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Saldrá de «Por Cobrar» al instante e imprimirá la factura.",
              color = palette.textMuted,
              fontSize = 11.5.sp
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              val currency = if (qpMethod in listOf("PAGO_MOVIL", "PUNTO_VENTA", "TRANSFERENCIA")) "VES" else "USD"
              viewModel.quickMarkOrderAsPaidCash(
                context = context,
                order = order,
                paperWidth = selectedPaperWidth,
                tipUsd = qpTipUsd,
                tipPercent = if (qpNoTip) 0.0 else qpTipPercent.toDouble(),
                noTip = qpNoTip,
                paymentMethod = qpMethod,
                paymentCurrency = currency,
                referenceCode = qpReferenceCode
              )
              orderToQuickPayConfirm = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
            modifier = Modifier.testTag("confirm_quick_pay_button")
          ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sí, Marcar Pagado", fontWeight = FontWeight.Bold, color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { orderToQuickPayConfirm = null }) {
            Text("Cancelar", color = palette.textMuted)
          }
        },
        containerColor = palette.bgCard
      )
    }

    // Modal de Liquidación Completa de Cuentas Acumuladas por Cliente
    debtGroupToSettle?.let { group ->
      var gMethod by remember(group.groupKey) { mutableStateOf("USD_EFECTIVO") }
      AlertDialog(
        onDismissRequest = { debtGroupToSettle = null },
        containerColor = palette.bgCard,
        title = {
          Text("Liquidar Deuda de ${group.customerName}", fontWeight = FontWeight.Bold, color = palette.textPrimary, fontSize = 16.sp)
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Se marcarán como PAGADAS ${group.orders.size} cuenta(s) acumuladas y desaparecerán de esta sección al instante.",
              color = palette.textSecondary,
              fontSize = 12.5.sp
            )
            Text(
              text = String.format(Locale.US, "Total a liquidar: $%.2f USD (%.2f Bs)", group.totalDebtUsd, group.totalDebtBs),
              color = palette.accentAmberText,
              fontWeight = FontWeight.Black,
              fontSize = 15.sp
            )
            Text("Método de pago:", color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(
                listOf(
                  "USD_EFECTIVO" to "💵 Efectivo $",
                  "PAGO_MOVIL" to "📱 Pago Móvil",
                  "PUNTO_VENTA" to "💳 Punto",
                  "TRANSFERENCIA" to "🏦 Transf.",
                  "ZELLE" to "💠 Zelle"
                )
              ) { (mKey, mLabel) ->
                FilterChip(
                  selected = gMethod == mKey,
                  onClick = { gMethod = mKey },
                  label = { Text(mLabel, fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GrillCrimson,
                    selectedLabelColor = Color.White,
                    containerColor = palette.bgChip,
                    labelColor = palette.textPrimary
                  )
                )
              }
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              val currency = if (gMethod in listOf("PAGO_MOVIL", "PUNTO_VENTA", "TRANSFERENCIA")) "VES" else "USD"
              viewModel.settleCustomerDebtGroup(group, paymentMethod = gMethod, paymentCurrency = currency)
              android.widget.Toast.makeText(context, "Deuda de ${group.customerName} liquidada.", android.widget.Toast.LENGTH_SHORT).show()
              debtGroupToSettle = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
            modifier = Modifier.testTag("confirm_settle_group_button")
          ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sí, Liquidar Todo", fontWeight = FontWeight.Bold, color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { debtGroupToSettle = null }) {
            Text("Cancelar", color = palette.textMuted)
          }
        }
      )
    }

    if (showSpecialSheetDialog) {
      SpecialSheetPrinterDialog(
        initialCustomerName = customerName,
        config = config,
        initialPaperWidth = selectedPaperWidth,
        onDismiss = { showSpecialSheetDialog = false },
        onSendToPc = { custName, html, width ->
          viewModel.sendSpecialSheetToPc(custName, html, html, width)
        }
      )
    }

    // Modal de Detalle de Cuenta Pagada (Sin botón de cobro para evitar duplicados)
    paidOrderToView?.let { order ->
      AlertDialog(
        onDismissRequest = { paidOrderToView = null },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accentGreenText)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cuenta Pagada #${order.orderNumber}", fontWeight = FontWeight.Bold, color = palette.textPrimary)
          }
        },
        text = {
          Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
              color = palette.bgBannerGreen,
              border = BorderStroke(1.dp, Color(0xFF4CAF50)),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text("CUENTA LIQUIDADA Y CERRADA", fontWeight = FontWeight.Black, fontSize = 12.sp, color = palette.accentGreenText)
                  Text("Esta cuenta ya fue cobrada y no se puede volver a cobrar.", fontSize = 11.sp, color = palette.textPrimary)
                }
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text("Mesa/Destino: ${order.tableOrDestination}", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text("Cliente: ${order.customerName}", color = palette.textMuted, fontSize = 12.sp)
            if (order.customerPhone.isNotBlank()) {
              Text("Teléfono: ${order.customerPhone}", color = palette.accentBlueText, fontSize = 12.sp)
            }
            Text("Moneda / Método: ${order.paymentMethod.replace("_", " ")} (${order.paymentCurrency.ifBlank { "USD" }})", color = palette.accentAmberText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            if (order.tipUsd > 0) {
              Text("Propina: $${String.format(Locale.US, "%.2f", order.tipUsd)}", color = palette.accentGreenText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            } else if (order.noTip) {
              Text("Propina: No dejó propina", color = palette.textMuted, fontSize = 11.5.sp)
            }
            if (order.referenceCode.isNotBlank()) {
              Text("Referencia: ${order.referenceCode}", color = palette.accentBlueText, fontSize = 12.sp)
            }
            Text("Total Pagado: $${String.format(Locale.US, "%.2f", order.totalUsd + order.tipUsd)} (${String.format(Locale.US, "%.2f", order.totalBs + order.tipBs)} Bs)", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)

            Spacer(modifier = Modifier.height(8.dp))
            Text("Platos consumidos:", color = palette.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            val parsedItems = remember(order.itemsJson) { viewModel.parseCartItems(order.itemsJson) }
            parsedItems.forEach { item ->
              val udsSuffix = if (item.requiredFlavorUnits > 0 && item.selectedFlavors.any { it.count > 0 }) " (${item.requiredFlavorUnits} uds)" else ""
              Text("• ${item.quantity}x ${item.dishName}$udsSuffix ($${String.format(Locale.US, "%.2f", item.priceUsd * item.quantity)})", color = palette.textSecondary, fontSize = 11.5.sp)
              if (item.selectedFlavors.any { it.count > 0 }) {
                Text(
                  text = "   Sabores: " + item.selectedFlavors.filter { it.count > 0 }.joinToString(" / ") { "${it.count} ${it.name}" },
                  color = palette.accentAmberText,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
        },
        confirmButton = {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
              onClick = {
                viewModel.sendOrderReceiptToPc(order, selectedPaperWidth)
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
              modifier = Modifier.testTag("modal_paid_print_pc_button")
            ) {
              Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("PC 15T2U", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 11.5.sp)
            }
            Button(
              onClick = {
                viewModel.reprintPaidOrderReceipt(context, order, selectedPaperWidth)
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238))
            ) {
              Icon(Icons.Default.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Factura", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 11.5.sp)
            }
          }
        },
        dismissButton = {
          TextButton(onClick = { paidOrderToView = null }) {
            Text("Cerrar", color = palette.textPrimary)
          }
        },
        containerColor = palette.bgCard
      )
    }

    // Modal de Confirmación para Eliminar Cuenta (Pruebas o Canceladas)
    orderToDelete?.let { order ->
      AlertDialog(
        onDismissRequest = { orderToDelete = null },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = GrillFireRed)
            Spacer(modifier = Modifier.width(8.dp))
            Text("¿Eliminar Cuenta #${order.orderNumber}?", fontWeight = FontWeight.Bold, color = palette.textPrimary)
          }
        },
        text = {
          Column {
            Text(
              text = "Mesa/Destino: ${order.tableOrDestination} (${order.customerName})",
              color = palette.textPrimary,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Estado: ${if (order.isPaid) "PAGADA" else "POR COBRAR"}",
              color = if (order.isPaid) palette.accentGreenText else palette.accentAmberText,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Esta acción eliminará definitivamente esta cuenta de la base de datos en la nube y de la lista. Ideal para limpiar cuentas de prueba.",
              color = palette.textSecondary,
              fontSize = 12.5.sp
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.deleteOrder(order.id)
              orderToDelete = null
              android.widget.Toast.makeText(context, "Cuenta #${order.orderNumber} eliminada", android.widget.Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = GrillFireRed),
            modifier = Modifier.testTag("confirm_delete_order_button")
          ) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sí, Eliminar Definitivamente", fontWeight = FontWeight.Bold, color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { orderToDelete = null }) {
            Text("Cancelar", color = palette.textMuted)
          }
        },
        containerColor = palette.bgCard
      )
    }

    if (showCustomersDialog) {
      CustomersDirectoryDialog(
        customers = customers,
        initialName = if (customerName.equals("Cliente", ignoreCase = true)) "" else customerName,
        initialPhone = customerPhone,
        initialTable = tableOrDestination,
        onDismiss = { showCustomersDialog = false },
        onSelectCustomer = { selected ->
          viewModel.selectRegisteredCustomer(selected)
          showCustomersDialog = false
        },
        onSaveCustomer = { doc ->
          viewModel.saveCustomer(doc)
        },
        onDeleteCustomer = { customerId ->
          viewModel.deleteCustomer(customerId)
        }
      )
    }
  }
}

@Composable
private fun DishPosCard(
  dish: MenuItemDoc,
  exchangeRate: Double,
  quantityInCart: Int,
  onIncrement: () -> Unit,
  onDecrement: () -> Unit,
  onCustomizeAndAdd: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val priceBs = dish.priceUsd * exchangeRate

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("dish_card_${dish.id}"),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, palette.borderSubtle),
    colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Ícono de parrilla / comida
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(palette.bgCardElevated),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.LocalFireDepartment,
          contentDescription = null,
          tint = GrillFireRed,
          modifier = Modifier.size(28.dp)
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = dish.name,
          fontWeight = FontWeight.Bold,
          fontSize = 14.5.sp,
          color = palette.textPrimary
        )
        if (dish.isConfigurableOptions && dish.requiredOptionUnits > 0) {
          Surface(
            color = palette.bgBannerAmber,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.padding(top = 3.dp)
          ) {
            Text(
              text = "🎛️ Configurable: elegir ${dish.requiredOptionUnits} uds",
              color = palette.accentAmberText,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
          }
        }
        if (dish.description.isNotBlank()) {
          Text(
            text = dish.description,
            fontSize = 11.5.sp,
            color = palette.textMuted,
            maxLines = 2
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = String.format(Locale.US, "$%.2f", dish.priceUsd),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            color = GrillFireRed
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = String.format(Locale.US, "•  %.2f Bs", priceBs),
            fontSize = 12.sp,
            color = palette.accentAmberText,
            fontWeight = FontWeight.SemiBold
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Column(horizontalAlignment = Alignment.End) {
        if (quantityInCart > 0) {
          // Contador rápido en la misma tarjeta: restar / cantidad / sumar
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            IconButton(
              onClick = onDecrement,
              modifier = Modifier
                .size(32.dp)
                .background(palette.bgChip, CircleShape)
                .testTag("decrement_${dish.id}")
            ) {
              Icon(Icons.Default.Remove, contentDescription = "Restar", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
            }
            Text(
              text = "$quantityInCart",
              fontWeight = FontWeight.Black,
              fontSize = 15.sp,
              color = palette.textPrimary,
              modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(
              onClick = onIncrement,
              modifier = Modifier
                .size(32.dp)
                .background(GrillCrimson, CircleShape)
                .testTag("increment_${dish.id}")
            ) {
              Icon(Icons.Default.Add, contentDescription = "Sumar", tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          // Botón secundario para personalizar ingredientes
          IconButton(
            onClick = onCustomizeAndAdd,
            modifier = Modifier
              .size(28.dp)
              .background(palette.bgChip, CircleShape)
              .testTag("customize_button_${dish.id}")
          ) {
            Icon(
              imageVector = Icons.Default.Tune,
              contentDescription = "Personalizar ingredientes",
              tint = palette.textMuted,
              modifier = Modifier.size(15.dp)
            )
          }
        } else {
          // Si no está en el carrito, mostrar botón rápido de añadir y botón de personalizar
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onCustomizeAndAdd,
              modifier = Modifier
                .size(34.dp)
                .background(palette.bgChip, CircleShape)
                .testTag("customize_button_${dish.id}")
            ) {
              Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "Personalizar ingredientes",
                tint = palette.textPrimary,
                modifier = Modifier.size(17.dp)
              )
            }
            IconButton(
              onClick = onIncrement,
              modifier = Modifier
                .size(36.dp)
                .background(GrillCrimson, CircleShape)
                .testTag("quick_add_${dish.id}")
            ) {
              Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Agregar rápido",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ItemCustomizerDialog(
  dish: MenuItemDoc,
  recipe: List<IngredientRequirement>,
  extras: List<MenuItemExtra>,
  flavorAvailabilities: List<FlavorOptionAvailability> = emptyList(),
  exchangeRate: Double,
  onDismiss: () -> Unit,
  onConfirm: (
    quantity: Int,
    excluded: List<String>,
    selectedExtras: List<MenuItemExtra>,
    selectedFlavors: List<SelectedFlavorOption>,
    notes: String
  ) -> Unit
) {
  val palette = LocalParrillaColors.current
  var quantity by remember { mutableIntStateOf(1) }
  val excludedList = remember { mutableStateListOf<String>() }
  val selectedExtrasIndices = remember { mutableStateListOf<Int>() }
  val flavorCounts = remember(dish.id) { mutableStateMapOf<String, Int>() }
  var specialNotes by remember { mutableStateOf("") }

  val isConfigurable = dish.isConfigurableOptions && dish.requiredOptionUnits > 0
  val requiredUnits = if (isConfigurable) dish.requiredOptionUnits.coerceAtLeast(1) else 0
  val availableFlavors = remember(flavorAvailabilities) { flavorAvailabilities.filter { it.isAvailable } }
  val exhaustedFlavorsCount = (flavorAvailabilities.size - availableFlavors.size).coerceAtLeast(0)
  val selectedFlavorsSum = availableFlavors.sumOf { flavorCounts[it.option.name] ?: 0 }
  val remainingUnits = (requiredUnits - selectedFlavorsSum).coerceAtLeast(0)
  val flavorsComplete = !isConfigurable || (availableFlavors.isNotEmpty() && selectedFlavorsSum == requiredUnits)
  val canIncrementPortion = availableFlavors.all { avail ->
    val c = flavorCounts[avail.option.name] ?: 0
    c == 0 || avail.maxUnits == Int.MAX_VALUE || c * (quantity + 1) <= avail.maxUnits
  }

  val extrasTotalUsd = selectedExtrasIndices.sumOf { idx -> extras.getOrNull(idx)?.priceUsd ?: 0.0 }
  val unitPriceUsd = dish.priceUsd + extrasTotalUsd

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("item_customizer_dialog"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgCard)
    ) {
      Column(
        modifier = Modifier
          .padding(16.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = dish.name,
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
              color = palette.textPrimary
            )
            Text(
              text = String.format(Locale.US, "$%.2f  •  %.2f Bs c/u", unitPriceUsd, unitPriceUsd * exchangeRate),
              fontSize = 12.5.sp,
              color = palette.accentAmberText,
              fontWeight = FontWeight.Bold
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary)
          }
        }

        if (isConfigurable) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            color = if (selectedFlavorsSum == requiredUnits) palette.bgBannerGreen else palette.bgBannerAmber,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
              1.dp,
              if (selectedFlavorsSum == requiredUnits) GreenSuccess else AmberWarning
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("flavor_selector_banner")
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Elige $requiredUnits unidades: $selectedFlavorsSum/$requiredUnits seleccionadas",
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 13.sp,
                  color = if (selectedFlavorsSum == requiredUnits) palette.accentGreenText else palette.accentAmberText
                )
                Text(
                  text = if (selectedFlavorsSum == requiredUnits) "✓ Completo" else "Faltan $remainingUnits",
                  fontWeight = FontWeight.Black,
                  fontSize = 11.5.sp,
                  color = if (selectedFlavorsSum == requiredUnits) palette.accentGreenText else GrillFireRed
                )
              }
              if (exhaustedFlavorsCount > 0) {
                Text(
                  text = "⛔ $exhaustedFlavorsCount sabor(es) oculto(s) por insumo agotado",
                  fontSize = 10.5.sp,
                  color = palette.accentRedText,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          if (availableFlavors.isEmpty()) {
            Text(
              text = "No hay sabores disponibles con existencia en inventario para este plato.",
              fontSize = 12.sp,
              color = palette.accentRedText,
              fontWeight = FontWeight.Bold
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              availableFlavors.forEach { avail ->
                val opt = avail.option
                val cur = flavorCounts[opt.name] ?: 0
                val maxPerPortion = if (avail.maxUnits == Int.MAX_VALUE) {
                  Int.MAX_VALUE
                } else {
                  (avail.maxUnits / quantity.coerceAtLeast(1))
                }
                val canPlus = remainingUnits > 0 && cur < maxPerPortion
                Surface(
                  color = if (cur > 0) palette.bgCardElevated else palette.bgSurface,
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, if (cur > 0) AmberWarning else palette.borderSubtle),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = opt.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = palette.textPrimary
                      )
                      val stockLabel = if (avail.maxUnits == Int.MAX_VALUE) {
                        opt.supplyName.ifBlank { "Disponible" }
                      } else {
                        "${opt.supplyName} • Máx ${avail.maxUnits} uds"
                      }
                      Text(
                        text = stockLabel,
                        fontSize = 10.5.sp,
                        color = palette.textMuted
                      )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      IconButton(
                        onClick = { if (cur > 0) flavorCounts[opt.name] = cur - 1 },
                        enabled = cur > 0,
                        modifier = Modifier
                          .size(36.dp)
                          .background(if (cur > 0) palette.bgChip else palette.bgChip.copy(alpha = 0.4f), CircleShape)
                          .testTag("flavor_minus_${opt.name}")
                      ) {
                        Icon(Icons.Default.Remove, contentDescription = "Restar ${opt.name}", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                      }
                      Text(
                        text = "$cur",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = if (cur > 0) palette.accentAmberText else palette.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                      )
                      IconButton(
                        onClick = { if (canPlus) flavorCounts[opt.name] = cur + 1 },
                        enabled = canPlus,
                        modifier = Modifier
                          .size(36.dp)
                          .background(if (canPlus) GrillCrimson else palette.bgChip.copy(alpha = 0.4f), CircleShape)
                          .testTag("flavor_plus_${opt.name}")
                      ) {
                        Icon(
                          Icons.Default.Add,
                          contentDescription = "Sumar ${opt.name}",
                          tint = if (canPlus) Color.White else palette.textMuted,
                          modifier = Modifier.size(16.dp)
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = "Personalizar Insumos (Desmarca para excluir del plato y stock):",
          fontSize = 12.sp,
          color = palette.textSecondary,
          fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Lista de Ingredientes de la Receta
        if (recipe.isEmpty()) {
          Text(
            text = "Este ítem no tiene ingredientes base configurados.",
            fontSize = 11.5.sp,
            color = palette.textMuted
          )
        } else {
          recipe.forEach { ing ->
            val isIncluded = !excludedList.contains(ing.supplyName)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (isIncluded) excludedList.add(ing.supplyName) else excludedList.remove(ing.supplyName)
                }
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Checkbox(
                checked = isIncluded,
                onCheckedChange = { checked ->
                  if (!checked) excludedList.add(ing.supplyName) else excludedList.remove(ing.supplyName)
                },
                colors = CheckboxDefaults.colors(
                  checkedColor = GrillCrimson,
                  uncheckedColor = palette.textMuted,
                  checkmarkColor = Color.White
                )
              )
              Spacer(modifier = Modifier.width(4.dp))
              Column {
                Text(
                  text = if (isIncluded) ing.supplyName else "SIN ${ing.supplyName.uppercase()} (No descontar)",
                  fontSize = 13.sp,
                  color = if (isIncluded) palette.textPrimary else palette.accentRedText,
                  fontWeight = if (isIncluded) FontWeight.Normal else FontWeight.Bold
                )
                Text(
                  text = "${ing.quantityRequired} ${ing.unit}" + if (!ing.isRemovable) " (Base)" else "",
                  fontSize = 10.5.sp,
                  color = palette.textMuted
                )
              }
            }
          }
        }

        if (extras.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Extras Opcionales (Se suman al precio y descuentan stock si aplica):",
            fontSize = 12.sp,
            color = palette.accentAmberText,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(4.dp))
          extras.forEachIndexed { idx, extra ->
            val isSelected = selectedExtrasIndices.contains(idx)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  if (isSelected) selectedExtrasIndices.remove(idx) else selectedExtrasIndices.add(idx)
                }
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
              ) {
                Checkbox(
                  checked = isSelected,
                  onCheckedChange = { checked ->
                    if (checked) {
                      if (!selectedExtrasIndices.contains(idx)) selectedExtrasIndices.add(idx)
                    } else {
                      selectedExtrasIndices.remove(idx)
                    }
                  },
                  colors = CheckboxDefaults.colors(
                    checkedColor = AmberWarning,
                    uncheckedColor = palette.textMuted,
                    checkmarkColor = Color.Black
                  )
                )
                Column {
                  Text(
                    text = "+ ${extra.name}",
                    fontSize = 13.sp,
                    color = if (isSelected) palette.accentAmberText else palette.textPrimary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                  )
                  if (extra.supplyName.isNotBlank() && extra.quantityRequired > 0) {
                    Text(
                      text = "Descuenta: ${extra.quantityRequired} ${extra.unit} de ${extra.supplyName}",
                      fontSize = 10.sp,
                      color = palette.accentBlueText
                    )
                  }
                }
              }
              Text(
                text = String.format(Locale.US, "+$%.2f", extra.priceUsd),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accentGreenText
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Instrucción especial para cocina
        OutlinedTextField(
          value = specialNotes,
          onValueChange = { specialNotes = it },
          label = { Text("Instrucción para cocina (ej. Término 3/4)") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dish_special_notes_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillCrimson,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
          ),
          singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Selector de Cantidad
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Cantidad:", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { if (quantity > 1) quantity-- },
              modifier = Modifier
                .size(32.dp)
                .background(palette.bgChip, CircleShape)
            ) {
              Icon(Icons.Default.Remove, contentDescription = "Menos", tint = palette.textPrimary)
            }
            Text(
              text = "$quantity",
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
              modifier = Modifier.padding(horizontal = 14.dp)
            )
            IconButton(
              onClick = { if (canIncrementPortion) quantity++ },
              enabled = canIncrementPortion,
              modifier = Modifier
                .size(32.dp)
                .background(if (canIncrementPortion) GrillCrimson else palette.bgChip.copy(alpha = 0.4f), CircleShape)
            ) {
              Icon(Icons.Default.Add, contentDescription = "Más", tint = Color.White)
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
          enabled = flavorsComplete,
          onClick = {
            val chosenExtras = selectedExtrasIndices.mapNotNull { extras.getOrNull(it) }
            val chosenFlavors = availableFlavors.mapNotNull { avail ->
              val c = flavorCounts[avail.option.name] ?: 0
              if (c > 0) {
                SelectedFlavorOption(
                  name = avail.option.name,
                  count = c,
                  supplyId = avail.option.supplyId,
                  supplyName = avail.option.supplyName,
                  quantityRequired = avail.option.quantityRequired,
                  unit = avail.option.unit
                )
              } else null
            }
            onConfirm(quantity, excludedList.toList(), chosenExtras, chosenFlavors, specialNotes)
          },
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .testTag("confirm_custom_item_button"),
          colors = ButtonDefaults.buttonColors(
            containerColor = GrillCrimson,
            disabledContainerColor = palette.bgChip
          ),
          shape = RoundedCornerShape(23.dp)
        ) {
          Text(
            text = if (!flavorsComplete) {
              "Faltan $remainingUnits unidad(es) ($selectedFlavorsSum/$requiredUnits)"
            } else {
              String.format(Locale.US, "Agregar al Pedido ($%.2f)", unitPriceUsd * quantity)
            },
            fontWeight = FontWeight.Bold,
            color = if (flavorsComplete) Color.White else palette.textMuted
          )
        }
      }
    }
  }
}

@Composable
private fun CartSheetContent(
  cart: List<CartOrderItem>,
  exchangeRate: Double,
  customerName: String,
  customerPhone: String,
  tableOrDestination: String,
  onCustomerNameChange: (String) -> Unit,
  onCustomerPhoneChange: (String) -> Unit,
  onTableChange: (String) -> Unit,
  onOpenCustomers: () -> Unit,
  onUpdateQuantity: (Int, Int) -> Unit,
  onClearCart: () -> Unit,
  onSendToKitchenFast: () -> Unit,
  onProceedToCheckout: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val totalUsd = cart.sumOf { it.priceUsd * it.quantity }
  val totalBs = totalUsd * exchangeRate
  val tables = listOf("Mesa 1", "Mesa 2", "Mesa 3", "Mesa 4", "Para Llevar", "Delivery", "Barra")

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(16.dp)
      .testTag("cart_sheet_content")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Resumen del Pedido",
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = palette.textPrimary
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onOpenCustomers) {
          Icon(Icons.Default.People, contentDescription = null, tint = palette.accentBlueText, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Clientes", color = palette.accentBlueText, fontSize = 12.sp)
        }
        IconButton(onClick = onClearCart, modifier = Modifier.testTag("clear_cart_button")) {
          Icon(Icons.Default.Delete, contentDescription = "Vaciar", tint = palette.accentRedText)
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Cliente y Teléfono
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = customerName,
        onValueChange = onCustomerNameChange,
        label = { Text("Cliente") },
        modifier = Modifier
          .weight(1f)
          .testTag("cart_customer_name_input"),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = GrillCrimson,
          unfocusedBorderColor = palette.borderSubtle,
          focusedTextColor = palette.textPrimary,
          unfocusedTextColor = palette.textPrimary
        ),
        singleLine = true
      )
      OutlinedTextField(
        value = customerPhone,
        onValueChange = onCustomerPhoneChange,
        label = { Text("Teléfono") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier
          .weight(1f)
          .testTag("cart_customer_phone_input"),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = GrillCrimson,
          unfocusedBorderColor = palette.borderSubtle,
          focusedTextColor = palette.textPrimary,
          unfocusedTextColor = palette.textPrimary
        ),
        singleLine = true
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      items(tables) { table ->
        val isSel = tableOrDestination == table
        Surface(
          color = if (isSel) GrillCrimson else palette.bgChip,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.clickable { onTableChange(table) }
        ) {
          Text(
            text = table,
            fontSize = 12.sp,
            color = if (isSel) Color.White else palette.textPrimary,
            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Lista de ítems en carrito
    LazyColumn(
      modifier = Modifier
        .fillMaxWidth()
        .height(200.dp)
    ) {
      itemsIndexed(cart) { idx, item ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (item.requiredFlavorUnits > 0 && item.selectedFlavors.any { it.count > 0 }) {
                "${item.dishName} (${item.requiredFlavorUnits} uds)"
              } else {
                item.dishName
              },
              fontWeight = FontWeight.Bold,
              fontSize = 13.5.sp,
              color = palette.textPrimary
            )
            Text(
              text = String.format(Locale.US, "$%.2f c/u", item.priceUsd),
              fontSize = 11.sp,
              color = palette.textMuted
            )
            if (item.selectedFlavors.any { it.count > 0 }) {
              Text(
                text = item.selectedFlavors.filter { it.count > 0 }.joinToString("  •  ") { "${it.count} ${it.name}" },
                color = palette.accentAmberText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
            if (item.excludedIngredientNames.isNotEmpty()) {
              Text(
                text = "Sin: ${item.excludedIngredientNames.joinToString(", ")}",
                color = palette.accentRedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
              )
            }
            if (item.specialInstructions.isNotBlank()) {
              Text(
                text = "Nota: ${item.specialInstructions}",
                color = palette.accentAmberText,
                fontSize = 11.sp
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onUpdateQuantity(idx, item.quantity - 1) },
              modifier = Modifier.size(28.dp)
            ) {
              Icon(Icons.Default.Remove, contentDescription = null, tint = palette.textPrimary)
            }
            Text(
              text = "${item.quantity}",
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(
              onClick = { onUpdateQuantity(idx, item.quantity + 1) },
              modifier = Modifier.size(28.dp)
            ) {
              Icon(Icons.Default.Add, contentDescription = null, tint = palette.textPrimary)
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Total
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text("Total a Pagar:", color = palette.textMuted, fontSize = 12.sp)
        Text(
          text = String.format(Locale.US, "$%.2f", totalUsd),
          fontSize = 20.sp,
          fontWeight = FontWeight.Black,
          color = palette.textPrimary
        )
      }
      Text(
        text = String.format(Locale.US, "%.2f Bs", totalBs),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = palette.accentAmberText
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Button(
        onClick = onSendToKitchenFast,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("cart_sheet_kitchen_button"),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD84315)),
        shape = RoundedCornerShape(24.dp)
      ) {
        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("⚡ A Cocina", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp)
      }

      Button(
        onClick = onProceedToCheckout,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("cart_proceed_checkout_button"),
        colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
        shape = RoundedCornerShape(24.dp)
      ) {
        Icon(Icons.Default.Payment, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Cobrar", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
      }
    }
  }
}

private data class CheckoutDialogResult(
  val method: String,
  val currency: String,
  val usdPaid: Double,
  val pagoMovilBs: Double,
  val puntoVentaBs: Double,
  val transferBs: Double,
  val tipUsd: Double,
  val tipPercent: Double,
  val noTip: Boolean,
  val ref: String,
  val notes: String,
  val paperWidth: PaperWidth
)

@Composable
private fun CheckoutMultiCurrencyDialog(
  totalUsd: Double,
  exchangeRate: Double,
  customerName: String,
  tableOrDestination: String,
  initialPaperWidth: PaperWidth = PaperWidth.WIDTH_58MM,
  onDismiss: () -> Unit,
  onConfirmCheckout: (CheckoutDialogResult) -> Unit
) {
  FlexibleCheckoutDialogContent(
    dialogTitle = "Cobro de Pedido",
    subtitle = "$tableOrDestination • $customerName",
    totalUsd = totalUsd,
    exchangeRate = exchangeRate,
    initialPaperWidth = initialPaperWidth,
    isAlreadyPaid = false,
    confirmButtonLabel = "Confirmar e Imprimir",
    onDismiss = onDismiss,
    onEditOrder = null,
    onRequestCancel = null,
    onConfirm = onConfirmCheckout
  )
}

@Composable
private fun SettlePaymentDialog(
  order: OrderDoc,
  exchangeRate: Double,
  initialPaperWidth: PaperWidth = PaperWidth.WIDTH_58MM,
  onDismiss: () -> Unit,
  onEditOrder: (() -> Unit)? = null,
  onRequestCancel: (() -> Unit)? = null,
  onConfirmSettle: (CheckoutDialogResult) -> Unit
) {
  FlexibleCheckoutDialogContent(
    dialogTitle = "Cobro de Cuenta Abierta",
    subtitle = "Comanda #${order.orderNumber} • ${order.tableOrDestination} (${order.customerName})",
    totalUsd = order.totalUsd,
    exchangeRate = if (order.exchangeRate > 0) order.exchangeRate else exchangeRate,
    initialPaperWidth = initialPaperWidth,
    isAlreadyPaid = order.isPaid,
    confirmButtonLabel = "💳 Registrar Pago e Imprimir",
    onDismiss = onDismiss,
    onEditOrder = onEditOrder,
    onRequestCancel = onRequestCancel,
    onConfirm = onConfirmSettle
  )
}

@Composable
private fun FlexibleCheckoutDialogContent(
  dialogTitle: String,
  subtitle: String,
  totalUsd: Double,
  exchangeRate: Double,
  initialPaperWidth: PaperWidth,
  isAlreadyPaid: Boolean,
  confirmButtonLabel: String,
  onDismiss: () -> Unit,
  onEditOrder: (() -> Unit)?,
  onRequestCancel: (() -> Unit)?,
  onConfirm: (CheckoutDialogResult) -> Unit
) {
  val palette = LocalParrillaColors.current
  var noTip by remember { mutableStateOf(false) }
  var tipPercentText by remember { mutableStateOf("0") }
  var tipUsdText by remember { mutableStateOf("0.00") }

  val tipUsdVal = if (noTip) 0.0 else (tipUsdText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
  val tipPercentVal = if (noTip) 0.0 else (tipPercentText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
  val grandTotalUsd = totalUsd + tipUsdVal
  val grandTotalBs = grandTotalUsd * exchangeRate

  var currency by remember { mutableStateOf("USD") }
  var paymentMethod by remember { mutableStateOf("USD_EFECTIVO") }
  var usdPaidText by remember { mutableStateOf(String.format(Locale.US, "%.2f", grandTotalUsd)) }
  var pagoMovilBsText by remember { mutableStateOf("0") }
  var puntoVentaBsText by remember { mutableStateOf("0") }
  var transferBsText by remember { mutableStateOf("0") }
  var referenceCode by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var selectedPaperWidth by remember { mutableStateOf(initialPaperWidth) }
  var isSubmitting by remember { mutableStateOf(false) }

  fun syncAmounts(nextMethod: String, nextCurrency: String, nextGrandUsd: Double) {
    val nextGrandBs = nextGrandUsd * exchangeRate
    when (nextMethod) {
      "USD_EFECTIVO", "ZELLE" -> {
        usdPaidText = String.format(Locale.US, "%.2f", nextGrandUsd)
        pagoMovilBsText = "0"; puntoVentaBsText = "0"; transferBsText = "0"
      }
      "PAGO_MOVIL" -> {
        usdPaidText = "0"
        pagoMovilBsText = String.format(Locale.US, "%.2f", nextGrandBs)
        puntoVentaBsText = "0"; transferBsText = "0"
      }
      "PUNTO_VENTA" -> {
        usdPaidText = "0"; pagoMovilBsText = "0"
        puntoVentaBsText = String.format(Locale.US, "%.2f", nextGrandBs)
        transferBsText = "0"
      }
      "TRANSFERENCIA" -> {
        if (nextCurrency == "VES") {
          usdPaidText = "0"; pagoMovilBsText = "0"; puntoVentaBsText = "0"
          transferBsText = String.format(Locale.US, "%.2f", nextGrandBs)
        } else {
          usdPaidText = String.format(Locale.US, "%.2f", nextGrandUsd)
          pagoMovilBsText = "0"; puntoVentaBsText = "0"; transferBsText = "0"
        }
      }
    }
  }

  val dialogFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GrillCrimson,
    unfocusedBorderColor = palette.borderSubtle,
    focusedTextColor = palette.textPrimary,
    unfocusedTextColor = palette.textPrimary
  )

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("checkout_dialog"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgCard)
    ) {
      Column(
        modifier = Modifier
          .padding(16.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(dialogTitle, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = palette.textPrimary)
            Text(subtitle, fontSize = 12.sp, color = palette.textMuted)
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onEditOrder != null) {
              IconButton(
                onClick = onEditOrder,
                modifier = Modifier.size(32.dp).background(palette.bgChip, CircleShape)
              ) {
                Icon(Icons.Default.Edit, contentDescription = "Modificar", tint = palette.accentBlueText, modifier = Modifier.size(16.dp))
              }
            }
            if (onRequestCancel != null) {
              IconButton(
                onClick = onRequestCancel,
                modifier = Modifier.size(32.dp).background(palette.bgBannerRed, CircleShape)
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Cancelar", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
              }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary)
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isAlreadyPaid) {
          Surface(
            color = palette.bgBannerGreen,
            border = BorderStroke(1.dp, Color(0xFF4CAF50)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
          ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("CUENTA YA PAGADA", fontWeight = FontWeight.Black, fontSize = 12.sp, color = palette.accentGreenText)
            }
          }
        }

        // Resumen Consumo + Propina + Total
        Surface(
          color = palette.bgCardElevated,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Consumo Neto:", color = palette.textSecondary, fontSize = 12.sp)
              Text(String.format(Locale.US, "$%.2f USD", totalUsd), color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                text = if (noTip) "Propina (No dejó):" else "Propina (${String.format(Locale.US, "%.0f", tipPercentVal)}%):",
                color = if (noTip) palette.textMuted else palette.accentGreenText,
                fontSize = 12.sp
              )
              Text(
                text = String.format(Locale.US, "+$%.2f USD", tipUsdVal),
                color = if (noTip) palette.textMuted else palette.accentGreenText,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column {
                Text("Total a Cobrar", color = palette.textMuted, fontSize = 11.sp)
                Text(String.format(Locale.US, "$%.2f USD", grandTotalUsd), fontWeight = FontWeight.Black, fontSize = 18.sp, color = palette.textPrimary)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(String.format(Locale.US, "Tasa: %.2f Bs/$", exchangeRate), color = palette.accentAmberText, fontSize = 10.5.sp)
                Text(String.format(Locale.US, "%.2f Bs", grandTotalBs), fontWeight = FontWeight.Black, fontSize = 17.sp, color = palette.accentAmberText)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sección Propina Opcional y Configurable
        Surface(
          color = palette.bgBannerGreen,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, Color(0xFF2E7D32).copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("💚 Propina (Opcional)", color = palette.accentGreenText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable {
                  noTip = !noTip
                  if (noTip) {
                    tipPercentText = "0"; tipUsdText = "0.00"
                    syncAmounts(paymentMethod, currency, totalUsd)
                  }
                }
              ) {
                Checkbox(
                  checked = noTip,
                  onCheckedChange = { checked ->
                    noTip = checked
                    if (checked) {
                      tipPercentText = "0"; tipUsdText = "0.00"
                      syncAmounts(paymentMethod, currency, totalUsd)
                    }
                  },
                  colors = CheckboxDefaults.colors(checkedColor = GrillCrimson)
                )
                Text("No dejó propina", color = palette.textPrimary, fontSize = 11.5.sp)
              }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(listOf(0, 5, 10, 15)) { pct ->
                FilterChip(
                  selected = !noTip && kotlin.math.round(tipPercentVal).toInt() == pct && pct > 0,
                  onClick = {
                    noTip = false
                    tipPercentText = pct.toString()
                    val tUsd = (totalUsd * pct) / 100.0
                    tipUsdText = String.format(Locale.US, "%.2f", tUsd)
                    syncAmounts(paymentMethod, currency, totalUsd + tUsd)
                  },
                  label = { Text(if (pct == 0) "Limpiar $0" else "$pct%", fontSize = 11.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF2E7D32),
                    selectedLabelColor = Color.White,
                    containerColor = palette.bgChip,
                    labelColor = palette.textPrimary
                  )
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedTextField(
                value = tipPercentText,
                onValueChange = { v ->
                  noTip = false
                  tipPercentText = v
                  val p = (v.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                  val tUsd = (totalUsd * p) / 100.0
                  tipUsdText = String.format(Locale.US, "%.2f", tUsd)
                  syncAmounts(paymentMethod, currency, totalUsd + tUsd)
                },
                enabled = !noTip,
                label = { Text("% Propina", fontSize = 11.sp) },
                modifier = Modifier.weight(1f).testTag("tip_percent_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GreenSuccess, focusedTextColor = palette.textPrimary, unfocusedTextColor = palette.textPrimary)
              )
              OutlinedTextField(
                value = tipUsdText,
                onValueChange = { v ->
                  noTip = false
                  tipUsdText = v
                  val tUsd = (v.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                  val p = if (totalUsd > 0) (tUsd / totalUsd) * 100.0 else 0.0
                  tipPercentText = String.format(Locale.US, "%.1f", p)
                  syncAmounts(paymentMethod, currency, totalUsd + tUsd)
                },
                enabled = !noTip,
                label = { Text("Propina $ USD", fontSize = 11.sp) },
                modifier = Modifier.weight(1f).testTag("tip_usd_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GreenSuccess, focusedTextColor = palette.textPrimary, unfocusedTextColor = palette.textPrimary)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Selector de Moneda (Solo Dólares USD, Bolívares Bs o Mixto)
        Text("Moneda (USD o Bolívares):", fontSize = 11.5.sp, color = palette.textSecondary, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf("USD", "VES", "MIXTO")) { c ->
            FilterChip(
              selected = currency == c,
              onClick = {
                currency = c
                when (c) {
                  "VES" -> {
                    val m = if (paymentMethod in listOf("USD_EFECTIVO", "ZELLE", "MIXTO")) "PAGO_MOVIL" else paymentMethod
                    paymentMethod = m
                    syncAmounts(m, c, grandTotalUsd)
                  }
                  "MIXTO" -> paymentMethod = "MIXTO"
                  else -> {
                    val m = if (paymentMethod in listOf("PAGO_MOVIL", "PUNTO_VENTA", "MIXTO")) "USD_EFECTIVO" else paymentMethod
                    paymentMethod = m
                    syncAmounts(m, c, grandTotalUsd)
                  }
                }
              },
              label = {
                Text(
                  when (c) {
                    "USD" -> "Dólares ($ USD)"
                    "VES" -> "Bolívares (Bs)"
                    else -> "Mixto ($ + Bs)"
                  },
                  fontSize = 11.sp
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Color(0xFF0284C7),
                selectedLabelColor = Color.White,
                containerColor = palette.bgChip,
                labelColor = palette.textPrimary
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Métodos de Pago Flexibles
        Text("Método de Pago:", fontSize = 11.5.sp, color = palette.textSecondary, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(
            listOf(
              "USD_EFECTIVO" to "💵 Efectivo $",
              "PAGO_MOVIL" to "📱 Pago Móvil (Bs)",
              "PUNTO_VENTA" to "💳 Punto (Bs)",
              "TRANSFERENCIA" to "🏦 Transf.",
              "ZELLE" to "💠 Zelle ($)",
              "MIXTO" to "🔄 Mixto ($ + Bs)"
            )
          ) { (key, label) ->
            FilterChip(
              selected = paymentMethod == key,
              onClick = {
                paymentMethod = key
                val nextCur = when (key) {
                  "PAGO_MOVIL", "PUNTO_VENTA" -> "VES"
                  "USD_EFECTIVO", "ZELLE" -> "USD"
                  "MIXTO" -> "MIXTO"
                  else -> currency
                }
                currency = nextCur
                syncAmounts(key, nextCur, grandTotalUsd)
              },
              label = { Text(label, fontSize = 11.sp) },
              modifier = Modifier.testTag("method_$key"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = GrillCrimson,
                selectedLabelColor = Color.White,
                containerColor = palette.bgChip,
                labelColor = palette.textPrimary
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Campos según método/moneda (Solo USD y Bs)
        if (paymentMethod in listOf("USD_EFECTIVO", "ZELLE", "MIXTO") || (paymentMethod == "TRANSFERENCIA" && currency != "VES")) {
          OutlinedTextField(
            value = usdPaidText,
            onValueChange = { usdPaidText = it },
            label = { Text(if (paymentMethod == "ZELLE") "Monto Zelle ($ USD)" else "Monto Efectivo ($ USD)") },
            modifier = Modifier.fillMaxWidth().testTag("input_usd_paid"),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = dialogFieldColors
          )
          Spacer(modifier = Modifier.height(6.dp))
        }
        if (paymentMethod in listOf("PAGO_MOVIL", "MIXTO")) {
          OutlinedTextField(
            value = pagoMovilBsText,
            onValueChange = { pagoMovilBsText = it },
            label = { Text("Pago Móvil (Bs)") },
            modifier = Modifier.fillMaxWidth().testTag("input_pagomovil_bs"),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = dialogFieldColors
          )
          Spacer(modifier = Modifier.height(6.dp))
        }
        if (paymentMethod in listOf("PUNTO_VENTA", "MIXTO")) {
          OutlinedTextField(
            value = puntoVentaBsText,
            onValueChange = { puntoVentaBsText = it },
            label = { Text("Punto de Venta (Bs)") },
            modifier = Modifier.fillMaxWidth().testTag("input_puntoventa_bs"),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = dialogFieldColors
          )
          Spacer(modifier = Modifier.height(6.dp))
        }
        if ((paymentMethod == "TRANSFERENCIA" && currency == "VES") || paymentMethod == "MIXTO") {
          OutlinedTextField(
            value = transferBsText,
            onValueChange = { transferBsText = it },
            label = { Text("Transferencia Bancaria (Bs)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = dialogFieldColors
          )
          Spacer(modifier = Modifier.height(6.dp))
        }

        OutlinedTextField(
          value = referenceCode,
          onValueChange = { referenceCode = it },
          label = { Text("Referencia / Lote / Banco (opcional)") },
          modifier = Modifier.fillMaxWidth().testTag("input_reference_code"),
          singleLine = true,
          colors = dialogFieldColors
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Formato de Ticket:", fontSize = 11.sp, color = palette.textMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = selectedPaperWidth == PaperWidth.WIDTH_58MM,
              onClick = { selectedPaperWidth = PaperWidth.WIDTH_58MM },
              label = { Text("58mm", fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = GrillCrimson,
                selectedLabelColor = Color.White,
                containerColor = palette.bgChip,
                labelColor = palette.textPrimary
              )
            )
            FilterChip(
              selected = selectedPaperWidth == PaperWidth.WIDTH_80MM,
              onClick = { selectedPaperWidth = PaperWidth.WIDTH_80MM },
              label = { Text("80mm", fontSize = 11.sp) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = GrillCrimson,
                selectedLabelColor = Color.White,
                containerColor = palette.bgChip,
                labelColor = palette.textPrimary
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
          enabled = !isSubmitting && !isAlreadyPaid,
          onClick = {
            if (isSubmitting || isAlreadyPaid) return@Button
            isSubmitting = true
            val usdVal = usdPaidText.toDoubleOrNull() ?: 0.0
            val pmVal = pagoMovilBsText.toDoubleOrNull() ?: 0.0
            val pvVal = puntoVentaBsText.toDoubleOrNull() ?: 0.0
            val trVal = transferBsText.toDoubleOrNull() ?: 0.0

            onConfirm(
              CheckoutDialogResult(
                method = paymentMethod,
                currency = currency,
                usdPaid = usdVal,
                pagoMovilBs = pmVal,
                puntoVentaBs = pvVal,
                transferBs = trVal,
                tipUsd = tipUsdVal,
                tipPercent = tipPercentVal,
                noTip = noTip,
                ref = referenceCode,
                notes = notes,
                paperWidth = selectedPaperWidth
              )
            )
          },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("confirm_checkout_button"),
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          shape = RoundedCornerShape(25.dp)
        ) {
          Icon(Icons.Default.Print, contentDescription = null, tint = Color.White)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (isAlreadyPaid) "Cuenta ya Pagada" else "$confirmButtonLabel ($${String.format(Locale.US, "%.2f", grandTotalUsd)})",
            fontWeight = FontWeight.Bold,
            color = Color.White,
            fontSize = 13.5.sp
          )
        }
      }
    }
  }
}

/**
 * Diálogo de Edición de Cuenta Abierta:
 * Permite al cajero agregar bebidas, platos o modificar cantidades a una comanda abierta
 * antes de que el cliente pida la cuenta final.
 */
@Composable
private fun EditOpenOrderDialog(
  order: OrderDoc,
  menuItems: List<MenuItemDoc>,
  supplies: List<SupplyDoc>,
  exchangeRate: Double,
  parseCartItems: (String) -> List<CartOrderItem>,
  parseIngredients: (String) -> List<IngredientRequirement>,
  parseExtras: (String) -> List<MenuItemExtra>,
  getFlavorAvailabilities: (MenuItemDoc) -> List<FlavorOptionAvailability>,
  onDismiss: () -> Unit,
  onSave: (
    updatedItems: List<CartOrderItem>,
    newTotalUsd: Double,
    newTotalBs: Double,
    newlyAddedItems: List<CartOrderItem>,
    removedItems: List<CartOrderItem>
  ) -> Unit,
  onRequestCancel: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val initialItems = remember(order.itemsJson) { parseCartItems(order.itemsJson) }

  val currentItems = remember {
    mutableStateListOf<CartOrderItem>().apply { addAll(initialItems) }
  }

  var selectedCatalogCategory by remember { mutableStateOf("Bebidas") }
  val catalogCategories = listOf("Bebidas", "Parrillas", "Pizzas", "Hamburguesas & Pepitos", "Combos", "Entradas & Guarniciones")
  var configuringDishToAdd by remember { mutableStateOf<MenuItemDoc?>(null) }

  val currentTotalUsd = currentItems.sumOf { it.priceUsd * it.quantity }
  val currentTotalBs = currentTotalUsd * exchangeRate

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .height(580.dp)
        .testTag("edit_open_order_dialog"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgCard)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp)
      ) {
        // Cabecera
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = "Modificar Cuenta Abierta",
              fontWeight = FontWeight.Black,
              fontSize = 17.sp,
              color = palette.textPrimary
            )
            Text(
              text = "Comanda #${order.orderNumber} • ${order.tableOrDestination} (${order.customerName})",
              fontSize = 12.sp,
              color = palette.accentBlueText,
              fontWeight = FontWeight.Bold
            )
          }

          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary)
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Total dinámico
        Surface(
          color = palette.bgCardElevated,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Total Cuenta:", color = palette.textMuted, fontSize = 12.sp)
            Text(
              text = String.format(Locale.US, "$%.2f USD  (%.2f Bs)", currentTotalUsd, currentTotalBs),
              color = palette.accentAmberText,
              fontWeight = FontWeight.Black,
              fontSize = 15.sp
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Lista de Ítems actuales en la cuenta
        Text(
          text = "Consumo Actual en Mesa:",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          itemsIndexed(currentItems) { index, item ->
            Surface(
              color = palette.bgCardElevated,
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  val udsLbl = if (item.requiredFlavorUnits > 0 && item.selectedFlavors.any { it.count > 0 }) " (${item.requiredFlavorUnits} uds)" else ""
                  Text(
                    text = "${item.dishName}$udsLbl",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                  )
                  if (item.selectedFlavors.any { it.count > 0 }) {
                    Text(
                      text = item.selectedFlavors.filter { it.count > 0 }.joinToString(" • ") { "${it.count} ${it.name}" },
                      color = palette.accentAmberText,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold
                    )
                  }
                  Text(
                    text = String.format(Locale.US, "$%.2f c/u", item.priceUsd),
                    color = palette.textMuted,
                    fontSize = 11.sp
                  )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  IconButton(
                    onClick = {
                      if (item.quantity > 1) {
                        currentItems[index] = item.copy(quantity = item.quantity - 1)
                      } else {
                        currentItems.removeAt(index)
                      }
                    },
                    modifier = Modifier.size(28.dp).background(palette.bgChip, CircleShape)
                  ) {
                    Icon(Icons.Default.Remove, contentDescription = "Restar", tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                  }

                  Text(
                    text = "${item.quantity}",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                  )

                  IconButton(
                    onClick = {
                      currentItems[index] = item.copy(quantity = item.quantity + 1)
                    },
                    modifier = Modifier.size(28.dp).background(GrillCrimson, CircleShape)
                  ) {
                    Icon(Icons.Default.Add, contentDescription = "Sumar", tint = Color.White, modifier = Modifier.size(14.dp))
                  }

                  IconButton(
                    onClick = {
                      currentItems.removeAt(index)
                    },
                    modifier = Modifier.size(28.dp).background(palette.bgBannerRed, CircleShape)
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Quitar plato", tint = palette.accentRedText, modifier = Modifier.size(14.dp))
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Sección: Agregar más Bebidas o Platos al cliente
        Text(
          text = "+ Agregar Bebida o Plato a la Cuenta:",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = palette.accentBlueText
        )
        Spacer(modifier = Modifier.height(4.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(catalogCategories) { cat ->
            FilterChip(
              selected = selectedCatalogCategory == cat,
              onClick = { selectedCatalogCategory = cat },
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

        Spacer(modifier = Modifier.height(4.dp))

        val dishesToAdd = menuItems.filter { it.category.equals(selectedCatalogCategory, ignoreCase = true) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(dishesToAdd) { dish ->
            Surface(
              color = palette.bgChip,
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier
                .clickable {
                  if (dish.isConfigurableOptions) {
                    configuringDishToAdd = dish
                  } else {
                    val existingIdx = currentItems.indexOfFirst {
                      it.menuItemId == dish.id &&
                        it.selectedFlavors.isEmpty() &&
                        it.excludedIngredientNames.isEmpty() &&
                        it.selectedExtras.isEmpty()
                    }
                    if (existingIdx >= 0) {
                      val curr = currentItems[existingIdx]
                      currentItems[existingIdx] = curr.copy(quantity = curr.quantity + 1)
                    } else {
                      currentItems.add(
                        CartOrderItem(
                          menuItemId = dish.id,
                          dishName = dish.name,
                          quantity = 1,
                          priceUsd = dish.priceUsd,
                          excludedIngredientNames = emptyList(),
                          specialInstructions = ""
                        )
                      )
                    }
                  }
                }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                  Text(dish.name, color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                  Text(
                    text = if (dish.isConfigurableOptions) {
                      String.format(Locale.US, "$%.2f • Sabores", dish.priceUsd)
                    } else {
                      String.format(Locale.US, "$%.2f", dish.priceUsd)
                    },
                    color = palette.accentAmberText,
                    fontSize = 10.5.sp
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Botones de Guardar / Cancelar Pedido
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedButton(
            onClick = onRequestCancel,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentRedText),
            border = BorderStroke(1.dp, palette.accentRedText)
          ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Cancelar", fontSize = 11.5.sp)
          }

          Button(
            onClick = {
              fun itemKey(it: CartOrderItem) = listOf(
                it.menuItemId,
                it.dishName,
                it.excludedIngredientNames.joinToString("|"),
                it.selectedExtras.joinToString("|") { ex -> "${ex.name}:${ex.supplyName}:${ex.quantityRequired}" },
                it.selectedFlavors.filter { fl -> fl.count > 0 }
                  .sortedBy { fl -> fl.name.trim().lowercase() }
                  .joinToString("|") { fl -> "${fl.name.trim().lowercase()}:${fl.count}:${fl.supplyId}" },
                it.specialInstructions.trim().lowercase()
              )
              val initialByKey = initialItems.groupBy { itemKey(it) }
              val currentByKey = currentItems.groupBy { itemKey(it) }
              val newlyAdded = mutableListOf<CartOrderItem>()
              val computedRemoved = mutableListOf<CartOrderItem>()

              for ((key, curList) in currentByKey) {
                val curQty = curList.sumOf { it.quantity }
                val prevQty = initialByKey[key]?.sumOf { it.quantity } ?: 0
                if (curQty > prevQty) {
                  newlyAdded.add(curList.first().copy(quantity = curQty - prevQty))
                }
              }
              for ((key, prevList) in initialByKey) {
                val prevQty = prevList.sumOf { it.quantity }
                val curQty = currentByKey[key]?.sumOf { it.quantity } ?: 0
                if (prevQty > curQty) {
                  computedRemoved.add(prevList.first().copy(quantity = prevQty - curQty))
                }
              }

              onSave(currentItems.toList(), currentTotalUsd, currentTotalBs, newlyAdded, computedRemoved)
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson)
          ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Guardar Cambios", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }

  configuringDishToAdd?.let { dish ->
    val recipe = remember(dish) { parseIngredients(dish.ingredientsJson) }
    val extras = remember(dish) { parseExtras(dish.extrasJson) }
    val flavorAvail = remember(dish, supplies) { getFlavorAvailabilities(dish) }
    ItemCustomizerDialog(
      dish = dish,
      recipe = recipe,
      extras = extras,
      flavorAvailabilities = flavorAvail,
      exchangeRate = exchangeRate,
      onDismiss = { configuringDishToAdd = null },
      onConfirm = { qty, excluded, selectedExtras, selectedFlavors, notes ->
        val displayName = if (selectedExtras.isNotEmpty()) {
          "${dish.name} (+ ${selectedExtras.joinToString(", ") { it.name }})"
        } else {
          dish.name
        }
        val unitPrice = dish.priceUsd + selectedExtras.sumOf { it.priceUsd }
        val newItem = CartOrderItem(
          menuItemId = dish.id,
          dishName = displayName,
          quantity = qty,
          priceUsd = unitPrice,
          excludedIngredientNames = excluded,
          specialInstructions = notes,
          selectedExtras = selectedExtras,
          selectedFlavors = selectedFlavors,
          requiredFlavorUnits = if (dish.isConfigurableOptions) dish.requiredOptionUnits else 0
        )
        currentItems.add(newItem)
        configuringDishToAdd = null
      }
    )
  }
}

@Composable
private fun CustomersDirectoryDialog(
  customers: List<CustomerDoc>,
  initialName: String,
  initialPhone: String,
  initialTable: String,
  onDismiss: () -> Unit,
  onSelectCustomer: (CustomerDoc) -> Unit,
  onSaveCustomer: (CustomerDoc) -> Unit,
  onDeleteCustomer: (String) -> Unit
) {
  val palette = LocalParrillaColors.current
  var searchQuery by remember { mutableStateOf("") }
  var showAddForm by remember { mutableStateOf(false) }
  var newName by remember { mutableStateOf(initialName) }
  var newPhone by remember { mutableStateOf(initialPhone) }
  var newTable by remember { mutableStateOf(initialTable.ifBlank { "Mesa 1" }) }
  var newNotes by remember { mutableStateOf("") }

  val filtered = remember(customers, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) customers
    else customers.filter {
      it.name.lowercase().contains(q) ||
        it.phone.lowercase().contains(q) ||
        it.lastTableOrDestination.lowercase().contains(q)
    }
  }

  val custFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GrillCrimson,
    unfocusedBorderColor = palette.borderSubtle,
    focusedTextColor = palette.textPrimary,
    unfocusedTextColor = palette.textPrimary
  )

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .height(580.dp)
        .testTag("customers_directory_dialog"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = palette.bgCard)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text("Directorio de Clientes", fontWeight = FontWeight.Black, fontSize = 17.sp, color = palette.textPrimary)
            Text("${customers.size} registrados en la nube", fontSize = 11.sp, color = palette.accentBlueText)
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { showAddForm = !showAddForm },
              modifier = Modifier
                .size(34.dp)
                .background(if (showAddForm) palette.bgChip else GrillCrimson, CircleShape)
            ) {
              Icon(Icons.Default.PersonAdd, contentDescription = "Nuevo Cliente", tint = if (showAddForm) palette.textPrimary else Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary)
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (showAddForm) {
          Surface(
            color = palette.bgCardElevated,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Registrar Cliente", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.accentAmberText)
              OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Nombre completo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = custFieldColors
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                  value = newPhone,
                  onValueChange = { newPhone = it },
                  label = { Text("Teléfono") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                  colors = custFieldColors
                )
                OutlinedTextField(
                  value = newTable,
                  onValueChange = { newTable = it },
                  label = { Text("Mesa habitual") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                  colors = custFieldColors
                )
              }
              OutlinedTextField(
                value = newNotes,
                onValueChange = { newNotes = it },
                label = { Text("Notas / Preferencias (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = custFieldColors
              )
              Button(
                onClick = {
                  if (newName.isNotBlank() || newPhone.isNotBlank()) {
                    val doc = CustomerDoc(
                      name = newName.trim().ifBlank { "Cliente ${newPhone.trim()}" },
                      phone = newPhone.trim(),
                      lastTableOrDestination = newTable.trim().ifBlank { "Mesa 1" },
                      notes = newNotes.trim()
                    )
                    onSaveCustomer(doc)
                    showAddForm = false
                    newName = ""
                    newPhone = ""
                    newNotes = ""
                  }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
                modifier = Modifier.fillMaxWidth()
              ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar Cliente", fontWeight = FontWeight.Bold)
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text("Buscar por nombre o teléfono...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textMuted) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("customers_search_input"),
          colors = custFieldColors
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
          Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
              text = if (customers.isEmpty()) "Aún no hay clientes registrados.\nSe guardan automáticamente al tomar pedidos con nombre o teléfono." else "No se encontraron coincidencias.",
              color = palette.textMuted,
              fontSize = 12.sp
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(filtered, key = { it.id }) { cust ->
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onSelectCustomer(cust) }
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(cust.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
                    if (cust.phone.isNotBlank()) {
                      Text("📞 ${cust.phone}", fontSize = 12.sp, color = palette.accentBlueText, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                      text = "Mesa: ${cust.lastTableOrDestination.ifBlank { "N/A" }} • ${cust.effectiveVisits} visitas ($${String.format(Locale.US, "%.2f", cust.totalSpentUsd)})",
                      fontSize = 10.5.sp,
                      color = palette.textMuted
                    )
                    if (cust.notes.isNotBlank()) {
                      Text("Nota: ${cust.notes}", fontSize = 10.5.sp, color = palette.accentAmberText)
                    }
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onSelectCustomer(cust) }) {
                      Text("Usar", color = palette.accentGreenText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    IconButton(
                      onClick = { onDeleteCustomer(cust.id) },
                      modifier = Modifier.size(30.dp)
                    ) {
                      Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = palette.accentRedText, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}


