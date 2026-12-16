package com.example.videoeditor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.model.ChatConversation
import com.example.model.MusicTrack
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.viewmodel.VideoEditorUiState
import com.example.viewmodel.VideoEditorViewModel

@UnstableApi
@Composable
fun VideoEditorScreen(
    editorViewModel: VideoEditorViewModel,
    availableTracks: List<MusicTrack>,
    conversations: List<ChatConversation>,
    onBack: () -> Unit,
    onShareToFeedReel: (caption: String, tagsRaw: String, mp4Path: String, trackId: String, templateName: String?, filterStyle: String) -> Unit,
    onShareToStory: (caption: String, mp4Path: String) -> Unit,
    onShareToConversation: (conversationId: String, caption: String, mp4Path: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by editorViewModel.uiState.collectAsStateWithLifecycle()
    var showRenameDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (state.showExportSheet) {
            editorViewModel.dismissExportSheet()
        } else {
            editorViewModel.pausePlayback()
            onBack()
        }
    }

    val multiMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            editorViewModel.importMediaUris(uris)
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            editorViewModel.attachCustomAudioUri(uri)
        }
    }

    val launchMediaPicker: () -> Unit = {
        multiMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val isWide = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top CapCut-style Workspace Bar
            EditorTopHeaderBar(
                projectTitle = state.project.title,
                aspectRatio = state.project.aspectRatio,
                onBack = {
                    editorViewModel.pausePlayback()
                    onBack()
                },
                onRenameClick = { showRenameDialog = true },
                onCycleAspectRatio = {
                    val ratios = VideoAspectRatio.entries
                    val next = ratios[(ratios.indexOf(state.project.aspectRatio) + 1) % ratios.size]
                    editorViewModel.setProjectAspectRatio(next)
                },
                onSaveClick = { editorViewModel.saveCurrentProject() },
                onExportClick = { editorViewModel.openExportSheet() },
            )

            // Status Banner
            state.statusBanner?.let { banner ->
                Surface(
                    color = CharcoalElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editorViewModel.clearBanner() },
                ) {
                    Text(
                        text = banner,
                        fontSize = 12.sp,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            if (isWide) {
                // Desktop / Tablet Split Layout: Preview Left, Tool Inspector Right, Full Timeline Dock Bottom
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                    ) {
                        VideoPreviewStage(
                            project = state.project,
                            playheadMs = state.playheadMs,
                            isPlaying = state.isPlaying,
                            selectedOverlayId = state.selectedOverlayId,
                            onSelectOverlay = { editorViewModel.selectOverlay(it) },
                            onMoveOverlay = { id, nx, ny ->
                                editorViewModel.updateOverlay(id) { it.copy(normalizedX = nx, normalizedY = ny) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        EditorTransportBar(
                            playheadMs = state.playheadMs,
                            totalDurationMs = state.totalDurationMs,
                            isPlaying = state.isPlaying,
                            onTogglePlayPause = { editorViewModel.togglePlayPause() },
                            onSplitClick = { editorViewModel.splitAtPlayhead() },
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .border(1.dp, GraphiticBorder),
                    ) {
                        EditorBottomToolbar(
                            activeTab = state.activeTab,
                            onSelectTab = { editorViewModel.setActiveTab(it) },
                        )
                        VideoEditorActiveToolPanel(
                            state = state,
                            editorViewModel = editorViewModel,
                            availableTracks = availableTracks,
                            onPickMedia = launchMediaPicker,
                            onPickAudioFile = { audioFilePicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                VideoTimelineView(
                    project = state.project,
                    playheadMs = state.playheadMs,
                    selectedClipId = state.selectedClip?.id,
                    selectedOverlayId = state.selectedOverlayId,
                    onSeekMs = { editorViewModel.seekToMs(it) },
                    onSelectClip = {
                        editorViewModel.selectClip(it)
                        editorViewModel.setActiveTab(EditorToolTab.CLIPS)
                    },
                    onSelectTransitionClip = {
                        editorViewModel.selectClip(it)
                        editorViewModel.setActiveTab(EditorToolTab.TRANSITIONS)
                    },
                    onSelectOverlay = {
                        editorViewModel.selectOverlay(it)
                        editorViewModel.setActiveTab(EditorToolTab.TEXT)
                    },
                    onOpenImport = launchMediaPicker,
                    onOpenAudioTab = { editorViewModel.setActiveTab(EditorToolTab.AUDIO) },
                )
            } else {
                // Mobile Vertical CapCut Studio Layout
                VideoPreviewStage(
                    project = state.project,
                    playheadMs = state.playheadMs,
                    isPlaying = state.isPlaying,
                    selectedOverlayId = state.selectedOverlayId,
                    onSelectOverlay = { editorViewModel.selectOverlay(it) },
                    onMoveOverlay = { id, nx, ny ->
                        editorViewModel.updateOverlay(id) { it.copy(normalizedX = nx, normalizedY = ny) }
                    },
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxWidth(),
                )

                EditorTransportBar(
                    playheadMs = state.playheadMs,
                    totalDurationMs = state.totalDurationMs,
                    isPlaying = state.isPlaying,
                    onTogglePlayPause = { editorViewModel.togglePlayPause() },
                    onSplitClick = { editorViewModel.splitAtPlayhead() },
                )

                VideoTimelineView(
                    project = state.project,
                    playheadMs = state.playheadMs,
                    selectedClipId = state.selectedClip?.id,
                    selectedOverlayId = state.selectedOverlayId,
                    onSeekMs = { editorViewModel.seekToMs(it) },
                    onSelectClip = {
                        editorViewModel.selectClip(it)
                        editorViewModel.setActiveTab(EditorToolTab.CLIPS)
                    },
                    onSelectTransitionClip = {
                        editorViewModel.selectClip(it)
                        editorViewModel.setActiveTab(EditorToolTab.TRANSITIONS)
                    },
                    onSelectOverlay = {
                        editorViewModel.selectOverlay(it)
                        editorViewModel.setActiveTab(EditorToolTab.TEXT)
                    },
                    onOpenImport = launchMediaPicker,
                    onOpenAudioTab = { editorViewModel.setActiveTab(EditorToolTab.AUDIO) },
                )

                VideoEditorActiveToolPanel(
                    state = state,
                    editorViewModel = editorViewModel,
                    availableTracks = availableTracks,
                    onPickMedia = launchMediaPicker,
                    onPickAudioFile = { audioFilePicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxWidth(),
                )

                EditorBottomToolbar(
                    activeTab = state.activeTab,
                    onSelectTab = { editorViewModel.setActiveTab(it) },
                )
            }
        }
    }

    if (showRenameDialog) {
        var titleDraft by remember(state.project.title) { mutableStateOf(state.project.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    label = { Text("Project Title") },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (titleDraft.isNotBlank()) editorViewModel.setProjectTitle(titleDraft.trim())
                        showRenameDialog = false
                    }
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (state.showExportSheet) {
        VideoExportAndShareDialog(
            state = state,
            editorViewModel = editorViewModel,
            conversations = conversations,
            onShareToFeed = { caption, tags, mp4Path ->
                val clip0 = state.project.clips.firstOrNull()
                onShareToFeedReel(
                    caption,
                    tags,
                    mp4Path,
                    state.project.audioTrack?.trackId ?: availableTracks.firstOrNull()?.id ?: "trk_1",
                    state.project.templateId,
                    clip0?.filterPreset?.displayName ?: "35mm Noir",
                )
            },
            onShareToStory = onShareToStory,
            onShareToConversation = onShareToConversation,
            onSystemShareMp4 = { mp4Path ->
                val uri = editorViewModel.getShareableMp4Uri(mp4Path)
                if (uri != null) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share AM Studio MP4"))
                }
            },
        )
    }
}

@Composable
private fun EditorTopHeaderBar(
    projectTitle: String,
    aspectRatio: VideoAspectRatio,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onSaveClick: () -> Unit,
    onExportClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CarbonSurface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("editor_close_button"),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close editor", tint = PureWhite)
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRenameClick)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = projectTitle,
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Filled.Edit, contentDescription = "Rename project", tint = MutedAsh, modifier = Modifier.size(13.dp))
        }

        Surface(
            color = CharcoalElevated,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .border(1.dp, GraphiticBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onCycleAspectRatio)
                .testTag("editor_aspect_ratio_btn"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.AspectRatio, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                Text(aspectRatio.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PureWhite)
            }
        }

        IconButton(
            onClick = onSaveClick,
            modifier = Modifier.testTag("editor_header_save_btn"),
        ) {
            Icon(Icons.Filled.Save, contentDescription = "Save draft", tint = PureWhite)
        }

        Button(
            onClick = onExportClick,
            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .height(36.dp)
                .testTag("editor_export_mp4_button"),
        ) {
            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Export", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun EditorTransportBar(
    playheadMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSplitClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "${VideoTimelineEngine.formatTimecode(playheadMs)} / ${VideoTimelineEngine.formatTimecode(totalDurationMs)}",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = PureWhite,
        )

        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PureWhite)
                .testTag("editor_play_pause_button"),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                tint = ObsidianBlack,
            )
        }

        Surface(
            color = CharcoalElevated,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .clickable(onClick = onSplitClick)
                .testTag("transport_split_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.ContentCut, contentDescription = "Split at playhead", tint = PureWhite, modifier = Modifier.size(14.dp))
                Text("Cut", fontSize = 11.sp, color = PureWhite)
            }
        }
    }
}

@Composable
private fun EditorBottomToolbar(
    activeTab: EditorToolTab,
    onSelectTab: (EditorToolTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .border(1.dp, GraphiticBorder)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EditorToolTab.entries.forEach { tab ->
            val selected = activeTab == tab
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) SignalRed.copy(alpha = 0.18f) else ObsidianBlack)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("editor_tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = toolIconFor(tab),
                    contentDescription = tab.label,
                    tint = if (selected) SignalRed else PureWhite,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = tab.label,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) SignalRed else MutedAsh,
                )
            }
        }
    }
}

private fun toolIconFor(tab: EditorToolTab): ImageVector = when (tab) {
    EditorToolTab.CLIPS -> Icons.Filled.ContentCut
    EditorToolTab.AUDIO -> Icons.Filled.MusicNote
    EditorToolTab.TEXT -> Icons.Filled.TextFields
    EditorToolTab.FILTERS -> Icons.Filled.FilterVintage
    EditorToolTab.TRANSITIONS -> Icons.Filled.AutoAwesomeMotion
    EditorToolTab.SPEED -> Icons.Filled.Speed
    EditorToolTab.CROP_ROTATE -> Icons.Filled.CropRotate
    EditorToolTab.TEMPLATES -> Icons.Filled.AutoAwesome
    EditorToolTab.PROJECTS -> Icons.Filled.FolderOpen
}

@UnstableApi
@Composable
private fun VideoExportAndShareDialog(
    state: VideoEditorUiState,
    editorViewModel: VideoEditorViewModel,
    conversations: List<ChatConversation>,
    onShareToFeed: (caption: String, tagsRaw: String, mp4Path: String) -> Unit,
    onShareToStory: (caption: String, mp4Path: String) -> Unit,
    onShareToConversation: (conversationId: String, caption: String, mp4Path: String) -> Unit,
    onSystemShareMp4: (mp4Path: String) -> Unit,
) {
    var shareCaption by remember(state.project.title) { mutableStateOf(state.project.title) }
    var shareTags by remember { mutableStateOf("amstudio, videoedit, monochrome") }
    var showChatPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {
            if (state.exportState !is VideoExportState.Exporting) {
                editorViewModel.dismissExportSheet()
            }
        },
        containerColor = CarbonSurface,
        title = {
            Text("Export & Share MP4", color = PureWhite, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Codec: H.264 / AAC (.mp4) • ${state.project.aspectRatio.label} • ${VideoTimelineEngine.formatTimecode(state.totalDurationMs)}",
                    fontSize = 12.sp,
                    color = MutedAsh,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoExportQuality.entries.forEach { q ->
                        FilterChip(
                            selected = state.exportQuality == q,
                            onClick = { editorViewModel.setExportQuality(q) },
                            label = { Text(q.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalRed,
                                selectedLabelColor = PureWhite,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Save MP4 copy to Device Gallery", fontSize = 12.sp, color = PureWhite)
                    Switch(
                        checked = state.saveExportToGallery,
                        onCheckedChange = { editorViewModel.setSaveToGallery(it) },
                    )
                }

                when (val export = state.exportState) {
                    is VideoExportState.Exporting -> {
                        LinearProgressIndicator(
                            progress = { (export.progressPercent / 100f).coerceIn(0f, 1f) },
                            color = SignalRed,
                            trackColor = CharcoalElevated,
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                        )
                        Text(export.stageLabel, fontSize = 12.sp, color = PureWhite)
                    }
                    is VideoExportState.Success -> {
                        Surface(
                            color = Color(0xFF102416),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = OnlineGreen)
                                Column {
                                    Text("MP4 Ready: ${export.fileName}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                                    Text(
                                        "${(export.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB • ${if (export.galleryUriString != null) "Saved to Gallery" else "Saved locally"}",
                                        fontSize = 11.sp,
                                        color = MutedAsh,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = shareCaption,
                            onValueChange = { shareCaption = it },
                            label = { Text("Share Caption") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = shareTags,
                            onValueChange = { shareTags = it },
                            label = { Text("Hashtags") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            onClick = { onShareToFeed(shareCaption, shareTags, export.filePath) },
                            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                            modifier = Modifier.fillMaxWidth().testTag("share_export_to_feed_btn"),
                        ) {
                            Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share to AM STUDIO Feed")
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onShareToStory(shareCaption, export.filePath) },
                                modifier = Modifier.weight(1f).testTag("share_export_to_story_btn"),
                            ) {
                                Text("24h Story", fontSize = 12.sp, color = PureWhite)
                            }
                            OutlinedButton(
                                onClick = { showChatPicker = !showChatPicker },
                                modifier = Modifier.weight(1f).testTag("share_export_to_chat_btn"),
                            ) {
                                Text("Send to Chat", fontSize = 12.sp, color = PureWhite)
                            }
                        }

                        if (showChatPicker && conversations.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                conversations.take(4).forEach { convo ->
                                    Surface(
                                        color = CharcoalElevated,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onShareToConversation(convo.id, shareCaption, export.filePath)
                                                showChatPicker = false
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(convo.title, fontSize = 12.sp, color = PureWhite)
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SignalRed, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { onSystemShareMp4(export.filePath) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share MP4 Outside App", color = PureWhite)
                        }
                    }
                    is VideoExportState.Error -> {
                        Text(export.message, fontSize = 12.sp, color = SignalRed)
                    }
                    VideoExportState.Idle -> {
                        Text("Tap Start MP4 Export to render your edited timeline.", fontSize = 12.sp, color = MutedAsh)
                    }
                }
            }
        },
        confirmButton = {
            if (state.exportState is VideoExportState.Exporting) {
                Button(
                    onClick = { editorViewModel.cancelMp4Export() },
                    colors = ButtonDefaults.buttonColors(containerColor = CharcoalElevated, contentColor = SignalRed),
                ) { Text("Cancel Export") }
            } else {
                Button(
                    onClick = { editorViewModel.startMp4Export() },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                    modifier = Modifier.testTag("start_mp4_export_btn"),
                ) {
                    Text(if (state.exportState is VideoExportState.Success) "Re-Export MP4" else "Start MP4 Export")
                }
            }
        },
        dismissButton = {
            if (state.exportState !is VideoExportState.Exporting) {
                TextButton(onClick = { editorViewModel.dismissExportSheet() }) {
                    Text("Close", color = PureWhite)
                }
            }
        },
    )
}
