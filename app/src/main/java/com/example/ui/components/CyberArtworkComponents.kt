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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.model.AudioTrack
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.exp

/**
 * GPU-accelerated holographic cassette artwork viewport with zero-recomposition VSync
 * bass reactivity, spinning spindles, swipe-to-skip, double-tap seek, and classic crisp
 * horizontal slide track transition.
 */
@Composable
fun HoloCassetteArtwork(
    track: AudioTrack?,
    direction: Int,
    isPlaying: Boolean,
    @Suppress("UNUSED_PARAMETER") bassEnergy: Float = 0f,
    chronosActive: Boolean,
    playbackSpeed: Float = 1.0f,
    onSwipeNext: (() -> Unit)? = null,
    onSwipePrevious: (() -> Unit)? = null,
    seekStepSeconds: Int = 10,
    onDoubleTapSeek: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cyberHaptics = rememberCyberHaptics()
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    // Keep ALL continuous animation states read STRICTLY inside graphicsLayer / DrawScope (0 recompositions/sec!)
    val animatedDragXState = animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "artwork_swipe_x"
    )
    val playEngagementState = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "deck_play_engagement"
    )

    val reelAngleState = remember { mutableFloatStateOf(0f) }
    val tapeDashOffsetState = remember { mutableFloatStateOf(0f) }
    val liveBassState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, safeSpeed) {
        var lastNanos = 0L
        var velocity = if (isPlaying) 0.45f else 0.95f
        while (isActive) {
            var keepGoing = isPlaying
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = now

                val targetVel = if (isPlaying) safeSpeed else 0f
                velocity += (targetVel - velocity) * (1f - exp(-dt * 8.5f))
                if (velocity > 0.008f) {
                    reelAngleState.floatValue = (reelAngleState.floatValue + dt * 144f * velocity) % 360f
                    tapeDashOffsetState.floatValue = (tapeDashOffsetState.floatValue + dt * 1.25f * velocity) % 1f
                    keepGoing = true
                }

                val targetBass = if (isPlaying) AudioEngineBus.liveBassEnergy.coerceIn(0f, 1f) else 0f
                val curBass = liveBassState.floatValue
                val alpha = if (targetBass > curBass) (1f - exp(-dt * 42f)) else (1f - exp(-dt * 15f))
                val nextBass = curBass + (targetBass - curBass) * alpha.coerceIn(0.05f, 1f)
                liveBassState.floatValue = if (nextBass < 0.003f) 0f else nextBass
                if (liveBassState.floatValue > 0.003f) keepGoing = true
            }
            if (!keepGoing) break
        }
    }

    // Classic subtle white-hot flash whenever track changes (read strictly in DrawScope)
    val switchFlash = remember { Animatable(0f) }
    LaunchedEffect(track?.id) {
        if (track != null) {
            switchFlash.snapTo(1f)
            delay(65)
            switchFlash.animateTo(0f, animationSpec = tween(150, easing = FastOutSlowInEasing))
        }
    }

    val frameColor by animateColorAsState(
        targetValue = when {
            chronosActive -> KatanaCrimson
            track?.isLossless == true -> NeonCyan
            else -> CyberYellow
        },
        animationSpec = tween(220),
        label = "frame_color"
    )
    val shape = remember { cyberCutShape(16.dp) }
    val vignetteAccent = if (chronosActive) KatanaCrimson else NeonCyan
    val vignetteBrush = remember(VoidBlack, CyberYellow, vignetteAccent) {
        Brush.verticalGradient(
            0f to VoidBlack.copy(alpha = 0.50f),
            0.34f to CyberYellow.copy(alpha = 0.06f),
            0.68f to vignetteAccent.copy(alpha = 0.12f),
            1f to VoidBlack.copy(alpha = 0.78f)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                val bass = liveBassState.floatValue
                val engage = playEngagementState.value
                val drag = animatedDragXState.value
                val deckScale = 0.975f + engage * 0.025f + bass * 0.012f
                scaleX = deckScale
                scaleY = deckScale
                translationX = drag * 0.32f
            }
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
            .drawWithCache {
                val r = (size.maxDimension * 0.74f).coerceAtLeast(1f)
                val cachedGlow = Brush.radialGradient(
                    colors = listOf(frameColor, Color.Transparent),
                    radius = r
                )
                val corner = CornerRadius(24f, 24f)
                onDrawBehind {
                    val bass = liveBassState.floatValue
                    val engage = playEngagementState.value
                    val glowAlpha = (0.06f + engage * 0.12f + bass * 0.26f).coerceIn(0f, 1f)
                    drawRoundRect(
                        brush = cachedGlow,
                        cornerRadius = corner,
                        alpha = glowAlpha
                    )
                }
            }
            .padding(3.dp)
            .clip(shape)
            .background(ChassisDark)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawWithContent {
                    drawContent()
                    val bass = liveBassState.floatValue
                    val engage = playEngagementState.value
                    val borderAlpha = (0.52f + engage * 0.24f + bass * 0.24f).coerceIn(0f, 1f)
                    drawOutline(
                        outline = outline,
                        color = frameColor.copy(alpha = borderAlpha),
                        style = Stroke(width = (1.5f + bass * 1.2f).dp.toPx())
                    )
                }
            }
    ) {
        val compactArt = maxWidth < 195.dp
        val spindleSize = if (compactArt) 15.dp else 18.dp
        val footerHeight = if (compactArt) 30.dp else 36.dp

        // Crisp, zero-jank GPU slide + fade track transition (512px RAM-cached Coil request, no crossfade fight)
        AnimatedContent(
            targetState = (track?.id ?: "empty") to track?.artworkUri,
            transitionSpec = {
                val dir = if (direction >= 0) 1 else -1
                (slideInHorizontally(tween(210, easing = FastOutSlowInEasing)) { (it * 0.28f * dir).toInt() } +
                    fadeIn(tween(180, easing = FastOutSlowInEasing))) togetherWith
                    (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -(it * 0.28f * dir).toInt() } +
                        fadeOut(tween(150, easing = FastOutSlowInEasing)))
            },
            label = "artwork_kinetic_slide"
        ) { target ->
            val targetArtworkUri = target.second
            if (targetArtworkUri != null) {
                val ctx = LocalContext.current
                val req = remember(targetArtworkUri) {
                    ImageRequest.Builder(ctx)
                        .data(targetArtworkUri)
                        .size(512)
                        .crossfade(false)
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
                .background(vignetteBrush)
        )

        // Dynamic GPU bass-reactive targeting reticles, moving tape ticks & subtle switch flash
        Canvas(modifier = Modifier.fillMaxSize()) {
            val smoothBass = liveBassState.floatValue
            val tapeDashOffset = tapeDashOffsetState.floatValue
            val footerPx = footerHeight.toPx()
            val insetShift = (if (isPlaying) 8.dp.toPx() - smoothBass * 2.dp.toPx() else 10.dp.toPx()).coerceAtLeast(5f)
            val len = (if (compactArt) 12.dp else 16.dp).toPx() + smoothBass * 2.5.dp.toPx()
            val stroke = 2.dp.toPx()
            val c = frameColor.copy(alpha = (0.82f + smoothBass * 0.18f).coerceIn(0f, 1f))

            drawLine(c, Offset(insetShift, insetShift), Offset(insetShift + len, insetShift), stroke)
            drawLine(c, Offset(insetShift, insetShift), Offset(insetShift, insetShift + len), stroke)

            val reticleBottomY = (size.height - footerPx - 7.dp.toPx()).coerceAtLeast(insetShift + len + 4f)
            drawLine(c, Offset(size.width - insetShift, reticleBottomY), Offset(size.width - insetShift - len, reticleBottomY), stroke)
            drawLine(c, Offset(size.width - insetShift, reticleBottomY), Offset(size.width - insetShift, reticleBottomY - len), stroke)

            val seamY = size.height - footerPx
            drawLine(
                color = frameColor.copy(alpha = 0.35f),
                start = Offset(0f, seamY),
                end = Offset(size.width, seamY),
                strokeWidth = 1.dp.toPx()
            )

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

            val flash = switchFlash.value
            if (flash > 0.02f) {
                drawRect(color = BoneWhite.copy(alpha = (flash * 0.26f).coerceIn(0f, 1f)))
            }
        }

        if (chronosActive) {
            ChronosArtworkWarpOverlay(
                playbackSpeed = safeSpeed,
                isPlaying = isPlaying,
                bassEnergy = 0f,
                readBassEnergy = { liveBassState.floatValue },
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
                rotationDeg = 0f,
                readRotationDeg = { reelAngleState.floatValue },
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
                rotationDeg = 0f,
                readRotationDeg = { reelAngleState.floatValue },
                accentColor = frameColor,
                modifier = Modifier.size(spindleSize)
            )
        }
    }
}

@Composable
fun CassetteSpindleIcon(
    rotationDeg: Float = 0f,
    accentColor: Color,
    modifier: Modifier = Modifier,
    readRotationDeg: (() -> Float)? = null
) {
    Canvas(modifier = modifier) {
        val deg = readRotationDeg?.invoke() ?: rotationDeg
        val radius = size.minDimension * 0.45f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = accentColor.copy(alpha = 0.85f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )
        rotate(degrees = deg, pivot = center) {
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
 * Keeps pulse state strictly inside Canvas DrawScope (0 Compose recompositions/sec).
 */
@Composable
fun AnimatedSignalFlowBanner(
    codecLabel: String,
    pureDirectBypass: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val pulsePosState = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "signal_flow")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
            label = "pulse_x"
        )
    } else {
        null
    }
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
            val pulsePos = pulsePosState?.value
            if (isPlaying && pulsePos != null) {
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
