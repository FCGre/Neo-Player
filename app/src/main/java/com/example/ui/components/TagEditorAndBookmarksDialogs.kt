package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AudioTrack
import com.example.model.TrackBookmark
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

/**
 * Interactive A-B Loop & Timestamped Bookmarks Console Dialog.
 */
@Composable
fun AbLoopAndBookmarksDialog(
    track: AudioTrack?,
    currentPositionMs: Long,
    loopPointAMs: Long?,
    loopPointBMs: Long?,
    bookmarks: List<TrackBookmark>,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClearLoop: () -> Unit,
    onAddBookmark: (String?) -> Unit,
    onJumpToMs: (Long) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    var labelInput by remember { mutableStateOf("") }
    val trackBookmarks = remember(bookmarks, track?.id) {
        if (track == null) emptyList() else bookmarks.filter { it.trackId == track.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChassisDark,
        titleContentColor = CyberYellow,
        textContentColor = BoneWhite,
        title = {
            Column {
                Text("A-B LOOP & BOOKMARKS", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = track?.title?.uppercase() ?: "NO TRACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // A-B Loop Control Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val aLabel = loopPointAMs?.let { "A ${formatTimecode(it)}" } ?: "SET A"
                    val bLabel = loopPointBMs?.let { "B ${formatTimecode(it)}" } ?: "SET B"
                    LoopActionChip(
                        label = aLabel,
                        active = loopPointAMs != null,
                        activeColor = NeonCyan,
                        onClick = {
                            haptics.click()
                            onSetA()
                        },
                        modifier = Modifier.weight(1f).testTag("ab_set_a")
                    )
                    LoopActionChip(
                        label = bLabel,
                        active = loopPointBMs != null,
                        activeColor = SignalGreen,
                        onClick = {
                            haptics.click()
                            onSetB()
                        },
                        modifier = Modifier.weight(1f).testTag("ab_set_b")
                    )
                    LoopActionChip(
                        label = "CLR",
                        active = false,
                        activeColor = KatanaCrimson,
                        onClick = {
                            haptics.click()
                            onClearLoop()
                        },
                        modifier = Modifier.weight(0.65f).testTag("ab_clear")
                    )
                }

                // Add Bookmark Input + Trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "BOOKMARK @ ${formatTimecode(currentPositionMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberYellow,
                            unfocusedBorderColor = SteelBorder,
                            focusedTextColor = BoneWhite,
                            unfocusedTextColor = BoneWhite
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            haptics.heavyToggle()
                            onAddBookmark(labelInput.ifBlank { null })
                            labelInput = ""
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(CyberYellow)
                            .testTag("add_bookmark_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = "Save Bookmark",
                            tint = VoidBlack
                        )
                    }
                }

                // Saved Bookmarks List
                if (trackBookmarks.isEmpty()) {
                    Text(
                        text = "NO BOOKMARKS ON THIS TRACK YET.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(trackBookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(PanelSlate)
                                    .border(1.dp, SteelBorder, CutCornerShape(4.dp))
                                    .clickable {
                                        haptics.click()
                                        onJumpToMs(bm.positionMs)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatTimecode(bm.positionMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PhosphorAmber
                                )
                                Text(
                                    text = bm.label.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        haptics.click()
                                        onDeleteBookmark(bm.id)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete Bookmark",
                                        tint = KatanaCrimson,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = CyberYellow, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun LoopActionChip(
    label: String,
    active: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(4.dp)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (active) activeColor else PanelElevated)
            .border(1.dp, if (active) BoneWhite else SteelBorder, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (active) VoidBlack else BoneWhite,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Tag & Cover Art Editor Dialog using zero-permission Android Photo Picker callback.
 * Allows editing title, artist, album, picking a persistent custom cover image, or
 * clearing cover art back to Walkman's bespoke cassette deck cover.
 */
@Composable
fun TagAndCoverEditorDialog(
    track: AudioTrack,
    pickedCoverUri: String?,
    onPickCoverArt: () -> Unit,
    onSave: (title: String, artist: String, album: String, artworkUri: String?, clearCover: Boolean) -> Unit,
    onResetOriginal: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var clearCoverRequested by remember(track.id) { mutableStateOf(false) }

    // If user picks a brand new photo after tapping "Use Default", show the newly picked photo
    val effectiveArtwork = when {
        pickedCoverUri != null && !clearCoverRequested -> pickedCoverUri
        clearCoverRequested -> null
        else -> track.artworkUri
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyberYellow,
        unfocusedBorderColor = SteelBorder,
        focusedTextColor = BoneWhite,
        unfocusedTextColor = BoneWhite,
        focusedLabelColor = CyberYellow,
        unfocusedLabelColor = MutedSteel
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChassisDark,
        titleContentColor = CyberYellow,
        textContentColor = BoneWhite,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("TRACK INFO & COVER", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = track.techSpecSummary,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelSlate)
                            .border(1.2.dp, CyberYellow, CutCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val fallbackCover = painterResource(R.drawable.img_walkman_cover_thumb)
                        if (effectiveArtwork != null) {
                            AsyncImage(
                                model = effectiveArtwork,
                                contentDescription = "Track Cover",
                                contentScale = ContentScale.Crop,
                                placeholder = fallbackCover,
                                error = fallbackCover,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Image(
                                painter = fallbackCover,
                                contentDescription = "Walkman Default Cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CyberTacticalButton(
                            onClick = {
                                clearCoverRequested = false
                                onPickCoverArt()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            borderColor = NeonCyan,
                            testTag = "tag_pick_cover_button"
                        ) {
                            Text(
                                text = "PICK COVER ART",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                        CyberTacticalButton(
                            onClick = { clearCoverRequested = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                            containerColor = if (clearCoverRequested) KatanaCrimson.copy(alpha = 0.22f) else PanelElevated,
                            borderColor = if (clearCoverRequested) KatanaCrimson else SteelBorder,
                            testTag = "tag_clear_cover_button"
                        ) {
                            Text(
                                text = if (clearCoverRequested) "DEFAULT COVER ACTIVE" else "USE WALKMAN COVER",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (clearCoverRequested) KatanaCrimson else MutedSteel
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("TRACK TITLE") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_title_input")
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("ARTIST") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("ALBUM") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tag_album_input")
                )
                Text(
                    text = "APPLIES INSTANTLY TO DECK, VAULT, WIDGET & MEDIA NOTIFICATION",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = MutedSteel
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        title,
                        artist,
                        album,
                        if (clearCoverRequested) null else pickedCoverUri,
                        clearCoverRequested
                    )
                },
                modifier = Modifier.testTag("tag_save_button")
            ) {
                Text("SAVE", color = CyberYellow, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onResetOriginal,
                    modifier = Modifier.testTag("tag_reset_button")
                ) {
                    Text("RESET", color = KatanaCrimson, style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = onDismiss) {
                    Text("CANCEL", color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    )
}
