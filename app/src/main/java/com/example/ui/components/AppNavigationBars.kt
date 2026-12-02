package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.UserRole
import com.example.data.model.SystemUserDoc
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBlack
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.AppScreen
import java.util.Locale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun ParrillaTopAppBar(
  businessName: String,
  exchangeRate: Double,
  effectiveRole: UserRole,
  isActualAdmin: Boolean,
  criticalStockCount: Int,
  isAiActive: Boolean = false,
  isNetworkOnline: Boolean = true,
  hasPendingSync: Boolean = false,
  activeUrgentCount: Int = 0,
  isLightTheme: Boolean = false,
  onReconnectClick: () -> Unit = {},
  onToggleRoleSimulation: () -> Unit,
  onNavigateToInventory: () -> Unit,
  onNavigateToAi: () -> Unit = {},
  onOpenUrgentMessages: () -> Unit = {},
  onToggleCleanView: () -> Unit = {},
  onToggleTheme: () -> Unit = {},
  onSignOut: () -> Unit
) {
  val palette = LocalParrillaColors.current
  val connColor = when {
    !isNetworkOnline -> if (palette.isLight) Color(0xFFC62828) else Color(0xFFEF5350)
    hasPendingSync -> if (palette.isLight) Color(0xFFB45309) else AmberWarning
    else -> if (palette.isLight) Color(0xFF15803D) else GreenSuccess
  }
  val connIcon = when {
    !isNetworkOnline -> Icons.Default.CloudOff
    hasPendingSync -> Icons.Default.CloudSync
    else -> Icons.Default.CloudDone
  }
  val connLabel = when {
    !isNetworkOnline -> "Offline"
    hasPendingSync -> "Sinc..."
    else -> "Nube OK"
  }

  Surface(
    color = palette.bgBase,
    shadowElevation = 4.dp,
    modifier = Modifier
      .fillMaxWidth()
      .statusBarsPadding()
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Fila 1: Marca + Estado Nube + Salir (sin solapamientos)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(GrillCrimson),
          contentAlignment = Alignment.Center
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_parrilla_logo),
            contentDescription = "Logo La Parrilla 200",
            modifier = Modifier.size(28.dp)
          )
        }

        Text(
          text = businessName.ifBlank { "LA PARRILLA 200" },
          fontWeight = FontWeight.ExtraBold,
          fontSize = 16.sp,
          color = palette.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )

        Surface(
          color = connColor.copy(alpha = 0.16f),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, connColor.copy(alpha = 0.5f)),
          modifier = Modifier
            .clickable(onClick = onReconnectClick)
            .testTag("connection_status_chip")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = connIcon,
              contentDescription = "Estado de conexión",
              tint = connColor,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = connLabel,
              color = connColor,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
          }
        }

        IconButton(
          onClick = onSignOut,
          modifier = Modifier
            .size(48.dp)
            .testTag("sign_out_button")
        ) {
          Icon(
            imageVector = Icons.Default.ExitToApp,
            contentDescription = "Cerrar sesión",
            tint = palette.textSecondary
          )
        }
      }

      // Fila 2: Tasa del Día (USD <-> Bs) + Rol + Stock + Gemini AI + Tema Claro/Oscuro + Vista Limpia
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Surface(
          color = palette.bgBannerAmber,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f))
        ) {
          Text(
            text = String.format(Locale.US, "Tasa: %.2f Bs/$", exchangeRate),
            fontSize = 12.sp,
            color = palette.accentAmberText,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }

        Surface(
          color = if (effectiveRole == UserRole.ADMIN) GrillCrimson else Color(0xFF2E7D32),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("role_badge_top")
        ) {
          Text(
            text = if (effectiveRole == UserRole.ADMIN) "👑 ADMIN" else "🍳 PERSONAL",
            fontSize = 11.5.sp,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }

        if (criticalStockCount > 0) {
          Surface(
            color = AmberWarning.copy(alpha = 0.2f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
            modifier = Modifier
              .clickable(onClick = onNavigateToInventory)
              .testTag("critical_stock_chip")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Alerta Stock",
                tint = AmberWarning,
                modifier = Modifier.size(15.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "$criticalStockCount bajos",
                color = AmberWarning,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
              )
            }
          }
        }

        Surface(
          color = if (isAiActive) GrillFireRed else palette.bgChip,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, if (isAiActive) GrillFireRed else AmberWarning.copy(alpha = 0.55f)),
          modifier = Modifier
            .clickable(onClick = onNavigateToAi)
            .testTag("ai_assistant_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = "Asistente Gemini AI",
              tint = if (isAiActive) Color.White else palette.accentAmberText,
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "IA",
              color = if (isAiActive) Color.White else palette.textPrimary,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
          }
        }

        Surface(
          color = if (activeUrgentCount > 0) GrillFireRed else palette.bgChip,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, if (activeUrgentCount > 0) Color(0xFFFF8A80) else palette.borderStrong),
          modifier = Modifier
            .clickable(onClick = onOpenUrgentMessages)
            .testTag("urgent_messages_top_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.NotificationsActive,
              contentDescription = "Mensajes y Alarmas",
              tint = if (activeUrgentCount > 0) Color.White else palette.accentAmberText,
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (activeUrgentCount > 0) "Alertas ($activeUrgentCount)" else "Mensajes",
              color = if (activeUrgentCount > 0) Color.White else palette.textPrimary,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
          }
        }

        Surface(
          color = if (isLightTheme) palette.bgBannerAmber else palette.bgChip,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, if (isLightTheme) AmberWarning else palette.borderStrong),
          modifier = Modifier
            .clickable(onClick = onToggleTheme)
            .testTag("theme_toggle_top_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = if (isLightTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
              contentDescription = if (isLightTheme) "Cambiar a Modo Oscuro" else "Cambiar a Modo Claro",
              tint = if (isLightTheme) palette.accentAmberText else Color(0xFFFFD54F),
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (isLightTheme) "Oscuro" else "Claro",
              color = if (isLightTheme) palette.accentAmberText else palette.textPrimary,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
          }
        }

        if (isActualAdmin) {
          Surface(
            color = palette.bgChip,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.borderStrong),
            modifier = Modifier
              .clickable(onClick = onToggleRoleSimulation)
              .testTag("toggle_role_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = "Cambiar vista Admin/Personal",
                tint = palette.textPrimary,
                modifier = Modifier.size(15.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (effectiveRole == UserRole.ADMIN) "Ver Personal" else "Ver Admin",
                color = palette.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
              )
            }
          }
        }

        Surface(
          color = palette.bgChip,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, palette.borderStrong),
          modifier = Modifier
            .clickable(onClick = onToggleCleanView)
            .testTag("clean_view_toggle_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.VisibilityOff,
              contentDescription = "Activar Vista Limpia (ocultar barra superior)",
              tint = palette.textSecondary,
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Vista Limpia",
              color = palette.textSecondary,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1
            )
          }
        }
      }

      HorizontalDivider(thickness = 1.dp, color = palette.borderSubtle)
    }
  }
}

@Composable
fun ParrillaBottomNavigationBar(
  currentScreen: AppScreen,
  effectiveRole: UserRole,
  pendingKitchenCount: Int,
  criticalStockCount: Int,
  loggedUser: SystemUserDoc? = null,
  onScreenSelect: (AppScreen) -> Unit
) {
  val isAdminView = effectiveRole == UserRole.ADMIN
  val palette = LocalParrillaColors.current

  NavigationBar(
    containerColor = palette.navBarBg,
    modifier = Modifier.testTag("bottom_navigation_bar")
  ) {
    // 1. Pedidos / Ventas (Si es Admin o tiene permiso en la App)
    if (isAdminView || (loggedUser?.hasPosApp() != false)) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.POS,
        onClick = { onScreenSelect(AppScreen.POS) },
        icon = {
          Icon(Icons.Default.PointOfSale, contentDescription = "Pedidos")
        },
        label = { Text("Pedidos", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = GrillCrimson,
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_pos")
      )
    }

    // 2. Cocina / KDS (Si es Admin o tiene permiso en la App)
    if (isAdminView || (loggedUser?.hasKitchenApp() != false)) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.KITCHEN,
        onClick = { onScreenSelect(AppScreen.KITCHEN) },
        icon = {
          if (pendingKitchenCount > 0) {
            BadgedBox(
              badge = {
                Badge(containerColor = GrillCrimson) {
                  Text("$pendingKitchenCount", color = Color.White, fontSize = 10.sp)
                }
              }
            ) {
              Icon(Icons.Default.Restaurant, contentDescription = "Cocina")
            }
          } else {
            Icon(Icons.Default.Restaurant, contentDescription = "Cocina")
          }
        },
        label = { Text("Cocina", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = GrillCrimson,
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_kitchen")
      )
    }

    // 3. Inventario (Si es Admin o tiene permiso en la App)
    if (isAdminView || (loggedUser?.hasInventoryApp() == true)) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.INVENTORY,
        onClick = { onScreenSelect(AppScreen.INVENTORY) },
        icon = {
          if (criticalStockCount > 0) {
            BadgedBox(
              badge = {
                Badge(containerColor = AmberWarning) {
                  Text("$criticalStockCount", color = CharcoalBlack, fontSize = 10.sp)
                }
              }
            ) {
              Icon(Icons.Default.Inventory, contentDescription = "Inventario")
            }
          } else {
            Icon(Icons.Default.Inventory, contentDescription = "Inventario")
          }
        },
        label = { Text("Inventario", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = GrillCrimson,
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_inventory")
      )
    }

    // 4. Cierres & Reportes (Si es Admin o tiene permiso otorgado)
    if (isAdminView || (loggedUser?.hasClosuresApp() == true)) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.CLOSURES,
        onClick = { onScreenSelect(AppScreen.CLOSURES) },
        icon = {
          Icon(Icons.Default.Assessment, contentDescription = "Cierres")
        },
        label = { Text("Reportes", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = GrillCrimson,
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_closures")
      )
    }

    // 5. Menú & Recetas (Si es Admin o tiene permiso otorgado)
    if (isAdminView || (loggedUser?.hasMenuApp() == true)) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.MENU_ADMIN,
        onClick = { onScreenSelect(AppScreen.MENU_ADMIN) },
        icon = {
          Icon(Icons.Default.RestaurantMenu, contentDescription = "Menú")
        },
        label = { Text("Menú", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = GrillCrimson,
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_menu")
      )
    }

    // 6. Ajustes del Sistema & Personal (Si es Admin o tiene permiso)
    if (isAdminView || (loggedUser?.hasSettingsApp() == true)) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.SETTINGS,
        onClick = { onScreenSelect(AppScreen.SETTINGS) },
        icon = {
          Icon(Icons.Default.Settings, contentDescription = "Ajustes")
        },
        label = { Text("Ajustes", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = GrillCrimson,
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_settings")
      )
    }

    // 7. Pestaña Mi Perfil (para Personal)
    if (!isAdminView) {
      NavigationBarItem(
        selected = currentScreen == AppScreen.PROFILE,
        onClick = { onScreenSelect(AppScreen.PROFILE) },
        icon = {
          Icon(Icons.Default.AccountCircle, contentDescription = "Mi Perfil")
        },
        label = { Text("Mi Perfil", fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = Color.White,
          selectedTextColor = GrillFireRed,
          indicatorColor = Color(0xFF2E7D32),
          unselectedIconColor = palette.navUnselected,
          unselectedTextColor = palette.navUnselected
        ),
        modifier = Modifier.testTag("nav_profile")
      )
    }
  }
}
