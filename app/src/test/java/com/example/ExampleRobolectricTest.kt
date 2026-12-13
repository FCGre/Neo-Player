package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Walkman", appName)
  }

  @Test
  fun `cue sheet parser extracts chapters and timestamps`() {
    val cue = """
      PERFORMER "REPLACED OST"
      TITLE "PHOENIX CITY"
      FILE "album.flac" WAVE
        TRACK 01 AUDIO
          TITLE "NEON DAWN"
          INDEX 01 00:00:00
        TRACK 02 AUDIO
          TITLE "CHROMATIC RAIN"
          INDEX 01 02:30:00
    """.trimIndent()
    val parsed = com.example.data.CueSheetParser.parse(cue)
    assertEquals("PHOENIX CITY", parsed.albumTitle)
    assertEquals(2, parsed.chapters.size)
    assertEquals("NEON DAWN", parsed.chapters[0].title)
    assertEquals(150_000L, parsed.chapters[1].startMs)
  }

  @Test
  fun `lrc parser parses synced timestamps and finds active line`() {
    val lrc = """
      [00:05.00]First line
      [00:12.50]Second line
      [00:25.00]Third line
    """.trimIndent()
    val lines = com.example.data.LrcLyricsParser.parse(lrc)
    assertEquals(3, lines.size)
    assertEquals(1, com.example.data.LrcLyricsParser.findActiveLineIndex(lines, 15_000L))
  }

  @Test
  fun `flac metadata cache stores and flushes header info`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val key = com.example.data.FlacMetadataCache.buildKey("content://audio/99", 1700000000L, 42000000L)
    val info = com.example.data.LosslessHeaderInfo(
      format = "FLAC",
      sampleRateHz = 96000,
      bitDepth = 24,
      channels = 2,
      totalSamples = 12345678L,
      replayGainDb = -4.2f,
      embeddedLyrics = "[00:01.00]TEST LINE"
    )
    com.example.data.FlacMetadataCache.put(key, info)
    com.example.data.FlacMetadataCache.flushIfDirty(context)
    val cached = com.example.data.FlacMetadataCache.get(key)
    assertEquals(96000, cached?.sampleRateHz)
    assertEquals(24, cached?.bitDepth)
    assertEquals(-4.2f, cached?.replayGainDb)
  }

  @Test
  fun `cyber playback service initializes media session without throwing`() {
    val controller = org.robolectric.Robolectric.buildService(
      com.example.audio.CyberPlaybackService::class.java
    ).create()
    val service = controller.get()
    org.junit.Assert.assertNotNull(service)
    controller.destroy()
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  @Test
  fun `walkman bitmap loader resolves default cover uri`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val loader = com.example.audio.WalkmanBitmapLoader(context)
    val bitmap = loader.loadBitmap(com.example.audio.WalkmanBitmapLoader.DEFAULT_COVER_URI).get()
    org.junit.Assert.assertNotNull(bitmap)
    org.junit.Assert.assertTrue(bitmap.width > 0 && bitmap.height > 0)
  }
}
