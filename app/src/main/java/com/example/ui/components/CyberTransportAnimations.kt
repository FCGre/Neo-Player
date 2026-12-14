package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction

/**
 * Custom Walkman geometric Play <-> Pause morphing icon.
 * Smoothly splits the razor Play triangle down its center into twin mechanical Pause bars
 * (and fuses them back on pause/stop) using a zero-recomposition, zero-allocation GPU Canvas morph.
 */
@Composable
fun CyberPlayPauseMorphIcon(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    glowColor: Color = Color.Transparent
) {
    val morphState = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 520f
        ),
        label = "play_pause_morph"
    )
    val leftPath = remember { Path() }
    val rightPath = remember { Path() }

    Canvas(modifier = modifier) {
        val t = morphState.value.coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val seamOverlap = if (t < 0.08f) 0.012f * (1f - t / 0.08f) else 0f

        // Left polygon: Play left trapezoid -> Pause left blade (reused Path — zero per-frame allocations)
        leftPath.reset()
        leftPath.moveTo(w * lerpFloat(0.20f, 0.19f, t), h * lerpFloat(0.13f, 0.16f, t))
        leftPath.lineTo(w * (lerpFloat(0.54f, 0.42f, t) + seamOverlap), h * lerpFloat(0.31f, 0.16f, t))
        leftPath.lineTo(w * (lerpFloat(0.54f, 0.42f, t) + seamOverlap), h * lerpFloat(0.69f, 0.84f, t))
        leftPath.lineTo(w * lerpFloat(0.20f, 0.19f, t), h * lerpFloat(0.87f, 0.84f, t))
        leftPath.close()

        // Right polygon: Play right arrow tip -> Pause right blade
        rightPath.reset()
        rightPath.moveTo(w * lerpFloat(0.54f, 0.58f, t), h * lerpFloat(0.31f, 0.16f, t))
        rightPath.lineTo(w * lerpFloat(0.88f, 0.81f, t), h * lerpFloat(0.50f, 0.16f, t))
        rightPath.lineTo(w * lerpFloat(0.88f, 0.81f, t), h * lerpFloat(0.50f, 0.84f, t))
        rightPath.lineTo(w * lerpFloat(0.54f, 0.58f, t), h * lerpFloat(0.69f, 0.84f, t))
        rightPath.close()

        if (glowColor.alpha > 0.01f) {
            val stroke = Stroke(width = 3.dp.toPx())
            drawPath(path = leftPath, color = glowColor, style = stroke)
            drawPath(path = rightPath, color = glowColor, style = stroke)
        }

        drawPath(path = leftPath, color = tint)
        drawPath(path = rightPath, color = tint)
    }
}

/**
 * Main Deck Walkman mechanical transport Play/Pause button featuring:
 * - Zero-recomposition GPU-layer press recoil & VSync-smoothed bass pulse
 * - Geometric Play <-> Pause polygon morph
 * - Expanding chamfered cybernetic shockwave ring & scan flash on every Play/Pause toggle
 * - Live side equalizer ticks running purely inside DrawScope (60-120fps)
 */
@Composable
fun CyberAnimatedPlayPauseButton(
    isPlaying: Boolean,
    accentColor: Color,
    bassEnergy: Float = 0f,
    contentDescriptionText: String,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    readBassEnergy: (() -> Float)? = null,
    testTag: String = "transport_play_pause_button"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Pure GPU press recoil state (read ONLY inside graphicsLayer)
    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 620f
        ),
        label = "transport_btn_press_scale"
    )

    // Smooth VSync-followed bass energy (read ONLY inside graphicsLayer & DrawScope)
    val smoothBassState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, readBassEnergy) {
        if (readBassEnergy == null) {
            smoothBassState.floatValue = if (isPlaying) bassEnergy.coerceIn(0f, 1f) else 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (isActive) {
            var keepGoing = isPlaying
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = now
                val target = if (isPlaying) readBassEnergy().coerceIn(0f, 1f) else 0f
                val cur = smoothBassState.floatValue
                val alpha = if (target > cur) (1f - exp(-dt * 42f)) else (1f - exp(-dt * 14f))
                val next = cur + (target - cur) * alpha.coerceIn(0.05f, 1f)
                smoothBassState.floatValue = if (next < 0.003f) 0f else next
                if (smoothBassState.floatValue > 0.003f) keepGoing = true
            }
            if (!keepGoing) break
        }
    }
    if (readBassEnergy == null) {
        smoothBassState.floatValue = if (isPlaying) bassEnergy.coerceIn(0f, 1f) else 0f
    }

    // Shockwave burst & flash whenever isPlaying toggles
    var hasInitialized by remember { mutableStateOf(false) }
    val shockwave = remember { Animatable(1f) }
    val scanFlash = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!hasInitialized) {
            hasInitialized = true
            return@LaunchedEffect
        }
        launch {
            shockwave.snapTo(0f)
            shockwave.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
        launch {
            scanFlash.snapTo(1f)
            delay(45)
            scanFlash.animateTo(0f, animationSpec = tween(200, easing = FastOutSlowInEasing))
        }
    }

    // Kept as State<Float> read STRICTLY inside drawBehind / Canvas (0 recompositions/sec!)
    val infinite = rememberInfiniteTransition(label = "transport_idle_anim")
    val railPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 880 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "transport_rail_phase"
    )

    val containerBg by animateColorAsState(
        targetValue = if (isPlaying) accentColor else PanelElevated,
        animationSpec = tween(190, easing = FastOutSlowInEasing),
        label = "transport_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isPlaying) VoidBlack else accentColor,
        animationSpec = tween(175, easing = FastOutSlowInEasing),
        label = "transport_icon_tint"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isPlaying) BoneWhite.copy(alpha = 0.92f) else accentColor.copy(alpha = 0.85f),
        animationSpec = tween(190, easing = FastOutSlowInEasing),
        label = "transport_border"
    )

    val cutSize = 12.dp
    val shape = remember(cutSize) { cyberCutShape(cutSize) }
    val ringPath = remember { Path() }
    val width = if (compact) 84.dp else 92.dp
    val height = if (compact) 48.dp else 56.dp

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .graphicsLayer {
                val bassPulse = if (isPlaying) smoothBassState.floatValue * 0.036f else 0f
                val s = pressScaleState.value * (1f + bassPulse)
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                // Expanding cybernetic chamfered shockwave on Play/Pause toggle (reused Path)
                val sw = shockwave.value
                if (sw < 0.99f) {
                    val expand = sw * 14.dp.toPx()
                    val alpha = ((1f - sw) * 0.85f).coerceIn(0f, 1f)
                    val cut = cutSize.toPx() + expand * 0.35f
                    ringPath.reset()
                    ringPath.moveTo(-expand + cut, -expand)
                    ringPath.lineTo(size.width + expand, -expand)
                    ringPath.lineTo(size.width + expand, size.height + expand - cut)
                    ringPath.lineTo(size.width + expand - cut, size.height + expand)
                    ringPath.lineTo(-expand, size.height + expand)
                    ringPath.lineTo(-expand, -expand + cut)
                    ringPath.close()
                    drawPath(
                        path = ringPath,
                        color = accentColor.copy(alpha = alpha),
                        style = Stroke(width = (2.4f - sw * 1.4f).coerceAtLeast(0.8f).dp.toPx())
                    )
                }

                // Ambient bass-reactive or standby halo
                val liveBass = smoothBassState.floatValue
                val rail = railPhaseState.value
                val glowAlpha = if (isPlaying) {
                    (0.24f + liveBass * 0.42f).coerceIn(0f, 0.72f)
                } else {
                    (0.10f + rail * 0.14f).coerceIn(0f, 0.3f)
                }
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = glowAlpha), Color.Transparent),
                        radius = (size.maxDimension * 0.95f).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(18f, 18f)
                )
            }
            .clip(shape)
            .background(containerBg)
            .border(width = if (isPlaying) 1.5.dp else 1.2.dp, color = borderColor, shape = shape)
            .semantics { contentDescription = contentDescriptionText }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = if (isPlaying) VoidBlack else accentColor),
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // Side kinetic equalizer LED ticks & toggle scan-wipe inside the transport deck switch
        Canvas(modifier = Modifier.fillMaxSize()) {
            val liveBass = smoothBassState.floatValue
            val rail = railPhaseState.value
            val tickColor = if (isPlaying) VoidBlack.copy(alpha = 0.44f) else accentColor.copy(alpha = 0.50f)
            val leftX = 11.dp.toPx()
            val rightX = size.width - 11.dp.toPx()
            val centerY = size.height * 0.5f
            val activeHalfH = if (isPlaying) {
                (5.dp.toPx() + (liveBass * 6.5.dp.toPx()) + (rail * 2.8.dp.toPx())).coerceAtMost(size.height * 0.35f)
            } else {
                (3.dp.toPx() + rail * 2.5.dp.toPx())
            }
            val barStroke = 2.dp.toPx()

            drawLine(
                color = tickColor,
                start = Offset(leftX, centerY - activeHalfH),
                end = Offset(leftX, centerY + activeHalfH),
                strokeWidth = barStroke,
                cap = StrokeCap.Square
            )
            drawLine(
                color = tickColor,
                start = Offset(rightX, centerY - activeHalfH),
                end = Offset(rightX, centerY + activeHalfH),
                strokeWidth = barStroke,
                cap = StrokeCap.Square
            )

            // Brief white-hot flash when toggling Play <-> Pause
            val flash = scanFlash.value
            if (flash > 0.02f) {
                drawRect(color = BoneWhite.copy(alpha = (flash * 0.38f).coerceIn(0f, 0.45f)))
            }
        }

        CyberPlayPauseMorphIcon(
            isPlaying = isPlaying,
            tint = iconTint,
            glowColor = if (!isPlaying) accentColor.copy(alpha = 0.25f) else Color.Transparent,
            modifier = Modifier.size(if (compact) 26.dp else 30.dp)
        )
    }
}

/**
 * Dedicated GPU-accelerated Previous / Next Walkman mechanical transport button.
 * Delivers an immediate directional kinetic kick (-X for Previous, +X for Next),
 * tactile spring press recoil, and a directional ember streak with zero recompositions.
 */
@Composable
fun CyberTransportSkipButton(
    direction: Int, // -1 for Previous, +1 for Next
    icon: ImageVector,
    contentDescriptionText: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val haptics = rememberCyberHaptics()
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Pure GPU press spring (read strictly inside graphicsLayer -> 0 recompositions!)
    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 760f
        ),
        label = "skip_press_scale"
    )
    val pressNudgeState = animateFloatAsState(
        targetValue = if (isPressed) direction * 2.2f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 720f
        ),
        label = "skip_press_nudge"
    )

    val iconGlideDp = remember { Animatable(0f) }
    val chassisRecoilScale = remember { Animatable(1f) }
    val wakeProgress = remember { Animatable(1f) }

    val shape = remember { cyberCutShape(8.dp) }
    val chevronPath = remember { Path() }
    val ringPath = remember { Path() }

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = pressScaleState.value * chassisRecoilScale.value
                scaleX = s
                scaleY = s
                translationX = (pressNudgeState.value + iconGlideDp.value * 0.25f).dp.toPx()
            }
            .drawWithCache {
                val glowR = (size.maxDimension * 0.92f).coerceAtLeast(1f)
                val cachedGlow = Brush.radialGradient(
                    colors = listOf(accentColor, Color.Transparent),
                    radius = glowR
                )
                val corner = CornerRadius(14f, 14f)
                val maxExpandPx = 8.dp.toPx()
                val cutBasePx = 8.dp.toPx()
                val tinyPx = 2.dp.toPx()
                val maxStrokePx = 1.8.dp.toPx()
                val minStrokePx = 0.7.dp.toPx()

                onDrawBehind {
                    val p = wakeProgress.value
                    if (p in 0.001f..0.995f) {
                        val fade = (1f - p).coerceIn(0f, 1f)
                        drawRoundRect(
                            brush = cachedGlow,
                            cornerRadius = corner,
                            alpha = fade * 0.40f
                        )
                        val expand = p * maxExpandPx
                        val cut = cutBasePx + expand * 0.28f
                        ringPath.reset()
                        ringPath.moveTo(-expand + tinyPx, -expand)
                        ringPath.lineTo(size.width + expand - cut, -expand)
                        ringPath.lineTo(size.width + expand, -expand + cut)
                        ringPath.lineTo(size.width + expand, size.height + expand - tinyPx)
                        ringPath.lineTo(-expand + cut, size.height + expand)
                        ringPath.lineTo(-expand, size.height + expand - cut)
                        ringPath.close()
                        drawPath(
                            path = ringPath,
                            color = accentColor.copy(alpha = fade * 0.72f),
                            style = Stroke(width = (maxStrokePx - p * (maxStrokePx - minStrokePx)))
                        )
                    }
                }
            }
            .clip(shape)
            .background(PanelElevated)
            .border(1.2.dp, SteelBorder, shape)
            .semantics { contentDescription = contentDescriptionText }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accentColor),
                role = Role.Button,
                onClick = {
                    haptics.click()
                    // Launch animations directly on scope (0 recompositions, instant frame-0 response!)
                    scope.launch {
                        iconGlideDp.snapTo(direction * 1.4f)
                        iconGlideDp.animateTo(
                            targetValue = direction * 7.2f,
                            animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing)
                        )
                        iconGlideDp.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.56f,
                                stiffness = 480f
                            )
                        )
                    }
                    scope.launch {
                        chassisRecoilScale.snapTo(0.93f)
                        chassisRecoilScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.64f,
                                stiffness = 540f
                            )
                        )
                    }
                    scope.launch {
                        wakeProgress.snapTo(0f)
                        wakeProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                        )
                    }
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // Zero-allocation directional sweep & twin speed chevrons drawn strictly on GPU
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val dirF = direction.toFloat()
                    val chevHalfH = size.height * 0.23f
                    val chevDepth = 5.2.dp.toPx() * dirF
                    val chevStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Square)
                    val edgeX = if (direction > 0) size.width - 2.dp.toPx() else 2.dp.toPx()
                    val edgeW = 2.2.dp.toPx()
                    val bandW = size.width * 0.42f

                    onDrawBehind {
                        val p = wakeProgress.value
                        if (p in 0.001f..0.995f) {
                            val fade = (1f - p).coerceIn(0f, 1f)
                            val bandX = if (direction > 0) {
                                -bandW * 0.6f + p * (size.width + bandW)
                            } else {
                                size.width - bandW * 0.4f - p * (size.width + bandW)
                            }
                            drawRect(
                                color = accentColor.copy(alpha = fade * 0.24f),
                                topLeft = Offset(bandX, 0f),
                                size = Size(bandW, size.height)
                            )

                            val cy = size.height * 0.5f
                            for (i in 0..1) {
                                val lag = i * 0.15f
                                val cp = ((p - lag) / (1f - lag)).coerceIn(0f, 1f)
                                if (cp <= 0.01f || cp >= 0.99f) continue
                                val chevAlpha = ((1f - cp) * 0.78f * (if (i == 0) 1f else 0.58f)).coerceIn(0f, 1f)
                                val cx = if (direction > 0) {
                                    size.width * (0.16f + cp * 0.76f)
                                } else {
                                    size.width * (0.84f - cp * 0.76f)
                                }
                                chevronPath.reset()
                                chevronPath.moveTo(cx - chevDepth, cy - chevHalfH)
                                chevronPath.lineTo(cx, cy)
                                chevronPath.lineTo(cx - chevDepth, cy + chevHalfH)
                                drawPath(
                                    path = chevronPath,
                                    color = (if (i == 0) BoneWhite else accentColor).copy(alpha = chevAlpha),
                                    style = chevStroke
                                )
                            }

                            drawLine(
                                color = accentColor.copy(alpha = fade * 0.92f),
                                start = Offset(edgeX, size.height * 0.16f),
                                end = Offset(edgeX, size.height * 0.84f),
                                strokeWidth = edgeW,
                                cap = StrokeCap.Square
                            )
                        }
                    }
                }
        )

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = BoneWhite,
            modifier = Modifier
                .size(25.dp)
                .graphicsLayer {
                    val glide = iconGlideDp.value
                    translationX = glide.dp.toPx()
                    val stretch = 1f + (abs(glide) * 0.011f).coerceAtMost(0.09f)
                    scaleX = stretch
                    scaleY = 1f / (1f + (abs(glide) * 0.005f).coerceAtMost(0.04f))
                }
        )
    }
}

/**
 * Compact chamfered Play/Pause button with geometric morphing & toggle pulse
 * for the MiniDeckBar and compact overlays.
 */
@Composable
fun CyberMiniPlayPauseButton(
    isPlaying: Boolean,
    accentColor: Color,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    testTag: String = "mini_play_pause_button"
) {
    val haptics = rememberCyberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 620f),
        label = "mini_play_scale"
    )
    var initialized by remember { mutableStateOf(false) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(isPlaying) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
    }

    val shape = remember { CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp) }
    val bg by animateColorAsState(
        targetValue = if (isPlaying) accentColor else accentColor.copy(alpha = 0.14f),
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "mini_play_bg"
    )
    val tint by animateColorAsState(
        targetValue = if (isPlaying) VoidBlack else accentColor,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "mini_play_tint"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = contentDescriptionText }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.transportSnap()
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size - 6.dp)
                .graphicsLayer {
                    val s = scaleState.value
                    scaleX = s
                    scaleY = s
                }
                .drawBehind {
                    val p = pulse.value
                    if (p < 0.99f) {
                        val r = size.toPx() * 0.48f + p * 8.dp.toPx()
                        drawCircle(
                            color = accentColor.copy(alpha = ((1f - p) * 0.7f).coerceIn(0f, 1f)),
                            radius = r,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }
                .clip(shape)
                .background(bg)
                .border(1.dp, if (isPlaying) BoneWhite.copy(alpha = 0.8f) else accentColor.copy(alpha = 0.7f), shape),
            contentAlignment = Alignment.Center
        ) {
            CyberPlayPauseMorphIcon(
                isPlaying = isPlaying,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Brief HUD status emblem flashed over the cassette artwork whenever Play/Pause toggles
 * ("ENGAGED" vs "STANDBY"), giving tactile retro-Walkman visual confirmation.
 */
@Composable
fun PlayPauseStatusFlashOverlay(
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var hasInitialized by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(isPlaying) {
        if (!hasInitialized) {
            hasInitialized = true
            return@LaunchedEffect
        }
        visible = true
        delay(560)
        visible = false
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ) + fadeIn(tween(110)),
            exit = scaleOut(targetScale = 1.18f, animationSpec = tween(220)) + fadeOut(tween(220))
        ) {
            val shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(VoidBlack.copy(alpha = 0.78f))
                    .border(1.4.dp, accentColor, shape)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CyberPlayPauseMorphIcon(
                    isPlaying = isPlaying,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isPlaying) "PLAY // ENGAGED" else "STOP // STANDBY",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = BoneWhite
                )
            }
        }
    }
}

/**
 * Chronos Time-Warp visual effect overlay rendered on the Deck artwork whenever playback
 * speed or pitch is warped away from 1.00x.
 * Rotation and pulse speed dynamically track [playbackSpeed] in real time!
 */
@Composable
fun ChronosArtworkWarpOverlay(
    playbackSpeed: Float,
    isPlaying: Boolean,
    bassEnergy: Float = 0f,
    footerHeight: Dp,
    modifier: Modifier = Modifier,
    readBassEnergy: (() -> Float)? = null
) {
    // Kept as MutableFloatState read STRICTLY inside Canvas DrawScope (0 recompositions/sec!)
    val phaseDegState = remember { mutableFloatStateOf(0f) }
    val wavePhaseState = remember { mutableFloatStateOf(0f) }
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)

    LaunchedEffect(isPlaying, safeSpeed) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val motionScale = if (isPlaying) safeSpeed else safeSpeed * 0.25f
                    phaseDegState.floatValue = (phaseDegState.floatValue + dtSec * 44f * motionScale) % 360f
                    wavePhaseState.floatValue = (wavePhaseState.floatValue + dtSec * 3.8f * motionScale) % (2f * PI.toFloat())
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val phaseDeg = phaseDegState.floatValue
        val wavePhase = wavePhaseState.floatValue
        val safeBass = (readBassEnergy?.invoke() ?: bassEnergy).coerceIn(0f, 1f)
        val footerPx = footerHeight.toPx()
        val usableH = (size.height - footerPx).coerceAtLeast(24f)
        val cx = size.width * 0.5f
        val cy = usableH * 0.5f
        val baseRadius = (minOf(size.width, usableH) * 0.37f).coerceAtLeast(16f)
        val pulseR = baseRadius + safeBass * 6.dp.toPx() + sin(wavePhase) * 3.dp.toPx()

        // Dual chromatic aberration orbital Chronos rings (Crimson + Cyan offset)
        val chromaShift = (2.0.dp.toPx() + abs(safeSpeed - 1.0f) * 2.5.dp.toPx()).coerceAtMost(6.dp.toPx())
        rotate(degrees = phaseDeg, pivot = Offset(cx, cy)) {
            drawArc(
                color = NeonCyan.copy(alpha = 0.42f),
                startAngle = 0f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(cx - pulseR - chromaShift, cy - pulseR),
                size = Size(pulseR * 2f, pulseR * 2f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Square)
            )
            drawArc(
                color = NeonCyan.copy(alpha = 0.42f),
                startAngle = 180f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(cx - pulseR - chromaShift, cy - pulseR),
                size = Size(pulseR * 2f, pulseR * 2f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Square)
            )
        }
        rotate(degrees = -phaseDeg * 1.35f, pivot = Offset(cx, cy)) {
            drawArc(
                color = KatanaCrimson.copy(alpha = 0.62f),
                startAngle = 45f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(cx - pulseR + chromaShift, cy - pulseR),
                size = Size(pulseR * 2f, pulseR * 2f),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Square)
            )
            drawArc(
                color = KatanaCrimson.copy(alpha = 0.62f),
                startAngle = 225f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(cx - pulseR + chromaShift, cy - pulseR),
                size = Size(pulseR * 2f, pulseR * 2f),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Square)
            )
        }

        // 12 precision Chronos dial ticks around the outer perimeter
        val tickOuter = pulseR + 8.dp.toPx()
        val tickInner = pulseR + 3.dp.toPx()
        for (i in 0 until 12) {
            val angleRad = ((i * 30f + phaseDeg * 0.5f) * PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val tickColor = if (i % 3 == 0) KatanaCrimson.copy(alpha = 0.72f) else NeonCyan.copy(alpha = 0.36f)
            drawLine(
                color = tickColor,
                start = Offset(cx + cosA * tickInner, cy + sinA * tickInner),
                end = Offset(cx + cosA * tickOuter, cy + sinA * tickOuter),
                strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx()
            )
        }

        // Horizontal temporal shimmer band drifting across the viewport
        val scanProgress = (wavePhase / (2f * PI.toFloat())).coerceIn(0f, 1f)
        val bandY = scanProgress * usableH
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    KatanaCrimson.copy(alpha = 0.14f),
                    NeonCyan.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                startY = bandY - 22.dp.toPx(),
                endY = bandY + 22.dp.toPx()
            ),
            topLeft = Offset(0f, (bandY - 22.dp.toPx()).coerceAtLeast(0f)),
            size = Size(size.width, 44.dp.toPx())
        )
    }
}

/**
 * Live animated Chronos time-dilation oscilloscope & dial banner embedded inside
 * [PlaybackSpeedDialog]. Visually speeds up or slows down as the user adjusts speed/pitch.
 * Runs purely inside Canvas DrawScope with reused Paths (0 recompositions, 0 per-frame allocations).
 */
@Composable
fun ChronosWarpHeaderCanvas(
    playbackSpeed: Float,
    playbackPitch: Float,
    modifier: Modifier = Modifier
) {
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)
    val safePitch = playbackPitch.coerceIn(0.50f, 2.00f)
    val isWarped = abs(safeSpeed - 1.0f) > 0.01f || abs(safePitch - 1.0f) > 0.01f
    val accent by animateColorAsState(
        targetValue = if (isWarped) KatanaCrimson else CyberYellow,
        animationSpec = tween(220),
        label = "chronos_header_accent"
    )

    val phaseState = remember { mutableFloatStateOf(0f) }
    val dialDegState = remember { mutableFloatStateOf(0f) }
    val primaryPath = remember { Path() }
    val ghostPath = remember { Path() }

    LaunchedEffect(safeSpeed, safePitch) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phaseState.floatValue = (phaseState.floatValue + dt * 5.2f * safeSpeed) % (2f * PI.toFloat())
                    dialDegState.floatValue = (dialDegState.floatValue + dt * 75f * safeSpeed) % 360f
                }
                lastNanos = now
            }
        }
    }

    val shape = remember { CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(PanelSlate)
            .border(1.dp, accent.copy(alpha = 0.7f), shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phase = phaseState.floatValue
            val dialDeg = dialDegState.floatValue
            val w = size.width
            val h = size.height
            val midY = h * 0.5f

            // Subtle grid horizon
            drawLine(
                color = BoneWhite.copy(alpha = 0.08f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx()
            )

            // Dual Chronos carrier waves (reused Path objects — zero allocations per frame)
            val freq = 2.6f * safePitch
            val amp = h * (if (isWarped) 0.30f else 0.18f)
            val steps = 56
            primaryPath.reset()
            ghostPath.reset()

            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val x = frac * w
                val env = sin(frac * PI).toFloat()
                val y1 = midY + sin(frac * freq * 2f * PI.toFloat() - phase) * amp * env
                val y2 = midY + sin(frac * freq * 2f * PI.toFloat() - phase + 0.65f) * (amp * 0.72f) * env
                if (i == 0) {
                    primaryPath.moveTo(x, y1)
                    ghostPath.moveTo(x, y2)
                } else {
                    primaryPath.lineTo(x, y1)
                    ghostPath.lineTo(x, y2)
                }
            }

            if (isWarped) {
                drawPath(
                    path = ghostPath,
                    color = NeonCyan.copy(alpha = 0.55f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
            drawPath(
                path = primaryPath,
                color = accent,
                style = Stroke(width = 2.dp.toPx())
            )

            // Rotating miniature Chronos chronometer ring on the right side
            val dialCenter = Offset(w - 28.dp.toPx(), midY)
            val dialR = 16.dp.toPx()
            drawCircle(
                color = ChassisDark.copy(alpha = 0.85f),
                radius = dialR,
                center = dialCenter
            )
            drawCircle(
                color = accent.copy(alpha = 0.4f),
                radius = dialR,
                center = dialCenter,
                style = Stroke(width = 1.2.dp.toPx())
            )
            rotate(degrees = dialDeg, pivot = dialCenter) {
                drawArc(
                    color = accent,
                    startAngle = 0f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(dialCenter.x - dialR, dialCenter.y - dialR),
                    size = Size(dialR * 2f, dialR * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Square)
                )
                drawLine(
                    color = if (isWarped) NeonCyan else BoneWhite,
                    start = dialCenter,
                    end = Offset(dialCenter.x, dialCenter.y - dialR * 0.75f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Square
                )
            }
        }

        val modeText = when {
            safeSpeed < 0.99f -> "CHRONOS // TIME SLOWDOWN"
            safeSpeed > 1.01f -> "CHRONOS // OVERDRIVE"
            abs(safePitch - 1.0f) > 0.01f -> "CHRONOS // PITCH WARP"
            else -> "CHRONOS // 1:1 LOCK"
        }
        Text(
            text = "$modeText  (${String.format(Locale.US, "%.2fX", safeSpeed)})",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = if (isWarped) BoneWhite else CyberYellow,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
