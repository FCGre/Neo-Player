package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LrcLyricsParser
import com.example.model.AudioTrack
import com.example.model.LyricLine
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Replaced-style CRT Terminal Synced Lyrics Viewer.
 * Highlights active .LRC line, auto-scrolls smoothly, supports tap-to-seek,
 * online LRCLIB auto-fetch, per-track ±timing sync offset, and manual .LRC import.
 */
@Composable
fun LyricsTerminalSheet(
    track: AudioTrack?,
    lyrics: List<LyricLine>,
    positionMsFlow: StateFlow<Long>,
    lyricsOffsetMs: Long = 0L,
    isFetchingOnline: Boolean = false,
    onSeekTo: (Long) -> Unit,
    onFetchOnlineClick: () -> Unit = {},
    onAdjustOffset: (Long) -> Unit = {},
    onResetOffset: () -> Unit = {},
    onImportLrcClick: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val adjustedPosMs = (positionMs + lyricsOffsetMs).coerceAtLeast(0L)
    val activeIdx = LrcLyricsParser.findActiveLineIndex(lyrics, adjustedPosMs)
    val hasSyncedTimestamps = lyrics.any { it.timeMs >= 0L }

    LaunchedEffect(activeIdx, lyrics.size) {
        if (activeIdx >= 0 && activeIdx < lyrics.size) {
            val target = (activeIdx - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Terminal Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CRT LYRICS // LRC SYNC",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = CyberYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CyberMarqueeText(
                        text = track?.title?.uppercase() ?: "NO ACTIVE SIGNAL",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = BoneWhite
                    )
                    Text(
                        text = track?.artist?.uppercase() ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Online LRCLIB Synced Fetch Button
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(if (isFetchingOnline) CyberYellow.copy(alpha = 0.22f) else PanelSlate)
                            .border(1.dp, CyberYellow.copy(alpha = 0.78f), CutCornerShape(4.dp))
                            .clickable(enabled = !isFetchingOnline && track != null, onClick = onFetchOnlineClick)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("fetch_online_lyrics_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFetchingOnline) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    color = CyberYellow,
                                    strokeWidth = 1.6.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CloudDownload,
                                    contentDescription = "Fetch Online Lyrics",
                                    tint = CyberYellow,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (isFetchingOnline) "SYNC..." else "ONLINE",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = CyberYellow
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(PanelSlate)
                            .border(1.dp, NeonCyan.copy(alpha = 0.7f), CutCornerShape(4.dp))
                            .clickable(onClick = onImportLrcClick)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("import_lrc_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileOpen,
                                contentDescription = "Import LRC",
                                tint = NeonCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = ".LRC",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = NeonCyan
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CutCornerShape(4.dp))
                            .background(PanelSlate)
                            .border(1.dp, SteelBorder, CutCornerShape(4.dp))
                            .testTag("close_lyrics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Lyrics",
                            tint = BoneWhite
                        )
                    }
                }
            }

            // Precision Timing Offset Calibration Strip (visible when synced lyrics are loaded)
            if (hasSyncedTimestamps) {
                val offsetSec = lyricsOffsetMs / 1000.0
                val offsetLabel = String.format(Locale.US, "%+.1fs", offsetSec)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(5.dp))
                        .background(PanelSlate.copy(alpha = 0.88f))
                        .border(1.dp, SteelBorder, CutCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "SYNC",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MutedSteel
                    )
                    LyricsOffsetChip("-0.5s", { onAdjustOffset(-500L) }, "lyrics_offset_m500")
                    LyricsOffsetChip("-0.2s", { onAdjustOffset(-200L) }, "lyrics_offset_m200")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CutCornerShape(4.dp))
                            .background(if (lyricsOffsetMs != 0L) SignalGreen.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.4f))
                            .border(1.dp, if (lyricsOffsetMs != 0L) SignalGreen else SteelBorder, CutCornerShape(4.dp))
                            .clickable(onClick = onResetOffset)
                            .padding(vertical = 4.dp)
                            .testTag("lyrics_offset_reset"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = offsetLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (lyricsOffsetMs != 0L) SignalGreen else BoneWhite
                        )
                    }
                    LyricsOffsetChip("+0.2s", { onAdjustOffset(200L) }, "lyrics_offset_p200")
                    LyricsOffsetChip("+0.5s", { onAdjustOffset(500L) }, "lyrics_offset_p500")
                }
            }

            // Terminal Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
                    .background(ChassisDark)
                    .border(1.dp, SteelBorder, CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
            ) {
                if (lyrics.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isFetchingOnline) ">_ FETCHING SYNCED LYRICS..." else ">_ NO SYNCED LYRICS DETECTED",
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberYellow
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "FETCH SYNCED .LRC LYRICS AUTOMATICALLY FROM LRCLIB OR IMPORT A LOCAL .LRC FILE.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSteel
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CyberTacticalButton(
                                onClick = onFetchOnlineClick,
                                modifier = Modifier
                                    .height(46.dp)
                                    .testTag("empty_fetch_online_lyrics_button"),
                                containerColor = CyberYellow,
                                borderColor = BoneWhite,
                                cutSize = 8.dp
                            ) {
                                Text(
                                    text = if (isFetchingOnline) "FETCHING..." else "FETCH ONLINE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VoidBlack,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                            CyberTacticalButton(
                                onClick = onImportLrcClick,
                                modifier = Modifier
                                    .height(46.dp)
                                    .testTag("empty_import_lrc_button"),
                                containerColor = PanelElevated,
                                borderColor = NeonCyan,
                                cutSize = 8.dp
                            ) {
                                Text(
                                    text = "IMPORT .LRC",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(lyrics) { idx, line ->
                            val isActive = idx == activeIdx
                            val isSynced = line.timeMs >= 0L
                            val textColor by animateColorAsState(
                                targetValue = when {
                                    isActive -> CyberYellow
                                    idx < activeIdx -> MutedSteel.copy(alpha = 0.6f)
                                    else -> BoneWhite.copy(alpha = 0.72f)
                                },
                                animationSpec = tween(220),
                                label = "lyricCol"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(
                                        if (isActive) CyberYellow.copy(alpha = 0.12f) else VoidBlack.copy(alpha = 0.25f)
                                    )
                                    .border(
                                        width = if (isActive) 1.dp else 0.5.dp,
                                        color = if (isActive) CyberYellow.copy(alpha = 0.7f) else SteelBorder.copy(alpha = 0.35f),
                                        shape = CutCornerShape(4.dp)
                                    )
                                    .clickable(enabled = isSynced) {
                                        if (isSynced) onSeekTo((line.timeMs - lyricsOffsetMs).coerceAtLeast(0L))
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (isSynced) {
                                    Text(
                                        text = formatLyricTimestamp(line.timeMs),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (isActive) NeonCyan else DimSteel
                                    )
                                }
                                Text(
                                    text = if (isActive) ">_ ${line.text}" else line.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = if (isActive) 15.sp else 13.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        lineHeight = 20.sp
                                    ),
                                    color = textColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                CrtScanlineOverlay(chronosActive = false, bassEnergy = 0.15f)
            }
        }
    }
}

@Composable
private fun LyricsOffsetChip(
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .clip(CutCornerShape(4.dp))
            .background(PanelElevated)
            .border(1.dp, SteelBorder, CutCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = NeonCyan
        )
    }
}

private fun formatLyricTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "[%02d:%02d]", mins, secs)
}
