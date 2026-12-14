package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.AudioOutputRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-permission hardware audio output monitor using Android AudioDeviceCallback.
 * Detects Speaker, Wired Headphones, Bluetooth A2DP/LE Audio, and USB-C DACs in real time
 * so Neo Player can auto-switch per-device DSP/EQ profiles cleanly.
 */
class OutputDeviceProfiler(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _currentRoute = MutableStateFlow(detectActiveRoute())
    val currentRoute: StateFlow<AudioOutputRoute> = _currentRoute.asStateFlow()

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
            audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
        }
    }

    private fun refreshRoute() {
        val route = detectActiveRoute()
        _currentRoute.value = route
        AudioEngineBus.publishOutputDevice(route.displayLabel)
        com.example.util.WalkmanDiagnostics.log(
            "AUDIO_ROUTE",
            "Active output=${route.displayLabel}, usbRates=${AudioEngineBus.supportedUsbDacRates.joinToString(",")}"
        )
    }

    private fun detectActiveRoute(): AudioOutputRoute {
        val outputs = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (_: Exception) {
            AudioEngineBus.supportedUsbDacRates = IntArray(0)
            return AudioOutputRoute.SPEAKER
        }

        var hasUsbDac = false
        var hasBluetooth = false
        var hasWired = false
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
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> hasBluetooth = true

                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_AUX_LINE -> hasWired = true

                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET || dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                    ) {
                        hasBluetooth = true
                    }
                }
            }
        }

        AudioEngineBus.supportedUsbDacRates = usbRates.sorted().toIntArray()

        return when {
            hasUsbDac -> AudioOutputRoute.USB_DAC
            hasWired -> AudioOutputRoute.WIRED_HEADSET
            hasBluetooth -> AudioOutputRoute.BLUETOOTH
            else -> AudioOutputRoute.SPEAKER
        }
    }
}
