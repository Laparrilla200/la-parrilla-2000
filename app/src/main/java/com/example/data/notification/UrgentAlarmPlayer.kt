package com.example.data.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/**
 * Controlador singleton de alarma sonora y vibración continua para mensajes urgentes.
 * La alarma solo se detiene cuando se invoca [stopAlarm] tras la respuesta del destinatario.
 */
object UrgentAlarmPlayer {

  private const val TAG = "UrgentAlarmPlayer"
  private var mediaPlayer: MediaPlayer? = null
  private var vibrator: Vibrator? = null

  @Volatile
  var isPlaying: Boolean = false
    private set

  @Synchronized
  fun startAlarm(context: Context) {
    if (isPlaying) return
    val appCtx = context.applicationContext
    try {
      val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

      if (alarmUri != null) {
        val player = MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ALARM)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          setDataSource(appCtx, alarmUri)
          isLooping = true
          setVolume(1.0f, 1.0f)
          prepare()
          start()
        }
        mediaPlayer = player
      }
      startVibration(appCtx)
      isPlaying = true
    } catch (e: Exception) {
      Log.w(TAG, "No se pudo reproducir alarma con MediaPlayer: ${e.message}")
      startVibration(appCtx)
      isPlaying = true
    }
  }

  private fun startVibration(context: Context) {
    try {
      val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      vibrator = vib
      if (vib != null && vib.hasVibrator()) {
        val pattern = longArrayOf(0, 600, 250, 600, 400)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
          @Suppress("DEPRECATION")
          vib.vibrate(pattern, 0)
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Error activando vibración de alarma: ${e.message}")
    }
  }

  @Synchronized
  fun stopAlarm() {
    isPlaying = false
    try {
      mediaPlayer?.apply {
        if (isPlaying) stop()
        reset()
        release()
      }
    } catch (_: Exception) {
    } finally {
      mediaPlayer = null
    }
    try {
      vibrator?.cancel()
    } catch (_: Exception) {
    } finally {
      vibrator = null
    }
  }
}
