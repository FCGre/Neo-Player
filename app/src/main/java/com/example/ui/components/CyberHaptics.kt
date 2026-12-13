package com.example.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.example.audio.AudioEngineBus

/**
 * Tactile cassette-deck haptic feedback helper.
 * Respects AudioEngineBus.hapticsEnabled so users can toggle mechanical clicks anytime.
 */
class CyberHapticController(private val view: View) {
    fun click() {
        if (!AudioEngineBus.hapticsEnabled) return
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun tick() {
        if (!AudioEngineBus.hapticsEnabled) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun heavyToggle() {
        if (!AudioEngineBus.hapticsEnabled) return
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }
}

@Composable
fun rememberCyberHaptics(): CyberHapticController {
    val view = LocalView.current
    return remember(view) { CyberHapticController(view) }
}
