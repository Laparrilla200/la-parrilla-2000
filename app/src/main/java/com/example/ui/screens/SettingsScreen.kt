package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppThemeMode
import com.example.data.model.SystemUserDoc
import com.example.data.model.TvCardScale
import com.example.data.model.UserRole
import com.example.data.notification.KitchenAlertTone
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import com.example.ui.viewmodel.ParrillaViewModel
import java.util.Locale

@Composable
fun SettingsScreen(viewModel: ParrillaViewModel) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val config by viewModel.config.collectAsState()
  val serverUrl by viewModel.webServerUrl.collectAsState()
  val fcmTokenStatus by viewModel.fcmTokenStatus.collectAsState()
  val selectedKitchenTone by viewModel.selectedKitchenTone.collectAsState()
  val appTheme by viewModel.appTheme.collectAsState()
  val tvCardScale by viewModel.tvCardScale.collectAsState()
  val hideKitchenSoundBar by viewModel.hideKitchenSoundBar.collectAsState()
  val tvBgMusicEnabled by viewModel.tvBgMusicEnabled.collectAsState()
  val palette = LocalParrillaColors.current
  val currentUserProfile by viewModel.userProfile.collectAsState()
  val loggedUser by viewModel.currentLoggedUser.collectAsState()
  val systemUsers by viewModel.systemUsers.collectAsState()
  val role = viewModel.currentEffectiveRole
  val actualRole = if (loggedUser?.role.equals("ADMIN", ignoreCase = true)) UserRole.ADMIN else UserRole.STAFF
  val isPrimaryAdmin = loggedUser?.username?.trim()?.lowercase() == "admin"

  // Estados para diálogos de usuarios y claves
  var showAddUserDialog by remember { mutableStateOf(false) }
  var userToEdit by remember { mutableStateOf<SystemUserDoc?>(null) }
  var userToDelete by remember { mutableStateOf<SystemUserDoc?>(null) }
  var showAdminQuickChangeDialog by remember { mutableStateOf(false) }
  var showConfirmClearTestDataDialog by remember { mutableStateOf(false) }

  // Formulario de Negocio y Ticket
  var businessName by remember(config) { mutableStateOf(config.businessName) }
  var rif by remember(config) { mutableStateOf(config.rif) }
  var phone by remember(config) { mutableStateOf(config.phone) }
  var address by remember(config) { mutableStateOf(config.address) }
  var ticketHeader by remember(config) { mutableStateOf(config.ticketHeader) }
  var ticketFooter by remember(config) { mutableStateOf(config.ticketFooter) }
  var rateText by remember(config) { mutableStateOf(String.format(Locale.US, "%.2f", config.exchangeRateUsdToBs)) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgBase)
      .padding(12.dp)
      .testTag("settings_screen"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Encabezado
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.Settings, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Panel de Configuración",
          fontWeight = FontWeight.ExtraBold,
          fontSize = 19.sp,
          color = palette.textPrimary
        )
      }
    }

    // 0.5 Apariencia (Modo Oscuro / Modo Claro)
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("theme_settings_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = if (appTheme == AppThemeMode.LIGHT) Icons.Default.LightMode else Icons.Default.DarkMode,
              contentDescription = null,
              tint = palette.accentAmberText,
              modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Apariencia Visual", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
              Text("Cambia entre Modo Oscuro y Modo Claro para mejor lectura.", fontSize = 11.sp, color = palette.textMuted)
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AppThemeMode.DARK, AppThemeMode.LIGHT).forEach { mode ->
              val isSel = appTheme == mode
              Surface(
                color = if (isSel) palette.bgBannerAmber else palette.bgCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) GrillFireRed else palette.borderSubtle),
                modifier = Modifier
                  .weight(1f)
                  .clickable { viewModel.setAppTheme(mode) }
                  .testTag(if (mode == AppThemeMode.DARK) "radio_theme_dark" else "radio_theme_light")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  RadioButton(
                    selected = isSel,
                    onClick = { viewModel.setAppTheme(mode) },
                    colors = RadioButtonDefaults.colors(selectedColor = GrillFireRed, unselectedColor = palette.textMuted)
                  )
                  Text(
                    text = mode.label,
                    color = palette.textPrimary,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.5.sp
                  )
                }
              }
            }
          }
        }
      }
    }

    // 0.6 Vista Smart TV 32" & Música Ambiental
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("tv_settings_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tv, contentDescription = null, tint = palette.accentBlueText, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Vista Smart TV 32\" (Cocina)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
              Text("Ajusta cuántos pedidos caben y la música de espera.", fontSize = 11.sp, color = palette.textMuted)
            }
          }

          Text("Tamaño de tarjetas en Cocina / TV:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TvCardScale.entries.forEach { scale ->
              FilterChip(
                selected = tvCardScale == scale,
                onClick = { viewModel.setTvCardScale(scale) },
                label = { Text(scale.shortLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                modifier = Modifier.weight(1f).testTag("settings_tv_scale_${scale.id}"),
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = GrillCrimson,
                  selectedLabelColor = Color.White,
                  containerColor = palette.bgChip,
                  labelColor = palette.textSecondary
                )
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Ocultar barra de sonido en TV", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
              Text("Da más espacio vertical a las comandas", fontSize = 10.5.sp, color = palette.textMuted)
            }
            Switch(
              checked = hideKitchenSoundBar,
              onCheckedChange = { viewModel.setHideKitchenSoundBar(it) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GrillCrimson)
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Música ambiental cuando no hay pedidos", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
              Text("Suena en TV libre y se pausa al llegar comanda", fontSize = 10.5.sp, color = palette.textMuted)
            }
            Switch(
              checked = tvBgMusicEnabled,
              onCheckedChange = { viewModel.setTvBgMusicEnabled(it) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GreenSuccess)
            )
          }
        }
      }
    }

    // 1. Tasa de Cambio del Día (Solo Dólares USD ↔ Bolívares Bs)
    item {
      val parsedPreviewRate = rateText.replace(",", ".").toDoubleOrNull() ?: config.exchangeRateUsdToBs
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AttachMoney, contentDescription = null, tint = palette.accentAmberText, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tasa de Cambio del Día (USD ↔ Bs)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
          }

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = rateText,
            onValueChange = { rateText = it },
            label = { Text("Bolívares (Bs) por cada $1 USD") },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("exchange_rate_input"),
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

          Text(
            text = String.format(
              Locale.US,
              "Conversión: $1 USD = %.2f Bs  •  $10 USD = %.2f Bs",
              parsedPreviewRate,
              parsedPreviewRate * 10.0
            ),
            fontSize = 12.sp,
            color = palette.accentAmberText,
            fontWeight = FontWeight.SemiBold
          )

          Spacer(modifier = Modifier.height(10.dp))

          Button(
            onClick = {
              val r = rateText.replace(",", ".").toDoubleOrNull() ?: 65.0
              viewModel.saveConfig(
                config.copy(exchangeRateUsdToBs = r)
              )
            },
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
            modifier = Modifier.fillMaxWidth().testTag("save_rate_button")
          ) {
            Text("Guardar Tasa del Día", fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }

    // 1.5 Notificaciones Push en Segundo Plano (FCM)
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = palette.accentBlueText, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Push 2do Plano (FCM)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = palette.textPrimary)
              Text("Estado: $fcmTokenStatus", fontSize = 11.sp, color = palette.accentBlueText)
            }
          }
          Button(
            onClick = { viewModel.syncFcmToken() },
            colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
            modifier = Modifier.testTag("sync_fcm_button")
          ) {
            Text("Sincronizar", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }

    // 1.6 Tono de Notificación en Cocina (15s)
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("kitchen_tone_settings_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.MusicNote, contentDescription = null, tint = palette.accentAmberText, modifier = Modifier.size(22.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("Tono de Notificación en Cocina (15s)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
                Text("Actual: ${selectedKitchenTone.label}", fontSize = 11.sp, color = palette.accentAmberText)
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KitchenAlertTone.entries.forEach { tone ->
              val isSelected = tone == selectedKitchenTone
              Surface(
                color = if (isSelected) palette.bgBannerRed else palette.bgCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) GrillFireRed else palette.borderSubtle
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { viewModel.setKitchenAlertTone(tone) }
                  .testTag("settings_tone_option_${tone.id}")
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  RadioButton(
                    selected = isSelected,
                    onClick = { viewModel.setKitchenAlertTone(tone) },
                    colors = RadioButtonDefaults.colors(
                      selectedColor = GrillFireRed,
                      unselectedColor = palette.textMuted
                    )
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = tone.label,
                      color = palette.textPrimary,
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.sp
                    )
                    Text(
                      text = tone.description,
                      color = palette.textMuted,
                      fontSize = 11.sp
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                viewModel.testKitchenAlertTone(isTvMode = false)
                Toast.makeText(context, "Probando: ${selectedKitchenTone.label} (15s)", Toast.LENGTH_SHORT).show()
              },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
              modifier = Modifier
                .weight(1f)
                .testTag("settings_test_kitchen_tone_btn")
            ) {
              Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Probar 15s", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            OutlinedButton(
              onClick = { viewModel.stopKitchenAlertTone() },
              border = BorderStroke(1.dp, palette.borderStrong),
              modifier = Modifier.testTag("settings_stop_kitchen_tone_btn")
            ) {
              Icon(Icons.Default.Stop, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Detener", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            }
          }
        }
      }
    }

    // 2. Acceso y Gestión desde Computadora (PC / Web)
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("pc_web_server_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Computer, contentDescription = null, tint = palette.accentBlueText, modifier = Modifier.size(22.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Gestión por Computadora (PC / Web)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
            }
            Surface(
              color = Color(0xFF1B5E20),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text(
                text = "🟢 SERVIDOR ACTIVO",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Conecta cualquier PC, laptop o tablet a la misma red WiFi para operar el sistema en pantalla completa. Podrás tomar pedidos rápido, ver la pantalla de cocina (KDS), cobrar comandas y revisar inventario y cierres.",
            fontSize = 11.5.sp,
            color = palette.textMuted
          )

          Spacer(modifier = Modifier.height(10.dp))

          Surface(
            color = palette.bgCardElevated,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text("Dirección de Acceso Local (Abrir en Chrome, Edge o Firefox):", fontSize = 10.5.sp, color = palette.textMuted)
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = serverUrl,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = palette.accentBlueText
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                clipboardManager.setText(AnnotatedString(serverUrl))
                Toast.makeText(context, "Enlace copiado: $serverUrl", Toast.LENGTH_SHORT).show()
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238)),
              modifier = Modifier
                .weight(1f)
                .testTag("copy_pc_url_button"),
              shape = RoundedCornerShape(8.dp)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copiar", fontSize = 11.5.sp, color = Color.White)
            }

            Button(
              onClick = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  putExtra(Intent.EXTRA_TEXT, "Acceso a La Parrilla 200 en Computadora: $serverUrl")
                  type = "text/plain"
                }
                val shareIntent = Intent.createChooser(sendIntent, "Compartir enlace PC")
                context.startActivity(shareIntent)
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
              modifier = Modifier
                .weight(1f)
                .testTag("share_pc_url_button"),
              shape = RoundedCornerShape(8.dp)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Compartir", fontSize = 11.5.sp, color = Color.White)
            }

            Button(
              onClick = {
                try {
                  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(serverUrl))
                  context.startActivity(intent)
                } catch (e: Exception) {
                  Toast.makeText(context, "No se pudo abrir el navegador", Toast.LENGTH_SHORT).show()
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
              modifier = Modifier
                .weight(1f)
                .testTag("open_pc_browser_button"),
              shape = RoundedCornerShape(8.dp)
            ) {
              Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Abrir", fontSize = 11.5.sp, color = Color.White)
            }
          }
        }
      }
    }

    // 3. Personalización de la Impresión Térmica (15t2 - 48mm)
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Print, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Impresión Térmica 15t2 (48mm x 216mm)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
            }
          }

          Text(
            text = "Personaliza el encabezado y pie de página de los comprobantes y comandas.",
            fontSize = 11.5.sp,
            color = palette.textMuted
          )

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = businessName,
            onValueChange = { businessName = it },
            label = { Text("Nombre del Negocio") },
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
              value = rif,
              onValueChange = { rif = it },
              label = { Text("RIF") },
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
              value = phone,
              onValueChange = { phone = it },
              label = { Text("Teléfono") },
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

          OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Dirección") },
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

          OutlinedTextField(
            value = ticketHeader,
            onValueChange = { ticketHeader = it },
            label = { Text("Mensaje de Encabezado") },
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

          Spacer(modifier = Modifier.height(6.dp))

          OutlinedTextField(
            value = ticketFooter,
            onValueChange = { ticketFooter = it },
            label = { Text("Mensaje de Despedida / Pie de Ticket") },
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

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                val updated = config.copy(
                  businessName = businessName,
                  rif = rif,
                  phone = phone,
                  address = address,
                  ticketHeader = ticketHeader,
                  ticketFooter = ticketFooter
                )
                viewModel.saveConfig(updated)
              },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
              modifier = Modifier
                .weight(1f)
                .testTag("save_printer_config_button")
            ) {
              Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Guardar Cambios", fontWeight = FontWeight.Bold, color = Color.White)
            }

            OutlinedButton(
              onClick = {
                val sampleText = """
                  ================================
                          LA PARRILLA 200         
                         RIF: $rif
                     Telf: $phone
                  ================================
                  TICKET DE PRUEBA 48MM
                  IMPRESORA TERMICA 15T2
                  --------------------------------
                  * Impresión de 32 columnas OK
                  * Sincronización en la nube OK
                  * Descuento de stock en vivo OK
                  ================================
                  $ticketFooter
                  ================================
                """.trimIndent()
                viewModel.showThermalTicket("Prueba Térmica 15t2", sampleText)
              },
              modifier = Modifier.testTag("test_print_button"),
              border = BorderStroke(1.dp, palette.borderSubtle),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary)
            ) {
              Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Probar 48mm")
            }
          }
        }
      }
    }

    // 3. Gestión de Usuarios, Personal y Claves (Sin Correos / Google)
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgSurface)
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Group, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Gestión de Personal y Claves", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.textPrimary)
            }

            if (actualRole == UserRole.ADMIN) {
              Button(
                onClick = { showAddUserDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("add_staff_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nuevo Personal", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
              }
            }
          }

          Text(
            text = "Administra las cuentas de acceso, cambia usuarios y claves en cualquier momento y agrega nuevo personal.",
            fontSize = 11.5.sp,
            color = palette.textMuted
          )

          Spacer(modifier = Modifier.height(12.dp))

          // Tarjeta destacada de Modificación Rápida de Administrador
          val adminUser = systemUsers.firstOrNull { it.role.equals("ADMIN", ignoreCase = true) }
            ?: SystemUserDoc(username = "admin", password = "admin200", displayName = "Administrador", role = "ADMIN")

          Surface(
            color = palette.bgBannerRed,
            border = BorderStroke(1.dp, GrillCrimson),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("👑 Cuenta Administrador", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textPrimary)
                  Text(
                    text = "Usuario: @${adminUser.username}  |  Clave: ${adminUser.password}",
                    fontSize = 12.sp,
                    color = palette.accentAmberText,
                    fontWeight = FontWeight.Bold
                  )
                }

                if (actualRole == UserRole.ADMIN) {
                  Button(
                    onClick = { showAdminQuickChangeDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("change_admin_creds_button")
                  ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cambiar Admin", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          // Conmutador de vista de rol
          if (actualRole == UserRole.ADMIN) {
            Surface(
              color = palette.bgCardElevated,
              border = BorderStroke(1.dp, palette.borderSubtle),
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Modo de Vista de Pantalla", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.textPrimary)
                  Text(
                    text = "Viendo como: ${if (role == UserRole.ADMIN) "👑 Administrador (Acceso Total)" else "🍳 Personal (Solo Pedidos e Inventario)"}",
                    fontSize = 11.sp,
                    color = if (role == UserRole.ADMIN) palette.accentRedText else palette.accentGreenText,
                    fontWeight = FontWeight.Bold
                  )
                }

                Button(
                  onClick = {
                    if (role == UserRole.ADMIN) {
                      viewModel.toggleRoleViewMode(UserRole.STAFF)
                    } else {
                      viewModel.toggleRoleViewMode(UserRole.ADMIN)
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = if (role == UserRole.ADMIN) GreenSuccess else GrillCrimson),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (role == UserRole.ADMIN) "Ver como Cocina" else "Ver como Admin",
                    fontSize = 11.sp,
                    color = Color.White
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          Text("Cuentas de Usuarios Registradas:", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = palette.textPrimary)
          Spacer(modifier = Modifier.height(8.dp))

          if (systemUsers.isEmpty()) {
            Text(
              text = "Cargando usuarios o lista vacía. El admin inicial es @admin / clave: admin200.",
              fontSize = 11.sp,
              color = palette.textMuted
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              for (usr in systemUsers) {
                val isCurrentLoggedUser = usr.username.equals(loggedUser?.username, ignoreCase = true)
                var showPassword by remember { mutableStateOf(false) }

                Surface(
                  color = palette.bgCardElevated,
                  border = BorderStroke(1.dp, palette.borderSubtle),
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = usr.displayName.ifBlank { usr.username },
                          fontWeight = FontWeight.Bold,
                          fontSize = 13.5.sp,
                          color = palette.textPrimary
                        )
                        if (isCurrentLoggedUser) {
                          Spacer(modifier = Modifier.width(6.dp))
                          Surface(
                            color = Color(0xFF455A64),
                            shape = RoundedCornerShape(4.dp)
                          ) {
                            Text(
                              text = "SESIÓN ACTUAL",
                              fontSize = 9.sp,
                              color = Color.White,
                              fontWeight = FontWeight.Black,
                              modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                          }
                        }
                      }

                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                          text = "@${usr.username}",
                          fontSize = 11.5.sp,
                          color = palette.accentAmberText,
                          fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = "• Clave: ${if (showPassword) usr.password else "••••••"}",
                          fontSize = 11.sp,
                          color = palette.textMuted
                        )
                        IconButton(
                          onClick = { showPassword = !showPassword },
                          modifier = Modifier.size(24.dp)
                        ) {
                          Icon(
                            imageVector = if (showPassword) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Mostrar clave",
                            tint = palette.textMuted,
                            modifier = Modifier.size(14.dp)
                          )
                        }
                      }

                      Surface(
                        color = if (usr.role.equals("ADMIN", ignoreCase = true)) palette.bgBannerRed else palette.bgBannerGreen,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                      ) {
                        Text(
                          text = if (usr.role.equals("ADMIN", ignoreCase = true)) "👑 ROL: ADMINISTRADOR (CONTROL TOTAL)" else "🍳 ROL: PERSONAL (STAFF)",
                          fontSize = 9.5.sp,
                          color = if (usr.role.equals("ADMIN", ignoreCase = true)) palette.accentRedText else palette.accentGreenText,
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                      }

                      if (!usr.isAdmin) {
                        val appPerms = mutableListOf<String>()
                        if (usr.canUsePosApp) appPerms.add("POS")
                        if (usr.canUseKitchenApp) appPerms.add("Cocina")
                        if (usr.canUseBillingApp) appPerms.add("Cobrar")
                        if (usr.canUseInventoryApp) appPerms.add("Inventario")
                        if (usr.canUseClosuresApp) appPerms.add("Cierres")
                        if (usr.canUseMenuApp) appPerms.add("Menú")
                        if (usr.canUseSettingsApp) appPerms.add("Ajustes")

                        val pcPerms = mutableListOf<String>()
                        if (usr.canAccessPc) {
                          if (usr.canUsePosPc) pcPerms.add("POS")
                          if (usr.canUseKitchenPc) pcPerms.add("Cocina")
                          if (usr.canUseBillingPc) pcPerms.add("Cobros")
                          if (usr.canUseInventoryPc) pcPerms.add("Stock")
                          if (usr.canUseReportsPc) pcPerms.add("Reportes")
                        }

                        Text(
                          text = "📱 App: ${if (appPerms.isEmpty()) "Sin permisos" else appPerms.joinToString(", ")}",
                          fontSize = 10.sp,
                          color = palette.accentBlueText,
                          modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                          text = if (usr.canAccessPc) "💻 PC: ${if (pcPerms.isEmpty()) "Solo lectura" else pcPerms.joinToString(", ")}" else "💻 PC: 🚫 Sin acceso a computadora",
                          fontSize = 10.sp,
                          color = if (usr.canAccessPc) palette.accentGreenText else palette.accentRedText,
                          modifier = Modifier.padding(top = 1.dp)
                        )
                      }
                      Text(
                        text = if (usr.alarmSoundEnabled) "🔊 Alarma urgente: SONIDO ACTIVADO" else "🔇 Alarma urgente: SILENCIADA por Admin",
                        fontSize = 10.sp,
                        color = if (usr.alarmSoundEnabled) palette.accentAmberText else palette.textMuted,
                        modifier = Modifier.padding(top = 1.dp)
                      )
                    }

                    // Acciones de edición y eliminación (solo si el que está conectado es ADMIN)
                    if (actualRole == UserRole.ADMIN) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        IconButton(
                          onClick = { viewModel.toggleUserAlarmSound(usr.username, !usr.alarmSoundEnabled) },
                          modifier = Modifier
                            .size(36.dp)
                            .testTag("toggle_sound_${usr.username}")
                        ) {
                          Icon(
                            imageVector = if (usr.alarmSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (usr.alarmSoundEnabled) "Desactivar alarma sonora" else "Activar alarma sonora",
                            tint = if (usr.alarmSoundEnabled) palette.accentAmberText else palette.textMuted,
                            modifier = Modifier.size(18.dp)
                          )
                        }

                        IconButton(
                          onClick = { userToEdit = usr },
                          modifier = Modifier
                            .size(36.dp)
                            .testTag("edit_user_${usr.username}")
                        ) {
                          Icon(
                            Icons.Default.Edit,
                            contentDescription = "Editar",
                            tint = palette.accentBlueText,
                            modifier = Modifier.size(18.dp)
                          )
                        }

                        IconButton(
                          onClick = { userToDelete = usr },
                          modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_user_${usr.username}")
                        ) {
                          Icon(
                            Icons.Default.Delete,
                            contentDescription = "Eliminar",
                            tint = palette.accentRedText,
                            modifier = Modifier.size(18.dp)
                          )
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

    // 4. Limpieza Segura de Pedidos y Cierres de Prueba (Solo Administrador Principal 'admin')
    if (isPrimaryAdmin) {
      item {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("clear_test_orders_closures_card"),
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = palette.bgBannerRed),
          border = BorderStroke(1.dp, GrillCrimson.copy(alpha = 0.55f))
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Delete, contentDescription = null, tint = palette.accentRedText, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "🧹 Limpiar Pedidos y Cierres de Prueba",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = palette.textPrimary
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Elimina únicamente el historial de pedidos y cierres de caja para dejar el sistema limpio antes de operar. Conserva intactos el Menú, Inventario, Clientes, Negocio y Usuarios.",
              fontSize = 11.5.sp,
              color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
              onClick = { showConfirmClearTestDataDialog = true },
              colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("clear_test_orders_closures_button")
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Limpiar Pedidos y Cierres de Prueba", fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }

  // --- DIÁLOGOS DE GESTIÓN DE USUARIOS ---

  // 1. Diálogo Agregar Nuevo Personal
  // 1. Diálogo Agregar Nuevo Personal
  if (showAddUserDialog) {
    var newName by remember { mutableStateOf("") }
    var newUsername by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf("STAFF") }
    var alarmSoundEnabled by remember { mutableStateOf(true) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    // Permisos App
    var canUsePosApp by remember { mutableStateOf(true) }
    var canUseKitchenApp by remember { mutableStateOf(true) }
    var canUseBillingApp by remember { mutableStateOf(true) }
    var canUseInventoryApp by remember { mutableStateOf(false) }
    var canUseClosuresApp by remember { mutableStateOf(false) }
    var canUseMenuApp by remember { mutableStateOf(false) }
    var canUseSettingsApp by remember { mutableStateOf(false) }

    // Permisos PC
    var canAccessPc by remember { mutableStateOf(true) }
    var canUsePosPc by remember { mutableStateOf(true) }
    var canUseKitchenPc by remember { mutableStateOf(true) }
    var canUseBillingPc by remember { mutableStateOf(true) }
    var canUseInventoryPc by remember { mutableStateOf(false) }
    var canUseReportsPc by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showAddUserDialog = false },
      containerColor = palette.bgSurface,
      title = {
        Text("Agregar Nuevo Personal / Usuario", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
      },
      text = {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .height(380.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          item {
            OutlinedTextField(
              value = newName,
              onValueChange = { newName = it },
              label = { Text("Nombre del Colaborador (Ej. María Gómez)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("add_user_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }

          item {
            OutlinedTextField(
              value = newUsername,
              onValueChange = { newUsername = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' } },
              label = { Text("Usuario para Iniciar Sesión (Ej. maria)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("add_user_username_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }

          item {
            OutlinedTextField(
              value = newPassword,
              onValueChange = { newPassword = it },
              label = { Text("Clave / Contraseña (Ej. 1234)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("add_user_password_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }

          item {
            Text("Rol Principal:", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
              RadioButton(
                selected = newRole == "STAFF",
                onClick = { newRole = "STAFF" },
                colors = RadioButtonDefaults.colors(selectedColor = GreenSuccess, unselectedColor = palette.textMuted)
              )
              Text("🍳 Personal (Con Permisos Personalizados)", color = palette.textPrimary, fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              RadioButton(
                selected = newRole == "ADMIN",
                onClick = { newRole = "ADMIN" },
                colors = RadioButtonDefaults.colors(selectedColor = GrillCrimson, unselectedColor = palette.textMuted)
              )
              Text("👑 Administrador (Acceso Total a Todo)", color = palette.textPrimary, fontSize = 12.sp)
            }
          }

          if (newRole == "STAFF") {
            item {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.accentBlueText.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text("📱 Permisos en la Aplicación Android:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.accentBlueText)
                  PermissionCheckboxItem("Tomar Pedidos (POS)", canUsePosApp) { canUsePosApp = it }
                  PermissionCheckboxItem("Monitor de Cocina (KDS)", canUseKitchenApp) { canUseKitchenApp = it }
                  PermissionCheckboxItem("Cobrar Cuentas y Facturar", canUseBillingApp) { canUseBillingApp = it }
                  PermissionCheckboxItem("Inventario e Insumos", canUseInventoryApp) { canUseInventoryApp = it }
                  PermissionCheckboxItem("Cierres de Caja y Finanzas", canUseClosuresApp) { canUseClosuresApp = it }
                  PermissionCheckboxItem("Menú y Platos", canUseMenuApp) { canUseMenuApp = it }
                  PermissionCheckboxItem("Ajustes del Sistema", canUseSettingsApp) { canUseSettingsApp = it }
                }
              }
            }

            item {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.accentGreenText.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text("💻 Permisos en la Computadora (PC / Web):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.accentGreenText)
                  PermissionCheckboxItem("Permitir Acceso a la Computadora (PC)", canAccessPc) { canAccessPc = it }
                  if (canAccessPc) {
                    PermissionCheckboxItem("• Tomar Pedidos en PC", canUsePosPc) { canUsePosPc = it }
                    PermissionCheckboxItem("• Monitor de Cocina en PC", canUseKitchenPc) { canUseKitchenPc = it }
                    PermissionCheckboxItem("• Cobros y Cuentas en PC", canUseBillingPc) { canUseBillingPc = it }
                    PermissionCheckboxItem("• Inventario en PC", canUseInventoryPc) { canUseInventoryPc = it }
                    PermissionCheckboxItem("• Cierres y Finanzas en PC", canUseReportsPc) { canUseReportsPc = it }
                  } else {
                    Text("🚫 Acceso a PC bloqueado para este usuario", fontSize = 10.sp, color = palette.accentRedText, modifier = Modifier.padding(start = 12.dp, top = 2.dp))
                  }
                }
              }
            }
          }

          item {
            Surface(
              color = palette.bgCardElevated,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, palette.accentAmberText.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text("🔊 Control de Alarma (Solo Admin):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.accentAmberText)
                PermissionCheckboxItem("Alarma Sonora Activa en Mensajes Urgentes", alarmSoundEnabled) { alarmSoundEnabled = it }
              }
            }
          }

          if (dialogError != null) {
            item {
              Text(text = dialogError ?: "", color = palette.accentRedText, fontSize = 11.5.sp)
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (newUsername.isBlank() || newPassword.isBlank()) {
              dialogError = "Usuario y clave son obligatorios"
              return@Button
            }
            val newUser = SystemUserDoc(
              id = newUsername.trim().lowercase(),
              username = newUsername.trim().lowercase(),
              password = newPassword.trim(),
              displayName = newName.ifBlank { newUsername },
              role = newRole,
              canUsePosApp = if (newRole == "ADMIN") true else canUsePosApp,
              canUseKitchenApp = if (newRole == "ADMIN") true else canUseKitchenApp,
              canUseBillingApp = if (newRole == "ADMIN") true else canUseBillingApp,
              canUseInventoryApp = if (newRole == "ADMIN") true else canUseInventoryApp,
              canUseClosuresApp = if (newRole == "ADMIN") true else canUseClosuresApp,
              canUseMenuApp = if (newRole == "ADMIN") true else canUseMenuApp,
              canUseSettingsApp = if (newRole == "ADMIN") true else canUseSettingsApp,
              canAccessPc = if (newRole == "ADMIN") true else canAccessPc,
              canUsePosPc = if (newRole == "ADMIN") true else canUsePosPc,
              canUseKitchenPc = if (newRole == "ADMIN") true else canUseKitchenPc,
              canUseBillingPc = if (newRole == "ADMIN") true else canUseBillingPc,
              canUseInventoryPc = if (newRole == "ADMIN") true else canUseInventoryPc,
              canUseReportsPc = if (newRole == "ADMIN") true else canUseReportsPc,
              alarmSoundEnabled = alarmSoundEnabled
            )
            viewModel.saveSystemUser(newUser) { success, err ->
              if (success) {
                showAddUserDialog = false
              } else {
                dialogError = err
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          modifier = Modifier.testTag("confirm_add_user_button")
        ) {
          Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddUserDialog = false }) {
          Text("Cancelar", color = palette.textMuted)
        }
      }
    )
  }

  // 2. Diálogo Editar Usuario y Clave con Permisos
  userToEdit?.let { targetUser ->
    var editName by remember(targetUser) { mutableStateOf(targetUser.displayName) }
    var editUsername by remember(targetUser) { mutableStateOf(targetUser.username) }
    var editPassword by remember(targetUser) { mutableStateOf(targetUser.password) }
    var editRole by remember(targetUser) { mutableStateOf(targetUser.role) }
    var editAlarmSoundEnabled by remember(targetUser) { mutableStateOf(targetUser.alarmSoundEnabled) }
    var editError by remember(targetUser) { mutableStateOf<String?>(null) }

    // Permisos App
    var editCanUsePosApp by remember(targetUser) { mutableStateOf(targetUser.canUsePosApp) }
    var editCanUseKitchenApp by remember(targetUser) { mutableStateOf(targetUser.canUseKitchenApp) }
    var editCanUseBillingApp by remember(targetUser) { mutableStateOf(targetUser.canUseBillingApp) }
    var editCanUseInventoryApp by remember(targetUser) { mutableStateOf(targetUser.canUseInventoryApp) }
    var editCanUseClosuresApp by remember(targetUser) { mutableStateOf(targetUser.canUseClosuresApp) }
    var editCanUseMenuApp by remember(targetUser) { mutableStateOf(targetUser.canUseMenuApp) }
    var editCanUseSettingsApp by remember(targetUser) { mutableStateOf(targetUser.canUseSettingsApp) }

    // Permisos PC
    var editCanAccessPc by remember(targetUser) { mutableStateOf(targetUser.canAccessPc) }
    var editCanUsePosPc by remember(targetUser) { mutableStateOf(targetUser.canUsePosPc) }
    var editCanUseKitchenPc by remember(targetUser) { mutableStateOf(targetUser.canUseKitchenPc) }
    var editCanUseBillingPc by remember(targetUser) { mutableStateOf(targetUser.canUseBillingPc) }
    var editCanUseInventoryPc by remember(targetUser) { mutableStateOf(targetUser.canUseInventoryPc) }
    var editCanUseReportsPc by remember(targetUser) { mutableStateOf(targetUser.canUseReportsPc) }

    AlertDialog(
      onDismissRequest = { userToEdit = null },
      containerColor = palette.bgSurface,
      title = {
        Text("Editar Usuario y Permisos", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
      },
      text = {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .height(380.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          item {
            OutlinedTextField(
              value = editName,
              onValueChange = { editName = it },
              label = { Text("Nombre Completo") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("edit_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }

          item {
            OutlinedTextField(
              value = editUsername,
              onValueChange = { editUsername = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' } },
              label = { Text("Nombre de Usuario") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("edit_username_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }

          item {
            OutlinedTextField(
              value = editPassword,
              onValueChange = { editPassword = it },
              label = { Text("Contraseña / Clave") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("edit_password_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GrillCrimson,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = GrillCrimson,
                unfocusedLabelColor = palette.textMuted,
                focusedContainerColor = palette.bgInput,
                unfocusedContainerColor = palette.bgInput
              )
            )
          }

          item {
            Text("Rol Asignado:", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
              RadioButton(
                selected = editRole == "STAFF",
                onClick = { editRole = "STAFF" },
                colors = RadioButtonDefaults.colors(selectedColor = GreenSuccess, unselectedColor = palette.textMuted)
              )
              Text("🍳 Personal (Con Permisos Asignados)", color = palette.textPrimary, fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              RadioButton(
                selected = editRole == "ADMIN",
                onClick = { editRole = "ADMIN" },
                colors = RadioButtonDefaults.colors(selectedColor = GrillCrimson, unselectedColor = palette.textMuted)
              )
              Text("👑 Administrador (Acceso Total)", color = palette.textPrimary, fontSize = 12.sp)
            }
          }

          if (editRole == "STAFF") {
            item {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.accentBlueText.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text("📱 Permisos en la Aplicación Android:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.accentBlueText)
                  PermissionCheckboxItem("Tomar Pedidos (POS)", editCanUsePosApp) { editCanUsePosApp = it }
                  PermissionCheckboxItem("Monitor de Cocina (KDS)", editCanUseKitchenApp) { editCanUseKitchenApp = it }
                  PermissionCheckboxItem("Cobrar Cuentas y Facturar", editCanUseBillingApp) { editCanUseBillingApp = it }
                  PermissionCheckboxItem("Inventario e Insumos", editCanUseInventoryApp) { editCanUseInventoryApp = it }
                  PermissionCheckboxItem("Cierres de Caja y Finanzas", editCanUseClosuresApp) { editCanUseClosuresApp = it }
                  PermissionCheckboxItem("Menú y Platos", editCanUseMenuApp) { editCanUseMenuApp = it }
                  PermissionCheckboxItem("Ajustes del Sistema", editCanUseSettingsApp) { editCanUseSettingsApp = it }
                }
              }
            }

            item {
              Surface(
                color = palette.bgCardElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.accentGreenText.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text("💻 Permisos en la Computadora (PC / Web):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.accentGreenText)
                  PermissionCheckboxItem("Permitir Acceso a la Computadora (PC)", editCanAccessPc) { editCanAccessPc = it }
                  if (editCanAccessPc) {
                    PermissionCheckboxItem("• Tomar Pedidos en PC", editCanUsePosPc) { editCanUsePosPc = it }
                    PermissionCheckboxItem("• Monitor de Cocina en PC", editCanUseKitchenPc) { editCanUseKitchenPc = it }
                    PermissionCheckboxItem("• Cobros y Cuentas en PC", editCanUseBillingPc) { editCanUseBillingPc = it }
                    PermissionCheckboxItem("• Inventario en PC", editCanUseInventoryPc) { editCanUseInventoryPc = it }
                    PermissionCheckboxItem("• Cierres y Finanzas en PC", editCanUseReportsPc) { editCanUseReportsPc = it }
                  } else {
                    Text("🚫 Acceso a PC bloqueado para este usuario", fontSize = 10.sp, color = palette.accentRedText, modifier = Modifier.padding(start = 12.dp, top = 2.dp))
                  }
                }
              }
            }
          }

          item {
            Surface(
              color = palette.bgCardElevated,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, palette.accentAmberText.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text("🔊 Control de Alarma (Solo Admin):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.accentAmberText)
                PermissionCheckboxItem("Alarma Sonora Activa en Mensajes Urgentes", editAlarmSoundEnabled) { editAlarmSoundEnabled = it }
              }
            }
          }

          if (editError != null) {
            item {
              Text(text = editError ?: "", color = palette.accentRedText, fontSize = 11.5.sp)
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (editUsername.isBlank() || editPassword.isBlank()) {
              editError = "Usuario y clave no pueden estar vacíos"
              return@Button
            }
            val updated = targetUser.copy(
              displayName = editName.ifBlank { editUsername },
              username = editUsername.trim().lowercase(),
              password = editPassword.trim(),
              role = editRole,
              canUsePosApp = if (editRole == "ADMIN") true else editCanUsePosApp,
              canUseKitchenApp = if (editRole == "ADMIN") true else editCanUseKitchenApp,
              canUseBillingApp = if (editRole == "ADMIN") true else editCanUseBillingApp,
              canUseInventoryApp = if (editRole == "ADMIN") true else editCanUseInventoryApp,
              canUseClosuresApp = if (editRole == "ADMIN") true else editCanUseClosuresApp,
              canUseMenuApp = if (editRole == "ADMIN") true else editCanUseMenuApp,
              canUseSettingsApp = if (editRole == "ADMIN") true else editCanUseSettingsApp,
              canAccessPc = if (editRole == "ADMIN") true else editCanAccessPc,
              canUsePosPc = if (editRole == "ADMIN") true else editCanUsePosPc,
              canUseKitchenPc = if (editRole == "ADMIN") true else editCanUseKitchenPc,
              canUseBillingPc = if (editRole == "ADMIN") true else editCanUseBillingPc,
              canUseInventoryPc = if (editRole == "ADMIN") true else editCanUseInventoryPc,
              canUseReportsPc = if (editRole == "ADMIN") true else editCanUseReportsPc,
              alarmSoundEnabled = editAlarmSoundEnabled
            )
            viewModel.saveSystemUser(updated, previousUsername = targetUser.username) { success, err ->
              if (success) {
                userToEdit = null
              } else {
                editError = err
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          modifier = Modifier.testTag("confirm_edit_user_button")
        ) {
          Text("Guardar Cambios", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { userToEdit = null }) {
          Text("Cancelar", color = palette.textMuted)
        }
      }
    )
  }

  // 3. Diálogo Eliminar Usuario
  userToDelete?.let { targetUser ->
    AlertDialog(
      onDismissRequest = { userToDelete = null },
      containerColor = palette.bgSurface,
      title = {
        Text("¿Eliminar Usuario?", color = palette.textPrimary, fontWeight = FontWeight.Bold)
      },
      text = {
        Text(
          text = "¿Estás seguro de que deseas eliminar la cuenta de '@${targetUser.username}' (${targetUser.displayName})? Esta acción no se puede deshacer.",
          color = palette.textSecondary,
          fontSize = 13.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteSystemUser(targetUser.username) { _, _ ->
              userToDelete = null
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
          modifier = Modifier.testTag("confirm_delete_user_button")
        ) {
          Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { userToDelete = null }) {
          Text("Cancelar", color = palette.textMuted)
        }
      }
    )
  }

  // 4. Diálogo Modificar Usuario y Clave de Administrador
  if (showAdminQuickChangeDialog) {
    val currentAdmin = systemUsers.firstOrNull { it.role.equals("ADMIN", ignoreCase = true) }
      ?: SystemUserDoc(username = "admin", password = "admin200", displayName = "Administrador", role = "ADMIN")

    var adminUsernameInput by remember { mutableStateOf(currentAdmin.username) }
    var adminPasswordInput by remember { mutableStateOf(currentAdmin.password) }
    var adminNameInput by remember { mutableStateOf(currentAdmin.displayName) }
    var adminError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showAdminQuickChangeDialog = false },
      containerColor = palette.bgSurface,
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Key, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(22.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Cambiar Usuario y Clave Admin", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Personaliza las credenciales maestras del Administrador a tu antojo.",
            fontSize = 12.sp,
            color = palette.textMuted
          )

          OutlinedTextField(
            value = adminNameInput,
            onValueChange = { adminNameInput = it },
            label = { Text("Nombre del Administrador") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_name_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = GrillCrimson,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            )
          )

          OutlinedTextField(
            value = adminUsernameInput,
            onValueChange = { adminUsernameInput = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' } },
            label = { Text("Nuevo Usuario Administrador") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_username_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = GrillCrimson,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            )
          )

          OutlinedTextField(
            value = adminPasswordInput,
            onValueChange = { adminPasswordInput = it },
            label = { Text("Nueva Clave Administrador") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("admin_password_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = GrillCrimson,
              unfocusedBorderColor = palette.borderSubtle,
              focusedTextColor = palette.textPrimary,
              unfocusedTextColor = palette.textPrimary,
              focusedLabelColor = GrillCrimson,
              unfocusedLabelColor = palette.textMuted,
              focusedContainerColor = palette.bgInput,
              unfocusedContainerColor = palette.bgInput
            )
          )

          if (adminError != null) {
            Text(text = adminError ?: "", color = palette.accentRedText, fontSize = 11.5.sp)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (adminUsernameInput.isBlank() || adminPasswordInput.isBlank()) {
              adminError = "El usuario y la clave no pueden estar vacíos"
              return@Button
            }
            val updatedAdmin = currentAdmin.copy(
              displayName = adminNameInput.ifBlank { "Administrador" },
              username = adminUsernameInput.trim().lowercase(),
              password = adminPasswordInput.trim(),
              role = "ADMIN"
            )
            viewModel.saveSystemUser(updatedAdmin, previousUsername = currentAdmin.username) { success, err ->
              if (success) {
                showAdminQuickChangeDialog = false
              } else {
                adminError = err
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          modifier = Modifier.testTag("confirm_change_admin_button")
        ) {
          Text("Actualizar Admin", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAdminQuickChangeDialog = false }) {
          Text("Cancelar", color = palette.textMuted)
        }
      }
    )
  }

  if (isPrimaryAdmin && showConfirmClearTestDataDialog) {
    AlertDialog(
      onDismissRequest = { showConfirmClearTestDataDialog = false },
      containerColor = palette.bgSurface,
      title = {
        Text("¿Limpiar Pedidos y Cierres de Prueba?", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
      },
      text = {
        Text(
          text = "Se eliminarán todos los documentos de 'orders' (pedidos/comandas) y 'closures' (cierres de caja).\n\nNO se tocará el Menú, Inventario, Clientes, Usuarios ni Configuración.",
          color = palette.textSecondary,
          fontSize = 13.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showConfirmClearTestDataDialog = false
            viewModel.clearTestOrdersAndClosures()
          },
          colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
          modifier = Modifier.testTag("confirm_clear_test_orders_closures_button")
        ) {
          Text("Sí, Limpiar Ahora", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showConfirmClearTestDataDialog = false }) {
          Text("Cancelar", color = palette.textMuted)
        }
      }
    )
  }
}

@Composable
private fun PermissionCheckboxItem(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  val palette = LocalParrillaColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 2.dp)
  ) {
    Checkbox(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = CheckboxDefaults.colors(
        checkedColor = GrillCrimson,
        uncheckedColor = palette.borderSubtle,
        checkmarkColor = Color.White
      )
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      color = if (checked) palette.textPrimary else palette.textMuted,
      fontSize = 12.sp,
      fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal
    )
  }
}
