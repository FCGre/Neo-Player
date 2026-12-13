package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.AudioTrack
import com.example.model.TrackPlayStat
import com.example.model.UserPlaylist
import com.example.ui.components.AnimatedMiniEqBars
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberPanel
import com.example.ui.components.CyberPixelHeartButton
import com.example.ui.components.CyberTacticalButton
import com.example.ui.components.cyberCutShape
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

enum class VaultFilter(val label: String) {
    ALL("ALL"),
    FLAC("FLAC"),
    HIRES("HI-RES"),
    MP3_AAC("MP3/AAC"),
    FAVORITES("FAV")
}

enum class VaultSort(val label: String) {
    RECENT("RECENT"),
    TITLE("A-Z"),
    ARTIST("ARTIST"),
    HIRES("HIRES")
}

enum class VaultBrowseMode(val label: String) {
    TRACKS("TRACKS"),
    ALBUMS("ALBUMS"),
    ARTISTS("ARTISTS"),
    FOLDERS("FOLDERS"),
    PLAYLISTS("PLAYLISTS")
}

private data class VaultGroupItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<AudioTrack>,
    val artworkUri: String? = null,
    val coverResId: Int? = null,
    val isPlaylist: Boolean = false,
    val isSmart: Boolean = false
)

@Composable
fun VaultScreen(
    tracks: List<AudioTrack>,
    playlists: List<UserPlaylist>,
    playStats: Map<String, TrackPlayStat> = emptyMap(),
    currentTrackId: String?,
    isPlaying: Boolean,
    isScanning: Boolean,
    hasStoragePermission: Boolean,
    statusBanner: String?,
    onDismissStatusBanner: () -> Unit = {},
    onSelectTrack: (AudioTrack) -> Unit,
    onSelectTrackFromSubset: (List<AudioTrack>, AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRemoveImportedTrack: (AudioTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onAttachLrcForTrack: (AudioTrack) -> Unit,
    onEditTrackTags: (AudioTrack) -> Unit = {},
    onOpenStats: () -> Unit = {},
    onRequestStorageOrRescan: () -> Unit,
    onImportFilesClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var showVaultActionsMenu by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(VaultFilter.ALL) }
    var activeSort by remember { mutableStateOf(VaultSort.RECENT) }
    var browseMode by remember { mutableStateOf(VaultBrowseMode.TRACKS) }
    var selectedGroupKey by remember { mutableStateOf<String?>(null) }

    var actionMenuTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    BackHandler(enabled = selectedGroupKey != null) {
        selectedGroupKey = null
    }

    val filteredTracks = remember(tracks, searchQuery, activeFilter, activeSort) {
        val base = tracks.filter { track ->
            val fmt = track.formatLabel.uppercase()
            val matchesFilter = when (activeFilter) {
                VaultFilter.ALL -> true
                VaultFilter.FLAC -> fmt.contains("FLAC") || fmt.contains("WAV") || fmt.contains("ALAC")
                VaultFilter.HIRES -> track.isLossless && (track.bitDepth >= 24 || track.sampleRateHz > 48000 || fmt.contains("FLAC"))
                VaultFilter.MP3_AAC -> fmt.contains("MP3") || fmt.contains("AAC") || fmt.contains("M4A") || fmt.contains("OGG") || fmt.contains("OPUS")
                VaultFilter.FAVORITES -> track.isFavorite
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                track.title.contains(q, ignoreCase = true) ||
                track.artist.contains(q, ignoreCase = true) ||
                track.album.contains(q, ignoreCase = true) ||
                track.folderName.contains(q, ignoreCase = true) ||
                track.formatLabel.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        when (activeSort) {
            VaultSort.RECENT -> base
            VaultSort.TITLE -> base.sortedBy { it.title.lowercase() }
            VaultSort.ARTIST -> base.sortedBy { it.artist.lowercase() }
            VaultSort.HIRES -> base.sortedWith(
                compareByDescending<AudioTrack> { it.isLossless }
                    .thenByDescending { it.sampleRateHz }
                    .thenBy { it.title.lowercase() }
            )
        }
    }

    val groups = remember(filteredTracks, playlists, tracks, playStats, browseMode) {
        val trackMap = tracks.associateBy { it.id }
        when (browseMode) {
            VaultBrowseMode.ALBUMS -> filteredTracks.groupBy { it.album }.entries
                .sortedBy { it.key.lowercase() }
                .map { (album, list) ->
                    VaultGroupItem(
                        id = album,
                        title = album,
                        subtitle = "${list.firstOrNull()?.artist ?: "VARIOUS"} // ${list.size} TRK",
                        tracks = list,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = list.firstOrNull()?.coverResId
                    )
                }

            VaultBrowseMode.ARTISTS -> filteredTracks.groupBy { it.artist }.entries
                .sortedBy { it.key.lowercase() }
                .map { (artist, list) ->
                    val albumCount = list.map { it.album }.distinct().size
                    VaultGroupItem(
                        id = artist,
                        title = artist,
                        subtitle = "$albumCount ALBUM(S) // ${list.size} TRK",
                        tracks = list,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = list.firstOrNull()?.coverResId
                    )
                }

            VaultBrowseMode.FOLDERS -> filteredTracks.groupBy { it.folderName }.entries
                .sortedBy { it.key.lowercase() }
                .map { (folder, list) ->
                    val lossless = list.count { it.isLossless }
                    VaultGroupItem(
                        id = folder,
                        title = folder,
                        subtitle = "${list.size} FILES // $lossless LOSSLESS",
                        tracks = list,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = list.firstOrNull()?.coverResId
                    )
                }

            VaultBrowseMode.PLAYLISTS -> {
                val hiResList = tracks.filter { it.isLossless }
                val mostPlayedList = playStats.values
                    .filter { it.playCount > 0 }
                    .sortedWith(compareByDescending<TrackPlayStat> { it.playCount }.thenByDescending { it.totalListenedMs })
                    .mapNotNull { trackMap[it.trackId] }
                val recentlyPlayedList = playStats.values
                    .filter { it.lastPlayedEpochMs > 0L }
                    .sortedByDescending { it.lastPlayedEpochMs }
                    .mapNotNull { trackMap[it.trackId] }
                val forgottenGemsList = tracks.filter { t ->
                    val stat = playStats[t.id]
                    stat == null || stat.playCount == 0
                }
                val favList = tracks.filter { it.isFavorite }

                val smartGroups = listOf(
                    VaultGroupItem(
                        id = "smart_hires",
                        title = "HI-RES & LOSSLESS VAULT",
                        subtitle = "SMART // ${hiResList.size} LOSSLESS TRACKS",
                        tracks = hiResList,
                        artworkUri = hiResList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_most_played",
                        title = "MOST PLAYED ROTATION",
                        subtitle = "SMART // ${mostPlayedList.size} TOP TRACKS",
                        tracks = mostPlayedList,
                        artworkUri = mostPlayedList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_recent",
                        title = "RECENTLY PLAYED",
                        subtitle = "SMART // ${recentlyPlayedList.size} RECENT SESSIONS",
                        tracks = recentlyPlayedList,
                        artworkUri = recentlyPlayedList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_forgotten",
                        title = "FORGOTTEN GEMS",
                        subtitle = "SMART // ${forgottenGemsList.size} UNPLAYED TRACKS",
                        tracks = forgottenGemsList,
                        artworkUri = forgottenGemsList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_favorites",
                        title = "FAVORITE TAPES",
                        subtitle = "SMART // ${favList.size} STARRED TRACKS",
                        tracks = favList,
                        artworkUri = favList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    )
                )

                val userGroups = playlists.map { pl ->
                    val plTracks = pl.trackIds.mapNotNull { trackMap[it] }
                    VaultGroupItem(
                        id = pl.id,
                        title = pl.name,
                        subtitle = "${plTracks.size} TRACK(S) // CUSTOM PLAYLIST",
                        tracks = plTracks,
                        artworkUri = plTracks.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = plTracks.firstOrNull()?.coverResId,
                        isPlaylist = true
                    )
                }
                smartGroups + userGroups
            }

            VaultBrowseMode.TRACKS -> emptyList()
        }
    }

    val activeGroup = remember(groups, selectedGroupKey) {
        selectedGroupKey?.let { key -> groups.firstOrNull { it.id == key } }
    }

    val losslessCount = remember(tracks) { tracks.count { it.isLossless } }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val compactWidth = maxWidth < 420.dp
        val showBannerInVault = statusBanner != null &&
            !statusBanner.startsWith("PLAYBACK SPEED", ignoreCase = true) &&
            !statusBanner.startsWith("VISUAL MODE", ignoreCase = true) &&
            !statusBanner.startsWith("HARDWARE TIER", ignoreCase = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = if (compactWidth) 10.dp else 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Streamlined Single-Row Vault Header (Title + Inline Count + 3 Unified Tactical Icons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vault_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (compactWidth) 18.5.sp else 21.sp
                        ),
                        color = CyberYellow,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tracks.isNotEmpty()) {
                            if (losslessCount > 0) {
                                "${tracks.size} TRACKS  ·  $losslessCount LOSSLESS"
                            } else {
                                "${tracks.size} LOCAL TRACKS"
                            }
                        } else {
                            stringResource(R.string.vault_subtitle)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val searchActive = searchExpanded || searchQuery.isNotEmpty()
                    val headerBtnShape = CutCornerShape(6.dp)

                    IconButton(
                        onClick = {
                            if (searchExpanded) {
                                searchQuery = ""
                                searchExpanded = false
                            } else {
                                searchExpanded = true
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_toggle_search_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(headerBtnShape)
                                .background(if (searchActive) CyberYellow else PanelElevated)
                                .border(
                                    1.dp,
                                    if (searchActive) BoneWhite else SteelBorder,
                                    headerBtnShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_vault_search),
                                tint = if (searchActive) VoidBlack else BoneWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showVaultActionsMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("vault_actions_menu_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(headerBtnShape)
                                    .background(PanelElevated)
                                    .border(1.dp, CyberYellow.copy(alpha = 0.65f), headerBtnShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.cd_vault_actions),
                                    tint = CyberYellow,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showVaultActionsMenu,
                            onDismissRequest = { showVaultActionsMenu = false },
                            containerColor = ChassisDark
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (hasStoragePermission) "RESCAN STORAGE" else "GRANT STORAGE ACCESS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CyberYellow
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = CyberYellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onRequestStorageOrRescan()
                                },
                                modifier = Modifier.testTag("vault_rescan_storage_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "IMPORT AUDIO / FLAC",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonCyan
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.AudioFile,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onImportFilesClick()
                                },
                                modifier = Modifier.testTag("vault_import_files_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "SCAN FOLDER",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BoneWhite
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.FolderOpen,
                                        contentDescription = null,
                                        tint = BoneWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showVaultActionsMenu = false
                                    onScanFolderClick()
                                },
                                modifier = Modifier.testTag("vault_scan_folder_button")
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenStats,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_open_stats_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(headerBtnShape)
                                .background(PanelElevated)
                                .border(1.dp, NeonCyan.copy(alpha = 0.6f), headerBtnShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = "Listening Stats",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Compact permission callout shown ONLY when storage access has not yet been granted
            if (!hasStoragePermission) {
                CyberTacticalButton(
                    onClick = onRequestStorageOrRescan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    containerColor = CyberYellow,
                    borderColor = BoneWhite.copy(alpha = 0.7f),
                    cutSize = 7.dp,
                    testTag = "vault_grant_storage_banner_button"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = VoidBlack,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "GRANT AUDIO ACCESS TO SCAN DEVICE",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = VoidBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isScanning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = CyberYellow,
                    trackColor = SteelBorder
                )
            }

            // Collapsible Search Bar (zero vertical clutter until tapped)
            AnimatedVisibility(visible = searchExpanded && activeGroup == null) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_search_input"),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.vault_search_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = NeonCyan
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = MutedSteel
                                )
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = BoneWhite),
                    shape = cyberCutShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberYellow,
                        unfocusedBorderColor = SteelBorder,
                        focusedContainerColor = ChassisDark,
                        unfocusedContainerColor = ChassisDark,
                        cursorColor = CyberYellow
                    )
                )
            }

            // Dismissible library status strip (hides unrelated Deck/Speed/Theme notices)
            AnimatedVisibility(visible = showBannerInVault) {
                statusBanner?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp))
                            .background(PanelElevated.copy(alpha = 0.72f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.35f), CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp))
                            .padding(start = 8.dp, end = 2.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = ">> $msg",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissStatusBanner,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss notice",
                                tint = MutedSteel,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // Browse Mode Strip: TRACKS | ALBUMS | ARTISTS | FOLDERS | PLAYLISTS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VaultBrowseMode.entries.forEach { mode ->
                    val selected = browseMode == mode
                    VaultFilterChip(
                        label = mode.label,
                        selected = selected,
                        onClick = {
                            browseMode = mode
                            selectedGroupKey = null
                        },
                        tag = "browse_${mode.name.lowercase()}"
                    )
                }
            }

            if (browseMode == VaultBrowseMode.TRACKS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VaultFilter.entries.forEach { filter ->
                        VaultSecondaryFilterChip(
                            label = filter.label,
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            tag = "filter_${filter.name.lowercase()}"
                        )
                    }
                    VaultSecondaryFilterChip(
                        label = "SORT: ${activeSort.label}",
                        selected = activeSort != VaultSort.RECENT,
                        onClick = {
                            val all = VaultSort.entries
                            activeSort = all[(activeSort.ordinal + 1) % all.size]
                        },
                        tag = "vault_sort_cycle"
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = SteelBorder.copy(alpha = 0.45f)
                )

                if (filteredTracks.isEmpty()) {
                    VaultEmptyState(hasStoragePermission = hasStoragePermission)
                } else {
                    val trackListState = rememberLazyListState()
                    val scrolling = trackListState.isScrollInProgress
                    LazyColumn(
                        state = trackListState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredTracks, key = { it.id }) { track ->
                            val isCurrent = track.id == currentTrackId
                            VaultTrackCard(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying && !scrolling,
                                compactWidth = compactWidth,
                                onClick = { onSelectTrack(track) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onOpenActions = { actionMenuTrack = track },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            } else if (activeGroup != null) {
                // Drill-Down View for Album / Artist / Folder / Playlist
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { selectedGroupKey = null },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelElevated)
                            .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                            .testTag("vault_group_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to list",
                            tint = CyberYellow
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        CyberMarqueeText(
                            text = activeGroup.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberYellow
                        )
                        Text(
                            text = activeGroup.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel,
                            maxLines = 1
                        )
                    }
                    if (activeGroup.tracks.isNotEmpty()) {
                        CyberTacticalButton(
                            onClick = {
                                onSelectTrackFromSubset(activeGroup.tracks, activeGroup.tracks.first())
                            },
                            modifier = Modifier.height(38.dp),
                            containerColor = CyberYellow,
                            borderColor = BoneWhite,
                            cutSize = 6.dp,
                            testTag = "vault_group_play_all"
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play All",
                                    tint = VoidBlack,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "PLAY",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VoidBlack
                                )
                            }
                        }
                    }
                }

                if (activeGroup.tracks.isEmpty()) {
                    CyberPanel(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = SteelBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "EMPTY PLAYLIST",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberYellow
                            )
                            Text(
                                text = "Tap the menu icon (⋮) on any track to add it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeGroup.tracks, key = { "${activeGroup.id}_${it.id}" }) { track ->
                            val isCurrent = track.id == currentTrackId
                            VaultTrackCard(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                compactWidth = compactWidth,
                                onClick = { onSelectTrackFromSubset(activeGroup.tracks, track) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onOpenActions = { actionMenuTrack = track },
                                onRemoveFromPlaylist = if (activeGroup.isPlaylist) {
                                    { onRemoveTrackFromPlaylist(activeGroup.id, track.id) }
                                } else null,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            } else {
                // Grouped List View (Albums / Artists / Folders / Playlists)
                if (browseMode == VaultBrowseMode.PLAYLISTS) {
                    CyberTacticalButton(
                        onClick = { showCreatePlaylistDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        containerColor = PanelElevated,
                        borderColor = CyberYellow,
                        cutSize = 8.dp,
                        testTag = "vault_create_playlist_button"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = CyberYellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "NEW CUSTOM PLAYLIST",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyberYellow
                            )
                        }
                    }
                }

                if (groups.isEmpty()) {
                    VaultEmptyState(
                        hasStoragePermission = hasStoragePermission,
                        overrideTitle = if (browseMode == VaultBrowseMode.PLAYLISTS) "NO PLAYLISTS YET" else null,
                        overrideHint = if (browseMode == VaultBrowseMode.PLAYLISTS) {
                            "Create a custom playlist above, then add any tracks using the ⋮ menu."
                        } else null
                    )
                } else {
                    val groupIcon: ImageVector = when (browseMode) {
                        VaultBrowseMode.ALBUMS -> Icons.Filled.Album
                        VaultBrowseMode.ARTISTS -> Icons.Filled.Person
                        VaultBrowseMode.FOLDERS -> Icons.Filled.Folder
                        VaultBrowseMode.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
                        else -> Icons.Filled.LibraryMusic
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(groups, key = { it.id }) { group ->
                            CyberPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedGroupKey = group.id }
                                    .testTag("vault_group_${group.id}"),
                                borderColor = if (group.isSmart) NeonCyan.copy(alpha = 0.65f) else SteelBorder,
                                cutSize = 8.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(cyberCutShape(6.dp))
                                            .background(PanelElevated)
                                            .border(
                                                1.dp,
                                                if (group.isSmart) NeonCyan.copy(alpha = 0.75f) else CyberYellow.copy(alpha = 0.55f),
                                                cyberCutShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!group.isSmart) {
                                            if (group.artworkUri != null) {
                                                val ctx = LocalContext.current
                                                val req = remember(group.artworkUri) {
                                                    ImageRequest.Builder(ctx)
                                                        .data(group.artworkUri)
                                                        .size(160)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = req,
                                                    contentDescription = null,
                                                    error = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                                    placeholder = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = NeonCyan,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        CyberMarqueeText(
                                            text = group.title.uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BoneWhite
                                        )
                                        Text(
                                            text = group.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                            maxLines = 1
                                        )
                                    }

                                    if (group.tracks.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSelectTrackFromSubset(group.tracks, group.tracks.first()) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Play Group",
                                                tint = CyberYellow
                                            )
                                        }
                                    }

                                    if (group.isPlaylist) {
                                        IconButton(
                                            onClick = { onDeletePlaylist(group.id) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete Playlist",
                                                tint = KatanaCrimson
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create New Playlist Dialog
    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = ChassisDark,
            titleContentColor = CyberYellow,
            textContentColor = BoneWhite,
            title = {
                Text(text = "NEW PLAYLIST", style = MaterialTheme.typography.headlineMedium)
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("e.g. NIGHT RUN FLAC", color = MutedSteel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberYellow,
                        unfocusedBorderColor = SteelBorder,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_playlist_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showCreatePlaylistDialog = false
                        }
                    }
                ) {
                    Text("CREATE", color = CyberYellow, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("CANCEL", color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    // Track Tactical Action Menu Dialog
    actionMenuTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { actionMenuTrack = null },
            containerColor = ChassisDark,
            titleContentColor = CyberYellow,
            textContentColor = BoneWhite,
            title = {
                Text(
                    text = track.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrackActionRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                        label = "PLAY NEXT",
                        accent = CyberYellow
                    ) {
                        onPlayNext(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = "ADD TO QUEUE",
                        accent = NeonCyan
                    ) {
                        onAddToQueue(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        label = "ADD TO PLAYLIST",
                        accent = BoneWhite
                    ) {
                        playlistPickerTrack = track
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = Icons.Filled.Lyrics,
                        label = "ATTACH .LRC LYRICS",
                        accent = NeonCyan
                    ) {
                        onAttachLrcForTrack(track)
                        actionMenuTrack = null
                    }
                    TrackActionRow(
                        icon = Icons.Filled.Edit,
                        label = "EDIT TAGS & COVER",
                        accent = CyberYellow
                    ) {
                        onEditTrackTags(track)
                        actionMenuTrack = null
                    }
                    if (track.id.startsWith("local_")) {
                        TrackActionRow(
                            icon = Icons.Filled.DeleteOutline,
                            label = "REMOVE IMPORT",
                            accent = KatanaCrimson
                        ) {
                            onRemoveImportedTrack(track)
                            actionMenuTrack = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionMenuTrack = null }) {
                    Text("CLOSE", color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    // Pick Playlist Dialog
    playlistPickerTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { playlistPickerTrack = null },
            containerColor = ChassisDark,
            titleContentColor = CyberYellow,
            textContentColor = BoneWhite,
            title = { Text("ADD TO PLAYLIST", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isEmpty()) {
                        Text(
                            text = "No playlists yet. Create one first!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    } else {
                        playlists.forEach { pl ->
                            TrackActionRow(
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                label = "${pl.name.uppercase()} (${pl.trackIds.size})",
                                accent = CyberYellow
                            ) {
                                onAddTrackToPlaylist(pl.id, track.id)
                                playlistPickerTrack = null
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TrackActionRow(
                        icon = Icons.Filled.Add,
                        label = "CREATE NEW PLAYLIST",
                        accent = NeonCyan
                    ) {
                        playlistPickerTrack = null
                        showCreatePlaylistDialog = true
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { playlistPickerTrack = null }) {
                    Text("CANCEL", color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun TrackActionRow(
    icon: ImageVector,
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(4.dp))
            .background(PanelElevated)
            .border(1.dp, SteelBorder, CutCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accent
        )
    }
}

@Composable
private fun VaultEmptyState(
    hasStoragePermission: Boolean,
    overrideTitle: String? = null,
    overrideHint: String? = null
) {
    CyberPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        borderColor = SteelBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LibraryMusic,
                contentDescription = null,
                tint = CyberYellow,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = overrideTitle ?: if (hasStoragePermission) {
                    stringResource(R.string.vault_empty_title)
                } else {
                    "AUDIO PERMISSION REQUIRED"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = BoneWhite
            )
            Text(
                text = overrideHint ?: if (hasStoragePermission) {
                    stringResource(R.string.vault_empty_hint)
                } else {
                    "Tap GRANT STORAGE above to auto-load all music files from internal storage."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel
            )
        }
    }
}

@Composable
private fun VaultFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) CyberYellow else PanelSlate)
            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) VoidBlack else BoneWhite
        )
    }
}

@Composable
private fun VaultSecondaryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(if (selected) NeonCyan.copy(alpha = 0.2f) else ChassisDark)
            .border(
                1.dp,
                if (selected) NeonCyan else SteelBorder.copy(alpha = 0.7f),
                shape
            )
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (selected) NeonCyan else MutedSteel,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun VaultTrackCard(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    compactWidth: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenActions: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val coverSize = if (compactWidth) 44.dp else 50.dp
    val actionBtnSize = if (compactWidth) 36.dp else 40.dp

    CyberPanel(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("track_card_${track.id}"),
        borderColor = if (isCurrent) CyberYellow else SteelBorder,
        glowAccent = if (isCurrent) CyberYellow else null,
        pulseBorder = isCurrent && isPlaying,
        cutSize = 9.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 7.dp else 9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .clip(cyberCutShape(7.dp))
                    .border(
                        1.dp,
                        if (isCurrent) CyberYellow else SteelBorder,
                        cyberCutShape(7.dp)
                    )
            ) {
                if (track.artworkUri != null) {
                    val ctx = LocalContext.current
                    val req = remember(track.artworkUri) {
                        ImageRequest.Builder(ctx)
                            .data(track.artworkUri)
                            .size(160)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = stringResource(R.string.cd_album_art),
                        error = painterResource(id = R.drawable.img_walkman_cover_thumb),
                        placeholder = painterResource(id = R.drawable.img_walkman_cover_thumb),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_walkman_cover_thumb),
                        contentDescription = stringResource(R.string.cd_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VoidBlack.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedMiniEqBars(isPlaying = isPlaying, accentColor = CyberYellow)
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CyberMarqueeText(
                    text = track.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) CyberYellow else BoneWhite
                )
                CyberMarqueeText(
                    text = track.artist,
                    style = MaterialTheme.typography.titleSmall,
                    color = MutedSteel
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyberBadge(
                        label = if (track.isCueChapter) "${track.formatLabel} CUE" else track.formatLabel,
                        accentColor = if (track.isLossless) NeonCyan else CyberYellow
                    )
                    Text(
                        text = buildString {
                            if (track.bitDepth > 0) append("${track.bitDepth}B/")
                            append("${track.sampleRateHz / 1000}K")
                            append(" • ${formatDurationShort(track.durationMs)}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSteel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                CyberPixelHeartButton(
                    isFavorite = track.isFavorite,
                    onClick = onToggleFavorite,
                    heartSize = 18.dp,
                    touchSize = actionBtnSize
                )
                if (onRemoveFromPlaylist != null) {
                    IconButton(
                        onClick = onRemoveFromPlaylist,
                        modifier = Modifier.size(actionBtnSize)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove from Playlist",
                            tint = KatanaCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onOpenActions,
                        modifier = Modifier
                            .size(actionBtnSize)
                            .testTag("track_more_${track.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Track Options",
                            tint = BoneWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
