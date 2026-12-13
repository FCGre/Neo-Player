package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.model.AudioOutputRoute
import com.example.model.AudioTelemetry
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberPanel
import com.example.ui.components.CyberTacticalButton
import com.example.ui.components.DspHardwareEngineCard
import com.example.ui.components.DspPlaybackEngineCard
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.ArcadePixelFontFamily
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfileState
import com.example.util.PerformanceMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dedicated full-screen System Configuration & Maintenance Terminal for Neo Player:
 * - Visual HUD Palette & Mechanical Haptics
 * - Hardware Performance Engine & OEM Battery Resilience
 * - Playback & Transition Engine (Gapless/Crossfade, Skip Silence, Fine Volume)
 * - Output Device Auto-EQ & ReplayGain Loudness Normalizer
 * - Sleep Timer
 * - Library Storage, Cache Maintenance & Factory Reset
 * - Interactive Cyberpunk Hardware Plate Footer crediting Creator: FCGRE
 */
@Composable
fun SettingsScreen(
    dspConfig: DspConfig,
    telemetryFlow: StateFlow<AudioTelemetry>,
    themeMode: NeoThemeMode,
    hapticsEnabled: Boolean,
    hardwareProfile: HardwareProfileState,
    activeOutputRoute: AudioOutputRoute,
    trackCount: Int,
    losslessCount: Int,
    playlistCount: Int,
    hasStoragePermission: Boolean,
    sleepTimerRemainingMsFlow: StateFlow<Long?>,
    sleepTimerTotalMinFlow: StateFlow<Int?>,
    onSelectThemeMode: (NeoThemeMode) -> Unit,
    onToggleHaptics: () -> Unit,
    onSelectPerformanceMode: (PerformanceMode) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onToggleSkipSilence: () -> Unit,
    onFineVolumeChange: (Float) -> Unit,
    onStepFineVolume: (Float) -> Unit,
    onToggleAutoDeviceProfiles: () -> Unit,
    onToggleReplayGain: () -> Unit,
    onReplayGainTargetChange: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onRescanLibrary: () -> Unit,
    onImportFiles: () -> Unit,
    onScanFolder: () -> Unit,
    onClearCaches: ((String) -> Unit) -> Unit,
    onResetAllSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val haptics = rememberCyberHaptics()
    var cacheFeedback by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        KatanaCrimson.copy(alpha = 0.16f),
                        ChassisDark,
                        VoidBlack,
                        VoidBlack
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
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
                // Top Header Bar with Back button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyberTacticalButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(44.dp),
                        containerColor = PanelElevated,
                        borderColor = NeonCyan.copy(alpha = 0.7f),
                        cutSize = 7.dp,
                        testTag = "settings_back_button"
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = if (compactWidth) 20.sp else 24.sp
                            ),
                            color = CyberYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CyberMarqueeText(
                            text = stringResource(R.string.settings_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                    CyberBadge(
                        label = "v${BuildConfig.VERSION_NAME}",
                        accentColor = CyberYellow,
                        filled = false
                    )
                }

                // 1. Visual HUD Palette (including AMOLED VOID) & Mechanical Haptic Feedback
                CyberPanel(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = CyberYellow.copy(alpha = 0.55f)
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
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = CyberYellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "HUD PALETTE & TACTILE",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            CyberBadge(label = themeMode.shortTag, accentColor = NeonCyan)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NeoThemeMode.entries.forEach { mode ->
                                val selected = mode == themeMode
                                val chipShape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(chipShape)
                                        .background(if (selected) CyberYellow else PanelElevated)
                                        .border(1.dp, if (selected) BoneWhite else SteelBorder, chipShape)
                                        .clickable {
                                            haptics.click()
                                            onSelectThemeMode(mode)
                                        }
                                        .padding(horizontal = 12.dp)
                                        .testTag("theme_mode_${mode.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.shortTag,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (selected) VoidBlack else BoneWhite,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "HAPTIC DECK CLICKS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Mechanical cassette clicks & waveform scrub ticks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSteel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = hapticsEnabled,
                                onCheckedChange = {
                                    onToggleHaptics()
                                    haptics.heavyToggle()
                                },
                                modifier = Modifier.testTag("dsp_haptics_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VoidBlack,
                                    checkedTrackColor = CyberYellow
                                )
                            )
                        }
                    }
                }

                // 2. Hardware-Adaptive Performance Engine & OEM Battery Protection
                DspHardwareEngineCard(
                    hardwareProfile = hardwareProfile,
                    onSelectPerformanceMode = onSelectPerformanceMode,
                    onOpenBatterySettings = onOpenBatterySettings
                )

                // 3. Playback & Transition Engine (Gapless/Crossfade, Skip Silence, Fine Volume)
                DspPlaybackEngineCard(
                    dspConfig = dspConfig,
                    onCrossfadeChange = onCrossfadeChange,
                    onToggleSkipSilence = onToggleSkipSilence,
                    onFineVolumeChange = onFineVolumeChange,
                    onStepFineVolume = onStepFineVolume
                )

                // 4. Audio Output Device Auto-EQ & ReplayGain Loudness Normalizer
                SettingsOutputAndLoudnessCard(
                    dspConfig = dspConfig,
                    telemetryFlow = telemetryFlow,
                    activeOutputRoute = activeOutputRoute,
                    onToggleAutoDeviceProfiles = onToggleAutoDeviceProfiles,
                    onToggleReplayGain = onToggleReplayGain,
                    onReplayGainTargetChange = onReplayGainTargetChange
                )

                // 5. Sleep Timer with 15s Smooth Gain Fade-Out
                SettingsSleepTimerCard(
                    sleepTimerRemainingMsFlow = sleepTimerRemainingMsFlow,
                    sleepTimerTotalMinFlow = sleepTimerTotalMinFlow,
                    onSetSleepTimer = onSetSleepTimer
                )

                // 6. Library Storage, Cache Maintenance & Factory Reset
                CyberPanel(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = NeonCyan.copy(alpha = 0.55f)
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
                                    text = "LIBRARY & STORAGE",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NeonCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$trackCount TRACKS // $losslessCount LOSSLESS // $playlistCount PLAYLISTS",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSteel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CyberBadge(
                                label = if (hasStoragePermission) "ACCESS OK" else "LOCKED",
                                accentColor = if (hasStoragePermission) SignalGreen else KatanaCrimson,
                                filled = hasStoragePermission
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CyberTacticalButton(
                                onClick = onRescanLibrary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                containerColor = PanelElevated,
                                borderColor = CyberYellow.copy(alpha = 0.7f),
                                cutSize = 6.dp,
                                testTag = "settings_rescan_button"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = CyberYellow,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "RESCAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberYellow,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            CyberTacticalButton(
                                onClick = onImportFiles,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                containerColor = PanelElevated,
                                borderColor = NeonCyan.copy(alpha = 0.7f),
                                cutSize = 6.dp,
                                testTag = "settings_import_files_button"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AudioFile,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "FILES",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            CyberTacticalButton(
                                onClick = onScanFolder,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                containerColor = PanelElevated,
                                borderColor = SteelBorder,
                                cutSize = 6.dp,
                                testTag = "settings_scan_folder_button"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FolderOpen,
                                        contentDescription = null,
                                        tint = BoneWhite,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "FOLDER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BoneWhite,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CyberTacticalButton(
                                onClick = {
                                    haptics.click()
                                    onClearCaches { msg -> cacheFeedback = msg }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                containerColor = PanelElevated,
                                borderColor = PhosphorAmber.copy(alpha = 0.75f),
                                cutSize = 6.dp,
                                testTag = "settings_clear_cache_button"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CleaningServices,
                                        contentDescription = null,
                                        tint = PhosphorAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "PURGE CACHE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PhosphorAmber,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            CyberTacticalButton(
                                onClick = {
                                    haptics.heavyToggle()
                                    showResetConfirm = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                containerColor = KatanaCrimson.copy(alpha = 0.14f),
                                borderColor = KatanaCrimson.copy(alpha = 0.8f),
                                cutSize = 6.dp,
                                testTag = "settings_reset_all_button"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestartAlt,
                                        contentDescription = null,
                                        tint = KatanaCrimson,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "RESET ALL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KatanaCrimson,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        cacheFeedback?.let { feedback ->
                            Text(
                                text = ">> $feedback",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 7. Creative Cyberpunk Motherboard Signature Footer: FCGRE
                FcgreCreatorSignatureFooter(
                    enableAnimations = hardwareProfile.enablePulseAnimations
                )

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ChassisDark,
            titleContentColor = KatanaCrimson,
            textContentColor = BoneWhite,
            title = {
                Text(text = "FACTORY RESET", style = MaterialTheme.typography.headlineMedium)
            },
            text = {
                Text(
                    text = "Restore EQ, DSP effects, performance mode, theme palette, and sleep timer back to defaults?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoneWhite
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetAllSettings()
                    }
                ) {
                    Text("RESTORE", color = KatanaCrimson, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("CANCEL", color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun SettingsOutputAndLoudnessCard(
    dspConfig: DspConfig,
    telemetryFlow: StateFlow<AudioTelemetry>,
    activeOutputRoute: AudioOutputRoute,
    onToggleAutoDeviceProfiles: () -> Unit,
    onToggleReplayGain: () -> Unit,
    onReplayGainTargetChange: (Float) -> Unit
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val safeGain = if (telemetry.activeReplayGainDb.isFinite()) telemetry.activeReplayGainDb else 0f

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (dspConfig.replayGainEnabled || dspConfig.autoDeviceProfiles) {
            NeonCyan.copy(alpha = 0.6f)
        } else SteelBorder
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "AUTO DEVICE EQ",
                        style = MaterialTheme.typography.titleMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CyberBadge(
                            label = activeOutputRoute.displayLabel,
                            accentColor = NeonCyan,
                            filled = true
                        )
                        Text(
                            text = "Saves EQ per output",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Switch(
                    checked = dspConfig.autoDeviceProfiles,
                    onCheckedChange = { onToggleAutoDeviceProfiles() },
                    modifier = Modifier.testTag("dsp_auto_device_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "REPLAYGAIN",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (dspConfig.replayGainEnabled) CyberYellow else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dspConfig.replayGainEnabled) {
                            CyberBadge(
                                label = String.format(Locale.US, "%+.1f dB", safeGain),
                                accentColor = CyberYellow
                            )
                        }
                        Text(
                            text = "FLAC/MP3 tags + smart RMS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Switch(
                    checked = dspConfig.replayGainEnabled,
                    onCheckedChange = { onToggleReplayGain() },
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier.testTag("dsp_replaygain_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = CyberYellow
                    )
                )
            }

            if (dspConfig.replayGainEnabled) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TARGET LOUDNESS",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoneWhite
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f dB", dspConfig.replayGainTargetDb),
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberYellow
                        )
                    }
                    Slider(
                        value = dspConfig.replayGainTargetDb,
                        onValueChange = onReplayGainTargetChange,
                        valueRange = -20f..-8f,
                        enabled = !dspConfig.pureDirectBypass,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dsp_replaygain_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = CyberYellow,
                            activeTrackColor = CyberYellow,
                            inactiveTrackColor = SteelBorder
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSleepTimerCard(
    sleepTimerRemainingMsFlow: StateFlow<Long?>,
    sleepTimerTotalMinFlow: StateFlow<Int?>,
    onSetSleepTimer: (Int?) -> Unit
) {
    val sleepTimerRemainingMs by sleepTimerRemainingMsFlow.collectAsStateWithLifecycle()
    val sleepTimerTotalMin by sleepTimerTotalMinFlow.collectAsStateWithLifecycle()

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (sleepTimerRemainingMs != null) KatanaCrimson else SteelBorder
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
                        text = "SLEEP TIMER",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (sleepTimerRemainingMs != null) KatanaCrimson else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Smooth 15s gain fade-out before pause",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val badgeText = sleepTimerRemainingMs?.let { rem ->
                    val s = (rem / 1000L).coerceAtLeast(0L)
                    String.format(Locale.US, "%02d:%02d", s / 60L, s % 60L)
                } ?: "OFF"
                CyberBadge(
                    label = badgeText,
                    accentColor = if (sleepTimerRemainingMs != null) KatanaCrimson else MutedSteel,
                    filled = sleepTimerRemainingMs != null
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val options = listOf(null to "OFF", 15 to "15M", 30 to "30M", 45 to "45M", 60 to "60M")
                options.forEach { (mins, label) ->
                    val selected = (mins == null && sleepTimerRemainingMs == null) ||
                        (mins != null && sleepTimerTotalMin == mins && sleepTimerRemainingMs != null)
                    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(shape)
                            .background(if (selected) KatanaCrimson else PanelElevated)
                            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                            .clickable { onSetSleepTimer(mins) }
                            .testTag("sleep_opt_${mins ?: 0}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) VoidBlack else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive Cyberpunk PCB Hardware Plate Signature Footer crediting Creator: FCGRE.
 * Tap the monogram plate for a tactile chromatic glitch pulse and rotating creator signature motto!
 */
@Composable
private fun FcgreCreatorSignatureFooter(
    enableAnimations: Boolean
) {
    val haptics = rememberCyberHaptics()
    val mottos = remember {
        listOf(
            "CRAFTED BY FCGRE // SIGNAL ARCHITECT",
            "FCGRE // ZERO-CLIP AUDIO ENGINE",
            "FCGRE // 64-BIT FLOAT SYNTHESIS",
            "FCGRE // BIT-PERFECT BY OBSESSION"
        )
    }
    var tapCount by remember { mutableIntStateOf(0) }
    var glitchShift by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            glitchShift = 5f
            delay(55)
            glitchShift = -3.5f
            delay(45)
            glitchShift = 2f
            delay(45)
            glitchShift = 0f
        }
    }

    val signalPos = if (enableAnimations) {
        val infinite = rememberInfiniteTransition(label = "fcgre_pcb_pulse")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
            label = "fcgre_trace"
        ).value
    } else {
        0.5f
    }

    val plateShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(plateShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        PanelSlate,
                        ChassisDark,
                        KatanaCrimson.copy(alpha = 0.14f)
                    )
                )
            )
            .border(1.2.dp, CyberYellow.copy(alpha = 0.55f), plateShape)
            .clickable {
                haptics.heavyToggle()
                tapCount++
            }
            .testTag("settings_fcgre_footer")
    ) {
        // Subtle Cyberpunk PCB circuit traces + travelling neon electron packet
        Canvas(
            modifier = Modifier
                .matchParentSize()
        ) {
            val traceColor = SteelBorder.copy(alpha = 0.45f)
            val stroke = 1.dp.toPx()

            // Left PCB circuit line
            val leftPath = Path().apply {
                moveTo(0f, size.height * 0.30f)
                lineTo(size.width * 0.14f, size.height * 0.30f)
                lineTo(size.width * 0.20f, size.height * 0.46f)
            }
            drawPath(leftPath, color = traceColor, style = Stroke(width = stroke))
            drawCircle(color = NeonCyan.copy(alpha = 0.65f), radius = 2.2.dp.toPx(), center = Offset(size.width * 0.20f, size.height * 0.46f))

            // Right PCB circuit line
            val rightPath = Path().apply {
                moveTo(size.width, size.height * 0.70f)
                lineTo(size.width * 0.86f, size.height * 0.70f)
                lineTo(size.width * 0.80f, size.height * 0.54f)
            }
            drawPath(rightPath, color = traceColor, style = Stroke(width = stroke))
            drawCircle(color = CyberYellow.copy(alpha = 0.7f), radius = 2.2.dp.toPx(), center = Offset(size.width * 0.80f, size.height * 0.54f))

            // Bottom gold trace bar with travelling data pulse
            val yBar = size.height - 3.dp.toPx()
            drawLine(
                color = SteelBorder.copy(alpha = 0.4f),
                start = Offset(12.dp.toPx(), yBar),
                end = Offset(size.width - 12.dp.toPx(), yBar),
                strokeWidth = 1.5.dp.toPx()
            )
            val pulseX = 12.dp.toPx() + signalPos * (size.width - 24.dp.toPx())
            drawCircle(
                color = if (tapCount % 2 == 0) CyberYellow else NeonCyan,
                radius = 2.6.dp.toPx(),
                center = Offset(pulseX, yBar)
            )

            // 4 corner micro hex-bolts
            val boltInset = 7.dp.toPx()
            val boltR = 1.6.dp.toPx()
            drawCircle(DimSteel, boltR, Offset(boltInset, boltInset))
            drawCircle(DimSteel, boltR, Offset(size.width - boltInset, boltInset))
            drawCircle(DimSteel, boltR, Offset(boltInset, size.height - boltInset))
            drawCircle(DimSteel, boltR, Offset(size.width - boltInset, size.height - boltInset))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "ENGINEERED & CREATED BY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 1.8.sp
                ),
                color = MutedSteel,
                maxLines = 1
            )

            // Chromatic Glitch 8-Bit Arcade Monogram: FCGRE
            Box(contentAlignment = Alignment.Center) {
                val shiftPx = glitchShift.roundToInt()
                Text(
                    text = "FCGRE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 4.sp
                    ),
                    color = NeonCyan.copy(alpha = 0.55f),
                    modifier = Modifier.offset { IntOffset(-2 - shiftPx, 0) }
                )
                Text(
                    text = "FCGRE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 4.sp
                    ),
                    color = KatanaCrimson.copy(alpha = 0.62f),
                    modifier = Modifier.offset { IntOffset(2 + shiftPx, 0) }
                )
                Text(
                    text = "FCGRE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 4.sp
                    ),
                    color = CyberYellow
                )
            }

            Text(
                text = mottos[tapCount % mottos.size],
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = NeonCyan,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CyberBadge(label = "NEO PLAYER", accentColor = CyberYellow, filled = false)
                CyberBadge(label = "64B DSP", accentColor = NeonCyan, filled = false)
                CyberBadge(label = "TAP PULSE", accentColor = KatanaCrimson, filled = false)
            }
        }
    }
}
