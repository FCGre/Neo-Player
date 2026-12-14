package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.audio.AudioEngineBus
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfile
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * GPU-accelerated retro-cyber Walkman cassette-deck ambient backdrop rendered strictly
 * inside DrawScope (`drawWithCache`) with zero Compose recompositions per frame.
 *
 * Features:
 * - Brushed obsidian Walkman chassis gradient with subtle micro-grid ticks & corner rivets
 * - Dual ghosted 6-tooth mechanical cassette reels spinning smoothly at [playbackSpeed] while playing
 * - Horizontal magnetic tape guide bridge & moving transport hash ticks
 * - Warm amber/crimson (or Chronos crimson/cyan) bass-reactive phosphor backlight glow
 * - 0% animation overhead when paused or in ECO hardware profile
 */
@Composable
fun WalkmanAmbientBackdrop(
    isPlaying: Boolean,
    chronosActive: Boolean,
    playbackSpeed: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    val allowMotion = HardwareProfile.current.enablePulseAnimations
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)

    // State objects read ONLY inside onDrawBehind -> ZERO Compose recompositions while playing!
    val reelAngleState = remember { mutableFloatStateOf(18f) }
    val tapeOffsetState = remember { mutableFloatStateOf(0f) }
    val bassGlowState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, safeSpeed, allowMotion) {
        if (!allowMotion) {
            bassGlowState.floatValue = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        var velocity = if (isPlaying) 0.45f else 0.75f
        while (isActive) {
            var keepGoing = isPlaying
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = now

                val targetVel = if (isPlaying) safeSpeed else 0f
                velocity += (targetVel - velocity) * (1f - exp(-dt * 7.5f))
                if (velocity > 0.006f) {
                    reelAngleState.floatValue = (reelAngleState.floatValue + dt * 38f * velocity) % 360f
                    tapeOffsetState.floatValue = (tapeOffsetState.floatValue + dt * 0.45f * velocity) % 1f
                    keepGoing = true
                }

                val targetBass = if (isPlaying) AudioEngineBus.liveBassEnergy.coerceIn(0f, 1f) else 0f
                val curBass = bassGlowState.floatValue
                val alpha = if (targetBass > curBass) (1f - exp(-dt * 22f)) else (1f - exp(-dt * 9f))
                val nextBass = curBass + (targetBass - curBass) * alpha
                bassGlowState.floatValue = if (nextBass < 0.004f) 0f else nextBass
                if (bassGlowState.floatValue > 0.004f) keepGoing = true
            }
            if (!keepGoing) break
        }
    }

    val primaryAccent = if (chronosActive) KatanaCrimson else CyberYellow
    val secondaryAccent = if (chronosActive) NeonCyan else KatanaCrimson

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height

                // Cached base chassis wash
                val baseWash = Brush.verticalGradient(
                    0.0f to secondaryAccent.copy(alpha = if (chronosActive) 0.20f else 0.14f),
                    0.26f to primaryAccent.copy(alpha = 0.06f),
                    0.62f to VoidBlack,
                    1.0f to VoidBlack
                )

                // Cached cassette window geometry centered behind the upper-middle deck viewport
                val deckCenterY = h * 0.34f
                val reelRadius = (minOf(w, h) * 0.24f).coerceIn(64.dp.toPx(), 138.dp.toPx())
                val reelSpread = (w * 0.255f).coerceIn(reelRadius * 0.92f, reelRadius * 1.48f)
                val leftCenter = Offset(w * 0.5f - reelSpread, deckCenterY)
                val rightCenter = Offset(w * 0.5f + reelSpread, deckCenterY)

                val windowPadX = reelRadius * 0.36f
                val windowLeft = (leftCenter.x - reelRadius - windowPadX).coerceAtLeast(10.dp.toPx())
                val windowRight = (rightCenter.x + reelRadius + windowPadX).coerceAtMost(w - 10.dp.toPx())
                val windowTop = (deckCenterY - reelRadius * 0.86f).coerceAtLeast(24.dp.toPx())
                val windowBottom = deckCenterY + reelRadius * 0.86f
                val windowW = (windowRight - windowLeft).coerceAtLeast(1f)
                val windowH = (windowBottom - windowTop).coerceAtLeast(1f)

                val cut = 18.dp.toPx()
                val windowPath = Path().apply {
                    moveTo(windowLeft + cut, windowTop)
                    lineTo(windowRight - cut, windowTop)
                    lineTo(windowRight, windowTop + cut)
                    lineTo(windowRight, windowBottom - cut)
                    lineTo(windowRight - cut, windowBottom)
                    lineTo(windowLeft + cut, windowBottom)
                    lineTo(windowLeft, windowBottom - cut)
                    lineTo(windowLeft, windowTop + cut)
                    close()
                }

                // Cached top & bottom ambient phosphor glow brushes
                val upperGlowBrush = Brush.radialGradient(
                    colors = listOf(primaryAccent, Color.Transparent),
                    center = Offset(w * 0.5f, deckCenterY),
                    radius = (minOf(w, h) * 0.76f).coerceAtLeast(1f)
                )
                val lowerGlowBrush = Brush.radialGradient(
                    colors = listOf(secondaryAccent, Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.78f),
                    radius = (minOf(w, h) * 0.68f).coerceAtLeast(1f)
                )

                // Cached architectural chassis tick lines
                val gridPath = Path().apply {
                    val step = 28.dp.toPx()
                    var y = step
                    while (y < h) {
                        moveTo(0f, y)
                        lineTo(8.dp.toPx(), y)
                        moveTo(w - 8.dp.toPx(), y)
                        lineTo(w, y)
                        y += step
                    }
                    // Subtle vertical guide hairlines along edges
                    val railX1 = 14.dp.toPx()
                    val railX2 = w - 14.dp.toPx()
                    moveTo(railX1, h * 0.08f)
                    lineTo(railX1, h * 0.92f)
                    moveTo(railX2, h * 0.08f)
                    lineTo(railX2, h * 0.92f)
                }

                val thinStroke = Stroke(width = 1.dp.toPx())
                val reelRingStroke = Stroke(width = 1.6.dp.toPx())
                val hubRingStroke = Stroke(width = 1.2.dp.toPx())
                val spokeWidth = 2.dp.toPx()
                val toothWidth = 3.dp.toPx()
                val tapeYTop = deckCenterY - reelRadius * 0.72f
                val tapeYBot = deckCenterY + reelRadius * 0.72f
                val rivetOffset = 18.dp.toPx()
                val rivetRadius = 2.4.dp.toPx()

                onDrawBehind {
                    val angle = reelAngleState.floatValue
                    val tapeShift = tapeOffsetState.floatValue
                    val bass = bassGlowState.floatValue

                    // 1. Base Walkman chassis gradient
                    drawRect(brush = baseWash)

                    // 2. Reactive phosphor backlight washes (pure GPU alpha modulation)
                    val topGlowAlpha = (0.075f + bass * 0.145f).coerceIn(0f, 0.26f)
                    val botGlowAlpha = (0.045f + bass * 0.085f).coerceIn(0f, 0.16f)
                    drawRect(brush = upperGlowBrush, alpha = topGlowAlpha)
                    drawRect(brush = lowerGlowBrush, alpha = botGlowAlpha)

                    // 3. Subtle chassis edge scale ticks & corner hex rivets
                    drawPath(
                        path = gridPath,
                        color = SteelBorder.copy(alpha = 0.18f),
                        style = thinStroke
                    )
                    val rivetColor = SteelBorder.copy(alpha = 0.30f)
                    drawCircle(rivetColor, rivetRadius, Offset(windowLeft + rivetOffset, windowTop + rivetOffset))
                    drawCircle(rivetColor, rivetRadius, Offset(windowRight - rivetOffset, windowTop + rivetOffset))
                    drawCircle(rivetColor, rivetRadius, Offset(windowLeft + rivetOffset, windowBottom - rivetOffset))
                    drawCircle(rivetColor, rivetRadius, Offset(windowRight - rivetOffset, windowBottom - rivetOffset))

                    // 4. Ghosted Walkman cassette bay window frame
                    val bayBorderAlpha = (0.14f + bass * 0.14f).coerceIn(0f, 0.32f)
                    drawPath(
                        path = windowPath,
                        color = primaryAccent.copy(alpha = bayBorderAlpha),
                        style = thinStroke
                    )

                    // Subtle recessed dark bay fill
                    drawRoundRect(
                        color = VoidBlack.copy(alpha = 0.24f),
                        topLeft = Offset(windowLeft + 4.dp.toPx(), windowTop + 4.dp.toPx()),
                        size = Size((windowW - 8.dp.toPx()).coerceAtLeast(1f), (windowH - 8.dp.toPx()).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )

                    // 5. Horizontal magnetic tape ribbons spanning the two reels
                    val ribbonAlpha = (0.12f + bass * 0.14f).coerceIn(0f, 0.30f)
                    drawLine(
                        color = primaryAccent.copy(alpha = ribbonAlpha),
                        start = Offset(leftCenter.x, tapeYTop),
                        end = Offset(rightCenter.x, tapeYTop),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawLine(
                        color = secondaryAccent.copy(alpha = ribbonAlpha * 0.85f),
                        start = Offset(leftCenter.x, tapeYBot),
                        end = Offset(rightCenter.x, tapeYBot),
                        strokeWidth = 1.2.dp.toPx()
                    )

                    // Animated magnetic tape flux markers gliding along the bottom tape path
                    val tickStep = 22.dp.toPx()
                    val tickLen = 7.dp.toPx()
                    var tx = leftCenter.x + tapeShift * tickStep
                    while (tx + tickLen < rightCenter.x) {
                        drawLine(
                            color = primaryAccent.copy(alpha = (0.18f + bass * 0.18f).coerceIn(0f, 0.40f)),
                            start = Offset(tx, tapeYBot),
                            end = Offset(tx + tickLen, tapeYBot),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Square
                        )
                        tx += tickStep
                    }

                    // 6. Dual oversized spinning Walkman tape reels (left slightly faster take-up ratio)
                    val reelAlpha = (0.13f + bass * 0.14f).coerceIn(0f, 0.32f)
                    val hubAlpha = (0.20f + bass * 0.18f).coerceIn(0f, 0.42f)

                    drawWalkmanAmbientReel(
                        center = leftCenter,
                        outerRadius = reelRadius,
                        angleDeg = angle,
                        ringColor = primaryAccent.copy(alpha = reelAlpha),
                        hubColor = primaryAccent.copy(alpha = hubAlpha),
                        ringStroke = reelRingStroke,
                        hubStroke = hubRingStroke,
                        spokeWidth = spokeWidth,
                        toothWidth = toothWidth
                    )
                    drawWalkmanAmbientReel(
                        center = rightCenter,
                        outerRadius = reelRadius * 0.88f,
                        angleDeg = angle * 1.18f + 30f,
                        ringColor = secondaryAccent.copy(alpha = reelAlpha),
                        hubColor = primaryAccent.copy(alpha = hubAlpha * 0.9f),
                        ringStroke = reelRingStroke,
                        hubStroke = hubRingStroke,
                        spokeWidth = spokeWidth,
                        toothWidth = toothWidth
                    )
                }
            }
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWalkmanAmbientReel(
    center: Offset,
    outerRadius: Float,
    angleDeg: Float,
    ringColor: Color,
    hubColor: Color,
    ringStroke: Stroke,
    hubStroke: Stroke,
    spokeWidth: Float,
    toothWidth: Float
) {
    val tapePackRadius = outerRadius * 0.74f
    val hubRadius = outerRadius * 0.34f
    val innerSpindle = outerRadius * 0.14f

    // Outer flange + wound magnetic tape pack ring
    drawCircle(color = ringColor, radius = outerRadius, center = center, style = ringStroke)
    drawCircle(
        color = ringColor.copy(alpha = ringColor.alpha * 0.55f),
        radius = tapePackRadius,
        center = center,
        style = hubStroke
    )
    drawCircle(color = hubColor, radius = hubRadius, center = center, style = hubStroke)
    drawCircle(color = hubColor.copy(alpha = hubColor.alpha * 0.7f), radius = innerSpindle, center = center, style = hubStroke)

    // Rotating 3 structural spokes + 6 mechanical cassette drive teeth
    rotate(degrees = angleDeg, pivot = center) {
        for (i in 0 until 3) {
            val rad = (i * 120.0) * PI / 180.0
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            drawLine(
                color = ringColor,
                start = Offset(center.x + c * hubRadius, center.y + s * hubRadius),
                end = Offset(center.x + c * outerRadius, center.y + s * outerRadius),
                strokeWidth = spokeWidth,
                cap = StrokeCap.Square
            )
        }
        for (t in 0 until 6) {
            val rad = (t * 60.0) * PI / 180.0
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            drawLine(
                color = hubColor,
                start = Offset(center.x + c * innerSpindle, center.y + s * innerSpindle),
                end = Offset(center.x + c * (hubRadius * 0.88f), center.y + s * (hubRadius * 0.88f)),
                strokeWidth = toothWidth,
                cap = StrokeCap.Square
            )
        }
    }
}
