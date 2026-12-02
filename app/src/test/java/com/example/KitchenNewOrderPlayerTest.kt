package com.example

import com.example.data.notification.KitchenAlertTone
import com.example.data.notification.KitchenNewOrderPlayer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KitchenNewOrderPlayerTest {

  @Test
  fun songDurationIsFifteenSecondsAndProfilesAreDistinctAndAudible() {
    val mobilePcm = KitchenNewOrderPlayer.buildSongPcm(isTvMode = false)
    val tvPcm = KitchenNewOrderPlayer.buildSongPcm(isTvMode = true)

    val mobileDurationSec = mobilePcm.size.toDouble() / KitchenNewOrderPlayer.SAMPLE_RATE
    val tvDurationSec = tvPcm.size.toDouble() / KitchenNewOrderPlayer.SAMPLE_RATE

    assertTrue("La alerta móvil/tablet debe durar ~15s, fue: $mobileDurationSec", mobileDurationSec in 14.5..15.5)
    assertTrue("La alerta Smart TV debe durar ~15s, fue: $tvDurationSec", tvDurationSec in 14.5..15.5)
    assertTrue("La duración declarada debe ser 15s", KitchenNewOrderPlayer.TOTAL_DURATION_SECONDS in 14.5..15.5)

    val mobilePeak = mobilePcm.maxOfOrNull { kotlin.math.abs(it.toInt()) } ?: 0
    val tvPeak = tvPcm.maxOfOrNull { kotlin.math.abs(it.toInt()) } ?: 0
    assertTrue("El audio móvil debe ser audible e intenso, pico=$mobilePeak", mobilePeak > 8000)
    assertTrue("El audio Smart TV debe ser audible e intenso, pico=$tvPeak", tvPeak > 8000)
    assertFalse("El perfil Smart TV debe diferenciarse del perfil móvil/tablet", tvPcm.contentEquals(mobilePcm))

    val explicitTones = KitchenAlertTone.entries.filter { it != KitchenAlertTone.AUTO }
    val pcms = explicitTones.map { tone ->
      val pcm = KitchenNewOrderPlayer.buildSongPcm(isTvMode = false, tone = tone)
      val durSec = pcm.size.toDouble() / KitchenNewOrderPlayer.SAMPLE_RATE
      val peak = pcm.maxOfOrNull { kotlin.math.abs(it.toInt()) } ?: 0
      assertTrue("El tono ${tone.id} debe durar ~15s, fue: $durSec", durSec in 14.5..15.5)
      assertTrue("El tono ${tone.id} debe ser audible, pico=$peak", peak > 8000)
      pcm
    }
    for (i in pcms.indices) {
      for (j in i + 1 until pcms.size) {
        assertFalse(
          "Los tonos ${explicitTones[i].id} y ${explicitTones[j].id} deben ser distintos",
          pcms[i].contentEquals(pcms[j])
        )
      }
    }

    KitchenNewOrderPlayer.stop()
    assertFalse("stop() debe dejar el estado de reproducción inactivo", KitchenNewOrderPlayer.isPlaying())
  }
}
