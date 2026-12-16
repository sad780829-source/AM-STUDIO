package com.example.videoeditor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.model.MusicTrack
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun TemplateStudioPreviewDialog(
    template: StudioTemplatePreset,
    isFavorite: Boolean,
    availableTracks: List<MusicTrack>,
    onDismiss: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onApplyTemplate: (StudioTemplatePreset) -> Unit,
    onApplyAndExport: (StudioTemplatePreset) -> Unit,
) {
    val context = LocalContext.current
    var selectedFilter by remember(template) { mutableStateOf(template.filterPreset) }
    var selectedTransition by remember(template) { mutableStateOf(template.transition) }
    var selectedTextAnim by remember(template) { mutableStateOf(template.textAnimation) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var previewPlayheadMs by remember(template) { mutableLongStateOf(0L) }

    val customizedPreset = remember(template, selectedFilter, selectedTransition, selectedTextAnim) {
        template.copy(
            filterPreset = selectedFilter,
            transition = selectedTransition,
            textAnimation = selectedTextAnim,
        )
    }

    val previewProject = remember(customizedPreset, availableTracks) {
        val base = VideoTimelineEngine.createStarterProject(customizedPreset.title)
        VideoTimelineEngine.applyTemplate(base, customizedPreset, availableTracks)
    }
    val totalMs = remember(previewProject) { VideoTimelineEngine.totalDurationMs(previewProject).coerceAtLeast(2_000L) }

    LaunchedEffect(isPlaying, totalMs) {
        while (isActive && isPlaying) {
            delay(45L)
            val next = previewPlayheadMs + 45L
            previewPlayheadMs = if (next >= totalMs) 0L else next
        }
    }

    // Optional synchronized soundtrack preview
    val audioPlayer = remember(template.id) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.release() }
    }
    LaunchedEffect(previewProject.audioTrack?.audioUri) {
        val uri = previewProject.audioTrack?.audioUri
        if (!uri.isNullOrBlank()) {
            audioPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            audioPlayer.prepare()
        }
    }
    LaunchedEffect(isPlaying, isMuted, previewProject.audioTrack?.audioUri) {
        audioPlayer.volume = if (isMuted) 0f else 0.75f
        if (isPlaying && !previewProject.audioTrack?.audioUri.isNullOrBlank()) {
            audioPlayer.play()
        } else {
            audioPlayer.pause()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = CarbonSurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(14.dp)
                .border(1.dp, GraphiticBorder, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${customizedPreset.category.uppercase()} • ${customizedPreset.bpmSync} BPM",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SignalRed,
                        )
                        Text(
                            text = customizedPreset.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { onToggleFavorite(template.id) },
                            modifier = Modifier.testTag("preview_favorite_btn"),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Save favorite",
                                tint = if (isFavorite) SignalRed else PureWhite,
                            )
                        }
                        if (template.isCustomUpload) {
                            IconButton(
                                onClick = {
                                    onDeleteCustom(template.id)
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("preview_delete_custom_btn"),
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete custom template", tint = SignalRed)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close preview", tint = PureWhite)
                        }
                    }
                }

                // Live Animated Template Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBlack),
                ) {
                    VideoPreviewStage(
                        project = previewProject,
                        playheadMs = previewPlayheadMs,
                        isPlaying = false,
                        selectedOverlayId = null,
                        onSelectOverlay = {},
                        onMoveOverlay = { _, _, _ -> },
                        modifier = Modifier.fillMaxSize(),
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.78f)),
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SignalRed)
                                .testTag("template_preview_play_btn"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Text(
                    text = "${customizedPreset.description} (${customizedPreset.clipDurationsMs.size} clips • ${VideoTimelineEngine.formatTimecode(totalMs)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedAsh,
                )

                // Live Effect Tweakers Before Applying
                Text("Preview Filter Grade", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoFilterPreset.entries, key = { it.name }) { preset ->
                        FilterChip(
                            selected = selectedFilter == preset,
                            onClick = { selectedFilter = preset },
                            label = { Text(preset.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalRed,
                                selectedLabelColor = PureWhite,
                            ),
                        )
                    }
                }

                Text("Preview Cinematic Transition", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ClipTransitionType.entries, key = { it.name }) { tr ->
                        FilterChip(
                            selected = selectedTransition == tr,
                            onClick = { selectedTransition = tr },
                            label = { Text(tr.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalRed,
                                selectedLabelColor = PureWhite,
                            ),
                        )
                    }
                }

                Text("Preview Text Animation Preset", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextAnimationPreset.entries, key = { it.name }) { anim ->
                        FilterChip(
                            selected = selectedTextAnim == anim,
                            onClick = {
                                selectedTextAnim = anim
                                previewPlayheadMs = 200L
                            },
                            label = { Text(anim.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PureWhite,
                                selectedLabelColor = ObsidianBlack,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onApplyAndExport(customizedPreset)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("template_apply_export_btn"),
                    ) {
                        Icon(Icons.Filled.FileUpload, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Export MP4", color = PureWhite, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            onDismiss()
                            onApplyTemplate(customizedPreset)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("template_apply_studio_btn"),
                    ) {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Apply in Studio", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadCustomTemplateDialog(
    availableTracks: List<MusicTrack>,
    currentUserHandle: String,
    onDismiss: () -> Unit,
    onSubmitTemplate: (
        title: String,
        description: String,
        category: TemplateStudioCategory,
        aspectRatio: VideoAspectRatio,
        filter: VideoFilterPreset,
        transition: ClipTransitionType,
        textStyle: TextOverlayStyle,
        textAnimation: TextAnimationPreset,
        introTitle: String,
        subtitleCaption: String,
        bpm: Int,
        clipsCount: Int,
        coverUri: String?,
        trackId: String?,
        rightsConfirmed: Boolean,
    ) -> String?,
) {
    val uploadCategories = listOf(
        TemplateStudioCategory.TRENDING,
        TemplateStudioCategory.PHOTO_SLIDESHOW,
        TemplateStudioCategory.BIRTHDAY,
        TemplateStudioCategory.GAMING,
        TemplateStudioCategory.SAD_STATUS,
        TemplateStudioCategory.LOVE_FRIENDSHIP,
    )

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TemplateStudioCategory.TRENDING) }
    var aspectRatio by remember { mutableStateOf(VideoAspectRatio.PORTRAIT_9_16) }
    var filter by remember { mutableStateOf(VideoFilterPreset.CRIMSON_CINEMA) }
    var transition by remember { mutableStateOf(ClipTransitionType.CRIMSON_FLASH) }
    var textStyle by remember { mutableStateOf(TextOverlayStyle.CRIMSON_BANNER) }
    var textAnim by remember { mutableStateOf(TextAnimationPreset.BOUNCE_POP) }
    var introTitle by remember { mutableStateOf("AM STUDIO CUT") }
    var subtitleCaption by remember { mutableStateOf("CREATOR TEMPLATE • 2026") }
    var bpm by remember { mutableIntStateOf(120) }
    var clipsCount by remember { mutableIntStateOf(3) }
    var coverUri by remember { mutableStateOf<String?>(null) }
    var selectedTrackId by remember { mutableStateOf(availableTracks.firstOrNull()?.id) }
    var rightsConfirmed by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coverUri = uri.toString()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = CarbonSurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(14.dp)
                .border(1.dp, GraphiticBorder, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Upload Custom Template", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close upload", tint = PureWhite)
                    }
                }

                // Cover Visual Preview + Picker
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 72.dp, height = 92.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBlack)
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp)),
                    ) {
                        if (!coverUri.isNullOrBlank()) {
                            AsyncImage(
                                model = coverUri,
                                contentDescription = "Template cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Image(
                                painter = painterResource(com.example.R.drawable.img_feed_cinema),
                                contentDescription = "Licensed sample cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose Licensed Cover", color = PureWhite, fontSize = 12.sp)
                        }
                        Text("Uploaded by $currentUserHandle", fontSize = 11.sp, color = MutedAsh)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; formError = null },
                    label = { Text("Template Title") },
                    placeholder = { Text("e.g. Neon Birthday Beat Cut") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upload_template_title_input"),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; formError = null },
                    label = { Text("Description") },
                    placeholder = { Text("Describe cuts, mood, transitions...") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("upload_template_desc_input"),
                )

                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uploadCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalRed,
                                selectedLabelColor = PureWhite,
                            ),
                        )
                    }
                }

                Text("Aspect Ratio & Clip Slots", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoAspectRatio.entries.forEach { ar ->
                        FilterChip(
                            selected = aspectRatio == ar,
                            onClick = { aspectRatio = ar },
                            label = { Text(ar.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PureWhite,
                                selectedLabelColor = ObsidianBlack,
                            ),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = clipsCount.toString(),
                        onValueChange = { v -> clipsCount = v.toIntOrNull()?.coerceIn(1, 8) ?: 3 },
                        label = { Text("Clips (1-8)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = bpm.toString(),
                        onValueChange = { v -> bpm = v.toIntOrNull()?.coerceIn(50, 220) ?: 120 },
                        label = { Text("BPM") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Filter & Transition", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VideoFilterPreset.entries, key = { it.name }) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.displayName) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalRed, selectedLabelColor = PureWhite),
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ClipTransitionType.entries, key = { it.name }) { tr ->
                        FilterChip(
                            selected = transition == tr,
                            onClick = { transition = tr },
                            label = { Text(tr.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalRed, selectedLabelColor = PureWhite),
                        )
                    }
                }

                Text("Text Animation & Intro Title", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextAnimationPreset.entries, key = { it.name }) { anim ->
                        FilterChip(
                            selected = textAnim == anim,
                            onClick = { textAnim = anim },
                            label = { Text(anim.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PureWhite, selectedLabelColor = ObsidianBlack),
                        )
                    }
                }
                OutlinedTextField(
                    value = introTitle,
                    onValueChange = { introTitle = it },
                    label = { Text("Animated Intro Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subtitleCaption,
                    onValueChange = { subtitleCaption = it },
                    label = { Text("Subtitle Caption") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Licensed Soundtrack Pairing", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableTracks, key = { it.id }) { track ->
                        FilterChip(
                            selected = selectedTrackId == track.id,
                            onClick = { selectedTrackId = track.id },
                            label = { Text("${track.title} (${track.bpm} BPM)") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SignalRed, selectedLabelColor = PureWhite),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { rightsConfirmed = !rightsConfirmed },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = rightsConfirmed,
                        onCheckedChange = { rightsConfirmed = it },
                        colors = CheckboxDefaults.colors(checkedColor = SignalRed),
                        modifier = Modifier.testTag("upload_template_rights_checkbox"),
                    )
                    Text(
                        text = "I confirm all template media, fonts, and paired audio are original or properly licensed.",
                        fontSize = 11.sp,
                        color = PureWhite,
                    )
                }

                formError?.let { err ->
                    Text(err, fontSize = 12.sp, color = SignalRed)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = PureWhite) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val err = onSubmitTemplate(
                                title,
                                description,
                                category,
                                aspectRatio,
                                filter,
                                transition,
                                textStyle,
                                textAnim,
                                introTitle,
                                subtitleCaption,
                                bpm,
                                clipsCount,
                                coverUri,
                                selectedTrackId,
                                rightsConfirmed,
                            )
                            if (err != null) {
                                formError = err
                            } else {
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("submit_custom_template_btn"),
                    ) {
                        Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Publish Template", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
