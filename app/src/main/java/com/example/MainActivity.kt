package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppThemeMode
import com.example.data.model.UserRole
import com.example.data.repository.ParrillaRepository
import com.example.ui.components.ParrillaBottomNavigationBar
import com.example.ui.components.ParrillaTopAppBar
import com.example.ui.components.ThermalTicketDialog
import com.example.ui.components.UrgentAlarmBlockerDialog
import com.example.ui.components.UrgentMessagesSheetDialog
import com.example.ui.screens.AccessDeniedScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClosuresScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.KitchenScreen
import com.example.ui.screens.MenuAdminScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StaffProfileScreen
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ParrillaViewModel
import com.example.util.configureAppCheck
import com.example.util.isAndroidTvDevice
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()

    setContent {
      val context = LocalContext.current
      val databaseId = remember { context.getString(R.string.firestore_database_id) }
      val firestore = remember(databaseId) {
        FirebaseFirestore.getInstance(databaseId).also { dbInstance ->
          try {
            dbInstance.firestoreSettings = firestoreSettings {
              setLocalCacheSettings(
                PersistentCacheSettings.newBuilder()
                  .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                  .build()
              )
            }
          } catch (_: Exception) {
            // Ya inicializado previamente en el ciclo de vida
          }
        }
      }
      val repository = remember(firestore) { ParrillaRepository(firestore) }
      val viewModel: ParrillaViewModel = viewModel(
        initializer = { ParrillaViewModel(repository, context.applicationContext) }
      )
      val appTheme by viewModel.appTheme.collectAsState()

      MyApplicationTheme(isLightTheme = appTheme == AppThemeMode.LIGHT) {
        // Solicitar permiso de notificaciones para alertas de inventario (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          val notifLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { /* Permiso procesado */ }
          )
          LaunchedEffect(Unit) {
            notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
          }
        }

        val loggedUser by viewModel.currentLoggedUser.collectAsState()
        val isTvDevice = remember(context) { context.isAndroidTvDevice() }

        LaunchedEffect(loggedUser?.username, isTvDevice) {
          if (loggedUser != null && isTvDevice) {
            if (viewModel.canUserAccessScreen(AppScreen.KITCHEN)) {
              viewModel.setScreen(AppScreen.KITCHEN)
              viewModel.setHeaderCollapsedByScroll(true)
            }
          }
        }

        if (loggedUser == null) {
          AuthScreen(
            viewModel = viewModel,
            onSignedIn = {
              if (isTvDevice && viewModel.canUserAccessScreen(AppScreen.KITCHEN)) {
                viewModel.setScreen(AppScreen.KITCHEN)
                viewModel.setHeaderCollapsedByScroll(true)
              } else {
                viewModel.setScreen(AppScreen.POS)
              }
            }
          )
        } else {
          MainContent(
            viewModel = viewModel,
            onSignOut = { viewModel.logout() }
          )
        }
      }
    }
  }
}

@Composable
fun MainContent(viewModel: ParrillaViewModel, onSignOut: () -> Unit) {

  val currentScreen by viewModel.currentScreen.collectAsState()
  val config by viewModel.config.collectAsState()
  val criticalSupplies by viewModel.criticalSupplies.collectAsState()
  val activeKitchenOrders by viewModel.activeKitchenOrders.collectAsState()
  val userProfile by viewModel.userProfile.collectAsState()
  val userMessage by viewModel.userMessage.collectAsState()

  val showTicketDialog by viewModel.showTicketDialog.collectAsState()
  val ticketTitle by viewModel.currentTicketTitle.collectAsState()
  val ticketText by viewModel.currentTicketText.collectAsState()

  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()

  val pendingKitchenCount = activeKitchenOrders.count { it.status == "EN_COCINA" }
  val effectiveRole = viewModel.currentEffectiveRole
  val isActualAdmin = userProfile?.role.equals("ADMIN", ignoreCase = true)

  // Mensajes de Toast / Snackbar
  LaunchedEffect(userMessage) {
    userMessage?.let {
      coroutineScope.launch {
        snackbarHostState.showSnackbar(it)
        viewModel.clearUserMessage()
      }
    }
  }

  // BackHandler para navegación limpia en Compose
  BackHandler(enabled = currentScreen != AppScreen.POS) {
    viewModel.setScreen(AppScreen.POS)
  }

  val isNetworkOnline by viewModel.isNetworkOnline.collectAsState()
  val syncStatus by viewModel.syncStatus.collectAsState()
  val isCleanViewMode by viewModel.isCleanViewMode.collectAsState()
  val isHeaderCollapsedByScroll by viewModel.isHeaderCollapsedByScroll.collectAsState()
  val urgentAlerts by viewModel.urgentAlerts.collectAsState()
  val activeAlarmForMe by viewModel.activeAlarmForMe.collectAsState()
  val systemUsers by viewModel.systemUsers.collectAsState()
  val loggedUser by viewModel.currentLoggedUser.collectAsState()
  val appTheme by viewModel.appTheme.collectAsState()
  val palette = LocalParrillaColors.current
  var showUrgentMessagesDialog by remember { mutableStateOf(false) }
  val activeUrgentCount = urgentAlerts.count { it.status == "ACTIVE" }
  val hideTopBar =
    isCleanViewMode ||
      ((currentScreen == AppScreen.KITCHEN ||
        currentScreen == AppScreen.INVENTORY ||
        currentScreen == AppScreen.MENU_ADMIN) && isHeaderCollapsedByScroll)

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = palette.bgBase,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      AnimatedVisibility(
        visible = !hideTopBar,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
      ) {
        ParrillaTopAppBar(
          businessName = config.businessName,
          exchangeRate = config.exchangeRateUsdToBs,
          effectiveRole = effectiveRole,
          isActualAdmin = isActualAdmin,
          criticalStockCount = criticalSupplies.size,
          isAiActive = currentScreen == AppScreen.AI_ASSISTANT,
          isNetworkOnline = isNetworkOnline && syncStatus.lastError == null,
          hasPendingSync = syncStatus.hasPendingWrites,
          activeUrgentCount = activeUrgentCount,
          isLightTheme = appTheme == AppThemeMode.LIGHT,
          onReconnectClick = { viewModel.reconnectCloud() },
          onToggleRoleSimulation = {
            if (effectiveRole == UserRole.ADMIN) {
              viewModel.toggleRoleViewMode(UserRole.STAFF)
            } else {
              viewModel.toggleRoleViewMode(UserRole.ADMIN)
            }
          },
          onNavigateToInventory = { viewModel.setScreen(AppScreen.INVENTORY) },
          onNavigateToAi = {
            viewModel.setScreen(
              if (currentScreen == AppScreen.AI_ASSISTANT) AppScreen.POS else AppScreen.AI_ASSISTANT
            )
          },
          onOpenUrgentMessages = { showUrgentMessagesDialog = true },
          onToggleCleanView = { viewModel.toggleCleanViewMode() },
          onToggleTheme = { viewModel.toggleAppTheme() },
          onSignOut = onSignOut
        )
      }
    },
    bottomBar = {
      val loggedUser by viewModel.currentLoggedUser.collectAsState()
      ParrillaBottomNavigationBar(
        currentScreen = currentScreen,
        effectiveRole = effectiveRole,
        pendingKitchenCount = pendingKitchenCount,
        criticalStockCount = criticalSupplies.size,
        loggedUser = loggedUser,
        onScreenSelect = { viewModel.setScreen(it) }
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .then(if (hideTopBar) Modifier.statusBarsPadding() else Modifier)
        .background(palette.bgBase)
    ) {
      when (currentScreen) {
        AppScreen.POS -> {
          if (viewModel.canUserAccessScreen(AppScreen.POS)) {
            PosScreen(viewModel = viewModel)
          } else {
            AccessDeniedScreen(
              featureName = "Toma de Pedidos (POS)",
              onReturnToPos = { viewModel.setScreen(AppScreen.KITCHEN) }
            )
          }
        }
        AppScreen.KITCHEN -> {
          if (viewModel.canUserAccessScreen(AppScreen.KITCHEN)) {
            KitchenScreen(viewModel = viewModel)
          } else {
            AccessDeniedScreen(
              featureName = "Monitor de Cocina (KDS)",
              onReturnToPos = { viewModel.setScreen(AppScreen.POS) }
            )
          }
        }
        AppScreen.INVENTORY -> {
          if (viewModel.canUserAccessScreen(AppScreen.INVENTORY)) {
            InventoryScreen(viewModel = viewModel)
          } else {
            AccessDeniedScreen(
              featureName = "Control de Inventario e Insumos",
              onReturnToPos = { viewModel.setScreen(AppScreen.POS) }
            )
          }
        }
        AppScreen.PROFILE -> StaffProfileScreen(viewModel = viewModel, onSignOut = onSignOut)
        AppScreen.CLOSURES -> {
          if (viewModel.canUserAccessScreen(AppScreen.CLOSURES)) {
            ClosuresScreen(viewModel = viewModel)
          } else {
            AccessDeniedScreen(
              featureName = "Cierres de Caja y Reportes Financieros",
              onReturnToPos = { viewModel.setScreen(AppScreen.POS) }
            )
          }
        }
        AppScreen.MENU_ADMIN -> {
          if (viewModel.canUserAccessScreen(AppScreen.MENU_ADMIN)) {
            MenuAdminScreen(viewModel = viewModel)
          } else {
            AccessDeniedScreen(
              featureName = "Menú y Recetas",
              onReturnToPos = { viewModel.setScreen(AppScreen.POS) }
            )
          }
        }
        AppScreen.SETTINGS -> {
          if (viewModel.canUserAccessScreen(AppScreen.SETTINGS)) {
            SettingsScreen(viewModel = viewModel)
          } else {
            AccessDeniedScreen(
              featureName = "Configuraciones del Sistema y Roles",
              onReturnToPos = { viewModel.setScreen(AppScreen.POS) }
            )
          }
        }
        AppScreen.AI_ASSISTANT -> AiAssistantScreen(parrillaViewModel = viewModel)
      }

      if (isCleanViewMode) {
        Surface(
          onClick = {
            if (isCleanViewMode) viewModel.setCleanViewMode(false)
            viewModel.setHeaderCollapsedByScroll(false)
          },
          color = palette.bgCardElevated.copy(alpha = 0.94f),
          shape = RoundedCornerShape(24.dp),
          shadowElevation = 6.dp,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 8.dp, end = 10.dp)
            .minimumInteractiveComponentSize()
            .testTag("exit_clean_view_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.Visibility,
              contentDescription = "Mostrar barra superior",
              tint = palette.accentAmberText,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Mostrar Barra",
              color = palette.accentAmberText,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }

  // Diálogo emergente del Ticket Térmico de 48mm
  if (showTicketDialog) {
    ThermalTicketDialog(
      title = ticketTitle,
      ticketText = ticketText,
      onSendToPc = { paperWidth ->
        viewModel.sendCurrentTicketDialogToPc(paperWidth)
      },
      onDismiss = { viewModel.closeTicketDialog() }
    )
  }

  // Centro de Mensajes y Alarmas Urgentes
  if (showUrgentMessagesDialog) {
    UrgentMessagesSheetDialog(
      currentUser = loggedUser,
      systemUsers = systemUsers,
      urgentAlerts = urgentAlerts,
      isAdmin = isActualAdmin,
      onSendAlert = { targetU, targetName, title, msg, highVol ->
        viewModel.sendUrgentAlert(targetU, targetName, title, msg, highVol)
      },
      onToggleUserSound = { uname, enabled ->
        viewModel.toggleUserAlarmSound(uname, enabled)
      },
      onReplyAlert = { alert, reply ->
        viewModel.respondToUrgentAlert(alert, reply)
      },
      onDismiss = { showUrgentMessagesDialog = false }
    )
  }

  // Bloqueo obligatorio si existe una alarma urgente ACTIVA para este usuario (no se cierra sin responder)
  activeAlarmForMe?.let { activeAlert ->
    val liveUser = systemUsers.firstOrNull { it.username.equals(loggedUser?.username, ignoreCase = true) } ?: loggedUser
    UrgentAlarmBlockerDialog(
      alert = activeAlert,
      isSoundEnabledForMe = liveUser?.alarmSoundEnabled ?: true,
      onSendReply = { reply ->
        viewModel.respondToUrgentAlert(activeAlert, reply)
      }
    )
  }
}
