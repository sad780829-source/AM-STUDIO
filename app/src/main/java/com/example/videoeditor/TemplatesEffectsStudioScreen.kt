package com.example.videoeditor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.MusicTrack
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist

private enum class FxShowcaseTab(val label: String) {
    TRANSITIONS("Transitions"),
    FILTERS("Filters & FX"),
    TEXT_ANIMS("Text Motion"),
}

@Composable
fun TemplatesEffectsStudioScreen(
    templates: List<StudioTemplatePreset>,
    favoriteTemplateIds: Set<String>,
    searchQuery: String,
    availableTracks: List<MusicTrack>,
    currentUserHandle: String,
    onToggleFavorite: (String) -> Unit,
    onApplyTemplate: (StudioTemplatePreset) -> Unit,
    onApplyAndExport: (StudioTemplatePreset) -> Unit,
    onOpenProEditorTab: (EditorToolTab) -> Unit,
    onUploadCustomTemplate: (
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
    onDeleteCustomTemplate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf(TemplateStudioCategory.ALL) }
    var fxTab by remember { mutableStateOf(FxShowcaseTab.TRANSITIONS) }
    var previewingTemplate by remember { mutableStateOf<StudioTemplatePreset?>(null) }
    var showUploadDialog by remember { mutableStateOf(false) }

    val filteredTemplates = remember(templates, favoriteTemplateIds, selectedCategory, searchQuery) {
        TemplatesCatalogFilter.filterTemplates(
            templates = templates,
            favoriteIds = favoriteTemplateIds,
            category = selectedCategory,
            query = searchQuery,
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 166.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero Banner: Templates & Effects Studio + Upload Custom CTA
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                color = ObsidianBlack,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, SignalRed, RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBlack, Color(0xFF230A0C), ObsidianBlack)
                            )
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "TEMPLATES & EFFECTS STUDIO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SignalRed,
                        )
                        Text(
                            text = "Beat-Synced Reels, Filters & Motion Presets",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${templates.size} curated presets • ${favoriteTemplateIds.size} saved • Licensed assets",
                            fontSize = 11.sp,
                            color = SilverMist,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { showUploadDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("open_upload_template_dialog_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Category Rail: All / Trending / Photo Slideshow / Birthday / Gaming / Sad Status / Love & Friendship / Favorites / Custom
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TemplateStudioCategory.entries, key = { it.name }) { category ->
                    val selected = selectedCategory == category
                    val countSuffix = if (category == TemplateStudioCategory.FAVORITES && favoriteTemplateIds.isNotEmpty()) {
                        " (${favoriteTemplateIds.size})"
                    } else ""
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = category },
                        label = { Text("${category.label}$countSuffix") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalRed,
                            selectedLabelColor = PureWhite,
                            containerColor = CarbonSurface,
                            labelColor = SilverMist,
                        ),
                        modifier = Modifier.testTag("template_cat_${category.name.lowercase()}"),
                    )
                }
            }
        }

        // Interactive FX / Transitions / Text Motion Showcase Strip
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FxShowcaseTab.entries.forEach { tab ->
                            val active = fxTab == tab
                            Surface(
                                color = if (active) PureWhite else CharcoalElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { fxTab = tab },
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val icon = when (tab) {
                                        FxShowcaseTab.TRANSITIONS -> Icons.Filled.AutoAwesomeMotion
                                        FxShowcaseTab.FILTERS -> Icons.Filled.FilterVintage
                                        FxShowcaseTab.TEXT_ANIMS -> Icons.Filled.Animation
                                    }
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = if (active) ObsidianBlack else PureWhite,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) ObsidianBlack else PureWhite,
                                    )
                                }
                            }
                        }
                    }

                    when (fxTab) {
                        FxShowcaseTab.TRANSITIONS -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ClipTransitionType.entries.filter { it != ClipTransitionType.NONE }) { tr ->
                                    FxPresetBadgeCard(
                                        title = tr.label,
                                        subtitle = "Cinematic Cut",
                                        accent = SignalRed,
                                        onClick = { onOpenProEditorTab(EditorToolTab.TRANSITIONS) },
                                    )
                                }
                            }
                        }
                        FxShowcaseTab.FILTERS -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VideoFilterPreset.entries) { f ->
                                    FxPresetBadgeCard(
                                        title = f.displayName,
                                        subtitle = "Contrast ${"%.1f".format(f.contrast)}x",
                                        accent = PureWhite,
                                        onClick = { onOpenProEditorTab(EditorToolTab.FILTERS) },
                                    )
                                }
                            }
                        }
                        FxShowcaseTab.TEXT_ANIMS -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TextAnimationPreset.entries.filter { it != TextAnimationPreset.NONE }) { anim ->
                                    FxPresetBadgeCard(
                                        title = anim.label,
                                        subtitle = anim.description,
                                        accent = SignalRed,
                                        onClick = { onOpenProEditorTab(EditorToolTab.TEXT) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filteredTemplates.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SignalRed, modifier = Modifier.size(32.dp))
                        Text(
                            text = if (selectedCategory == TemplateStudioCategory.FAVORITES) {
                                "No favorite templates saved yet"
                            } else {
                                "No matching templates found"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                        )
                        Text(
                            text = "Tap the bookmark icon on any template or upload your own custom template preset.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedAsh,
                        )
                    }
                }
            }
        } else {
            items(filteredTemplates, key = { it.id }) { tpl ->
                StudioTemplateGalleryCard(
                    template = tpl,
                    isFavorite = tpl.id in favoriteTemplateIds,
                    onPreview = { previewingTemplate = tpl },
                    onToggleFavorite = { onToggleFavorite(tpl.id) },
                    onApply = { onApplyTemplate(tpl) },
                )
            }
        }
    }

    previewingTemplate?.let { tpl ->
        TemplateStudioPreviewDialog(
            template = tpl,
            isFavorite = tpl.id in favoriteTemplateIds,
            availableTracks = availableTracks,
            onDismiss = { previewingTemplate = null },
            onToggleFavorite = onToggleFavorite,
            onDeleteCustom = onDeleteCustomTemplate,
            onApplyTemplate = onApplyTemplate,
            onApplyAndExport = onApplyAndExport,
        )
    }

    if (showUploadDialog) {
        UploadCustomTemplateDialog(
            availableTracks = availableTracks,
            currentUserHandle = currentUserHandle,
            onDismiss = { showUploadDialog = false },
            onSubmitTemplate = onUploadCustomTemplate,
        )
    }
}

@Composable
private fun FxPresetBadgeCard(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        color = CharcoalElevated,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(142.dp)
            .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 10.sp, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudioTemplateGalleryCard(
    template: StudioTemplatePreset,
    isFavorite: Boolean,
    onPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    onApply: () -> Unit,
) {
    val colorMatrix = remember(template.filterPreset) {
        buildClipColorMatrix(
            VideoClipItem(
                label = template.title,
                filterPreset = template.filterPreset,
                brightness = template.filterPreset.brightness,
                contrast = template.filterPreset.contrast,
                saturation = template.filterPreset.saturation,
            )
        )
    }

    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GraphiticBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onPreview)
            .testTag("studio_template_card_${template.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(ObsidianBlack),
            ) {
                if (!template.coverMediaUri.isNullOrBlank()) {
                    AsyncImage(
                        model = template.coverMediaUri,
                        contentDescription = template.title,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.colorMatrix(colorMatrix),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(template.previewRes),
                        contentDescription = template.title,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.colorMatrix(colorMatrix),
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.2f), ObsidianBlack.copy(alpha = 0.88f))
                            )
                        ),
                )

                // Top Badges Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (template.isTrending) SignalRed else ObsidianBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (template.isTrending) {
                                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = PureWhite, modifier = Modifier.size(11.dp))
                            }
                            Text(
                                text = "${template.clipDurationsMs.size} clips • ${template.aspectRatio.label}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite,
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.72f))
                            .testTag("fav_template_btn_${template.id}"),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isFavorite) "Saved favorite" else "Save favorite",
                            tint = if (isFavorite) SignalRed else PureWhite,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                // Bottom Overlay Metadata
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = template.categoryGroup.label.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SignalRed,
                    )
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${template.filterPreset.displayName} • ${template.textAnimation.label}",
                        fontSize = 10.sp,
                        color = SilverMist,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = template.description,
                    fontSize = 11.sp,
                    color = MutedAsh,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = onPreview,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_template_${template.id}"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PureWhite, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Preview", fontSize = 11.sp, color = PureWhite)
                    }
                    Button(
                        onClick = onApply,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("use_template_${template.id}"),
                    ) {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Use", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
