package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.AudioTrack
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfile
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

fun cyberCutShape(cut: Dp = 10.dp) = CutCornerShape(
    topStart = 2.dp,
    topEnd = cut,
    bottomEnd = 2.dp,
    bottomStart = cut
)

@Composable
fun CyberPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = SteelBorder,
    cutSize: Dp = 10.dp,
    glowAccent: Color? = null,
    pulseBorder: Boolean = false,
    backgroundColor: Color = PanelSlate,
    content: @Composable BoxScope.() -> Unit
) {
    val allowPulse = pulseBorder && HardwareProfile.current.enablePulseAnimations
    val pulse = if (allowPulse) {
        val infinite = rememberInfiniteTransition(label = "panel_pulse")
        infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "border_pulse"
        ).value
    } else {
        1f
    }
    val effectiveBorder = if (allowPulse) {
        borderColor.copy(alpha = pulse.coerceIn(0f, 1f))
    } else {
        borderColor
    }

    val shape = cyberCutShape(cutSize)
    val bgBrush = remember(backgroundColor) {
        Brush.verticalGradient(
            colors = listOf(
                backgroundColor.copy(alpha = 0.96f),
                ChassisDark.copy(alpha = 0.98f)
            )
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .then(
                if (glowAccent != null) {
                    val glowAlpha = (if (allowPulse) 0.14f + pulse * 0.08f else 0.16f).coerceIn(0f, 1f)
                    Modifier.drawWithCache {
                        val r = (size.maxDimension * 0.9f).coerceAtLeast(1f)
                        val cachedBrush = Brush.radialGradient(
                            colors = listOf(glowAccent, Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = r
                        )
                        onDrawBehind {
                            drawRect(brush = cachedBrush, alpha = glowAlpha)
                        }
                    }
                } else Modifier
            )
            .border(BorderStroke(if (allowPulse) 1.4.dp else 1.dp, effectiveBorder), shape),
        content = content
    )
}

@Composable
fun CyberTacticalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = PanelElevated,
    borderColor: Color = SteelBorder,
    cutSize: Dp = 8.dp,
    pulseGlowColor: Color? = null,
    pulseIntensity: Float = 0f,
    enableDefaultHaptic: Boolean = true,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cyberHaptics = rememberCyberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "btn_scale"
    )
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(180),
        label = "btn_bg"
    )
    val animatedBorder by animateColorAsState(
        targetValue = borderColor,
        animationSpec = tween(180),
        label = "btn_border"
    )
    val shape = cyberCutShape(cutSize)
    val safePulse = pulseIntensity.coerceIn(0f, 1f)

    Surface(
        modifier = modifier
            .then(
                if (pulseGlowColor != null && safePulse > 0.02f && HardwareProfile.current.enablePulseAnimations) {
                    val glowAlpha = (0.18f + safePulse * 0.32f).coerceIn(0f, 1f)
                    Modifier.drawWithCache {
                        val r = (size.maxDimension * 0.85f).coerceAtLeast(1f)
                        val cachedGlow = Brush.radialGradient(
                            colors = listOf(pulseGlowColor, Color.Transparent),
                            radius = r
                        )
                        val corner = CornerRadius(14f, 14f)
                        onDrawBehind {
                            drawRoundRect(
                                brush = cachedGlow,
                                cornerRadius = corner,
                                alpha = glowAlpha
                            )
                        }
                    }
                } else Modifier
            )
            .scale(scale)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = shape,
        color = animatedContainer,
        border = BorderStroke(1.2.dp, animatedBorder),
        onClick = {
            if (enableDefaultHaptic) cyberHaptics.click()
            onClick()
        },
        interactionSource = interactionSource
    ) {
        Box(
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Rugged, harsh Replaced-style mechanical hardware bottom navigation bar with
 * animated sliding neon ember rail, blinking active LED, and Minecraft pixel labels.
 */
data class TacticalNavItem(
    val id: String,
    val code: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun ReplacedTacticalNavBar(
    items: List<TacticalNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    isAudioPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cyberHaptics = rememberCyberHaptics()
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val animatedTabIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sliding_rail_idx"
    )
    val infinite = rememberInfiniteTransition(label = "nav_led")
    val ledBlink by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "led_blink"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0807))
            .navigationBarsPadding()
    ) {
        val compact = maxWidth < 390.dp
        val navHeight = if (compact) 52.dp else 56.dp
        val cutDp = if (compact) 7.dp else 9.dp
        val labelFontSize = if (compact) 12.5.sp else 14.5.sp
        val labelSpacing = if (compact) 0.4.sp else 0.85.sp

        Column(modifier = Modifier.fillMaxWidth()) {
            // Animated sliding fiery ember laser rail above the active hardware switch
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                drawRect(color = SteelBorder.copy(alpha = 0.45f))
                val count = items.size.coerceAtLeast(1)
                val segW = size.width / count
                val activeX = animatedTabIndex * segW
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(KatanaCrimson, CyberYellow, NeonCyan, CyberYellow, KatanaCrimson),
                        startX = activeX,
                        endX = activeX + segW
                    ),
                    topLeft = Offset(activeX, 0f),
                    size = Size(segW, size.height)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = when {
                            pressed -> 0.91f
                            selected -> 1.015f
                            else -> 0.985f
                        },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "nav_scale_${item.id}"
                    )
                    val switchShape = CutCornerShape(
                        topStart = 2.dp,
                        topEnd = cutDp,
                        bottomEnd = 2.dp,
                        bottomStart = cutDp
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(navHeight)
                            .scale(scale)
                            .clip(switchShape)
                            .background(
                                if (selected) {
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            CyberYellow,
                                            KatanaCrimson.copy(alpha = 0.92f)
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colors = listOf(PanelSlate, ChassisDark)
                                    )
                                }
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) BoneWhite.copy(alpha = 0.9f) else SteelBorder,
                                shape = switchShape
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                cyberHaptics.tick()
                                onSelect(item.id)
                            }
                            .testTag("nav_${item.id}")
                    ) {
                        // Blinking hardware LED notch at top center
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(0.46f)
                                .height(2.5.dp)
                                .background(
                                    if (selected) VoidBlack.copy(alpha = ledBlink.coerceIn(0f, 1f))
                                    else if (item.id == "deck" && isAudioPlaying) KatanaCrimson.copy(alpha = ledBlink.coerceIn(0f, 1f))
                                    else SteelBorder.copy(alpha = 0.5f)
                                )
                        )

                        Text(
                            text = item.code,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compact) 7.5.sp else 8.5.sp
                            ),
                            color = if (selected) VoidBlack.copy(alpha = 0.78f) else DimSteel,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 4.dp, top = 2.dp)
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 5.dp, start = 4.dp, end = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (selected) VoidBlack else MutedSteel,
                                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = labelFontSize,
                                    letterSpacing = labelSpacing
                                ),
                                color = if (selected) VoidBlack else BoneWhite.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CrtScanlineOverlay(
    chronosActive: Boolean,
    bassEnergy: Float = 0f,
    playbackSpeed: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    val safeBass = bassEnergy.coerceIn(0f, 1f)
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)
    val beamColor = if (chronosActive) KatanaCrimson else CyberYellow
    val vigColor = if (chronosActive) KatanaCrimson.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.24f)

    // Only animate CRT sweep when Chronos is active; sweep rate scales with playbackSpeed
    val sweepY = if (chronosActive) {
        val sweepMs = (3600f / safeSpeed).toInt().coerceIn(1300, 7500)
        val infiniteTransition = rememberInfiniteTransition(label = "crt_scan")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = sweepMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "scan_sweep"
        ).value
    } else {
        -1f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val lineSpacing = 5.dp.toPx()
                val strokeW = 1.dp.toPx()
                val lineAlpha = if (chronosActive) 0.075f else 0.036f
                val scanPath = Path().apply {
                    var y = 0f
                    while (y < size.height) {
                        moveTo(0f, y)
                        lineTo(size.width, y)
                        y += lineSpacing
                    }
                }
                val vigRadius = (size.maxDimension * 0.82f).coerceAtLeast(1f)
                val vignetteBrush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, vigColor),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = vigRadius
                )
                onDrawBehind {
                    drawPath(
                        path = scanPath,
                        color = Color.Black.copy(alpha = lineAlpha),
                        style = Stroke(width = strokeW)
                    )
                    if (sweepY >= 0f) {
                        val beamY = sweepY * size.height
                        val beamAlpha = (0.06f + safeBass * 0.025f).coerceIn(0f, 0.22f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    beamColor.copy(alpha = beamAlpha),
                                    Color.Transparent
                                ),
                                startY = beamY - 56f,
                                endY = beamY + 56f
                            ),
                            topLeft = Offset(0f, beamY - 56f),
                            size = Size(size.width, 112f)
                        )
                    }
                    drawRect(brush = vignetteBrush)
                }
            }
    )
}

/**
 * Single-line text that pauses naturally so the user can read the start, then smoothly
 * glides horizontally (marquee) ONLY when it overflows its container bounds.
 */
@Composable
fun CyberMarqueeText(
    text: String,
    style: TextStyle,
    color: Color = BoneWhite,
    textAlign: TextAlign? = null,
    velocity: Dp = 28.dp,
    initialDelayMillis: Int = 2800,
    repeatDelayMillis: Int = 2600,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            repeatDelayMillis = repeatDelayMillis,
            initialDelayMillis = initialDelayMillis,
            spacing = MarqueeSpacing(44.dp),
            velocity = velocity
        )
    )
}

@Composable
fun CyberGlitchText(
    text: String,
    style: TextStyle,
    color: Color = BoneWhite,
    chronosActive: Boolean = false,
    maxLines: Int = 1,
    enableMarquee: Boolean = true,
    modifier: Modifier = Modifier
) {
    var glitchIntensity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(text, chronosActive) {
        glitchIntensity = 1f
        delay(55)
        glitchIntensity = -0.65f
        delay(45)
        glitchIntensity = 0.35f
        delay(45)
        glitchIntensity = 0f
    }

    val chromaticShift = if (chronosActive) 2.0f + kotlin.math.abs(glitchIntensity) * 5f else glitchIntensity * 6.5f
    val marqueeModifier = if (enableMarquee && maxLines == 1) {
        Modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            repeatDelayMillis = 2600,
            initialDelayMillis = 2800,
            spacing = MarqueeSpacing(44.dp),
            velocity = 28.dp
        )
    } else {
        Modifier
    }

    Box(modifier = modifier) {
        if (kotlin.math.abs(chromaticShift) > 0.2f) {
            Text(
                text = text,
                style = style,
                color = NeonCyan.copy(alpha = if (chronosActive) 0.55f else 0.72f),
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = if (enableMarquee && maxLines == 1) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = marqueeModifier.offset { IntOffset(-chromaticShift.roundToInt(), 0) }
            )
            Text(
                text = text,
                style = style,
                color = KatanaCrimson.copy(alpha = if (chronosActive) 0.68f else 0.72f),
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = if (enableMarquee && maxLines == 1) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = marqueeModifier.offset { IntOffset(chromaticShift.roundToInt(), 0) }
            )
        }
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = if (enableMarquee && maxLines == 1) TextOverflow.Clip else TextOverflow.Ellipsis,
            modifier = marqueeModifier
        )
    }
}

@Composable
fun CyberBadge(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (filled) accentColor else accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = if (filled) 1f else 0.75f), shape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (filled) VoidBlack else accentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun HoloCassetteArtwork(
    track: AudioTrack?,
    direction: Int,
    isPlaying: Boolean,
    bassEnergy: Float,
    chronosActive: Boolean,
    playbackSpeed: Float = 1.0f,
    onSwipeNext: (() -> Unit)? = null,
    onSwipePrevious: (() -> Unit)? = null,
    seekStepSeconds: Int = 10,
    onDoubleTapSeek: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cyberHaptics = rememberCyberHaptics()
    val safeTargetBass = (if (isPlaying) bassEnergy else 0f).coerceIn(0f, 1f)
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "artwork_swipe_x"
    )

    // Mechanical Play/Pause engagement curve (smooth spin-up & coast-down + subtle zoom breath)
    val playEngagement by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "deck_play_engagement"
    )
    var reelAngle by remember { mutableFloatStateOf(0f) }
    var tapeDashOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, safeSpeed) {
        var lastNanos = 0L
        var velocity = if (isPlaying) 0.45f else 0.95f
        while (true) {
            val targetVel = if (isPlaying) safeSpeed else 0f
            androidx.compose.runtime.withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    velocity += (targetVel - velocity) * (dt * 7.5f).coerceIn(0f, 1f)
                    if (velocity > 0.008f) {
                        reelAngle = (reelAngle + dt * 144f * velocity) % 360f
                        tapeDashOffset = (tapeDashOffset + dt * 1.25f * velocity) % 1f
                    }
                }
                lastNanos = now
            }
            if (!isPlaying && velocity <= 0.01f) break
        }
    }

    val smoothBassRaw by animateFloatAsState(
        targetValue = safeTargetBass,
        animationSpec = tween(75, easing = FastOutSlowInEasing),
        label = "bass_pulse"
    )
    val smoothBass = smoothBassRaw.coerceIn(0f, 1f)

    // Brief white-hot cyber scan wipe whenever track changes
    var switchFlash by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(track?.id) {
        if (track != null) {
            switchFlash = 1f
            delay(80)
            switchFlash = 0.35f
            delay(70)
            switchFlash = 0f
        }
    }
    val animatedFlash by animateFloatAsState(
        targetValue = switchFlash,
        animationSpec = tween(140),
        label = "switch_flash"
    )

    val frameColor by animateColorAsState(
        targetValue = when {
            chronosActive -> KatanaCrimson
            track?.isLossless == true -> NeonCyan
            else -> CyberYellow
        },
        animationSpec = tween(220),
        label = "frame_color"
    )
    val shape = cyberCutShape(16.dp)
    val borderAlpha = (0.52f + playEngagement * 0.24f + smoothBass * 0.24f).coerceIn(0f, 1f)
    val glowAlpha = (0.06f + playEngagement * 0.12f + smoothBass * 0.26f).coerceIn(0f, 1f)
    val deckScale = 0.975f + playEngagement * 0.025f + smoothBass * 0.012f

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = deckScale
                scaleY = deckScale
            }
            .offset { IntOffset((animatedDragX * 0.32f).roundToInt(), 0) }
            .then(
                if (onSwipeNext != null || onSwipePrevious != null) {
                    Modifier.pointerInput(onSwipeNext, onSwipePrevious) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount ->
                                dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-160f, 160f)
                            },
                            onDragEnd = {
                                val threshold = 72f
                                if (dragOffsetX <= -threshold && onSwipeNext != null) {
                                    cyberHaptics.transportSnap()
                                    onSwipeNext()
                                } else if (dragOffsetX >= threshold && onSwipePrevious != null) {
                                    cyberHaptics.transportSnap()
                                    onSwipePrevious()
                                }
                                dragOffsetX = 0f
                            },
                            onDragCancel = { dragOffsetX = 0f }
                        )
                    }
                } else Modifier
            )
            .then(
                if (onDoubleTapSeek != null) {
                    Modifier.pointerInput(onDoubleTapSeek, seekStepSeconds) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                val delta = if (offset.x < size.width * 0.5f) -seekStepSeconds else seekStepSeconds
                                cyberHaptics.tick()
                                onDoubleTapSeek(delta)
                            }
                        )
                    }
                } else Modifier
            )
            .drawBehind {
                val r = (size.maxDimension * 0.74f).coerceAtLeast(1f)
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(frameColor.copy(alpha = glowAlpha), Color.Transparent),
                        radius = r
                    ),
                    cornerRadius = CornerRadius(24f, 24f)
                )
            }
            .padding(3.dp)
            .clip(shape)
            .background(ChassisDark)
            .border(
                width = (1.5f + smoothBass * 1.2f).dp,
                color = frameColor.copy(alpha = borderAlpha),
                shape = shape
            )
    ) {
        val compactArt = maxWidth < 195.dp
        val spindleSize = if (compactArt) 15.dp else 18.dp
        val footerHeight = if (compactArt) 30.dp else 36.dp

        AnimatedContent(
            targetState = (track?.id ?: "empty") to track?.artworkUri,
            transitionSpec = {
                val dir = if (direction >= 0) 1 else -1
                (slideInHorizontally(tween(240)) { it / 3 * dir } + fadeIn(tween(220)) + scaleIn(tween(240), 0.94f)) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 3 * dir } + fadeOut(tween(180)) + scaleOut(tween(200), 0.95f))
            },
            label = "artwork_kinetic_slide"
        ) { target ->
            val targetArtworkUri = target.second
            if (targetArtworkUri != null) {
                val ctx = LocalContext.current
                val req = remember(targetArtworkUri) {
                    ImageRequest.Builder(ctx)
                        .data(targetArtworkUri)
                        .size(720)
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = stringResource(R.string.cd_album_art),
                    error = painterResource(id = R.drawable.img_walkman_cover_hd),
                    placeholder = painterResource(id = R.drawable.img_walkman_cover_hd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_walkman_cover_hd),
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Replaced smoky crimson-amber atmospheric tint & legibility vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to VoidBlack.copy(alpha = 0.50f),
                        0.34f to CyberYellow.copy(alpha = 0.06f),
                        0.68f to KatanaCrimson.copy(alpha = 0.12f),
                        1f to VoidBlack.copy(alpha = 0.78f)
                    )
                )
        )

        // Dynamic bass-reactive targeting reticles cleanly framing the artwork viewport ABOVE the reel bar
        Canvas(modifier = Modifier.fillMaxSize()) {
            val footerPx = footerHeight.toPx()
            val insetShift = (if (isPlaying) 8.dp.toPx() - smoothBass * 2.dp.toPx() else 10.dp.toPx()).coerceAtLeast(5f)
            val len = (if (compactArt) 12.dp else 16.dp).toPx() + smoothBass * 2.5.dp.toPx()
            val stroke = 2.dp.toPx()
            val c = frameColor.copy(alpha = (0.82f + smoothBass * 0.18f).coerceIn(0f, 1f))

            // Top-left reticle (clear of top badges)
            drawLine(c, Offset(insetShift, insetShift), Offset(insetShift + len, insetShift), stroke)
            drawLine(c, Offset(insetShift, insetShift), Offset(insetShift, insetShift + len), stroke)

            // Bottom-right reticle anchored cleanly ABOVE the bottom cassette reel footer (zero wheel overlap!)
            val reticleBottomY = (size.height - footerPx - 7.dp.toPx()).coerceAtLeast(insetShift + len + 4f)
            drawLine(c, Offset(size.width - insetShift, reticleBottomY), Offset(size.width - insetShift - len, reticleBottomY), stroke)
            drawLine(c, Offset(size.width - insetShift, reticleBottomY), Offset(size.width - insetShift, reticleBottomY - len), stroke)

            // Top seam divider of the cassette reel deck
            val seamY = size.height - footerPx
            drawLine(
                color = frameColor.copy(alpha = 0.35f),
                start = Offset(0f, seamY),
                end = Offset(size.width, seamY),
                strokeWidth = 1.dp.toPx()
            )

            // Moving magnetic tape stream ticks gliding along the deck seam while playing
            if (isPlaying) {
                val dashW = 10.dp.toPx()
                val step = 20.dp.toPx()
                var x = -step + tapeDashOffset * step
                while (x < size.width) {
                    drawLine(
                        color = frameColor.copy(alpha = 0.65f),
                        start = Offset(x, seamY),
                        end = Offset(x + dashW, seamY),
                        strokeWidth = 1.8.dp.toPx()
                    )
                    x += step
                }
            }

            if (animatedFlash > 0.02f) {
                drawRect(color = BoneWhite.copy(alpha = (animatedFlash * 0.28f).coerceIn(0f, 1f)))
            }
        }

        if (chronosActive) {
            ChronosArtworkWarpOverlay(
                playbackSpeed = safeSpeed,
                isPlaying = isPlaying,
                bassEnergy = smoothBass,
                footerHeight = footerHeight
            )
        }

        PlayPauseStatusFlashOverlay(
            isPlaying = isPlaying,
            accentColor = frameColor,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = footerHeight)
        )

        if (track != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = if (compactArt) 13.dp else 16.dp,
                        top = if (compactArt) 12.dp else 14.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CyberBadge(
                    label = if (track.isLossless) "LOSSLESS" else track.formatLabel,
                    accentColor = if (track.isLossless) NeonCyan else CyberYellow,
                    filled = track.isLossless
                )
                if (chronosActive) {
                    CyberBadge(
                        label = String.format(java.util.Locale.US, "CHRONOS %.2fX", safeSpeed),
                        accentColor = KatanaCrimson,
                        filled = true
                    )
                }
            }
        }

        // Dedicated mechanical cassette reel footer strip (spindles cleanly separated from reticles)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(footerHeight)
                .background(VoidBlack.copy(alpha = 0.76f))
                .padding(horizontal = if (compactArt) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CassetteSpindleIcon(
                rotationDeg = reelAngle,
                accentColor = frameColor,
                modifier = Modifier.size(spindleSize)
            )
            CyberMarqueeText(
                text = track?.techSpecSummary ?: "STANDBY // NO SIGNAL",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = if (compactArt) 10.sp else 11.sp
                ),
                color = BoneWhite.copy(alpha = 0.94f),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            CassetteSpindleIcon(
                rotationDeg = reelAngle,
                accentColor = frameColor,
                modifier = Modifier.size(spindleSize)
            )
        }
    }
}

@Composable
fun CassetteSpindleIcon(
    rotationDeg: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.45f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = accentColor.copy(alpha = 0.85f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )
        rotate(degrees = rotationDeg, pivot = center) {
            for (i in 0 until 3) {
                rotate(degrees = i * 120f, pivot = center) {
                    drawLine(
                        color = accentColor,
                        start = center,
                        end = Offset(center.x, center.y - radius * 0.78f),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Square
                    )
                }
            }
        }
        drawCircle(color = VoidBlack, radius = radius * 0.25f, center = center)
    }
}

/**
 * Animated signal pipeline diagram showing live neon pulses travelling from Codec -> Biquad -> Analog -> DAC.
 */
@Composable
fun AnimatedSignalFlowBanner(
    codecLabel: String,
    pureDirectBypass: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "signal_flow")
    val pulsePos by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse_x"
    )
    val accent = if (pureDirectBypass) NeonCyan else CyberYellow
    val nodes = if (pureDirectBypass) {
        listOf(codecLabel, "BIT-PERFECT", "DIRECT DAC")
    } else {
        listOf(codecLabel, "10B BIQUAD", "M/S + TAPE", "32B DSP")
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            nodes.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
                if (idx < nodes.lastIndex) {
                    Text(
                        text = ">>",
                        style = MaterialTheme.typography.labelSmall,
                        color = KatanaCrimson,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
        ) {
            drawRect(color = SteelBorder.copy(alpha = 0.5f))
            if (isPlaying) {
                val packetW = size.width * 0.22f
                val x = pulsePos * (size.width + packetW) - packetW
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, accent, BoneWhite, Color.Transparent),
                        startX = x,
                        endX = x + packetW
                    ),
                    topLeft = Offset(x.coerceAtLeast(0f), 0f),
                    size = Size(packetW.coerceAtMost(size.width), size.height)
                )
            }
        }
    }
}

@Composable
fun PixelLedSpectrumVisualizer(
    bands: List<Float>,
    peaks: List<Float>,
    chronosActive: Boolean,
    barHeight: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        val count = bands.size.coerceAtLeast(1)
        val gapX = 2.dp.toPx()
        val barWidth = ((size.width - gapX * (count - 1)) / count).coerceAtLeast(2f)
        val segments = 10
        val gapY = 1.8.dp.toPx()
        val segHeight = ((size.height - gapY * (segments - 1)) / segments).coerceAtLeast(2f)

        for (i in 0 until count) {
            val mag = bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            val peak = peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            val x = i * (barWidth + gapX)
            val activeSegs = (mag * segments).roundToInt().coerceIn(0, segments)
            val peakSeg = (peak * segments).roundToInt().coerceIn(0, segments - 1)

            for (s in 0 until segments) {
                val y = size.height - (s + 1) * segHeight - s * gapY
                val ratio = s.toFloat() / (segments - 1)
                val segColor = when {
                    chronosActive && ratio > 0.65f -> NeonCyan
                    chronosActive -> KatanaCrimson
                    ratio > 0.70f -> KatanaCrimson
                    ratio > 0.34f -> CyberYellow
                    else -> NeonCyan
                }

                val isLit = s < activeSegs
                val isPeakCap = com.example.audio.AudioEngineBus.visualizerPeakHold && peak > 0.04f && s == peakSeg

                drawRect(
                    color = when {
                        isPeakCap -> BoneWhite
                        isLit -> segColor
                        else -> SteelBorder.copy(alpha = 0.28f)
                    },
                    topLeft = Offset(x, y),
                    size = Size(barWidth, segHeight)
                )
            }
        }
    }
}

@Composable
fun DualStereoVuBar(
    vuLeft: Float,
    vuRight: Float,
    clipLeft: Boolean,
    clipRight: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SingleChannelVuRow(label = "L", level = vuLeft, clipping = clipLeft)
        SingleChannelVuRow(label = "R", level = vuRight, clipping = clipRight)
    }
}

@Composable
private fun SingleChannelVuRow(
    label: String,
    level: Float,
    clipping: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NeonCyan,
            modifier = Modifier.width(12.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val segments = 28
            val gap = 2.dp.toPx()
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val litCount = (level.coerceIn(0f, 1f) * segments).roundToInt()

            for (i in 0 until segments) {
                val frac = i.toFloat() / segments
                val c = when {
                    frac > 0.84f -> KatanaCrimson
                    frac > 0.58f -> CyberYellow
                    else -> SignalGreen
                }
                drawRect(
                    color = if (i < litCount) c else SteelBorder.copy(alpha = 0.35f),
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height)
                )
            }
        }
        Text(
            text = if (clipping) "CLIP" else "NOM",
            style = MaterialTheme.typography.labelSmall,
            color = if (clipping) KatanaCrimson else DimSteel,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 42.dp)
        )
    }
}

@Composable
fun TacticalWaveformScrubber(
    positionMs: Long,
    durationMs: Long,
    waveformPeaks: List<Float>,
    chronosActive: Boolean,
    onSeekToMs: (Long) -> Unit,
    compact: Boolean = false,
    loopPointAMs: Long? = null,
    loopPointBMs: Long? = null,
    bookmarkPositionsMs: List<Long> = emptyList(),
    modifier: Modifier = Modifier
) {
    val cyberHaptics = rememberCyberHaptics()
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    var lastHapticBucket by remember { mutableStateOf(-1) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = draggingFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayPositionMs = (progress * safeDuration).toLong()
    val peaks = remember(waveformPeaks) {
        if (waveformPeaks.size >= 16) waveformPeaks else List(64) { 0.35f + (it % 5) * 0.12f }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 30.dp else 36.dp)
                .testTag("waveform_scrubber")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        cyberHaptics.tick()
                        onSeekToMs((frac * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            draggingFraction = frac
                            lastHapticBucket = (frac * 24f).toInt()
                            cyberHaptics.tick()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            draggingFraction = frac
                            val bucket = (frac * 24f).toInt()
                            if (bucket != lastHapticBucket) {
                                lastHapticBucket = bucket
                                cyberHaptics.tick()
                            }
                        },
                        onDragEnd = {
                            draggingFraction?.let { frac ->
                                cyberHaptics.click()
                                onSeekToMs((frac * safeDuration).toLong())
                            }
                            draggingFraction = null
                            lastHapticBucket = -1
                        },
                        onDragCancel = {
                            draggingFraction = null
                            lastHapticBucket = -1
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 21.dp else 26.dp)
            ) {
                val count = peaks.size
                val gap = 2.dp.toPx()
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                val playheadX = progress * size.width
                val playedColor = if (chronosActive) KatanaCrimson else CyberYellow
                val unplayedColor = SteelBorder.copy(alpha = 0.55f)

                // A-B Loop shaded zone behind waveform
                if (loopPointAMs != null && loopPointBMs != null && loopPointBMs > loopPointAMs) {
                    val xA = (loopPointAMs.toFloat() / safeDuration).coerceIn(0f, 1f) * size.width
                    val xB = (loopPointBMs.toFloat() / safeDuration).coerceIn(0f, 1f) * size.width
                    drawRect(
                        color = NeonCyan.copy(alpha = 0.18f),
                        topLeft = Offset(xA, -2.dp.toPx()),
                        size = Size((xB - xA).coerceAtLeast(2f), size.height + 4.dp.toPx())
                    )
                }

                for (i in 0 until count) {
                    val x = i * (barW + gap)
                    val amp = peaks[i].coerceIn(0.14f, 1f)
                    val h = size.height * amp
                    val top = (size.height - h) / 2f
                    val isPlayed = x + barW * 0.5f <= playheadX

                    drawRect(
                        color = if (isPlayed) playedColor else unplayedColor,
                        topLeft = Offset(x, top),
                        size = Size(barW, h)
                    )
                }

                // Saved bookmark ticks
                bookmarkPositionsMs.forEach { bmPos ->
                    val bx = (bmPos.toFloat() / safeDuration).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = PhosphorAmber,
                        start = Offset(bx, -2.dp.toPx()),
                        end = Offset(bx, size.height + 2.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx()
                    )
                    drawCircle(
                        color = PhosphorAmber,
                        radius = 2.2.dp.toPx(),
                        center = Offset(bx, -2.dp.toPx())
                    )
                }

                // A & B Loop boundary brackets
                loopPointAMs?.let { aMs ->
                    val xA = (aMs.toFloat() / safeDuration).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = NeonCyan,
                        start = Offset(xA, -3.dp.toPx()),
                        end = Offset(xA, size.height + 3.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                loopPointBMs?.let { bMs ->
                    val xB = (bMs.toFloat() / safeDuration).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = SignalGreen,
                        start = Offset(xB, -3.dp.toPx()),
                        end = Offset(xB, size.height + 3.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                drawLine(
                    color = KatanaCrimson,
                    start = Offset(playheadX, -3.dp.toPx()),
                    end = Offset(playheadX, size.height + 3.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Square
                )
                drawCircle(
                    color = BoneWhite,
                    radius = 3.dp.toPx(),
                    center = Offset(playheadX, size.height / 2f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimecode(displayPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = if (chronosActive) KatanaCrimson else CyberYellow
            )
            Text(
                text = "-${formatTimecode((safeDuration - displayPositionMs).coerceAtLeast(0L))}",
                style = MaterialTheme.typography.labelMedium,
                color = MutedSteel
            )
        }
    }
}

@Composable
fun AnimatedMiniEqBars(
    isPlaying: Boolean,
    accentColor: Color = CyberYellow,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mini_eq")
    val b1 by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(320), RepeatMode.Reverse),
        label = "b1"
    )
    val b2 by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(240), RepeatMode.Reverse),
        label = "b2"
    )
    val b3 by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(390), RepeatMode.Reverse),
        label = "b3"
    )

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val heights = if (isPlaying) listOf(b1, b2, b3) else listOf(0.35f, 0.55f, 0.35f)
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(h.coerceIn(0.1f, 1f))
                    .background(accentColor)
            )
        }
    }
}

/**
 * Smoothly animated motorized 10-Band Frequency Response Curve Canvas.
 */
@Composable
fun EqResponseCurveCanvas(
    bandGainsDb: List<Float>,
    enabled: Boolean,
    pureDirectBypass: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedBands = List(10) { idx ->
        val animatedVal by animateFloatAsState(
            targetValue = bandGainsDb.getOrElse(idx) { 0f },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "eq_curve_band_$idx"
        )
        animatedVal
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(86.dp)
    ) {
        val gridRows = 4
        for (r in 0..gridRows) {
            val y = size.height * (r.toFloat() / gridRows)
            drawLine(
                color = if (r == 2) NeonCyan.copy(alpha = 0.38f) else SteelBorder.copy(alpha = 0.35f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (r == 2) 1.5.dp.toPx() else 1.dp.toPx()
            )
        }

        val count = animatedBands.size.coerceAtLeast(2)
        val points = animatedBands.mapIndexed { idx, gain ->
            val x = size.width * (idx.toFloat() / (count - 1))
            val normY = 0.5f - (gain.coerceIn(-12f, 12f) / 26f)
            Offset(x, size.height * normY)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(size.width, size.height * 0.5f)
            lineTo(0f, size.height * 0.5f)
            close()
        }

        val strokeColor = when {
            pureDirectBypass -> DimSteel
            enabled -> CyberYellow
            else -> MutedSteel
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    strokeColor.copy(alpha = if (pureDirectBypass) 0.05f else 0.26f),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = curvePath,
            color = strokeColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(color = VoidBlack, radius = 4.5.dp.toPx(), center = pt)
            drawCircle(color = if (pureDirectBypass) DimSteel else NeonCyan, radius = 2.8.dp.toPx(), center = pt)
        }
    }
}

fun formatTimecode(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = ((ms % 1000L) / 100L).coerceIn(0L, 9L)
    return String.format(java.util.Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatDurationShort(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
}

// Crisp 11x10 cyberpunk 8-bit pixel heart matrix:
// '#' = outer pixel border, 'F' = crimson core fill, 'H' = bright specular glint, 'S' = shaded bevel
private val PIXEL_HEART_GRID = arrayOf(
    "..###.###..",
    ".#FFF#FFF#.",
    "#FHFFFFFSF#",
    "#FHFFFFFFS#",
    "#FFFFFFFFS#",
    ".#FFFFFFS#.",
    "..#FFFFS#..",
    "...#FFS#...",
    "....#S#....",
    ".....#....."
)

/**
 * Custom Cyberpunk 8-bit Pixel Heart button with multi-stage arcade animation:
 * - Elastic squash-recoil -> oversized pop -> tilt snap -> spring settle
 * - Expanding neon diamond shockwave ring
 * - 8 radial pixel-square sparks in KatanaCrimson, CyberYellow & NeonCyan
 */
@Composable
fun CyberPixelHeartButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    heartSize: Dp = 24.dp,
    touchSize: Dp = 48.dp,
    activeColor: Color = KatanaCrimson,
    inactiveColor: Color = MutedSteel,
    testTag: String? = null
) {
    val haptics = rememberCyberHaptics()
    val cdFavorite = stringResource(R.string.cd_favorite)

    val burstProgress = remember { Animatable(1f) }
    val heartScale = remember { Animatable(1f) }
    val heartTilt = remember { Animatable(0f) }
    var previousFavorite by remember { mutableStateOf(isFavorite) }

    LaunchedEffect(isFavorite) {
        if (isFavorite && !previousFavorite) {
            // Favorite ON: arcade squash -> pop -> tilt -> radial pixel spark burst
            burstProgress.snapTo(0f)
            heartScale.snapTo(0.74f)
            heartTilt.snapTo(-10f)
            heartScale.animateTo(
                targetValue = 1.34f,
                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
            )
            heartTilt.animateTo(5f, animationSpec = tween(durationMillis = 90))
            heartTilt.animateTo(0f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            heartScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else if (!isFavorite && previousFavorite) {
            // Favorite OFF: crisp mechanical micro-recoil
            heartScale.snapTo(0.82f)
            heartTilt.snapTo(0f)
            heartScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
        previousFavorite = isFavorite
    }

    LaunchedEffect(isFavorite) {
        if (isFavorite && burstProgress.value < 1f) {
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val baseModifier = modifier
        .size(touchSize)
        .semantics { contentDescription = cdFavorite }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button
        ) {
            if (!isFavorite) haptics.heartBeat() else haptics.tick()
            onClick()
        }
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val burst = burstProgress.value

            // 1. Subtle neon core aura when favorited
            if (isFavorite) {
                val auraRadius = (heartSize.toPx() * 0.82f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(activeColor.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = Offset(cx, cy)
                )
            }

            // 2. Expanding cyberpunk diamond shockwave + 8 pixel sparks during activation burst
            if (isFavorite && burst in 0.001f..0.995f) {
                val inv = (1f - burst).coerceIn(0f, 1f)
                val ringRadius = heartSize.toPx() * (0.38f + burst * 0.68f)
                val diamond = Path().apply {
                    moveTo(cx, cy - ringRadius)
                    lineTo(cx + ringRadius, cy)
                    lineTo(cx, cy + ringRadius)
                    lineTo(cx - ringRadius, cy)
                    close()
                }
                drawPath(
                    path = diamond,
                    color = CyberYellow.copy(alpha = (inv * 0.75f).coerceIn(0f, 1f)),
                    style = Stroke(width = (1.8f * inv + 0.6f).dp.toPx())
                )

                val sparkColors = arrayOf(activeColor, CyberYellow, NeonCyan, BoneWhite)
                val maxDist = heartSize.toPx() * 0.92f
                val sparkPx = (2.8f * inv + 1.0f).dp.toPx()
                for (i in 0 until 8) {
                    val angleRad = (i * 45.0 + 22.5) * kotlin.math.PI / 180.0
                    val dist = maxDist * (0.28f + burst * 0.72f)
                    val sx = cx + (kotlin.math.cos(angleRad) * dist).toFloat() - sparkPx * 0.5f
                    val sy = cy + (kotlin.math.sin(angleRad) * dist).toFloat() - sparkPx * 0.5f
                    drawRect(
                        color = sparkColors[i % sparkColors.size].copy(alpha = (inv * 0.95f).coerceIn(0f, 1f)),
                        topLeft = Offset(sx, sy),
                        size = Size(sparkPx, sparkPx)
                    )
                }
            }

            // 3. Crisp 11x10 Pixel-Art Heart Matrix
            val cols = 11
            val rows = 10
            val drawW = heartSize.toPx()
            val cell = drawW / cols.toFloat()
            val totalW = cell * cols
            val totalH = cell * rows
            val startX = cx - totalW * 0.5f
            val startY = cy - totalH * 0.5f

            val shadowColor = Color(0xFF991130)
            val outlineColor = if (isFavorite) activeColor else inactiveColor

            rotate(degrees = heartTilt.value, pivot = Offset(cx, cy)) {
                scale(scale = heartScale.value, pivot = Offset(cx, cy)) {
                    for (r in 0 until rows) {
                        val rowStr = PIXEL_HEART_GRID[r]
                        for (c in 0 until cols) {
                            val ch = rowStr[c]
                            if (ch == '.') continue
                            val pixelColor = when {
                                !isFavorite && ch == '#' -> outlineColor
                                !isFavorite -> null
                                ch == '#' -> activeColor
                                ch == 'H' -> BoneWhite
                                ch == 'S' -> shadowColor
                                else -> activeColor
                            }
                            if (pixelColor != null) {
                                drawRect(
                                    color = pixelColor,
                                    topLeft = Offset(startX + c * cell, startY + r * cell),
                                    size = Size(cell + 0.45f, cell + 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

