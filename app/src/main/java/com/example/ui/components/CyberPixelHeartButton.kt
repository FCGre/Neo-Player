package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import java.util.Locale

fun formatTimecode(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = ((ms % 1000L) / 100L).coerceIn(0L, 9L)
    return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatDurationShort(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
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
 * - Expanding neon diamond shockwave ring (reused Path, zero allocations)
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
    val diamondPath = remember { Path() }

    LaunchedEffect(isFavorite) {
        if (isFavorite && !previousFavorite) {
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

            if (isFavorite && burst in 0.001f..0.995f) {
                val inv = (1f - burst).coerceIn(0f, 1f)
                val ringRadius = heartSize.toPx() * (0.38f + burst * 0.68f)
                diamondPath.reset()
                diamondPath.moveTo(cx, cy - ringRadius)
                diamondPath.lineTo(cx + ringRadius, cy)
                diamondPath.lineTo(cx, cy + ringRadius)
                diamondPath.lineTo(cx - ringRadius, cy)
                diamondPath.close()
                drawPath(
                    path = diamondPath,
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
