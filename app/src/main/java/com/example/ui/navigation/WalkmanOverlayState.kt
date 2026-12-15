package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.model.AudioTrack

enum class WalkmanOverlay {
    NONE,
    SCOPE,
    LYRICS,
    CAR_HUD,
    DESK_STANDBY,
    STATS,
    SETTINGS
}

enum class WalkmanDialog {
    NONE,
    AB_BOOKMARKS,
    SLEEP_TIMER,
    SPEED_PITCH
}

/**
 * Centralized navigation & modal state holder replacing scattered overlay/dialog boolean flags.
 * Preserves active full-screen overlay & modal dialog across configuration changes.
 */
@Stable
class WalkmanOverlayState(
    initialOverlay: WalkmanOverlay = WalkmanOverlay.NONE,
    initialDialog: WalkmanDialog = WalkmanDialog.NONE
) {
    var activeOverlay by mutableStateOf(initialOverlay)
        private set

    var activeDialog by mutableStateOf(initialDialog)
        private set

    var editingTagsTrack by mutableStateOf<AudioTrack?>(null)
        private set

    var batchEditingTracks by mutableStateOf<List<AudioTrack>>(emptyList())
        private set

    var pickedTagCoverUri by mutableStateOf<String?>(null)
        private set

    val hasFullScreenOverlay: Boolean
        get() = activeOverlay != WalkmanOverlay.NONE

    val needsBackdropBlur: Boolean
        get() = activeOverlay == WalkmanOverlay.SETTINGS ||
            activeOverlay == WalkmanOverlay.SCOPE ||
            activeOverlay == WalkmanOverlay.LYRICS ||
            activeOverlay == WalkmanOverlay.STATS

    fun openOverlay(overlay: WalkmanOverlay) {
        activeOverlay = overlay
    }

    fun dismissOverlay() {
        activeOverlay = WalkmanOverlay.NONE
    }

    fun openDialog(dialog: WalkmanDialog) {
        activeDialog = dialog
    }

    fun dismissDialog() {
        activeDialog = WalkmanDialog.NONE
    }

    fun openTagEditor(track: AudioTrack) {
        pickedTagCoverUri = null
        batchEditingTracks = emptyList()
        editingTagsTrack = track
    }

    fun openBatchTagEditor(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        pickedTagCoverUri = null
        editingTagsTrack = null
        batchEditingTracks = tracks
    }

    fun setPickedCoverUri(uri: String?) {
        pickedTagCoverUri = uri
    }

    fun dismissTagEditor() {
        editingTagsTrack = null
        pickedTagCoverUri = null
    }

    fun dismissBatchTagEditor() {
        batchEditingTracks = emptyList()
        pickedTagCoverUri = null
    }

    companion object {
        val Saver: Saver<WalkmanOverlayState, List<String>> = Saver(
            save = { listOf(it.activeOverlay.name, it.activeDialog.name) },
            restore = { saved ->
                val ov = runCatching { WalkmanOverlay.valueOf(saved.getOrNull(0).orEmpty()) }
                    .getOrDefault(WalkmanOverlay.NONE)
                val dlg = runCatching { WalkmanDialog.valueOf(saved.getOrNull(1).orEmpty()) }
                    .getOrDefault(WalkmanDialog.NONE)
                WalkmanOverlayState(ov, dlg)
            }
        )
    }
}

@Composable
fun rememberWalkmanOverlayState(): WalkmanOverlayState {
    return rememberSaveable(saver = WalkmanOverlayState.Saver) {
        WalkmanOverlayState()
    }
}
