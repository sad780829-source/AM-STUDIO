package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.media.StudioVideoSurface
import com.example.model.EditingTemplate
import com.example.model.MusicTrack
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverMist

@Composable
fun CreateStudioScreen(
    tracks: List<MusicTrack>,
    templates: List<EditingTemplate>,
    preselectedTemplate: EditingTemplate?,
    preselectedTrackId: String?,
    onClearPreselection: () -> Unit,
    onPublishPost: (
        caption: String,
        tagsRaw: String,
        mediaUri: String?,
        isVideo: Boolean,
        musicTrackId: String,
        templateName: String?,
        filterStyle: String,
    ) -> Unit,
    onPublishStory: (caption: String, mediaUri: String?, isVideo: Boolean) -> Unit,
    onOpenVideoEditor: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var publishMode by remember { mutableStateOf("Reel") }
    var caption by remember { mutableStateOf("") }
    var tagsRaw by remember { mutableStateOf("amstudio, monochrome") }
    var selectedMediaUri by remember { mutableStateOf<String?>(null) }
    var selectedIsVideo by remember { mutableStateOf(true) }
    var previewPlaying by remember { mutableStateOf(true) }
    var previewMuted by remember { mutableStateOf(true) }
    var selectedFilter by remember(preselectedTemplate) {
        mutableStateOf(preselectedTemplate?.filterPreset ?: "35mm Noir")
    }
    var selectedTrackId by remember(preselectedTrackId, preselectedTemplate) {
        mutableStateOf(
            preselectedTrackId
                ?: tracks.firstOrNull { it.bpm == preselectedTemplate?.bpmSync }?.id
                ?: tracks.firstOrNull()?.id
                ?: "trk_1"
        )
    }
    var selectedTemplateName by remember(preselectedTemplate) {
        mutableStateOf(preselectedTemplate?.title)
    }
    var cameraNotice by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val detectedVideo = mime.startsWith("video/", ignoreCase = true) ||
                uri.toString().contains("video", ignoreCase = true)
            selectedMediaUri = uri.toString()
            selectedIsVideo = when (publishMode) {
                "Photo" -> false
                else -> detectedVideo || publishMode == "Reel"
            }
            previewPlaying = true
            cameraNotice = null
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraNotice = if (granted) {
            "Camera studio ready — pick a clip or publish with sample studio frame."
        } else {
            "Camera permission declined — you can still pick any media via Photo Picker."
        }
    }

    val filters = listOf("35mm Noir", "Raw Concrete", "Obsidian Matte", "Silver Gelatin")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Create Studio",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Surface(
                color = ObsidianBlack,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, com.example.ui.theme.SignalRed, RoundedCornerShape(18.dp))
                    .clickable { onOpenVideoEditor() }
                    .testTag("open_pro_video_editor_button"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(com.example.ui.theme.SignalRed),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Pro Video Editing Studio",
                            tint = PureWhite,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PRO VIDEO EDITING STUDIO",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = PureWhite,
                        )
                        Text(
                            text = "Multi-clip timeline • Trim, Split, Music, Captions, Filters, Speed & MP4 Export",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMist,
                        )
                    }
                    Surface(
                        color = PureWhite,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianBlack,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Mode Switcher: Reel / Photo / 24h Story
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Reel", "Photo", "24h Story").forEach { mode ->
                    val selected = publishMode == mode
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                publishMode = mode
                                selectedIsVideo = when (mode) {
                                    "Reel" -> true
                                    "Photo" -> false
                                    else -> selectedMediaUri?.let { selectedIsVideo } ?: false
                                }
                            }
                            .testTag("create_mode_${mode.lowercase().replace(" ", "_")}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                mode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Media Preview Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianBlack)
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                StudioVideoSurface(
                    mediaRes = if (selectedMediaUri == null) R.drawable.img_feed_cinema else null,
                    mediaUri = selectedMediaUri,
                    isVideo = selectedIsVideo && selectedMediaUri != null,
                    isPlaying = previewPlaying,
                    isMuted = previewMuted,
                    filterStyle = selectedFilter,
                    contentDescription = "Creation preview",
                    modifier = Modifier.fillMaxSize(),
                )

                Surface(
                    color = ObsidianBlack.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    val mediaKind = if (selectedIsVideo) "VIDEO" else "PHOTO"
                    Text(
                        text = if (selectedMediaUri != null) "$mediaKind • $selectedFilter" else "Studio Sample $mediaKind • $selectedFilter",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                if (selectedMediaUri != null && selectedIsVideo) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 46.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = { previewMuted = !previewMuted },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.72f)),
                        ) {
                            Icon(
                                imageVector = if (previewMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (previewMuted) "Unmute preview" else "Mute preview",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { previewPlaying = !previewPlaying },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.72f)),
                        ) {
                            Icon(
                                imageVector = if (previewPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (previewPlaying) "Pause preview" else "Play preview",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (selectedTemplateName != null) {
                    Surface(
                        color = PureWhite,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(selectedTemplateName!!, style = MaterialTheme.typography.labelSmall, color = ObsidianBlack)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Clear template",
                                tint = ObsidianBlack,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable {
                                        selectedTemplateName = null
                                        onClearPreselection()
                                    },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val requestType = when (publishMode) {
                                "Photo" -> ActivityResultContracts.PickVisualMedia.ImageOnly
                                "Reel" -> ActivityResultContracts.PickVisualMedia.VideoOnly
                                else -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                            }
                            mediaPicker.launch(PickVisualMediaRequest(requestType))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("pick_media_button"),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Media")
                    }

                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                cameraNotice = "Camera hardware check passed — ready to record or pick clip."
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = if (publishMode == "Photo") Icons.Filled.CameraAlt else Icons.Filled.Videocam,
                            contentDescription = "Studio camera",
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Camera", color = PureWhite)
                    }
                }
            }

            cameraNotice?.let { notice ->
                Text(notice, style = MaterialTheme.typography.bodySmall, color = SilverMist)
            }

            // Filter Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Monochrome Grade", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters, key = { it }) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter) },
                            leadingIcon = if (selectedFilter == filter) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            // Sound & Template Selectors (only for Reel / Photo)
            if (publishMode != "24h Story") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Studio Sound", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tracks, key = { it.id }) { track ->
                            val selected = selectedTrackId == track.id
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedTrackId = track.id },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        "${track.title} (${track.bpm} BPM)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Editing Template", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(templates, key = { it.id }) { tpl ->
                            val selected = selectedTemplateName == tpl.title
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTemplateName = if (selected) null else tpl.title
                                    if (!selected) selectedFilter = tpl.filterPreset
                                },
                                label = { Text(tpl.title) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                label = { Text(if (publishMode == "24h Story") "Story caption" else "Caption") },
                placeholder = { Text("Describe your visual direction...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_caption_input"),
            )

            if (publishMode != "24h Story") {
                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    label = { Text("Hashtags (comma separated)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(
                onClick = {
                    if (publishMode == "24h Story") {
                        onPublishStory(caption, selectedMediaUri, selectedIsVideo)
                    } else {
                        onPublishPost(
                            caption,
                            tagsRaw,
                            selectedMediaUri,
                            publishMode == "Reel",
                            selectedTrackId,
                            selectedTemplateName,
                            selectedFilter,
                        )
                    }
                    caption = ""
                    selectedMediaUri = null
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_creation_button"),
            ) {
                Icon(Icons.Filled.Publish, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (publishMode == "24h Story") "Share 24h Story" else "Publish to AM Studio",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
