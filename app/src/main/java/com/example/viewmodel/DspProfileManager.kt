package com.example.viewmodel

import com.example.audio.AudioEngineBus
import com.example.data.KuroDeckPreferences
import com.example.model.AudioOutputRoute
import com.example.model.DspConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Manages live DSP configuration updates, per-output-device EQ profile auto-switching,
 * and debounced DataStore persistence (350ms) so continuous slider drags never flood disk I/O.
 */
class DspProfileManager(
    private val prefs: KuroDeckPreferences,
    private val scope: CoroutineScope
) {
    private var persistJob: Job? = null
    private var lastInitializedRoute: AudioOutputRoute? = null

    fun updateAndPersistDebounced(
        activeRoute: AudioOutputRoute,
        immediateDiskSave: Boolean = false,
        transform: (DspConfig) -> DspConfig
    ): DspConfig {
        AudioEngineBus.updateDspConfig(transform)
        val snapshot = AudioEngineBus.currentConfigSnapshot
        schedulePersist(snapshot, activeRoute, immediateDiskSave)
        return snapshot
    }

    private fun schedulePersist(
        snapshot: DspConfig,
        route: AudioOutputRoute,
        immediate: Boolean
    ) {
        persistJob?.cancel()
        persistJob = scope.launch {
            if (!immediate) {
                delay(350L)
            }
            prefs.saveDspConfig(snapshot)
            if (snapshot.autoDeviceProfiles) {
                prefs.saveDeviceProfile(route, snapshot)
            }
        }
    }

    /**
     * Switches DSP profile automatically when audio output route changes (e.g. Speaker -> BT / USB DAC).
     * Returns an optional HUD status banner message.
     */
    suspend fun handleOutputRouteChange(route: AudioOutputRoute): String? {
        val prev = lastInitializedRoute
        lastInitializedRoute = route
        if (prev == null || prev == route) return null

        val currentCfg = AudioEngineBus.currentConfigSnapshot
        if (!currentCfg.autoDeviceProfiles) return null

        val savedProfile = prefs.loadDeviceProfile(route, currentCfg)
        return if (savedProfile != null) {
            AudioEngineBus.setDspConfig(savedProfile)
            prefs.saveDspConfig(savedProfile)
            "AUTO EQ LOADED // ${route.displayLabel}"
        } else {
            prefs.saveDeviceProfile(route, currentCfg)
            "OUTPUT LOCKED // ${route.displayLabel}"
        }
    }

    fun cancel() {
        persistJob?.cancel()
    }
}
