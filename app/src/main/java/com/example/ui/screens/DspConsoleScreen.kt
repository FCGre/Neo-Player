package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.model.AudioTelemetry
import com.example.model.AutoEqProfile
import com.example.model.DspConfig
import com.example.model.EqPreset
import com.example.model.ParametricBand
import com.example.ui.components.AnimatedSignalFlowBanner
import com.example.ui.components.ChronosWarpHeaderCanvas
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberPanel
import com.example.ui.components.CyberTacticalButton
import com.example.ui.components.DspParametricAutoEqCard
import com.example.ui.components.DspStereoCalibrationCard
import com.example.ui.components.DualStereoVuBar
import com.example.ui.components.EqResponseCurveCanvas
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DspConsoleScreen(
    dspConfig: DspConfig,
    telemetryFlow: StateFlow<AudioTelemetry>,
    isPlaying: Boolean,
    onChannelBalanceChange: (Float) -> Unit,
    onToggleMonoDownmix: () -> Unit,
    onToggleParametricEq: () -> Unit,
    onSelectAutoEqProfile: (AutoEqProfile) -> Unit,
    onUpdateParametricBand: (Int, ParametricBand) -> Unit,
    onImportAutoEqClick: () -> Unit,
    onTogglePureDirect: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onPreampChange: (Float) -> Unit,
    onStereoWidthChange: (Float) -> Unit,
    onTapeWarmthChange: (Float) -> Unit,
    onCrossfeedChange: (Float) -> Unit,
    onToggleLimiter: () -> Unit,
    onOpenSpeedPicker: () -> Unit,
    onResetSpeed: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetFlat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val dspDimAlpha = if (dspConfig.pureDirectBypass) 0.45f else 1f

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val compactWidth = maxWidth < 420.dp
        val screenPad = if (compactWidth) 12.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = screenPad, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_title),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = if (compactWidth) 20.sp else 24.sp
                        ),
                        color = CyberYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CyberMarqueeText(
                        text = stringResource(R.string.dsp_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
                CyberTacticalButton(
                    onClick = {
                        haptics.warning()
                        onResetFlat()
                    },
                    modifier = Modifier.height(40.dp),
                    borderColor = SteelBorder,
                    cutSize = 7.dp,
                    enableDefaultHaptic = false,
                    testTag = "dsp_reset_button"
                ) {
                    Text(
                        text = stringResource(R.string.dsp_reset),
                        style = MaterialTheme.typography.labelSmall,
                        color = BoneWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
                CyberTacticalButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.height(40.dp),
                    containerColor = PanelElevated,
                    borderColor = NeonCyan.copy(alpha = 0.7f),
                    cutSize = 7.dp,
                    testTag = "dsp_open_settings_button"
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = NeonCyan,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }

            // Live Signal Chain Telemetry & Output VU (isolated 30fps scope so rest of screen never recomposes)
            DspLiveSignalCard(
                telemetryFlow = telemetryFlow,
                pureDirectBypass = dspConfig.pureDirectBypass,
                isPlaying = isPlaying
            )

            // Pure Direct Master Bypass Switch
            CyberPanel(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (dspConfig.pureDirectBypass) NeonCyan else SteelBorder
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dsp_pure_direct),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (dspConfig.pureDirectBypass) NeonCyan else BoneWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.dsp_pure_direct_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = dspConfig.pureDirectBypass,
                        onCheckedChange = {
                            haptics.heavyToggle()
                            onTogglePureDirect()
                        },
                        modifier = Modifier.testTag("dsp_pure_direct_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = NeonCyan,
                            uncheckedThumbColor = MutedSteel,
                            uncheckedTrackColor = PanelElevated
                        )
                    )
                }
            }

            // 10-Band Parametric/Graphic Matrix Panel
            CyberPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(dspDimAlpha),
                borderColor = if (dspConfig.eqEnabled && !dspConfig.pureDirectBypass) {
                    CyberYellow.copy(alpha = 0.65f)
                } else {
                    SteelBorder
                }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dsp_eq_section),
                            style = MaterialTheme.typography.titleMedium,
                            color = BoneWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = dspConfig.eqEnabled,
                            onCheckedChange = {
                                haptics.heavyToggle()
                                onToggleEqEnabled()
                            },
                            enabled = !dspConfig.pureDirectBypass,
                            modifier = Modifier.testTag("dsp_eq_enable_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = CyberYellow
                            )
                        )
                    }

                    // Preset Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DspConfig.PRESETS.forEach { preset ->
                            val selected = dspConfig.eqPresetId == preset.id
                            val shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(shape)
                                    .background(if (selected) CyberYellow else PanelElevated)
                                    .border(
                                        1.dp,
                                        if (selected) BoneWhite else SteelBorder,
                                        shape
                                    )
                                    .clickable(enabled = !dspConfig.pureDirectBypass) {
                                        haptics.confirm()
                                        onSelectPreset(preset)
                                    }
                                    .testTag("preset_${preset.id}")
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) VoidBlack else BoneWhite,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Real-time Frequency Response Curve
                    EqResponseCurveCanvas(
                        bandGainsDb = dspConfig.bandGainsDb,
                        enabled = dspConfig.eqEnabled,
                        pureDirectBypass = dspConfig.pureDirectBypass
                    )

                    // 10-Band Vertical Faders
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DspConfig.EQ_LABELS.forEachIndexed { idx, freqLabel ->
                            val gain = dspConfig.bandGainsDb.getOrElse(idx) { 0f }
                            VerticalEqFader(
                                label = freqLabel,
                                gainDb = gain,
                                enabled = !dspConfig.pureDirectBypass && dspConfig.eqEnabled,
                                onGainChange = { onBandGainChange(idx, it) },
                                tag = "eq_band_$idx"
                            )
                        }
                    }
                }
            }

            // 5-Band Parametric EQ & AutoEQ Headphone Calibration
            DspParametricAutoEqCard(
                dspConfig = dspConfig,
                onToggleParametric = onToggleParametricEq,
                onSelectAutoEqProfile = onSelectAutoEqProfile,
                onUpdateParametricBand = onUpdateParametricBand,
                onImportAutoEqClick = onImportAutoEqClick
            )

            // Stereo Routing & Calibration: L/R Channel Balance & Mono Downmix
            DspStereoCalibrationCard(
                dspConfig = dspConfig,
                onBalanceChange = onChannelBalanceChange,
                onToggleMonoDownmix = onToggleMonoDownmix
            )

            // Analog Stage & Spatial Field Panel
            CyberPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(dspDimAlpha),
                borderColor = SteelBorder
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dsp_dynamics_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    DspSliderRow(
                        title = stringResource(R.string.dsp_preamp),
                        valueText = String.format(Locale.US, "%+.1f dB", dspConfig.preampDb),
                        value = dspConfig.preampDb,
                        valueRange = -12f..6f,
                        accent = CyberYellow,
                        enabled = !dspConfig.pureDirectBypass,
                        onValueChange = onPreampChange,
                        tag = "dsp_preamp_slider"
                    )

                    DspSliderRow(
                        title = stringResource(R.string.dsp_stereo_width),
                        valueText = "${(dspConfig.stereoWidth * 100).toInt()}%",
                        value = dspConfig.stereoWidth,
                        valueRange = 0f..1.8f,
                        accent = NeonCyan,
                        enabled = !dspConfig.pureDirectBypass,
                        onValueChange = onStereoWidthChange,
                        tag = "dsp_stereo_slider"
                    )

                    DspSliderRow(
                        title = stringResource(R.string.dsp_tape_warmth),
                        valueText = "${(dspConfig.tapeWarmth * 100).toInt()}%",
                        value = dspConfig.tapeWarmth,
                        valueRange = 0f..1f,
                        accent = PhosphorAmber,
                        enabled = !dspConfig.pureDirectBypass,
                        onValueChange = onTapeWarmthChange,
                        tag = "dsp_tape_slider"
                    )

                    DspSliderRow(
                        title = stringResource(R.string.dsp_crossfeed),
                        valueText = "${(dspConfig.crossfeedAmount * 100).toInt()}%",
                        value = dspConfig.crossfeedAmount,
                        valueRange = 0f..1f,
                        accent = NeonCyan,
                        enabled = !dspConfig.pureDirectBypass,
                        onValueChange = onCrossfeedChange,
                        tag = "dsp_crossfeed_slider"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.dsp_limiter),
                                style = MaterialTheme.typography.bodyMedium,
                                color = BoneWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Prevents digital distortion under heavy bass boost",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = dspConfig.softClipLimiter,
                            onCheckedChange = { onToggleLimiter() },
                            enabled = !dspConfig.pureDirectBypass,
                            modifier = Modifier.testTag("dsp_limiter_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = CyberYellow
                            )
                        )
                    }
                }
            }

            // User-Selectable Playback Speed & Pitch Engine
            val customSpeedOrPitch = abs(dspConfig.playbackSpeed - 1.0f) > 0.01f ||
                abs(dspConfig.playbackPitch - 1.0f) > 0.01f
            CyberPanel(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (customSpeedOrPitch) KatanaCrimson else SteelBorder,
                glowAccent = if (customSpeedOrPitch) KatanaCrimson else null
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.dsp_speed_section),
                                style = MaterialTheme.typography.titleMedium,
                                color = KatanaCrimson,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Custom selectable speed (0.25x–2.50x) & pitch shift",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (customSpeedOrPitch) {
                            CyberBadge(
                                label = "RESET",
                                accentColor = NeonCyan,
                                filled = false,
                                modifier = Modifier
                                    .clickable {
                                        haptics.click()
                                        onResetSpeed()
                                    }
                                    .testTag("dsp_speed_reset_badge")
                            )
                        }
                        CyberBadge(
                            label = "EXACT",
                            accentColor = KatanaCrimson,
                            filled = customSpeedOrPitch,
                            modifier = Modifier
                                .clickable {
                                    haptics.click()
                                    onOpenSpeedPicker()
                                }
                                .testTag("dsp_speed_exact_button")
                        )
                    }

                    // Live Chronos Time-Warp Visualizer
                    ChronosWarpHeaderCanvas(
                        playbackSpeed = dspConfig.playbackSpeed,
                        playbackPitch = dspConfig.playbackPitch
                    )

                    // Quick Speed Preset Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickSpeeds = listOf(0.50f, 0.75f, 0.90f, 1.00f, 1.25f, 1.50f, 2.00f)
                        val chipShape = CutCornerShape(4.dp)
                        quickSpeeds.forEach { sp ->
                            val selected = abs(dspConfig.playbackSpeed - sp) < 0.015f
                            val chipAccent = if (abs(sp - 1.0f) < 0.01f) CyberYellow else KatanaCrimson
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(chipShape)
                                    .background(if (selected) chipAccent else PanelElevated)
                                    .border(1.dp, if (selected) BoneWhite else SteelBorder, chipShape)
                                    .clickable {
                                        haptics.heavyToggle()
                                        onSpeedChange(sp)
                                    }
                                    .padding(horizontal = 10.dp)
                                    .testTag("dsp_speed_preset_${String.format(Locale.US, "%.2f", sp)}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.2fX", sp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) VoidBlack else BoneWhite,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    DspSliderRow(
                        title = stringResource(R.string.dsp_speed),
                        valueText = String.format(Locale.US, "%.2fX", dspConfig.playbackSpeed),
                        value = dspConfig.playbackSpeed.coerceIn(0.25f, 2.50f),
                        valueRange = 0.25f..2.50f,
                        accent = KatanaCrimson,
                        enabled = true,
                        onValueChange = onSpeedChange,
                        tag = "dsp_speed_slider"
                    )

                    DspSliderRow(
                        title = stringResource(R.string.dsp_pitch),
                        valueText = String.format(Locale.US, "%.2fX", dspConfig.playbackPitch),
                        value = dspConfig.playbackPitch.coerceIn(0.50f, 2.00f),
                        valueRange = 0.50f..2.00f,
                        accent = NeonCyan,
                        enabled = true,
                        onValueChange = onPitchChange,
                        tag = "dsp_pitch_slider"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DspLiveSignalCard(
    telemetryFlow: StateFlow<AudioTelemetry>,
    pureDirectBypass: Boolean,
    isPlaying: Boolean
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val dolbyState by AudioEngineBus.dolbySpatialState.collectAsStateWithLifecycle()
    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (pureDirectBypass) NeonCyan else CyberYellow.copy(alpha = 0.65f),
        glowAccent = if (pureDirectBypass) NeonCyan else CyberYellow,
        pulseBorder = isPlaying
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedSignalFlowBanner(
                codecLabel = telemetry.activeCodec,
                pureDirectBypass = pureDirectBypass,
                isPlaying = isPlaying
            )
            if (dolbyState.isActiveForPlayback) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyberBadge(
                        label = dolbyState.statusBadge,
                        accentColor = NeonCyan,
                        filled = true
                    )
                    Text(
                        text = "-0.5 dB ATMOS GUARD",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MutedSteel,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            DualStereoVuBar(
                vuLeft = telemetry.vuLeft,
                vuRight = telemetry.vuRight,
                clipLeft = telemetry.peakClipLeft,
                clipRight = telemetry.peakClipRight,
                isPlaying = isPlaying,
                useLiveBus = true
            )
        }
    }
}

@Composable
private fun VerticalEqFader(
    label: String,
    gainDb: Float,
    enabled: Boolean,
    onGainChange: (Float) -> Unit,
    tag: String
) {
    val haptics = rememberCyberHaptics()
    Column(
        modifier = Modifier
            .width(46.dp)
            .clip(CutCornerShape(4.dp))
            .background(PanelSlate.copy(alpha = 0.6f))
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = String.format(Locale.US, "%+.0f", gainDb),
            style = MaterialTheme.typography.labelSmall,
            color = if (gainDb > 0.2f) CyberYellow else if (gainDb < -0.2f) NeonCyan else MutedSteel
        )

        Slider(
            value = gainDb,
            onValueChange = { next ->
                val prevStep = gainDb.roundToInt()
                val nextStep = next.roundToInt()
                if (nextStep != prevStep) {
                    if (nextStep == 0) haptics.click() else haptics.tick()
                }
                onGainChange(next)
            },
            valueRange = -12f..12f,
            enabled = enabled,
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = 270f
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        Constraints(
                            minWidth = constraints.minHeight,
                            maxWidth = constraints.maxHeight,
                            minHeight = constraints.minWidth,
                            maxHeight = constraints.maxWidth
                        )
                    )
                    layout(placeable.height, placeable.width) {
                        placeable.place(-placeable.width, 0)
                    }
                }
                .width(126.dp)
                .height(40.dp)
                .testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = if (enabled) CyberYellow else DimSteel,
                activeTrackColor = if (enabled) NeonCyan else DimSteel,
                inactiveTrackColor = SteelBorder
            )
        )

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BoneWhite
        )
    }
}

@Composable
private fun DspSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    tag: String
) {
    val haptics = rememberCyberHaptics()
    val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.01f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = BoneWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = value,
            onValueChange = { next ->
                if (abs(next - value) / rangeSpan >= 0.04f) {
                    haptics.tick()
                }
                onValueChange(next)
            },
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SteelBorder
            )
        )
    }
}

