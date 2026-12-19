package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Hardware-accelerated Predictive Back gesture container for full-screen overlays and sub-tabs.
 * Tracks Android 14–16 swipe-back progress strictly inside [graphicsLayer] for zero-recomposition
 * 60–120 FPS scaling, edge-aware drift, subtle corner rounding, and spring cancellation recovery.
 */
@Composable
fun WalkmanPredictiveBackContainer(
    enabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxScaleShrink: Float = 0.085f,
    maxTranslationDp: Float = 28f,
    maxAlphaDrop: Float = 0.14f,
    content: @Composable () -> Unit
) {
    val progressAnim = remember { Animatable(0f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val scope = rememberCoroutineScope()

    PredictiveBackHandler(enabled = enabled) { flow ->
        try {
            flow.collect { event ->
                swipeEdge = event.swipeEdge
                progressAnim.snapTo(event.progress.coerceIn(0f, 1f))
            }
            onDismiss()
            scope.launch { progressAnim.snapTo(0f) }
        } catch (_: CancellationException) {
            scope.launch {
                progressAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progressAnim.value
                if (p > 0.001f) {
                    val scale = 1f - (maxScaleShrink * p)
                    scaleX = scale
                    scaleY = scale
                    val dir = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                    translationX = dir * maxTranslationDp.dp.toPx() * p
                    translationY = 10.dp.toPx() * p
                    alpha = (1f - maxAlphaDrop * p).coerceIn(0.65f, 1f)
                    shape = RoundedCornerShape((22f * p).dp)
                    clip = true
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (swipeEdge == BackEventCompat.EDGE_RIGHT) 0.15f else 0.85f,
                        pivotFractionY = 0.5f
                    )
                }
            }
    ) {
        content()
    }
}
