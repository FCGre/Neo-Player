package com.example

import android.content.Context
import androidx.media3.common.Player
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.KuroDeckPreferences
import com.example.data.LrcLibOnlineFetcher
import com.example.data.WalkmanBackupManager
import com.example.data.WalkmanBackupPayload
import com.example.data.db.WalkmanDatabase
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.TrackBookmark
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.ui.components.HapticStrength
import com.example.util.WalkmanDiagnostics
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
                mechanicalSfxEnabled = false,
                floatOutputEnabled = false,
                usbDacDirectRateEnabled = false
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
            minTrackDurationSec = 30,
            shuffleEnabled = true,
            repeatMode = Player.REPEAT_MODE_ONE
        )

        val json = WalkmanBackupManager.serialize(original)
        val restored = WalkmanBackupManager.deserialize(json)

        assertNotNull("Valid Walkman backup JSON must deserialize", restored)
        requireNotNull(restored)
        assertEquals(NeoThemeMode.AMOLED_VOID, restored.themeMode)
        assertEquals(30, restored.minTrackDurationSec)
        assertTrue(restored.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_ONE, restored.repeatMode)
        assertFalse(restored.appSettings.floatOutputEnabled)
        assertFalse(restored.appSettings.usbDacDirectRateEnabled)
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

    @Test
    fun roomLibraryRepository_persistsPlaylistsBookmarksTagsStatsAndCachedLyrics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WalkmanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = WalkmanLibraryRepository(db.walkmanDao(), legacyPrefs = null)

            // 1. Playlists
            val pl = UserPlaylist(id = "pl_cyb", name = "Night City", trackIds = listOf("t1", "t2"))
            repo.upsertPlaylist(pl)
            assertEquals(listOf(pl), repo.getAllPlaylists())

            // 2. Bookmarks
            val bm = TrackBookmark(id = "bm_1", trackId = "t1", positionMs = 12_500L, label = "Intro Drop")
            repo.upsertBookmark(bm)
            assertEquals(listOf(bm), repo.getAllBookmarks())

            // 3. Tag overrides
            val ov = TrackTagOverride(trackId = "t1", title = "V's Theme", artist = "Samurai", album = "2077")
            repo.saveTagOverride(ov)
            assertEquals("V's Theme", repo.getAllTagOverrides()["t1"]?.title)

            // 4. Listening stats atomic increment
            val s1 = repo.recordTrackPlayStat("t1", incrementPlay = true, addListenedMs = 5_000L)
            val s2 = repo.recordTrackPlayStat("t1", incrementPlay = false, addListenedMs = 5_000L)
            assertEquals(1, s1.playCount)
            assertEquals(1, s2.playCount)
            assertEquals(10_000L, s2.totalListenedMs)

            // 5. LRCLIB offline disk cache
            repo.saveCachedLyrics("t1", "[00:05.00] Wake up", "LRCLIB SYNCED")
            val cached = repo.getCachedLyrics("t1")
            assertNotNull(cached)
            assertEquals("[00:05.00] Wake up", cached!!.rawLrc)
            assertEquals("LRCLIB SYNCED", cached.sourceLabel)

            // Cleanup verify
            repo.deletePlaylist("pl_cyb")
            repo.deleteBookmark("bm_1")
            repo.clearTagOverride("t1")
            assertTrue(repo.getAllPlaylists().isEmpty())
            assertTrue(repo.getAllBookmarks().isEmpty())
            assertTrue(repo.getAllTagOverrides().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun kuroDeckPreferences_persistsShuffleRepeatAndAudioEngineToggles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = KuroDeckPreferences(context)

        prefs.saveShuffleEnabled(true)
        prefs.saveRepeatMode(Player.REPEAT_MODE_ONE)
        prefs.saveAppSettings(AppSettings(floatOutputEnabled = false, usbDacDirectRateEnabled = false))

        assertTrue(prefs.shuffleEnabledFlow.first())
        assertEquals(Player.REPEAT_MODE_ONE, prefs.repeatModeFlow.first())
        val settings = prefs.appSettingsFlow.first()
        assertFalse(settings.floatOutputEnabled)
        assertFalse(settings.usbDacDirectRateEnabled)

        prefs.saveShuffleEnabled(false)
        prefs.saveRepeatMode(Player.REPEAT_MODE_OFF)
        assertFalse(prefs.shuffleEnabledFlow.first())
        assertEquals(Player.REPEAT_MODE_OFF, prefs.repeatModeFlow.first())
    }

    @Test
    fun walkmanDiagnostics_recordsRingBufferAndBuildsReport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WalkmanDiagnostics.clear()
        WalkmanDiagnostics.log("TEST", "Engine initialized at 96kHz Float32")
        val report = WalkmanDiagnostics.buildReport(context)
        assertTrue(report.contains("WALKMAN DIAGNOSTIC REPORT"))
        assertTrue(report.contains("OEM Profile:"))
        assertTrue(report.contains("BT Accessory:"))
        assertTrue(report.contains("Engine initialized at 96kHz Float32"))
        assertTrue(report.contains("Float32 Output Pref:"))
        assertTrue(report.contains("USB DAC Direct Rate:"))
    }

    @Test
    fun hardwareProfile_detectsSamsungAndXiaomiOemTuningAndThermalGuard() {
        assertEquals(com.example.util.OemFamily.SAMSUNG, com.example.util.HardwareProfile.detectOemFamily("samsung", "samsung"))
        assertEquals(com.example.util.OemFamily.XIAOMI, com.example.util.HardwareProfile.detectOemFamily("Xiaomi", "Redmi"))
        assertEquals(com.example.util.OemFamily.XIAOMI, com.example.util.HardwareProfile.detectOemFamily("Xiaomi", "POCO"))
        assertEquals(com.example.util.OemFamily.GENERIC, com.example.util.HardwareProfile.detectOemFamily("Google", "google"))

        val samsungWarm = com.example.util.HardwareProfileState(
            userMode = com.example.util.PerformanceMode.AUTO,
            detectedTier = com.example.util.PerformanceTier.ULTRA,
            oemFamily = com.example.util.OemFamily.SAMSUNG,
            isThermalThrottled = true,
            isSevereThermal = false
        )
        assertEquals(
            "Samsung MODERATE thermal should step smoothly to BALANCED instead of laggy ECO",
            com.example.util.PerformanceTier.BALANCED,
            com.example.util.HardwareProfile.resolveEffectiveTier(samsungWarm)
        )
        assertEquals(160_000, samsungWarm.pcmMinBufferUs)
        assertEquals(-0.3f, samsungWarm.oemHeadroomGuardDb, 0.001f)

        val samsungSevere = samsungWarm.copy(isSevereThermal = true)
        assertEquals(
            com.example.util.PerformanceTier.ECO,
            com.example.util.HardwareProfile.resolveEffectiveTier(samsungSevere)
        )

        val xiaomiStd = com.example.util.HardwareProfileState(
            oemFamily = com.example.util.OemFamily.XIAOMI,
            effectiveTier = com.example.util.PerformanceTier.BALANCED
        )
        assertEquals(180_000, xiaomiStd.pcmMinBufferUs)
        assertEquals(520_000, xiaomiStd.pcmMaxBufferUs)
        assertEquals(65_000, xiaomiStd.exoMaxBufferMs)
        assertEquals(-0.6f, xiaomiStd.oemHeadroomGuardDb, 0.001f)
    }

    @Test
    fun qcyAutoEq_matchesQcyT13ProAndProvidesCalibrated5BandProfiles() {
        assertEquals("qcy_t13_pro", DspConfig.matchAccessoryAutoEqId("QCY-T13 Pro"))
        assertEquals("qcy_t13_pro", DspConfig.matchAccessoryAutoEqId("QCY T13PRO"))
        assertEquals("qcy_t13_anc", DspConfig.matchAccessoryAutoEqId("QCY-T13 ANC"))
        assertEquals("qcy_melobuds", DspConfig.matchAccessoryAutoEqId("QCY MeloBuds ANC"))
        assertEquals("qcy_melobuds", DspConfig.matchAccessoryAutoEqId("QCY-HT05"))
        assertEquals("qcy_t13_pro", DspConfig.matchAccessoryAutoEqId("QCY-T18"))
        assertNull(DspConfig.matchAccessoryAutoEqId("Generic Speaker"))

        val t13Pro = DspConfig.findAutoEqProfile("qcy_t13_pro")
        assertNotNull(t13Pro)
        requireNotNull(t13Pro)
        assertEquals("QCY T13 PRO", t13Pro.name)
        assertEquals(5, t13Pro.bands.size)
        assertTrue("QCY T13 Pro profile must cut mid-bass bloat", t13Pro.bands[1].gainDb < 0f)
        assertTrue("QCY T13 Pro profile must lift vocal presence", t13Pro.bands[2].gainDb > 0f)
        assertTrue("QCY T13 Pro profile must apply negative preamp headroom", t13Pro.preampDb < 0f)
    }

    @Test
    fun dspConfig_defaultsToPureDirectBypass() {
        val defaultConfig = DspConfig()
        assertTrue("Pure Direct must default to enabled in v1.5.0", defaultConfig.pureDirectBypass)
    }

    @Test
    fun onlineMetadataFetcher_parsesTidalAndSpotifyViaOdesliAndItunes() {
        val itunesJson = """
            {
              "results": [
                {
                  "trackName": "Midnight Signal",
                  "artistName": "Kuro Synth",
                  "collectionName": "Neon Tape",
                  "primaryGenreName": "Electronic",
                  "releaseDate": "2025-11-04T08:00:00Z",
                  "trackNumber": 3,
                  "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/100x100bb.jpg",
                  "trackViewUrl": "https://music.apple.com/us/album/123"
                }
              ]
            }
        """.trimIndent()
        val itunesMatches = com.example.data.OnlineMetadataFetcher.parseItunesJson(itunesJson)
        assertEquals(1, itunesMatches.size)
        val seed = itunesMatches.first()
        assertEquals("ITUNES", seed.source)
        assertEquals("2025", seed.year)
        assertEquals("3", seed.trackNumber)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/1000x1000bb.jpg", seed.artworkUrl)

        val odesliJson = """
            {
              "linksByPlatform": {
                "tidal": {
                  "entityUniqueId": "TIDAL_SONG::999",
                  "url": "https://listen.tidal.com/track/999"
                },
                "spotify": {
                  "entityUniqueId": "SPOTIFY_SONG::abc",
                  "url": "https://open.spotify.com/track/abc"
                }
              },
              "entitiesByUniqueId": {
                "TIDAL_SONG::999": {
                  "apiProvider": "tidal",
                  "title": "Midnight Signal (Master)",
                  "artistName": "Kuro Synth",
                  "thumbnailUrl": "https://resources.tidal.com/images/aa/640x640.jpg"
                },
                "SPOTIFY_SONG::abc": {
                  "apiProvider": "spotify",
                  "title": "Midnight Signal",
                  "artistName": "Kuro Synth",
                  "thumbnailUrl": "https://i.scdn.co/image/sp640"
                }
              }
            }
        """.trimIndent()
        val odesliMatches = com.example.data.OnlineMetadataFetcher.parseOdesliJson(odesliJson, seed)
        assertEquals(2, odesliMatches.size)
        val tidal = odesliMatches.first { it.source == "TIDAL" }
        val spotify = odesliMatches.first { it.source == "SPOTIFY" }
        assertEquals("https://resources.tidal.com/images/aa/1280x1280.jpg", tidal.artworkUrl)
        assertEquals("Neon Tape", tidal.album)
        assertEquals("https://i.scdn.co/image/sp640", spotify.artworkUrl)
        assertEquals("https://open.spotify.com/track/abc", spotify.externalUrl)
    }

    @Test
    fun dynamicPaletteExtractor_classifiesMonochromeAndChromaticCovers() {
        val w = 16
        val h = 16
        // 1. Monochrome B&W cover -> isMonochrome = true
        val monoPixels = IntArray(w * h) { idx ->
            if (idx % 2 == 0) 0xFF141414.toInt() else 0xFFEAEAEA.toInt()
        }
        val mono = com.example.ui.theme.DynamicPaletteExtractor.extractFromPixels(monoPixels, w, h)
        assertTrue("Grayscale pixels must classify as monochrome", mono.isMonochrome)

        // 2. Vivid cyan-blue cover -> isMonochrome = false & rich chromatic primary
        val cyanPixels = IntArray(w * h) { 0xFF00D4FF.toInt() }
        val cyan = com.example.ui.theme.DynamicPaletteExtractor.extractFromPixels(cyanPixels, w, h)
        assertFalse("Vibrant cyan cover must not classify as monochrome", cyan.isMonochrome)
        assertTrue("Cyan cover primary should keep strong blue channel", cyan.primary.blue > 0.7f)

        // 3. Soft pastel pink cover -> preserves pastel hue instead of graying out
        val pastelPixels = IntArray(w * h) { 0xFFF4B8D4.toInt() }
        val pastel = com.example.ui.theme.DynamicPaletteExtractor.extractFromPixels(pastelPixels, w, h)
        assertFalse("Pastel cover must not collapse to monochrome", pastel.isMonochrome)
        assertTrue("Pastel cover primary should remain bright", pastel.primary.red > 0.65f)
    }

    @Test
    fun classicSilverThemeAndWcacContrastGuard_maintainAccessibleLegibility() {
        val silverSpec = com.example.ui.theme.NeoPalettes.resolve(
            mode = com.example.model.NeoThemeMode.CLASSIC_SILVER,
            extracted = null,
            oledPureBlack = true // Light theme must stay bright even if OLED black switch is toggled
        )
        assertTrue(com.example.model.NeoThemeMode.CLASSIC_SILVER.isLightTheme)
        assertTrue(
            "Silver Metallic voidBlack must remain bright daytime background",
            com.example.ui.theme.DynamicPaletteExtractor.relativeLuminance(silverSpec.voidBlack) > 0.5
        )
        val inkContrast = com.example.ui.theme.DynamicPaletteExtractor.contrastRatio(
            silverSpec.boneWhite,
            silverSpec.voidBlack
        )
        assertTrue("Silver Metallic text contrast must satisfy WCAG >= 4.5:1 (got $inkContrast)", inkContrast >= 4.5)

        val lowContrastNeon = androidx.compose.ui.graphics.Color(0xFF1A2233)
        val darkBg = androidx.compose.ui.graphics.Color(0xFF0A0D14)
        val guarded = com.example.ui.theme.DynamicPaletteExtractor.ensureMinContrast(
            foreground = lowContrastNeon,
            background = darkBg,
            minRatio = 4.5
        )
        val finalRatio = com.example.ui.theme.DynamicPaletteExtractor.contrastRatio(guarded, darkBg)
        assertTrue("Contrast guard must lift foreground >= 4.5:1 (got $finalRatio)", finalRatio >= 4.5)
    }
}

