package com.example.data.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Tonos disponibles para las alertas de nuevos pedidos en Cocina (~15 segundos).
 */
enum class KitchenAlertTone(
  val id: String,
  val label: String,
  val shortLabel: String,
  val description: String
) {
  AUTO(
    id = "AUTO",
    label = "Automático (Smart TV / Móvil)",
    shortLabel = "Auto",
    description = "Usa Sirena Smart TV en modo TV y Campana Doble en teléfono o tablet"
  ),
  SIRENA_TV(
    id = "SIRENA_TV",
    label = "Sirena Fanfarria Smart TV",
    shortLabel = "Sirena TV",
    description = "Fanfarria ascendente intensa de alta proyección a distancia (15s)"
  ),
  CAMPANA_DOBLE(
    id = "CAMPANA_DOBLE",
    label = "Campana Doble Cocina",
    shortLabel = "Campana",
    description = "Timbre clásico brillante de doble golpe para barra y pase (15s)"
  ),
  ALERTA_TURBO(
    id = "ALERTA_TURBO",
    label = "Alerta Turbo Urgente",
    shortLabel = "Turbo",
    description = "Pulso rítmico rápido de triple golpe para horas pico (15s)"
  ),
  MARIMBA_BRASA(
    id = "MARIMBA_BRASA",
    label = "Marimba Brasa (Musical)",
    shortLabel = "Marimba",
    description = "Melodía alegre tipo marimba tropical con armónicos cálidos (15s)"
  ),
  CARILLON_SUAVE(
    id = "CARILLON_SUAVE",
    label = "Carillón Prolongado",
    shortLabel = "Carillón",
    description = "Campanadas armónicas claras estilo Westminster (15s)"
  );

  fun resolveEffective(isTvMode: Boolean): KitchenAlertTone {
    return if (this == AUTO) {
      if (isTvMode) SIRENA_TV else CAMPANA_DOBLE
    } else {
      this
    }
  }

  companion object {
    fun fromId(raw: String?): KitchenAlertTone {
      val clean = raw?.trim()?.uppercase() ?: return AUTO
      return entries.firstOrNull { it.id == clean } ?: AUTO
    }
  }
}

/**
 * Reproductor de alerta sonora intensa (~15 segundos) para Cocina cuando llega un nuevo pedido (`EN_COCINA`).
 *
 * Permite elegir entre múltiples tonos (~15.0s cada uno) o usar el perfil `AUTO` que diferencia Smart TV vs Móvil.
 */
object KitchenNewOrderPlayer {
  private const val TAG = "KitchenNewOrderPlayer"
  const val SAMPLE_RATE = 22_050
  const val TOTAL_DURATION_SECONDS: Double = 15.0

  private data class SongNote(val freqHz: Double, val durationSec: Double)

  // 1. SIRENA_TV: 5 ciclos x 3.00s = 15.00s (sirena ascendente + fanfarria urgente de cocina)
  private val SIRENA_TV_CYCLE = listOf(
    SongNote(880.00, 0.22),   // A5
    SongNote(1318.51, 0.22),  // E6
    SongNote(1567.98, 0.26),  // G6
    SongNote(1760.00, 0.36),  // A6
    SongNote(0.0, 0.12),
    SongNote(1318.51, 0.20),  // E6
    SongNote(1760.00, 0.28),  // A6
    SongNote(1567.98, 0.22),  // G6
    SongNote(1760.00, 0.42),  // A6 sostenido
    SongNote(0.0, 0.14),
    SongNote(987.77, 0.18),   // B5
    SongNote(1318.51, 0.18),  // E6
    SongNote(0.0, 0.20)
  ) // suma = 3.00s

  // 2. CAMPANA_DOBLE: 6 ciclos x 2.50s = 15.00s (timbre clásico de doble golpe)
  private val CAMPANA_CYCLE = listOf(
    SongNote(659.25, 0.16),   // E5
    SongNote(987.77, 0.16),   // B5
    SongNote(1318.51, 0.24),  // E6
    SongNote(0.0, 0.14),
    SongNote(783.99, 0.16),   // G5
    SongNote(1174.66, 0.16),  // D6
    SongNote(1567.98, 0.30),  // G6
    SongNote(0.0, 0.18),
    SongNote(1318.51, 0.18),  // E6
    SongNote(1567.98, 0.28),  // G6
    SongNote(1174.66, 0.22),  // D6
    SongNote(0.0, 0.32)
  ) // suma = 2.50s

  // 3. ALERTA_TURBO: 6 ciclos x 2.50s = 15.00s (triple pulso urgente de alto contraste)
  private val TURBO_CYCLE = listOf(
    SongNote(1046.50, 0.12),  // C6
    SongNote(1567.98, 0.12),  // G6
    SongNote(2093.00, 0.16),  // C7
    SongNote(0.0, 0.10),
    SongNote(1046.50, 0.12),  // C6
    SongNote(1567.98, 0.12),  // G6
    SongNote(2093.00, 0.16),  // C7
    SongNote(0.0, 0.10),
    SongNote(1760.00, 0.18),  // A6
    SongNote(1975.53, 0.18),  // B6
    SongNote(2093.00, 0.34),  // C7
    SongNote(0.0, 0.16),
    SongNote(1567.98, 0.16),  // G6
    SongNote(2093.00, 0.24),  // C7
    SongNote(0.0, 0.24)
  ) // suma = 2.50s

  // 4. MARIMBA_BRASA: 5 ciclos x 3.00s = 15.00s (arpegio musical cálido estilo marimba)
  private val MARIMBA_CYCLE = listOf(
    SongNote(523.25, 0.18),   // C5
    SongNote(659.25, 0.18),   // E5
    SongNote(783.99, 0.18),   // G5
    SongNote(880.00, 0.22),   // A5
    SongNote(1046.50, 0.28),  // C6
    SongNote(783.99, 0.18),   // G5
    SongNote(0.0, 0.12),
    SongNote(659.25, 0.18),   // E5
    SongNote(783.99, 0.18),   // G5
    SongNote(1046.50, 0.24),  // C6
    SongNote(1174.66, 0.22),  // D6
    SongNote(1046.50, 0.32),  // C6
    SongNote(880.00, 0.18),   // A5
    SongNote(783.99, 0.20),   // G5
    SongNote(0.0, 0.14)
  ) // suma = 3.00s

  // 5. CARILLON_SUAVE: 5 ciclos x 3.00s = 15.00s (campanadas armónicas Westminster)
  private val CARILLON_CYCLE = listOf(
    SongNote(659.25, 0.32),   // E5
    SongNote(523.25, 0.32),   // C5
    SongNote(587.33, 0.32),   // D5
    SongNote(392.00, 0.54),   // G4
    SongNote(0.0, 0.16),
    SongNote(392.00, 0.30),   // G4
    SongNote(587.33, 0.30),   // D5
    SongNote(659.25, 0.30),   // E5
    SongNote(523.25, 0.44)    // C5
  ) // suma = 3.00s

  private val NOTES_BY_TONE: Map<KitchenAlertTone, List<SongNote>> = mapOf(
    KitchenAlertTone.SIRENA_TV to buildList { repeat(5) { addAll(SIRENA_TV_CYCLE) } },
    KitchenAlertTone.CAMPANA_DOBLE to buildList { repeat(6) { addAll(CAMPANA_CYCLE) } },
    KitchenAlertTone.ALERTA_TURBO to buildList { repeat(6) { addAll(TURBO_CYCLE) } },
    KitchenAlertTone.MARIMBA_BRASA to buildList { repeat(5) { addAll(MARIMBA_CYCLE) } },
    KitchenAlertTone.CARILLON_SUAVE to buildList { repeat(5) { addAll(CARILLON_CYCLE) } }
  )

  private val playing = AtomicBoolean(false)
  private val playGeneration = AtomicLong(0L)
  private val lastStartedAtMs = AtomicLong(0L)
  @Volatile private var activeTrack: AudioTrack? = null
  @Volatile private var playbackThread: Thread? = null
  private val cachedPcmByTone = ConcurrentHashMap<KitchenAlertTone, ShortArray>()

  fun buildSongPcm(
    isTvMode: Boolean = false,
    tone: KitchenAlertTone = KitchenAlertTone.AUTO
  ): ShortArray {
    val effectiveTone = tone.resolveEffective(isTvMode)
    cachedPcmByTone[effectiveTone]?.let { return it }

    val notes = NOTES_BY_TONE[effectiveTone] ?: NOTES_BY_TONE.getValue(KitchenAlertTone.CAMPANA_DOBLE)
    val totalSamples = notes.sumOf { (it.durationSec * SAMPLE_RATE).toInt() }
    val pcm = ShortArray(totalSamples)
    var offset = 0
    val attackSamples = (0.006 * SAMPLE_RATE).toInt().coerceAtLeast(1)
    val releaseSamples = (0.020 * SAMPLE_RATE).toInt().coerceAtLeast(1)

    for (note in notes) {
      val noteSamples = (note.durationSec * SAMPLE_RATE).toInt()
      if (note.freqHz <= 0.0) {
        offset += noteSamples
        continue
      }
      val twoPiF = 2.0 * PI * note.freqHz
      for (i in 0 until noteSamples) {
        val t = i.toDouble() / SAMPLE_RATE
        val rawWave = when (effectiveTone) {
          KitchenAlertTone.SIRENA_TV, KitchenAlertTone.AUTO -> {
            // Timbre intenso tipo sirena/bocina penetrante (armónicos brillantes impares + pares)
            val f1 = sin(twoPiF * t)
            val f2 = 0.42 * sin(2.0 * twoPiF * t)
            val f3 = 0.34 * sin(3.0 * twoPiF * t)
            val f4 = 0.18 * sin(4.0 * twoPiF * t)
            (f1 + f2 + f3 + f4) * 0.58
          }
          KitchenAlertTone.CAMPANA_DOBLE -> {
            // Timbre agudo y claro tipo campana de barra
            val f1 = sin(twoPiF * t)
            val f2 = 0.35 * sin(2.0 * twoPiF * t)
            val f3 = 0.24 * sin(3.0 * twoPiF * t)
            (f1 + f2 + f3) * 0.56
          }
          KitchenAlertTone.ALERTA_TURBO -> {
            // Timbre cuadrado/cortante de emergencia
            val f1 = sin(twoPiF * t)
            val f3 = 0.40 * sin(3.0 * twoPiF * t)
            val f5 = 0.25 * sin(5.0 * twoPiF * t)
            val f7 = 0.14 * sin(7.0 * twoPiF * t)
            (f1 + f3 + f5 + f7) * 0.62
          }
          KitchenAlertTone.MARIMBA_BRASA -> {
            // Golpe de madera cálido con caída rápida de armónicos
            val f1 = sin(twoPiF * t)
            val f2 = 0.22 * sin(2.0 * twoPiF * t) * exp(-10.0 * t)
            val f4 = 0.16 * sin(4.0 * twoPiF * t) * exp(-18.0 * t)
            (f1 + f2 + f4) * 0.72
          }
          KitchenAlertTone.CARILLON_SUAVE -> {
            // Campanada armónica estilo carillón
            val f1 = sin(twoPiF * t)
            val f2 = 0.28 * sin(2.0 * twoPiF * t)
            val f25 = 0.14 * sin(2.5 * twoPiF * t) * exp(-5.0 * t)
            (f1 + f2 + f25) * 0.66
          }
        }

        val attackEnv = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
        val decayRate = when (effectiveTone) {
          KitchenAlertTone.SIRENA_TV, KitchenAlertTone.AUTO -> 1.5
          KitchenAlertTone.ALERTA_TURBO -> 1.8
          KitchenAlertTone.MARIMBA_BRASA -> 2.8
          KitchenAlertTone.CARILLON_SUAVE -> 2.0
          KitchenAlertTone.CAMPANA_DOBLE -> 2.2
        }
        val decayEnv = exp(-decayRate * (t / note.durationSec))
        val tailRemaining = noteSamples - 1 - i
        val releaseEnv = if (tailRemaining < releaseSamples) tailRemaining.toDouble() / releaseSamples else 1.0
        val gainScale = when {
          effectiveTone == KitchenAlertTone.SIRENA_TV || effectiveTone == KitchenAlertTone.ALERTA_TURBO -> 0.85
          else -> 0.74
        }

        val amp = (rawWave * attackEnv * decayEnv * releaseEnv * gainScale).coerceIn(-0.98, 0.98)
        pcm[offset + i] = (amp * Short.MAX_VALUE).toInt().toShort()
      }
      offset += noteSamples
    }

    cachedPcmByTone[effectiveTone] = pcm
    return pcm
  }

  fun isPlaying(): Boolean = playing.get()

  fun playNewOrderSong(
    context: Context? = null,
    isTvMode: Boolean = false,
    tone: KitchenAlertTone = KitchenAlertTone.AUTO,
    forceRestart: Boolean = false
  ) {
    val now = System.currentTimeMillis()
    // Evitar reiniciar en los primeros 1.2s si llegan múltiples actualizaciones simultáneas (salvo prueba manual)
    if (!forceRestart && playing.get() && (now - lastStartedAtMs.get()) < 1_200L) {
      return
    }

    stop()

    val gen = playGeneration.incrementAndGet()
    lastStartedAtMs.set(now)
    playing.set(true)

    val effectiveTone = tone.resolveEffective(isTvMode)
    val pcm = buildSongPcm(isTvMode = isTvMode, tone = effectiveTone)

    val worker = Thread({
      var track: AudioTrack? = null
      try {
        try {
          val am = context?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
          if (am != null) {
            val currentVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (currentVol == 0 && maxVol > 0) {
              val targetRatio = if (isTvMode) 0.75f else 0.65f
              am.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                (maxVol * targetRatio).toInt().coerceAtLeast(1),
                0
              )
            }
          }
        } catch (_: Exception) {
        }

        val minBufBytes = AudioTrack.getMinBufferSize(
          SAMPLE_RATE,
          AudioFormat.CHANNEL_OUT_MONO,
          AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val attrs = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()

        val format = AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build()

        track = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        } else {
          @Suppress("DEPRECATION")
          AudioTrack(
            AudioManager.STREAM_MUSIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBufBytes,
            AudioTrack.MODE_STREAM
          )
        }

        if (playGeneration.get() != gen || !playing.get()) {
          track.release()
          return@Thread
        }

        activeTrack = track
        track.play()

        val chunkSize = 1024
        var cursor = 0
        while (cursor < pcm.size && playing.get() && playGeneration.get() == gen) {
          val count = minOf(chunkSize, pcm.size - cursor)
          val written = track.write(pcm, cursor, count)
          if (written <= 0) break
          cursor += written
        }

        if (playing.get() && playGeneration.get() == gen) {
          try {
            Thread.sleep(220L)
          } catch (_: InterruptedException) {
          }
        }
      } catch (e: Exception) {
        Log.e(TAG, "Error reproduciendo alerta sonora de nuevo pedido", e)
      } finally {
        if (playGeneration.get() == gen) {
          playing.set(false)
        }
        try {
          track?.pause()
          track?.flush()
          track?.release()
        } catch (_: Exception) {
        }
        if (activeTrack === track) {
          activeTrack = null
        }
      }
    }, "KitchenNewOrderSongThread")

    worker.isDaemon = true
    playbackThread = worker
    worker.start()
  }

  fun stop() {
    playGeneration.incrementAndGet()
    playing.set(false)
    val track = activeTrack
    activeTrack = null
    try {
      track?.pause()
      track?.flush()
      track?.release()
    } catch (_: Exception) {
    }
    try {
      playbackThread?.interrupt()
    } catch (_: Exception) {
    }
    playbackThread = null
  }
}
