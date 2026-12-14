package com.example.audio

import com.example.model.AudioTelemetry
import com.example.model.DspConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lock-free process-wide bridge between the Media3 AudioProcessor / PlaybackService
 * and the Compose UI layer.
 */
object AudioEngineBus {

    private val _dspConfig = MutableStateFlow(DspConfig())
    val dspConfig: StateFlow<DspConfig> = _dspConfig.asStateFlow()

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    @Volatile
    var currentConfigSnapshot: DspConfig = DspConfig()
        private set

    @Volatile
    var activeTrackReplayGainDb: Float? = null

    @Volatile
    var activeTrackIsLossy: Boolean = false

    @Volatile
    var sleepFadeGain: Float = 1.0f

    @Volatile
    var crossfadeGain: Float = 1.0f

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var hapticStrength: com.example.ui.components.HapticStrength = com.example.ui.components.HapticStrength.MEDIUM

    @Volatile
    var mechanicalSfxEnabled: Boolean = true

    @Volatile
    var pauseOnHeadsetDisconnect: Boolean = true

    @Volatile
    var autoResumeOnHeadsetConnect: Boolean = false

    @Volatile
    var hardwareOffloadEnabled: Boolean = true

    @Volatile
    var lossyHeadroomGuard: Boolean = true

    @Volatile
    var visualizerPeakHold: Boolean = true

    @Volatile
    var visualizerSensitivity: Float = 1.0f

    @Volatile
    var hideShortClips: Boolean = false

    @Volatile
    var floatOutputEnabled: Boolean = true

    @Volatile
    var usbDacDirectRateEnabled: Boolean = true

    @Volatile
    var supportedUsbDacRates: IntArray = IntArray(0)

    /**
     * Bluetooth AAC/SBC inter-sample headroom guard (dB) applied automatically when Bluetooth
     * earbuds (especially QCY TWS) are connected so BT encoders never clip on loud masters.
     */
    @Volatile
    var bluetoothHeadroomGuardDb: Float = 0f

    @Volatile
    var connectedAccessoryName: String? = null

    private val _detectedAutoEqProfileId = MutableStateFlow<String?>(null)
    val detectedAutoEqProfileId: StateFlow<String?> = _detectedAutoEqProfileId.asStateFlow()

    fun publishDetectedAccessory(accessoryName: String?, autoEqProfileId: String?, btHeadroomDb: Float) {
        connectedAccessoryName = accessoryName
        bluetoothHeadroomGuardDb = btHeadroomDb
        _detectedAutoEqProfileId.value = autoEqProfileId
    }

    private val _serviceSettingsRevision = MutableStateFlow(0)
    val serviceSettingsRevision: StateFlow<Int> = _serviceSettingsRevision.asStateFlow()

    fun notifyServiceSettingsChanged() {
        _serviceSettingsRevision.update { it + 1 }
    }

    /**
     * Set to false when MainActivity stops / screen turns off so CyberDspAudioProcessor
     * skips FFT, VU, and oscilloscope processing entirely during background playback.
     */
    @Volatile
    var uiTelemetryActive: Boolean = true

    /**
     * Enabled only while the full-screen CRT Oscilloscope overlay is visible.
     */
    @Volatile
    var oscilloscopeActive: Boolean = false

    fun updateDspConfig(transform: (DspConfig) -> DspConfig) {
        _dspConfig.update { prev ->
            val next = transform(prev)
            currentConfigSnapshot = next
            next
        }
    }

    fun setDspConfig(config: DspConfig) {
        currentConfigSnapshot = config
        _dspConfig.value = config
    }

    /**
     * Zero-allocation lock-free live telemetry buffers read directly by 60-120fps VSync Canvas
     * visualizers & VU meters without causing Jetpack Compose recompositions.
     */
    val liveSpectrumTargets: FloatArray = FloatArray(32)
    val livePeakTargets: FloatArray = FloatArray(32)

    @Volatile
    var liveVuLeft: Float = 0f

    @Volatile
    var liveVuRight: Float = 0f

    @Volatile
    var liveClipLeft: Boolean = false

    @Volatile
    var liveClipRight: Boolean = false

    @Volatile
    var liveBassEnergy: Float = 0f

    @Volatile
    var liveAnalysisSequence: Long = 0L

    fun publishLiveFast(
        bands: FloatArray,
        peaks: FloatArray,
        vuLeft: Float,
        vuRight: Float,
        clipLeft: Boolean,
        clipRight: Boolean,
        bassEnergy: Float
    ) {
        val count = minOf(bands.size, liveSpectrumTargets.size)
        for (i in 0 until count) {
            liveSpectrumTargets[i] = bands[i]
            livePeakTargets[i] = peaks[i]
        }
        liveVuLeft = vuLeft
        liveVuRight = vuRight
        liveClipLeft = clipLeft
        liveClipRight = clipRight
        liveBassEnergy = bassEnergy
        liveAnalysisSequence += 1L
    }

    fun clearLiveFast() {
        for (i in liveSpectrumTargets.indices) {
            liveSpectrumTargets[i] = 0f
            livePeakTargets[i] = 0f
        }
        liveVuLeft = 0f
        liveVuRight = 0f
        liveClipLeft = false
        liveClipRight = false
        liveBassEnergy = 0f
        liveAnalysisSequence += 1L
    }

    fun publishAnalysis(
        spectrum: List<Float>,
        peaks: List<Float>,
        oscLeft: List<Float>?,
        oscRight: List<Float>?,
        vuLeft: Float,
        vuRight: Float,
        clipLeft: Boolean,
        clipRight: Boolean,
        bassEnergy: Float,
        sampleRateHz: Int,
        channels: Int,
        processingPath: String,
        appliedReplayGainDb: Float,
        phaseCorrelation: Float = 1f
    ) {
        _telemetry.update { current ->
            current.copy(
                spectrumBands = spectrum,
                peakHoldBands = peaks,
                oscilloscopeLeft = oscLeft ?: current.oscilloscopeLeft,
                oscilloscopeRight = oscRight ?: current.oscilloscopeRight,
                vuLeft = vuLeft,
                vuRight = vuRight,
                peakClipLeft = clipLeft,
                peakClipRight = clipRight,
                bassEnergy = bassEnergy,
                activeSampleRateHz = sampleRateHz,
                activeChannels = channels,
                processingPath = processingPath,
                activeReplayGainDb = appliedReplayGainDb,
                phaseCorrelation = phaseCorrelation
            )
        }
    }

    fun publishCodecInfo(
        codecLabel: String,
        sampleRateHz: Int? = null,
        channels: Int? = null,
        replayGainDb: Float? = null
    ) {
        if (replayGainDb != null || codecLabel != "ERR") {
            activeTrackReplayGainDb = replayGainDb
        }
        _telemetry.update { current ->
            current.copy(
                activeCodec = codecLabel,
                activeSampleRateHz = sampleRateHz?.takeIf { it > 0 } ?: current.activeSampleRateHz,
                activeChannels = channels?.takeIf { it > 0 } ?: current.activeChannels
            )
        }
    }

    fun publishOutputDevice(deviceLabel: String) {
        _telemetry.update { it.copy(outputDeviceLabel = deviceLabel) }
    }

    fun publishIdleDecay(spectrum: List<Float>, peaks: List<Float>) {
        val count = minOf(spectrum.size, liveSpectrumTargets.size)
        for (i in 0 until count) {
            liveSpectrumTargets[i] = spectrum[i]
            livePeakTargets[i] = peaks.getOrElse(i) { 0f }
        }
        liveVuLeft = (liveVuLeft * 0.72f).takeIf { it > 0.008f } ?: 0f
        liveVuRight = (liveVuRight * 0.72f).takeIf { it > 0.008f } ?: 0f
        liveClipLeft = false
        liveClipRight = false
        liveBassEnergy = (liveBassEnergy * 0.72f).takeIf { it > 0.008f } ?: 0f
        liveAnalysisSequence += 1L

        _telemetry.update { current ->
            val decayedOscL = if (oscilloscopeActive) {
                current.oscilloscopeLeft.map { if (kotlin.math.abs(it) > 0.005f) it * 0.72f else 0f }
            } else {
                current.oscilloscopeLeft
            }
            val decayedOscR = if (oscilloscopeActive) {
                current.oscilloscopeRight.map { if (kotlin.math.abs(it) > 0.005f) it * 0.72f else 0f }
            } else {
                current.oscilloscopeRight
            }
            current.copy(
                spectrumBands = spectrum,
                peakHoldBands = peaks,
                oscilloscopeLeft = decayedOscL,
                oscilloscopeRight = decayedOscR,
                vuLeft = (current.vuLeft * 0.8f).takeIf { it > 0.01f } ?: 0f,
                vuRight = (current.vuRight * 0.8f).takeIf { it > 0.01f } ?: 0f,
                peakClipLeft = false,
                peakClipRight = false,
                bassEnergy = (current.bassEnergy * 0.8f).takeIf { it > 0.01f } ?: 0f
            )
        }
    }
}
