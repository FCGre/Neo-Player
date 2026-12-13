package com.example.util

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class PerformanceMode(val id: String, val label: String) {
    AUTO("auto", "AUTO"),
    ULTRA("ultra", "ULTRA"),
    BALANCED("balanced", "BALANCED"),
    ECO("eco", "ECO");

    companion object {
        fun fromId(id: String?): PerformanceMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class PerformanceTier(val label: String) {
    ULTRA("ULTRA"),
    BALANCED("BALANCED"),
    ECO("ECO")
}

@Immutable
data class HardwareProfileState(
    val userMode: PerformanceMode = PerformanceMode.AUTO,
    val detectedTier: PerformanceTier = PerformanceTier.BALANCED,
    val effectiveTier: PerformanceTier = PerformanceTier.BALANCED,
    val totalRamGb: Float = 6.0f,
    val cpuCores: Int = 8,
    val isLowRamDevice: Boolean = false,
    val isPowerSaveActive: Boolean = false,
    val isThermalThrottled: Boolean = false,
    val isSevereThermal: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false
) {
    val telemetryIntervalMs: Long
        get() = when (effectiveTier) {
            PerformanceTier.ULTRA -> 24L
            PerformanceTier.BALANCED -> 33L
            PerformanceTier.ECO -> 66L
        }

    val enableCrtScanlines: Boolean
        get() = effectiveTier != PerformanceTier.ECO

    val enablePulseAnimations: Boolean
        get() = effectiveTier != PerformanceTier.ECO

    val useLightweightResampler: Boolean
        get() = when (effectiveTier) {
            PerformanceTier.ULTRA -> false
            PerformanceTier.ECO -> true
            PerformanceTier.BALANCED -> cpuCores <= 4
        }

    val ioParallelism: Int
        get() = when {
            effectiveTier == PerformanceTier.ULTRA -> 4
            isLowRamDevice || cpuCores <= 4 || effectiveTier == PerformanceTier.ECO -> 2
            else -> 3
        }

    val coilMemoryPercent: Double
        get() = when {
            isLowRamDevice || totalRamGb <= 3.5f -> 0.12
            totalRamGb >= 8.0f -> 0.22
            else -> 0.17
        }

    val preferRgb565Thumbnails: Boolean
        get() = isLowRamDevice || totalRamGb <= 4.5f

    val pcmMinBufferUs: Int
        get() = if (isLowRamDevice || cpuCores <= 4 || effectiveTier == PerformanceTier.ECO) 500_000 else 400_000

    val exoMaxBufferMs: Int
        get() = if (isLowRamDevice || totalRamGb <= 3.5f) 30_000 else 60_000
}

/**
 * Hardware-adaptive runtime monitor that inspects RAM, CPU core count, Android Media Performance Class,
 * Battery Saver mode, and live Thermal Throttling state to tune audio buffers, DSP resampler cost,
 * Coil artwork memory, I/O concurrency, and Compose animations automatically across devices.
 */
object HardwareProfile {

    private val initialized = AtomicBoolean(false)
    private val _state = MutableStateFlow(HardwareProfileState())
    val state: StateFlow<HardwareProfileState> = _state.asStateFlow()

    @Volatile
    var current: HardwareProfileState = HardwareProfileState()
        private set

    private var appContext: Context? = null
    private var thermalListener: Any? = null

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        appContext = appCtx

        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }
        val totalRamGb = if (memInfo.totalMem > 0L) {
            (memInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
        } else {
            6.0f
        }
        val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val perfClass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.VERSION.MEDIA_PERFORMANCE_CLASS
        } else 0

        val detected = when {
            isLowRam || totalRamGb < 3.5f || cores <= 4 -> PerformanceTier.ECO
            perfClass >= Build.VERSION_CODES.TIRAMISU || (totalRamGb >= 6.8f && cores >= 8) -> PerformanceTier.ULTRA
            else -> PerformanceTier.BALANCED
        }

        val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val powerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            runCatching { pm.currentThermalStatus }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else PowerManager.THERMAL_STATUS_NONE
        val thermalThrottled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        } else false
        val severeThermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        } else false
        val ignoringBattery = checkBatteryWhitelist(appCtx, pm)

        publishState(
            _state.value.copy(
                detectedTier = detected,
                totalRamGb = totalRamGb,
                cpuCores = cores,
                isLowRamDevice = isLowRam,
                isPowerSaveActive = powerSave,
                isThermalThrottled = thermalThrottled,
                isSevereThermal = severeThermal,
                isIgnoringBatteryOptimizations = ignoringBattery
            )
        )

        // Observe live Battery Saver changes
        runCatching {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    refreshPowerAndThermalState()
                }
            }
            val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appCtx.registerReceiver(receiver, filter)
            }
        }

        // Observe live Thermal Status changes (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            runCatching {
                val listener = PowerManager.OnThermalStatusChangedListener { status ->
                    val throttled = status >= PowerManager.THERMAL_STATUS_MODERATE
                    val severe = status >= PowerManager.THERMAL_STATUS_SEVERE
                    publishState(
                        _state.value.copy(
                            isThermalThrottled = throttled,
                            isSevereThermal = severe
                        )
                    )
                }
                thermalListener = listener
                pm.addThermalStatusListener(listener)
            }
        }
    }

    fun setUserMode(mode: PerformanceMode) {
        publishState(_state.value.copy(userMode = mode))
    }

    fun refreshPowerAndThermalState() {
        val ctx = appContext ?: return
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val powerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            runCatching { pm.currentThermalStatus }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else PowerManager.THERMAL_STATUS_NONE
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        } else false
        val severe = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        } else false
        val ignoringBattery = checkBatteryWhitelist(ctx, pm)
        publishState(
            _state.value.copy(
                isPowerSaveActive = powerSave,
                isThermalThrottled = thermal,
                isSevereThermal = severe,
                isIgnoringBatteryOptimizations = ignoringBattery
            )
        )
    }

    private fun checkBatteryWhitelist(context: Context, pm: PowerManager?): Boolean {
        return runCatching {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
    }

    private fun publishState(raw: HardwareProfileState) {
        // Explicit user selections (ULTRA / BALANCED / ECO) are ALWAYS honored directly so OEM thermal
        // sensor quirks (e.g. Samsung/Exynos warm states) never hijack manual ULTRA mode.
        // AUTO mode dynamically adapts to moderate thermal throttling and Android Battery Saver.
        val effective = when (raw.userMode) {
            PerformanceMode.ULTRA -> PerformanceTier.ULTRA
            PerformanceMode.BALANCED -> PerformanceTier.BALANCED
            PerformanceMode.ECO -> PerformanceTier.ECO
            PerformanceMode.AUTO -> when {
                raw.isPowerSaveActive || raw.isThermalThrottled -> PerformanceTier.ECO
                else -> raw.detectedTier
            }
        }
        val finalState = raw.copy(effectiveTier = effective)
        current = finalState
        _state.value = finalState
    }
}
