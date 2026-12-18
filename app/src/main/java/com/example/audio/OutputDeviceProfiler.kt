package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.AudioOutputRoute
import com.example.model.DspConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OutputRouteSnapshot(
    val route: AudioOutputRoute,
    val accessoryName: String? = null,
    val matchedAutoEqId: String? = null
)

/**
 * Zero-permission hardware audio output monitor using Android AudioDeviceCallback.
 * Detects Speaker, Wired Headphones, Bluetooth A2DP/LE Audio (including QCY T13 Pro / QCY TWS
 * via zero-permission `AudioDeviceInfo.productName`), and USB-C DACs in real time so Walkman
 * can auto-switch per-device DSP/EQ profiles and protect Bluetooth AAC headroom cleanly.
 */
class OutputDeviceProfiler(context: Context) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val initialSnapshot = detectActiveSnapshot()
    private val _currentRoute = MutableStateFlow(initialSnapshot.route)
    val currentRoute: StateFlow<AudioOutputRoute> = _currentRoute.asStateFlow()

    private val _routeSnapshot = MutableStateFlow(initialSnapshot)
    val routeSnapshot: StateFlow<OutputRouteSnapshot> = _routeSnapshot.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoute()
        }
    }

    fun start() {
        refreshRoute()
        try {
            audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            audioManager?.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
        }
    }

    private fun refreshRoute() {
        val snap = detectActiveSnapshot()
        _currentRoute.value = snap.route
        _routeSnapshot.value = snap

        val isQcy = snap.matchedAutoEqId?.startsWith("qcy_") == true
        val btHeadroomDb = when {
            snap.route == AudioOutputRoute.BLUETOOTH && isQcy -> -0.8f
            snap.route == AudioOutputRoute.BLUETOOTH -> -0.4f
            else -> 0f
        }
        AudioEngineBus.publishDetectedAccessory(
            accessoryName = snap.accessoryName,
            autoEqProfileId = snap.matchedAutoEqId,
            btHeadroomDb = btHeadroomDb
        )

        val displayLabel = when {
            snap.route == AudioOutputRoute.BLUETOOTH && !snap.accessoryName.isNullOrBlank() -> {
                "BT // ${snap.accessoryName.uppercase().take(18)}"
            }
            else -> snap.route.displayLabel
        }
        AudioEngineBus.publishOutputDevice(displayLabel)
        com.example.util.WalkmanDiagnostics.log(
            "AUDIO_ROUTE",
            "Active output=$displayLabel, autoEq=${snap.matchedAutoEqId ?: "none"}, btGuard=${btHeadroomDb}dB, usbRates=${AudioEngineBus.supportedUsbDacRates.joinToString(",")}"
        )
    }

    private fun detectActiveSnapshot(): OutputRouteSnapshot {
        val manager = audioManager ?: run {
            AudioEngineBus.supportedUsbDacRates = IntArray(0)
            return OutputRouteSnapshot(AudioOutputRoute.SPEAKER)
        }
        val outputs = try {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (_: Exception) {
            AudioEngineBus.supportedUsbDacRates = IntArray(0)
            return OutputRouteSnapshot(AudioOutputRoute.SPEAKER)
        }

        var hasUsbDac = false
        var hasBluetooth = false
        var hasWired = false
        var btProductName: String? = null
        val usbRates = LinkedHashSet<Int>()

        for (dev in outputs) {
            when (dev.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> {
                    hasUsbDac = true
                    dev.sampleRates
                        .filter { it in 44100..192000 }
                        .forEach { usbRates.add(it) }
                }

                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> {
                    hasBluetooth = true
                    val candidate = dev.productName?.toString()?.trim()?.takeIf {
                        it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true)
                    }
                    if (dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP && candidate != null) {
                        btProductName = candidate
                    } else if (btProductName == null && candidate != null) {
                        btProductName = candidate
                    }
                }

                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_AUX_LINE -> hasWired = true

                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET || dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                    ) {
                        hasBluetooth = true
                        val candidate = dev.productName?.toString()?.trim()?.takeIf {
                            it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true)
                        }
                        if (btProductName == null && candidate != null) {
                            btProductName = candidate
                        }
                    }
                }
            }
        }

        AudioEngineBus.supportedUsbDacRates = usbRates.sorted().toIntArray()

        val route = when {
            hasUsbDac -> AudioOutputRoute.USB_DAC
            hasWired -> AudioOutputRoute.WIRED_HEADSET
            hasBluetooth -> AudioOutputRoute.BLUETOOTH
            else -> AudioOutputRoute.SPEAKER
        }
        val accessory = if (route == AudioOutputRoute.BLUETOOTH) btProductName else null
        val matchedAutoEq = if (route == AudioOutputRoute.BLUETOOTH) {
            DspConfig.matchAccessoryAutoEqId(accessory)
        } else null
        return OutputRouteSnapshot(
            route = route,
            accessoryName = accessory,
            matchedAutoEqId = matchedAutoEq
        )
    }
}
