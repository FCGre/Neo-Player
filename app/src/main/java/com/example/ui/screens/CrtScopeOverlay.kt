package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioEngineBus
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs

private enum class ScopeMode(val label: String) {
    WAVEFORM("WAVE"),
    VECTORSCOPE("M-S PHASE"),
    LISSAJOUS("X-Y LISSAJOUS")
}

/**
 * Full-Screen CRT Phosphor Oscilloscope & Stereo Lissajous Vectorscope Visualizer Mode.
 * Enables DSP oscilloscope capture only while mounted for maximum battery & CPU efficiency.
 */
@Composable
fun CrtScopeOverlay(
    track: AudioTrack?,
    telemetryFlow: StateFlow<AudioTelemetry>,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    DisposableEffect(Unit) {
        AudioEngineBus.oscilloscopeActive = true
        onDispose {
            AudioEngineBus.oscilloscopeActive = false
        }
    }

    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    var scopeMode by remember { mutableStateOf(ScopeMode.LISSAJOUS) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Track Title + Close Button (spacious on Galaxy Note 10)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CRT OSCILLOSCOPE // LIVE PCM",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = CyberYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CyberMarqueeText(
                        text = track?.title?.uppercase() ?: "NO SIGNAL",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = BoneWhite
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CutCornerShape(4.dp))
                        .background(PanelSlate)
                        .border(1.dp, SteelBorder, CutCornerShape(4.dp))
                        .testTag("close_scope_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Oscilloscope",
                        tint = BoneWhite
                    )
                }
            }

            // Row 2: Mode Selector + Stereo VU Readout (scrollable so 3 modes never crowd on Note 10)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScopeMode.entries.forEach { mode ->
                    val active = scopeMode == mode
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(if (active) CyberYellow else PanelSlate)
                            .border(1.dp, if (active) CyberYellow else SteelBorder, CutCornerShape(4.dp))
                            .clickable { scopeMode = mode }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("scope_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (active) VoidBlack else MutedSteel,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = String.format(
                        Locale.US,
                        "L:%02d R:%02d",
                        (telemetry.vuLeft * 99).toInt(),
                        (telemetry.vuRight * 99).toInt()
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MutedSteel,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }

            // Row 3: Scrollable Telemetry Badges + Live Stereo Phase Correlation Readout
            val corr = telemetry.phaseCorrelation.coerceIn(-1f, 1f)
            val corrColor = when {
                corr < 0f -> KatanaCrimson
                corr < 0.35f -> NeonCyan
                else -> SignalGreen
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CyberBadge(
                    label = "${telemetry.activeCodec} ${String.format(Locale.US, "%.1fK", telemetry.activeSampleRateHz / 1000f)}",
                    accentColor = NeonCyan
                )
                CyberBadge(
                    label = String.format(Locale.US, "PHASE %+.2f", corr),
                    accentColor = corrColor
                )
                CyberBadge(
                    label = telemetry.outputDeviceLabel,
                    accentColor = CyberYellow
                )
                val safeRg = if (telemetry.activeReplayGainDb.isFinite()) telemetry.activeReplayGainDb else 0f
                if (abs(safeRg) > 0.05f) {
                    CyberBadge(
                        label = String.format(Locale.US, "RG %+.1f dB", safeRg),
                        accentColor = SignalGreen
                    )
                }
            }

            // Main CRT Oscilloscope Tube
            val primaryColor = CyberYellow
            val secondaryColor = NeonCyan
            val crimsonColor = KatanaCrimson
            val greenColor = SignalGreen
            val borderCol = SteelBorder

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(ChassisDark, VoidBlack)
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        color = primaryColor.copy(alpha = 0.65f),
                        shape = CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp)
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    val w = size.width
                    val h = size.height
                    val midY = h * 0.5f
                    val midX = w * 0.5f

                    val gridCols = 10
                    val gridRows = 8
                    for (c in 0..gridCols) {
                        val x = (w / gridCols) * c
                        val isCenter = c == gridCols / 2
                        drawLine(
                            color = borderCol.copy(alpha = if (isCenter) 0.55f else 0.22f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = if (isCenter) 1.5f else 1f
                        )
                    }
                    for (r in 0..gridRows) {
                        val y = (h / gridRows) * r
                        val isCenter = r == gridRows / 2
                        drawLine(
                            color = borderCol.copy(alpha = if (isCenter) 0.55f else 0.22f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = if (isCenter) 1.5f else 1f
                        )
                    }

                    val leftWave = telemetry.oscilloscopeLeft
                    val rightWave = telemetry.oscilloscopeRight

                    when (scopeMode) {
                        ScopeMode.WAVEFORM -> {
                            val n = minOf(leftWave.size, rightWave.size)
                            if (n >= 2) {
                                val stepX = w / (n - 1).toFloat()
                                val pathL = Path()
                                val pathR = Path()
                                for (i in 0 until n) {
                                    val x = i * stepX
                                    val yL = midY - (leftWave[i].coerceIn(-1f, 1f) * (h * 0.36f)) - (h * 0.06f)
                                    val yR = midY - (rightWave[i].coerceIn(-1f, 1f) * (h * 0.36f)) + (h * 0.06f)
                                    if (i == 0) {
                                        pathL.moveTo(x, yL)
                                        pathR.moveTo(x, yR)
                                    } else {
                                        pathL.lineTo(x, yL)
                                        pathR.lineTo(x, yR)
                                    }
                                }
                                drawPath(
                                    path = pathR,
                                    color = secondaryColor.copy(alpha = 0.24f),
                                    style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = pathR,
                                    color = secondaryColor,
                                    style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = pathL,
                                    color = primaryColor.copy(alpha = 0.28f),
                                    style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = pathL,
                                    color = primaryColor,
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }

                        ScopeMode.VECTORSCOPE -> {
                            val radius = minOf(w, h) * 0.44f
                            drawCircle(
                                color = borderCol.copy(alpha = 0.32f),
                                radius = radius,
                                center = Offset(midX, midY),
                                style = Stroke(width = 1.2f)
                            )
                            drawLine(
                                color = borderCol.copy(alpha = 0.28f),
                                start = Offset(midX - radius * 0.7f, midY - radius * 0.7f),
                                end = Offset(midX + radius * 0.7f, midY + radius * 0.7f),
                                strokeWidth = 1f
                            )
                            drawLine(
                                color = borderCol.copy(alpha = 0.28f),
                                start = Offset(midX - radius * 0.7f, midY + radius * 0.7f),
                                end = Offset(midX + radius * 0.7f, midY - radius * 0.7f),
                                strokeWidth = 1f
                            )

                            val n = minOf(leftWave.size, rightWave.size)
                            if (n >= 2) {
                                val vecPath = Path()
                                for (i in 0 until n) {
                                    val l = leftWave[i].coerceIn(-1f, 1f)
                                    val r = rightWave[i].coerceIn(-1f, 1f)
                                    val x = midX + ((l - r) * 0.68f * radius)
                                    val y = midY - ((l + r) * 0.68f * radius)
                                    if (i == 0) vecPath.moveTo(x, y) else vecPath.lineTo(x, y)
                                    drawCircle(
                                        color = if (abs(l) > 0.85f || abs(r) > 0.85f) crimsonColor else primaryColor,
                                        radius = 2.6f,
                                        center = Offset(x, y)
                                    )
                                }
                                drawPath(
                                    path = vecPath,
                                    color = primaryColor.copy(alpha = 0.26f),
                                    style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = vecPath,
                                    color = secondaryColor.copy(alpha = 0.9f),
                                    style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }

                        ScopeMode.LISSAJOUS -> {
                            // Classic Analog CRT XY Lissajous Figure (X = Left, Y = Right) with Phosphor Decay + Phase Bar
                            val radius = minOf(w, h) * 0.42f
                            drawCircle(
                                color = borderCol.copy(alpha = 0.35f),
                                radius = radius,
                                center = Offset(midX, midY),
                                style = Stroke(width = 1.4f)
                            )
                            drawCircle(
                                color = borderCol.copy(alpha = 0.2f),
                                radius = radius * 0.55f,
                                center = Offset(midX, midY),
                                style = Stroke(width = 1f)
                            )
                            // +45 deg (Mono L=R) and -45 deg (Out-of-phase L=-R) guide axes
                            drawLine(
                                color = greenColor.copy(alpha = 0.30f),
                                start = Offset(midX - radius * 0.75f, midY + radius * 0.75f),
                                end = Offset(midX + radius * 0.75f, midY - radius * 0.75f),
                                strokeWidth = 1.2f
                            )
                            drawLine(
                                color = crimsonColor.copy(alpha = 0.24f),
                                start = Offset(midX - radius * 0.75f, midY - radius * 0.75f),
                                end = Offset(midX + radius * 0.75f, midY + radius * 0.75f),
                                strokeWidth = 1.2f
                            )

                            val n = minOf(leftWave.size, rightWave.size)
                            if (n >= 2) {
                                val lissPath = Path()
                                for (i in 0 until n) {
                                    val l = leftWave[i].coerceIn(-1f, 1f)
                                    val r = rightWave[i].coerceIn(-1f, 1f)
                                    val x = midX + (l * radius * 0.92f)
                                    val y = midY - (r * radius * 0.92f)
                                    if (i == 0) lissPath.moveTo(x, y) else lissPath.lineTo(x, y)

                                    val ageAlpha = ((i + 1).toFloat() / n.toFloat()).coerceIn(0.18f, 1f)
                                    val dotColor = if (abs(l) > 0.85f || abs(r) > 0.85f) {
                                        crimsonColor
                                    } else {
                                        primaryColor
                                    }
                                    drawCircle(
                                        color = dotColor.copy(alpha = ageAlpha * 0.85f),
                                        radius = 2.0f + ageAlpha * 2.4f,
                                        center = Offset(x, y)
                                    )
                                }
                                drawPath(
                                    path = lissPath,
                                    color = primaryColor.copy(alpha = 0.24f),
                                    style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = lissPath,
                                    color = secondaryColor.copy(alpha = 0.92f),
                                    style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            // Live Stereo Phase Correlation Bar (-1 .. 0 .. +1) along bottom edge of CRT tube
                            val barW = w * 0.68f
                            val barH = 8f
                            val barLeft = (w - barW) * 0.5f
                            val barTop = h - 18f
                            drawRect(
                                color = borderCol.copy(alpha = 0.45f),
                                topLeft = Offset(barLeft, barTop),
                                size = Size(barW, barH)
                            )
                            val centerBarX = barLeft + barW * 0.5f
                            val markerX = centerBarX + (corr * (barW * 0.5f))
                            val fillStart = minOf(centerBarX, markerX)
                            val fillW = abs(markerX - centerBarX).coerceAtLeast(3f)
                            drawRect(
                                color = corrColor,
                                topLeft = Offset(fillStart, barTop),
                                size = Size(fillW, barH)
                            )
                            drawLine(
                                color = BoneWhite,
                                start = Offset(centerBarX, barTop - 3f),
                                end = Offset(centerBarX, barTop + barH + 3f),
                                strokeWidth = 2f
                            )
                        }
                    }
                }
                CrtScanlineOverlay(chronosActive = false, bassEnergy = telemetry.bassEnergy)

                Text(
                    text = when (scopeMode) {
                        ScopeMode.WAVEFORM -> "CH1:L / CH2:R // 0-CROSS TRIG"
                        ScopeMode.VECTORSCOPE -> "MID-SIDE STEREO VECTOR"
                        ScopeMode.LISSAJOUS -> "X:LEFT / Y:RIGHT // PHASE CORR"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = DimSteel,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }

            // 32-Band Mini Spectrum Bar Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CutCornerShape(4.dp))
                    .background(PanelSlate)
                    .border(1.dp, SteelBorder, CutCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val pCol = CyberYellow
                val sCol = NeonCyan
                val cCol = KatanaCrimson
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bands = telemetry.spectrumBands
                    val count = bands.size.coerceAtLeast(1)
                    val gap = 3f
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                    for (i in 0 until count) {
                        val mag = bands[i].coerceIn(0f, 1f)
                        val barH = (mag * size.height).coerceAtLeast(2f)
                        val x = i * (barW + gap)
                        val col = when {
                            mag > 0.82f -> cCol
                            i > count * 2 / 3 -> sCol
                            else -> pCol
                        }
                        drawRect(
                            color = col,
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barW, barH)
                        )
                    }
                }
            }

            // Minimal Transport HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate)
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Previous Track",
                        tint = BoneWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 52.dp)
                        .clip(CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp))
                        .background(if (isPlaying) CyberYellow else PanelSlate)
                        .border(1.5.dp, CyberYellow, CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp))
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("scope_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = if (isPlaying) VoidBlack else CyberYellow,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate)
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next Track",
                        tint = BoneWhite
                    )
                }
            }
        }
    }
}
