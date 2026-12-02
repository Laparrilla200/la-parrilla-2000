package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.SystemUserDoc
import com.example.data.model.UrgentAlertDoc
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.GrillCrimson
import com.example.ui.theme.GrillFireRed
import com.example.ui.theme.LocalParrillaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Diálogo bloqueante de alarma urgente.
 * NO tiene botón de cerrar ni botón de silenciar: solo se detiene cuando el destinatario envía una respuesta.
 */
@Composable
fun UrgentAlarmBlockerDialog(
  alert: UrgentAlertDoc,
  isSoundEnabledForMe: Boolean,
  onSendReply: (String) -> Unit
) {
  val palette = LocalParrillaColors.current
  var replyText by remember(alert.id) { mutableStateOf("") }
  val quickReplies = listOf("¡Recibido, voy!", "¡En proceso!", "¡Entendido, listo!", "Dame 2 min")
  val timeStr = remember(alert.createdAt) {
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(alert.createdAt))
  }

  Dialog(
    onDismissRequest = { /* No se puede cerrar sin responder */ },
    properties = DialogProperties(
      dismissOnBackPress = false,
      dismissOnClickOutside = false
    )
  ) {
    Card(
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(2.dp, GrillFireRed),
      colors = CardDefaults.cardColors(containerColor = palette.bgSurface),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("urgent_alarm_blocker_dialog")
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            color = GrillFireRed,
            shape = RoundedCornerShape(10.dp)
          ) {
            Icon(
              imageVector = Icons.Default.NotificationsActive,
              contentDescription = "Alarma Urgente",
              tint = Color.White,
              modifier = Modifier
                .padding(8.dp)
                .size(26.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "MENSAJE URGENTE • $timeStr",
              color = palette.accentRedText,
              fontWeight = FontWeight.Black,
              fontSize = 11.sp
            )
            Text(
              text = alert.title.ifBlank { "Aviso de Administración" },
              color = palette.textPrimary,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 17.sp
            )
            Text(
              text = "De: ${alert.senderName} (@${alert.senderUsername})",
              color = palette.accentAmberText,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Surface(
          color = palette.bgBannerRed,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, GrillCrimson.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = alert.message,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(12.dp)
          )
        }

        Surface(
          color = palette.bgCardElevated,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = if (isSoundEnabledForMe && alert.isHighVolumeAlarm) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
              contentDescription = null,
              tint = if (isSoundEnabledForMe && alert.isHighVolumeAlarm) palette.accentAmberText else palette.textMuted,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = if (isSoundEnabledForMe && alert.isHighVolumeAlarm)
                "Alarma sonora continua activa. Solo se detiene al responder."
              else
                "Sonido silenciado por el Administrador. Responde para confirmar.",
              color = palette.textSecondary,
              fontSize = 11.sp
            )
          }
        }

        Text(
          text = "Respuestas rápidas:",
          color = palette.textSecondary,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(quickReplies) { preset ->
            Surface(
              color = palette.bgChip,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, palette.borderSubtle),
              modifier = Modifier.clickable { replyText = preset }
            ) {
              Text(
                text = preset,
                color = palette.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
          }
        }

        OutlinedTextField(
          value = replyText,
          onValueChange = { replyText = it },
          label = { Text("Escribe tu respuesta obligatoria...") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("urgent_alarm_reply_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GrillFireRed,
            unfocusedBorderColor = palette.borderSubtle,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
          ),
          minLines = 2
        )

        Button(
          onClick = { onSendReply(replyText) },
          enabled = replyText.trim().isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("urgent_alarm_reply_submit")
        ) {
          Icon(Icons.Default.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Enviar Respuesta y Detener Alarma", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
      }
    }
  }
}

/**
 * Centro de Mensajes y Alarmas Urgentes:
 * - Administradores pueden enviar alertas urgentes con alarma a cualquier usuario o a todos,
 *   y el Administrador Principal puede activar/desactivar el sonido de alarma para cada usuario.
 * - Todos los usuarios pueden consultar el historial de mensajes y respuestas.
 */
@Composable
fun UrgentMessagesSheetDialog(
  currentUser: SystemUserDoc?,
  systemUsers: List<SystemUserDoc>,
  urgentAlerts: List<UrgentAlertDoc>,
  isAdmin: Boolean,
  onSendAlert: (targetUsername: String, targetDisplayName: String, title: String, message: String, isHighVolume: Boolean) -> Unit,
  onToggleUserSound: (username: String, enabled: Boolean) -> Unit,
  onReplyAlert: (UrgentAlertDoc, String) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalParrillaColors.current
  var selectedTarget by remember { mutableStateOf("ALL") }
  var titleInput by remember { mutableStateOf("Aviso Urgente") }
  var messageInput by remember { mutableStateOf("") }
  var isHighVolume by remember { mutableStateOf(true) }
  var inlineReplyTargetId by remember { mutableStateOf<String?>(null) }
  var inlineReplyText by remember { mutableStateOf("") }

  val targetsList = remember(systemUsers, currentUser) {
    listOf("ALL" to "Todos los Usuarios") +
      systemUsers
        .filter { !it.username.equals(currentUser?.username, ignoreCase = true) }
        .map { it.username to "${it.displayName.ifBlank { it.username }} (@${it.username})" }
  }

  val timeFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

  Dialog(onDismissRequest = onDismiss) {
    Card(
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, palette.borderSubtle),
      colors = CardDefaults.cardColors(containerColor = palette.bgSurface),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 620.dp)
        .testTag("urgent_messages_center_dialog")
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Campaign, contentDescription = null, tint = GrillFireRed, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text("Mensajes y Alarmas Urgentes", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
              Text("Notificaciones en tiempo real con respuesta obligatoria", color = palette.textMuted, fontSize = 10.5.sp)
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = palette.textPrimary)
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          if (isAdmin) {
            item {
              Surface(
                color = palette.bgBannerRed,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GrillCrimson.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("🚨 Enviar Notificación Tipo Alarma", color = palette.accentAmberText, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                  Text("Destinatario:", color = palette.textSecondary, fontSize = 11.sp)
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(targetsList) { (uname, label) ->
                      FilterChip(
                        selected = selectedTarget == uname,
                        onClick = { selectedTarget = uname },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                          selectedContainerColor = GrillCrimson,
                          selectedLabelColor = Color.White,
                          containerColor = palette.bgChip,
                          labelColor = palette.textPrimary
                        )
                      )
                    }
                  }

                  OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Título del aviso") },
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

                  OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Mensaje para el usuario (no deja de sonar hasta responder)") },
                    minLines = 2,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("urgent_compose_message_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                      focusedBorderColor = GrillCrimson,
                      unfocusedBorderColor = palette.borderSubtle,
                      focusedTextColor = palette.textPrimary,
                      unfocusedTextColor = palette.textPrimary,
                      focusedContainerColor = palette.bgInput,
                      unfocusedContainerColor = palette.bgInput
                    )
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text("🔊 Alarma de alto volumen", color = palette.textPrimary, fontSize = 12.sp)
                    Switch(
                      checked = isHighVolume,
                      onCheckedChange = { isHighVolume = it },
                      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GrillCrimson)
                    )
                  }

                  Button(
                    onClick = {
                      val targetLabel = targetsList.firstOrNull { it.first == selectedTarget }?.second ?: selectedTarget
                      onSendAlert(selectedTarget, targetLabel, titleInput, messageInput, isHighVolume)
                      messageInput = ""
                    },
                    enabled = messageInput.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = GrillCrimson),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("send_urgent_alert_button")
                  ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enviar Alerta Ahora", fontWeight = FontWeight.Bold, color = Color.White)
                  }
                }
              }
            }

            // Control de sonido de alarma por usuario (solo Administrador Principal)
            item {
              Surface(
                color = palette.bgBannerBlue,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("🔊 Control Admin de Sonido por Usuario", color = palette.accentBlueText, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                  Text("El personal no puede apagar su alarma salvo al responder; solo tú decides si su dispositivo emite sonido.", color = palette.textSecondary, fontSize = 10.5.sp)
                  systemUsers.forEach { usr ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text("${usr.displayName.ifBlank { usr.username }} (@${usr.username})", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                          text = if (usr.alarmSoundEnabled) "Sonido Activado 🔊" else "Silenciado por Admin 🔇",
                          color = if (usr.alarmSoundEnabled) palette.accentGreenText else palette.accentRedText,
                          fontSize = 10.sp
                        )
                      }
                      Switch(
                        checked = usr.alarmSoundEnabled,
                        onCheckedChange = { enabled -> onToggleUserSound(usr.username, enabled) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GreenSuccess)
                      )
                    }
                  }
                }
              }
            }
          }

          item {
            Text("Historial Reciente de Mensajes (${urgentAlerts.size})", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }

          if (urgentAlerts.isEmpty()) {
            item {
              Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                Text("No hay mensajes urgentes registrados.", color = palette.textMuted, fontSize = 12.sp)
              }
            }
          } else {
            items(urgentAlerts.take(25), key = { it.id }) { alert ->
              val isActive = alert.status == "ACTIVE"
              Surface(
                color = if (isActive) palette.bgBannerRed else palette.bgCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isActive) GrillFireRed else palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = "${alert.title} • ${timeFormat.format(Date(alert.createdAt))}",
                      color = palette.accentAmberText,
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Bold
                    )
                    Surface(
                      color = if (isActive) GrillFireRed else GreenSuccess,
                      shape = RoundedCornerShape(6.dp)
                    ) {
                      Text(
                        text = if (isActive) "ACTIVA" else "RESPONDIDA",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                  Text("De: ${alert.senderName} → Para: ${alert.targetDisplayName}", color = palette.accentBlueText, fontSize = 11.sp)
                  Text(alert.message, color = palette.textPrimary, fontSize = 12.5.sp)

                  if (!isActive && alert.responseText.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accentGreenText, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "Respuesta (${alert.respondedByName}): \"${alert.responseText}\"",
                        color = palette.accentGreenText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                      )
                    }
                  } else if (isActive && currentUser != null &&
                    (alert.targetUsername.equals("ALL", ignoreCase = true) || alert.targetUsername.equals(currentUser.username, ignoreCase = true)) &&
                    !alert.senderUsername.equals(currentUser.username, ignoreCase = true)
                  ) {
                    if (inlineReplyTargetId == alert.id) {
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                          value = inlineReplyText,
                          onValueChange = { inlineReplyText = it },
                          label = { Text("Responder...") },
                          singleLine = true,
                          modifier = Modifier.weight(1f),
                          colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedContainerColor = palette.bgInput,
                            unfocusedContainerColor = palette.bgInput
                          )
                        )
                        Button(
                          onClick = {
                            onReplyAlert(alert, inlineReplyText)
                            inlineReplyTargetId = null
                            inlineReplyText = ""
                          },
                          colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess)
                        ) {
                          Text("Enviar", fontSize = 11.sp, color = Color.White)
                        }
                      }
                    } else {
                      Button(
                        onClick = { inlineReplyTargetId = alert.id },
                        colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
                        modifier = Modifier.fillMaxWidth()
                      ) {
                        Text("Responder para Detener Alarma", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
}
