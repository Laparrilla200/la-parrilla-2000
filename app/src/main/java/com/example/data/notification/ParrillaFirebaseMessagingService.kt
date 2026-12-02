package com.example.data.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.session.SessionManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.security.MessageDigest

/**
 * Servicio Firebase Cloud Messaging (FCM) para recibir y mostrar notificaciones push
 * en segundo plano o incluso cuando la aplicación está cerrada.
 */
class ParrillaFirebaseMessagingService : FirebaseMessagingService() {

  companion object {
    private const val TAG = "ParrillaFCM"
    const val CHANNEL_GENERAL = "parrilla_push_general"
    const val CHANNEL_NEW_ORDER = "parrilla_new_order_alerts"
    const val CHANNEL_URGENT_ALARMS = "parrilla_urgent_alarms"

    fun ensureAllChannels(context: Context) {
      InventoryNotificationHelper.createNotificationChannel(context)
      OrderReadyNotificationHelper.createNotificationChannel(context)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val channel = NotificationChannel(
          CHANNEL_GENERAL,
          "Avisos Generales La Parrilla 200",
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "Notificaciones en segundo plano para pedidos, cocina e inventario"
          enableVibration(true)
        }
        manager?.createNotificationChannel(channel)

        val notifAudioAttr = android.media.AudioAttributes.Builder()
          .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
          .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
        val notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val newOrderChannel = NotificationChannel(
          CHANNEL_NEW_ORDER,
          "Nuevos Pedidos en Cocina",
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "Avisos instantáneos cuando entra un nuevo pedido a cocina"
          enableVibration(true)
          vibrationPattern = longArrayOf(0, 400, 150, 400, 150, 500)
          setSound(notifUri, notifAudioAttr)
          setBypassDnd(true)
        }
        manager?.createNotificationChannel(newOrderChannel)

        val alarmAudioAttr = android.media.AudioAttributes.Builder()
          .setUsage(android.media.AudioAttributes.USAGE_ALARM)
          .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
          ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        val urgentChannel = NotificationChannel(
          CHANNEL_URGENT_ALARMS,
          "Alarmas Urgentes de Personal",
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "Mensajes urgentes con alarma que requieren respuesta obligatoria"
          enableVibration(true)
          vibrationPattern = longArrayOf(0, 600, 200, 600, 200, 600)
          setSound(alarmUri, alarmAudioAttr)
          setBypassDnd(true)
        }
        manager?.createNotificationChannel(urgentChannel)
      }
    }

    fun tokenDocId(token: String): String {
      val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
      return "android_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }
  }

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    Log.i(TAG, "Nuevo token FCM registrado")
    try {
      val sessionUser = SessionManager(applicationContext).getSession()
      val databaseId = getString(R.string.firestore_database_id)
      val db = FirebaseFirestore.getInstance(databaseId)
      val docId = tokenDocId(token)
      val payload = mapOf(
        "id" to docId,
        "token" to token,
        "platform" to "ANDROID",
        "username" to (sessionUser?.username ?: ""),
        "displayName" to (sessionUser?.displayName ?: "Dispositivo Android"),
        "role" to (sessionUser?.role ?: "STAFF"),
        "enabled" to true,
        "updatedAt" to System.currentTimeMillis()
      )
      db.collection("fcm_tokens").document(docId).set(payload, SetOptions.merge())
    } catch (e: Exception) {
      Log.w(TAG, "No se pudo sincronizar nuevo token FCM: ${e.message}")
    }
  }

  override fun onMessageReceived(remoteMessage: RemoteMessage) {
    super.onMessageReceived(remoteMessage)
    val data = remoteMessage.data
    val type = data["type"]?.uppercase() ?: "GENERAL"
    val sessionUser = SessionManager(applicationContext).getSession()

    if (type == "URGENT_ALERT") {
      val target = data["targetUsername"]?.trim()?.lowercase() ?: "all"
      val sender = data["senderUsername"]?.trim()?.lowercase() ?: ""
      val currentUsername = sessionUser?.username?.trim()?.lowercase() ?: ""
      if (target != "all" && currentUsername.isNotBlank() && target != currentUsername) {
        return
      }
      if (target == "all" && currentUsername.isNotBlank() && sender == currentUsername) {
        return
      }
      val payloadSound = data["alarmSoundEnabled"] != "false"
      val localSound = sessionUser?.alarmSoundEnabled != false
      val shouldRing = payloadSound && localSound
      if (shouldRing) {
        UrgentAlarmPlayer.startAlarm(applicationContext)
      }
      val title = remoteMessage.notification?.title ?: data["title"] ?: "🚨 Mensaje Urgente"
      val body = remoteMessage.notification?.body ?: data["body"] ?: "Responde en la app para detener la alarma."
      val chId = if (shouldRing) CHANNEL_URGENT_ALARMS else CHANNEL_GENERAL
      showBackgroundNotification(
        title = title,
        body = body,
        channelId = chId,
        notificationId = (data["alertId"]?.hashCode() ?: System.currentTimeMillis().toInt()),
        isUrgentAlarm = true,
        withSound = shouldRing
      )
      return
    }

    val title = remoteMessage.notification?.title
      ?: data["title"]
      ?: when (type) {
        "NEW_ORDER" -> "🔥 ¡Nuevo Pedido en Cocina!"
        "ORDER_CANCELLED" -> "🚫 Pedido Cancelado"
        "ORDER_READY" -> "🍽️ ¡Pedido LISTO en Cocina!"
        "LOW_STOCK" -> "⚠️ Alerta de Stock Crítico"
        else -> "La Parrilla 200"
      }
    val body = remoteMessage.notification?.body
      ?: data["body"]
      ?: "Tienes una nueva actualización en tiempo real."

    // Respetar regla: alertas de inventario solo al administrador
    if (type == "LOW_STOCK") {
      if (sessionUser != null && !sessionUser.isAdmin) {
        return
      }
    }

    val channelId = when (type) {
      "NEW_ORDER" -> CHANNEL_NEW_ORDER
      "ORDER_READY" -> OrderReadyNotificationHelper.CHANNEL_ID
      "LOW_STOCK" -> InventoryNotificationHelper.CHANNEL_ID
      else -> CHANNEL_GENERAL
    }

    val notificationId = (data["orderId"]?.hashCode() ?: type.hashCode()) + (System.currentTimeMillis() % 10000).toInt()
    showBackgroundNotification(title, body, channelId, notificationId)
  }

  private fun showBackgroundNotification(
    title: String,
    body: String,
    channelId: String,
    notificationId: Int,
    isUrgentAlarm: Boolean = false,
    withSound: Boolean = true
  ) {
    try {
      ensureAllChannels(applicationContext)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
          applicationContext,
          Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
      }

      val intent = Intent(applicationContext, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
      val pendingIntent = PendingIntent.getActivity(
        applicationContext,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val soundUri = if (isUrgentAlarm) {
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
          ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
      } else {
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      }
      val builder = NotificationCompat.Builder(applicationContext, channelId)
        .setSmallIcon(R.drawable.ic_parrilla_logo)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(if (isUrgentAlarm) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(pendingIntent)
        .setAutoCancel(!isUrgentAlarm)
        .setOngoing(isUrgentAlarm)
        .setFullScreenIntent(if (isUrgentAlarm) pendingIntent else null, isUrgentAlarm)

      if (withSound) {
        builder.setSound(soundUri)
      } else {
        builder.setSilent(true)
      }
      if (isUrgentAlarm) {
        builder.setCategory(NotificationCompat.CATEGORY_ALARM)
      }

      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      manager?.notify(notificationId, builder.build())
    } catch (e: Exception) {
      Log.e(TAG, "Error mostrando notificación FCM: ${e.message}", e)
    }
  }
}
