package com.example

import com.example.data.AppSettings
import com.example.data.LrcLibOnlineFetcher
import com.example.data.WalkmanBackupManager
import com.example.data.WalkmanBackupPayload
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.TrackBookmark
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.ui.components.HapticStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric unit tests for org.json-backed Walkman codecs:
 * - WalkmanBackupManager JSON round-trip & validation
 * - LrcLibOnlineFetcher single & multi-result duration-matched parsing
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WalkmanDataCodecsTest {

    @Test
    fun walkmanBackupManager_roundTripPreservesAllUserData() {
        val original = WalkmanBackupPayload(
            dspConfig = DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                eqPresetId = "custom",
                bandGainsDb = listOf(3f, 2f, 1f, 0f, -1f, -1f, 0f, 1.5f, 2.5f, 3f),
                preampDb = -1.5f,
                stereoWidth = 1.2f,
                tapeWarmth = 0.35f,
                crossfeedAmount = 0.25f,
                playbackSpeed = 1.1f,
                playbackPitch = 0.95f,
                chronosActive = true,
                crossfadeSeconds = 4,
                skipSilenceEnabled = true,
                parametricEnabled = true,
                autoEqProfileId = "sony_xm5"
            ),
            themeMode = NeoThemeMode.AMOLED_VOID,
            appSettings = AppSettings(
                hapticStrength = HapticStrength.HEAVY,
                crtScanlinesEnabled = true,
                keepScreenOn = true,
                seekStepSeconds = 15,
                mechanicalSfxEnabled = false
            ),
            favoriteIds = setOf("trk_1", "trk_42"),
            playlists = listOf(
                UserPlaylist(id = "pl_1", name = "Night Tape", trackIds = listOf("trk_1", "trk_2"))
            ),
            bookmarks = listOf(
                TrackBookmark(id = "bm_1", trackId = "trk_1", positionMs = 45_000L, label = "Solo")
            ),
            tagOverrides = mapOf(
                "trk_1" to TrackTagOverride(
                    trackId = "trk_1",
                    title = "Analog Dream",
                    artist = "Kuro",
                    album = "Cassette 99",
                    genre = "Synthwave",
                    year = "2026"
                )
            ),
            excludedFolders = setOf("WhatsApp Audio", "Recordings"),
            minTrackDurationSec = 30
        )

        val json = WalkmanBackupManager.serialize(original)
        val restored = WalkmanBackupManager.deserialize(json)

        assertNotNull("Valid Walkman backup JSON must deserialize", restored)
        requireNotNull(restored)
        assertEquals(NeoThemeMode.AMOLED_VOID, restored.themeMode)
        assertEquals(30, restored.minTrackDurationSec)
        assertEquals(setOf("WhatsApp Audio", "Recordings"), restored.excludedFolders)
        assertEquals(setOf("trk_1", "trk_42"), restored.favoriteIds)
        assertEquals(1, restored.playlists.size)
        assertEquals("Night Tape", restored.playlists.first().name)
        assertEquals(listOf("trk_1", "trk_2"), restored.playlists.first().trackIds)
        assertEquals(1, restored.bookmarks.size)
        assertEquals(45_000L, restored.bookmarks.first().positionMs)
        assertEquals("Analog Dream", restored.tagOverrides["trk_1"]?.title)
        assertEquals(HapticStrength.HEAVY, restored.appSettings.hapticStrength)
        assertEquals(15, restored.appSettings.seekStepSeconds)
        assertEquals(4, restored.dspConfig.crossfadeSeconds)
        assertEquals(1.2f, restored.dspConfig.stereoWidth, 0.01f)
        assertTrue(restored.dspConfig.chronosActive)
    }

    @Test
    fun walkmanBackupManager_rejectsInvalidOrForeignJson() {
        assertNull(WalkmanBackupManager.deserialize("""{"app":"OtherApp"}"""))
        assertNull(WalkmanBackupManager.deserialize("not valid json"))
    }

    @Test
    fun lrcLibOnlineFetcher_parsesSyncedPreferredAndMatchesClosestDuration() {
        val singleJson = """
            {
              "trackName": "Midnight Signal",
              "syncedLyrics": "[00:12.00] First line\n[00:16.50] Second line",
              "plainLyrics": "First line\nSecond line"
            }
        """.trimIndent()
        val single = LrcLibOnlineFetcher.parseSingleResult(singleJson)
        assertNotNull(single)
        assertTrue(single!!.isSynced)
        assertTrue(single.rawLrc.contains("[00:12.00]"))

        val searchJson = """
            [
              {"duration": 180.0, "syncedLyrics": "[00:05.00] Short edit"},
              {"duration": 242.0, "syncedLyrics": "[00:10.00] Album master"},
              {"duration": 241.0, "plainLyrics": "Plain only"}
            ]
        """.trimIndent()
        val best = LrcLibOnlineFetcher.parseSearchResults(searchJson, targetDurationSec = 240L)
        assertNotNull(best)
        assertTrue(best!!.isSynced)
        assertTrue(best.rawLrc.contains("Album master"))

        val plainOnlyJson = """[{"duration": 200.0, "plainLyrics": "Pure plain lyrics"}]"""
        val plain = LrcLibOnlineFetcher.parseSearchResults(plainOnlyJson, targetDurationSec = 200L)
        assertNotNull(plain)
        assertFalse(plain!!.isSynced)
        assertEquals("Pure plain lyrics", plain.rawLrc)
    }

    @Test
    fun cyberpunkTheme_resolvesYellowCyanPaletteAndIdRoundTrip() {
        assertEquals(NeoThemeMode.CYBERPUNK, NeoThemeMode.fromId("cyberpunk"))
        val spec = com.example.ui.theme.NeoPalettes.resolve(NeoThemeMode.CYBERPUNK, null)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFCEE0A), spec.cyberYellow)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF00F0FF), spec.neonCyan)
    }
}
