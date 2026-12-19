package com.example.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier

/**
 * Centralized Material 3 [SliderState]-backed slider wrapper eliminating deprecated
 * `Slider(value = ...)` overloads across DSP, Settings, and Speed controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkmanSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors()
) {
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentOnFinished = rememberUpdatedState(onValueChangeFinished)

    val sliderState = remember(steps, valueRange.start, valueRange.endInclusive) {
        SliderState(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            steps = steps,
            trackRange = valueRange
        )
    }

    // Keep external programmatic updates synchronized without fighting active drag
    LaunchedEffect(value, valueRange.start, valueRange.endInclusive) {
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        if (kotlin.math.abs(sliderState.value - clamped) > 0.0005f) {
            sliderState.value = clamped
        }
    }

    Slider(
        state = sliderState,
        onValueChange = { newVal ->
            sliderState.value = newVal
            currentOnValueChange.value(newVal)
        },
        onValueChangeFinished = {
            currentOnFinished.value?.invoke()
        },
        modifier = modifier,
        enabled = enabled,
        colors = colors
    )
}
