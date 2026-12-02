package com.example

import com.example.data.model.BusinessConfigDoc
import com.example.data.model.CartOrderItem
import com.example.data.model.MenuItemDoc
import com.example.data.model.MenuItemFlavorOption
import com.example.data.model.OrderDoc
import com.example.data.model.SelectedFlavorOption
import com.example.data.model.SupplyDoc
import com.example.data.printer.ThermalTicketHelper
import com.example.data.repository.ParrillaRepository
import com.example.printer.EscPosTicketBuilder
import com.example.printer.HtmlTicketGenerator
import com.example.printer.PaperWidth
import com.example.ui.viewmodel.ParrillaViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigurableFlavorsUnitTest {

  private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
  private val cartAdapter = moshi.adapter<List<CartOrderItem>>(
    Types.newParameterizedType(List::class.java, CartOrderItem::class.java)
  )
  private val flavorOptionAdapter = moshi.adapter<List<MenuItemFlavorOption>>(
    Types.newParameterizedType(List::class.java, MenuItemFlavorOption::class.java)
  )

  @Test
  fun testCartOrderItemSelectedFlavorsMoshiRoundTrip() {
    val item = CartOrderItem(
      menuItemId = "dish_teq_6",
      dishName = "Ración de Tequeños",
      quantity = 2,
      priceUsd = 6.50,
      requiredFlavorUnits = 6,
      selectedFlavors = listOf(
        SelectedFlavorOption(
          name = "Queso",
          count = 4,
          supplyId = "sup_queso",
          supplyName = "Tequeño Queso",
          quantityRequired = 1.0,
          unit = "ud"
        ),
        SelectedFlavorOption(
          name = "Guayaba",
          count = 2,
          supplyId = "sup_guayaba",
          supplyName = "Tequeño Guayaba",
          quantityRequired = 1.0,
          unit = "ud"
        )
      )
    )

    val json = cartAdapter.toJson(listOf(item))
    val parsed = cartAdapter.fromJson(json)
    assertEquals(1, parsed?.size)
    val decoded = parsed!!.first()
    assertEquals(6, decoded.requiredFlavorUnits)
    assertEquals(2, decoded.selectedFlavors.size)
    assertEquals("Queso", decoded.selectedFlavors[0].name)
    assertEquals(4, decoded.selectedFlavors[0].count)
    assertEquals("sup_queso", decoded.selectedFlavors[0].supplyId)
    assertEquals("Guayaba", decoded.selectedFlavors[1].name)
    assertEquals(2, decoded.selectedFlavors[1].count)
  }

  @Test
  fun testFlavorAvailabilityAndAutoHideWhenTotalCapacityBelowRequired() {
    val flavors = listOf(
      MenuItemFlavorOption(name = "Queso", supplyId = "s_q", supplyName = "Teq Queso", quantityRequired = 1.0, unit = "ud"),
      MenuItemFlavorOption(name = "Guayaba", supplyId = "s_g", supplyName = "Teq Guayaba", quantityRequired = 1.0, unit = "ud"),
      MenuItemFlavorOption(name = "Chocolate", supplyId = "s_c", supplyName = "Teq Choco", quantityRequired = 1.0, unit = "ud")
    )
    val dish = MenuItemDoc(
      id = "d_teq",
      name = "Ración de Tequeños",
      isAvailable = true,
      isConfigurableOptions = true,
      requiredOptionUnits = 6,
      flavorOptionsJson = flavorOptionAdapter.toJson(flavors)
    )

    val suppliesOk = listOf(
      SupplyDoc(id = "s_q", name = "Teq Queso", currentStock = 4.0),
      SupplyDoc(id = "s_g", name = "Teq Guayaba", currentStock = 4.0),
      SupplyDoc(id = "s_c", name = "Teq Choco", currentStock = 0.0, outOfStock = true)
    )

    val availOk = ParrillaViewModel.computeFlavorAvailabilityList(flavors, suppliesOk)
    assertTrue(availOk[0].isAvailable)
    assertEquals(4, availOk[0].maxUnits)
    assertTrue(availOk[1].isAvailable)
    assertEquals(4, availOk[1].maxUnits)
    assertFalse(availOk[2].isAvailable)
    assertEquals(0, availOk[2].maxUnits)

    assertTrue(
      "Total flavor capacity 4+4=8 >= 6 so dish stays available",
      ParrillaViewModel.computeDishAvailabilityWithSupplies(dish, emptyList(), flavors, suppliesOk)
    )

    val suppliesLow = listOf(
      SupplyDoc(id = "s_q", name = "Teq Queso", currentStock = 2.0),
      SupplyDoc(id = "s_g", name = "Teq Guayaba", currentStock = 3.0),
      SupplyDoc(id = "s_c", name = "Teq Choco", currentStock = 0.0, outOfStock = true)
    )
    assertFalse(
      "Total flavor capacity 2+3=5 < 6 so dish must auto-hide",
      ParrillaViewModel.computeDishAvailabilityWithSupplies(dish, emptyList(), flavors, suppliesLow)
    )

    val suppliesRestocked = listOf(
      SupplyDoc(id = "s_q", name = "Teq Queso", currentStock = 3.0),
      SupplyDoc(id = "s_g", name = "Teq Guayaba", currentStock = 3.0),
      SupplyDoc(id = "s_c", name = "Teq Choco", currentStock = 0.0, outOfStock = true)
    )
    assertTrue(
      "Restocked capacity 3+3=6 >= 6 so dish re-enables",
      ParrillaViewModel.computeDishAvailabilityWithSupplies(dish, emptyList(), flavors, suppliesRestocked)
    )
  }

  @Test
  fun testProportionalInventoryDeductionCancelAndEditDeltas() {
    val item = CartOrderItem(
      menuItemId = "d_teq",
      dishName = "Ración de Tequeños",
      quantity = 2,
      priceUsd = 6.0,
      requiredFlavorUnits = 6,
      selectedFlavors = listOf(
        SelectedFlavorOption(name = "Queso", count = 4, supplyId = "s_q", supplyName = "Teq Queso", quantityRequired = 1.0),
        SelectedFlavorOption(name = "Guayaba", count = 2, supplyId = "s_g", supplyName = "Teq Guayaba", quantityRequired = 1.0)
      )
    )

    // Create order (deduct)
    val (deductById, _) = ParrillaRepository.computeSupplyDeltasForItems(listOf(item), emptyMap(), multiplier = -1.0)
    assertEquals(-8.0, deductById["s_q"] ?: 0.0, 0.0001)
    assertEquals(-4.0, deductById["s_g"] ?: 0.0, 0.0001)

    // Cancel order (restore)
    val (restoreById, _) = ParrillaRepository.computeSupplyDeltasForItems(listOf(item), emptyMap(), multiplier = 1.0)
    assertEquals(8.0, restoreById["s_q"] ?: 0.0, 0.0001)
    assertEquals(4.0, restoreById["s_g"] ?: 0.0, 0.0001)
  }

  @Test
  fun testTicketsRenderFlavorBreakdownIn58mmAnd80mm() {
    val order = OrderDoc(
      orderNumber = 17,
      customerName = "Ana",
      tableOrDestination = "Mesa 2",
      totalUsd = 6.50,
      totalBs = 422.50,
      exchangeRate = 65.0
    )
    val items = listOf(
      CartOrderItem(
        menuItemId = "d_teq",
        dishName = "Racion Tequenos",
        quantity = 1,
        priceUsd = 6.50,
        requiredFlavorUnits = 6,
        selectedFlavors = listOf(
          SelectedFlavorOption(name = "Queso", count = 4, supplyId = "s_q"),
          SelectedFlavorOption(name = "Guayaba", count = 2, supplyId = "s_g")
        )
      )
    )
    val config = BusinessConfigDoc(businessName = "La Parrilla 200")

    val kitchen58 = ThermalTicketHelper.generateKitchenTicketText(order, items, PaperWidth.WIDTH_58MM)
    assertTrue(kitchen58.contains("(6 UDS)"))
    assertTrue(kitchen58.contains("4 QUESO"))
    assertTrue(kitchen58.contains("2 GUAYABA"))

    val receipt58 = ThermalTicketHelper.generateOrderReceiptText(order, items, config, PaperWidth.WIDTH_58MM)
    for (line in receipt58.lines().filter { it.isNotBlank() }) {
      assertTrue("58mm receipt line <= 32 chars: '$line'", line.length <= 32)
    }
    assertTrue(receipt58.contains("4 QUESO"))
    assertTrue(receipt58.contains("2 GUAYABA"))

    val kitchenHtml = HtmlTicketGenerator.generateKitchenTicketHtml(order, items, PaperWidth.WIDTH_80MM)
    assertTrue(kitchenHtml.contains("(6 UDS)"))
    assertTrue(kitchenHtml.contains("• 4 QUESO"))
    assertTrue(kitchenHtml.contains("• 2 GUAYABA"))

    val receiptHtml = HtmlTicketGenerator.generateOrderReceiptHtml(order, items, config, PaperWidth.WIDTH_58MM)
    assertTrue(receiptHtml.contains("• 4 QUESO"))
    assertTrue(receiptHtml.contains("• 2 GUAYABA"))

    val escBytes = EscPosTicketBuilder.buildKitchenTicketBytes(order, items, PaperWidth.WIDTH_58MM)
    val escAscii = String(escBytes, Charsets.ISO_8859_1)
    assertTrue(escAscii.contains("4 QUESO"))
    assertTrue(escAscii.contains("2 GUAYABA"))
  }
}
