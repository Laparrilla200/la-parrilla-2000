package com.example.data.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.data.model.TvBgMusicTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Reproductor de música ambiental en bucle para Smart TV cuando NO hay pedidos pendientes en cocina.
 * Soporta pistas sintetizadas suaves (Bossa Nova Brasa, Lo-Fi Parrilla, Acústica Suave)
 * o un archivo de audio local seleccionado por el usuario (MP3/WAV/M4A).
 */
object KitchenTvBgMusicPlayer {
  private const val TAG = "KitchenTvBgMusicPlayer"
  private const val SAMPLE_RATE = 22_050

  private val playing = AtomicBoolean(false)
  private val generation = AtomicLong(0L)
  @Volatile private var currentVolume: Float = 0.35f
  @Volatile private var activeTrackId: String = ""
  @Volatile private var activeCustomUri: String = ""
  @Volatile private var audioTrack: AudioTrack? = null
  @Volatile private var mediaPlayer: MediaPlayer? = null
  @Volatile private var workerThread: Thread? = null

  private val cachedLoops = mutableMapOf<TvBgMusicTrack, ShortArray>()

  fun isPlaying(): Boolean = playing.get()

  fun setVolume(volume: Float) {
    val safeVol = volume.coerceIn(0.05f, 1.0f)
    currentVolume = safeVol
    try {
      audioTrack?.setVolume(safeVol)
    } catch (_: Exception) {
    }
    try {
      mediaPlayer?.setVolume(safeVol, safeVol)
    } catch (_: Exception) {
    }
  }

  fun start(
    context: Context,
    track: TvBgMusicTrack,
    volume: Float,
    customUri: String = ""
  ) {
    val safeVol = volume.coerceIn(0.05f, 1.0f)
    currentVolume = safeVol

    if (track == TvBgMusicTrack.NONE) {
      stop()
      return
    }

    if (playing.get() && activeTrackId == track.id && (track != TvBgMusicTrack.CUSTOM_FILE || activeCustomUri == customUri)) {
      setVolume(safeVol)
      return
    }

    stop()
    if (track == TvBgMusicTrack.CUSTOM_FILE && customUri.isBlank()) {
      // Fallback amigable si eligió CUSTOM_FILE pero aún no carga archivo
      startInternalSynth(TvBgMusicTrack.BOSSANOVA_BRASA, safeVol)
      return
    }

    activeTrackId = track.id
    activeCustomUri = customUri
    if (track == TvBgMusicTrack.CUSTOM_FILE) {
      startCustomAudioFile(context, customUri, safeVol)
    } else {
      startInternalSynth(track, safeVol)
    }
  }

  private fun startCustomAudioFile(context: Context, uriString: String, volume: Float) {
    val gen = generation.incrementAndGet()
    playing.set(true)
    try {
      val uri = Uri.parse(uriString)
      val mp = MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        setDataSource(context.applicationContext, uri)
        isLooping = true
        setVolume(volume, volume)
        setOnErrorListener { _, what, extra ->
          Log.w(TAG, "Error MediaPlayer música TV ($what/$extra), usando pista interna")
          if (generation.get() == gen) {
            stop()
            startInternalSynth(TvBgMusicTrack.BOSSANOVA_BRASA, currentVolume)
          }
          true
        }
        prepareAsync()
        setOnPreparedListener { player ->
          if (generation.get() == gen && playing.get()) {
            player.setVolume(currentVolume, currentVolume)
            player.start()
          } else {
            try {
              player.release()
            } catch (_: Exception) {
            }
          }
        }
      }
      mediaPlayer = mp
    } catch (e: Exception) {
      Log.w(TAG, "No se pudo abrir archivo de música personalizado, usando pista integrada: ${e.message}")
      stop()
      startInternalSynth(TvBgMusicTrack.BOSSANOVA_BRASA, volume)
    }
  }

  private fun startInternalSynth(track: TvBgMusicTrack, volume: Float) {
    val gen = generation.incrementAndGet()
    playing.set(true)
    activeTrackId = track.id
    val pcm = buildLoopPcm(track)

    val thread = Thread({
      var trackOut: AudioTrack? = null
      try {
        val minBuf = AudioTrack.getMinBufferSize(
          SAMPLE_RATE,
          AudioFormat.CHANNEL_OUT_MONO,
          AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val attrs = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build()

        val format = AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build()

        trackOut = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        } else {
          @Suppress("DEPRECATION")
          AudioTrack(
            AudioManager.STREAM_MUSIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf,
            AudioTrack.MODE_STREAM
          )
        }

        if (generation.get() != gen || !playing.get()) {
          trackOut.release()
          return@Thread
        }

        audioTrack = trackOut
        try {
          trackOut.setVolume(currentVolume)
        } catch (_: Exception) {
        }
        trackOut.play()

        val chunkSize = 1024
        var cursor = 0
        while (playing.get() && generation.get() == gen) {
          val count = minOf(chunkSize, pcm.size - cursor)
          val written = trackOut.write(pcm, cursor, count)
          if (written <= 0) break
          cursor += written
          if (cursor >= pcm.size) {
            cursor = 0
          }
        }
      } catch (e: Exception) {
        Log.w(TAG, "Error en bucle ambiental TV: ${e.message}")
      } finally {
        if (generation.get() == gen) {
          playing.set(false)
        }
        try {
          trackOut?.pause()
          trackOut?.flush()
          trackOut?.release()
        } catch (_: Exception) {
        }
        if (audioTrack === trackOut) {
          audioTrack = null
        }
      }
    }, "KitchenTvBgMusicThread")

    thread.isDaemon = true
    workerThread = thread
    thread.start()
  }

  private fun buildLoopPcm(track: TvBgMusicTrack): ShortArray {
    synchronized(cachedLoops) {
      cachedLoops[track]?.let { return it }
    }

    val chords: List<List<Double>> = when (track) {
      TvBgMusicTrack.LOFI_PARRILLA -> listOf(
        listOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
        listOf(164.81, 196.00, 246.94, 293.66), // Em7
        listOf(146.83, 174.61, 220.00, 261.63), // Dm7
        listOf(130.81, 164.81, 196.00, 246.94)  // Cmaj7
      )
      TvBgMusicTrack.ACUSTICA_SUAVE -> listOf(
        listOf(196.00, 246.94, 293.66, 392.00), // G
        listOf(164.81, 246.94, 329.63, 392.00), // Em7
        listOf(130.81, 196.00, 261.63, 329.63), // C
        listOf(146.83, 220.00, 293.66, 369.99)  // D
      )
      else -> listOf(
        // BOSSANOVA_BRASA
        listOf(130.81, 164.81, 196.00, 246.94), // Cmaj7
        listOf(220.00, 261.63, 329.63, 392.00), // Am7
        listOf(146.83, 174.61, 220.00, 261.63), // Dm7
        listOf(196.00, 246.94, 293.66, 349.23)  // G7
      )
    }

    val chordSec = 2.0
    val chordSamples = (chordSec * SAMPLE_RATE).toInt()
    val totalSamples = chords.size * chordSamples
    val pcm = ShortArray(totalSamples)
    val attack = (0.08 * SAMPLE_RATE).toInt()
    val release = (0.14 * SAMPLE_RATE).toInt()

    chords.forEachIndexed { chordIdx, freqs ->
      val baseOffset = chordIdx * chordSamples
      for (i in 0 until chordSamples) {
        val t = i.toDouble() / SAMPLE_RATE
        var sum = 0.0
        freqs.forEachIndexed { noteIdx, f ->
          // Arpegio sutil al inicio del compás para sonar musical y orgánico
          val entryOffsetSec = noteIdx * 0.14
          if (t >= entryOffsetSec) {
            val nt = t - entryOffsetSec
            val w = sin(2.0 * PI * f * nt) + 0.22 * sin(4.0 * PI * f * nt) * exp(-2.5 * nt)
            val noteDecay = exp(-0.85 * nt)
            sum += w * noteDecay
          }
        }
        val envAttack = if (i < attack) i.toDouble() / attack else 1.0
        val rem = chordSamples - 1 - i
        val envRelease = if (rem < release) rem.toDouble() / release else 1.0
        val sample = (sum / freqs.size * 0.55 * envAttack * envRelease).coerceIn(-0.9, 0.9)
        pcm[baseOffset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
      }
    }

    synchronized(cachedLoops) {
      cachedLoops[track] = pcm
    }
    return pcm
  }

  fun stop() {
    generation.incrementAndGet()
    playing.set(false)
    activeTrackId = ""
    activeCustomUri = ""

    val tr = audioTrack
    audioTrack = null
    try {
      tr?.pause()
      tr?.flush()
      tr?.release()
    } catch (_: Exception) {
    }

    val mp = mediaPlayer
    mediaPlayer = null
    try {
      if (mp?.isPlaying == true) mp.stop()
      mp?.release()
    } catch (_: Exception) {
    }

    try {
      workerThread?.interrupt()
    } catch (_: Exception) {
    }
    workerThread = null
  }
}
