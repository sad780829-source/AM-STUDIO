package com.example

import com.example.videoeditor.BuiltInStudioTemplates
import com.example.videoeditor.ClipTransitionType
import com.example.videoeditor.LocalTemplatesCatalogStore
import com.example.videoeditor.StudioTemplatePreset
import com.example.videoeditor.TemplateStudioCategory
import com.example.videoeditor.TemplateUploadValidator
import com.example.videoeditor.TemplatesCatalogFilter
import com.example.videoeditor.TextAnimationPreset
import com.example.videoeditor.TextOverlayStyle
import com.example.videoeditor.VideoAspectRatio
import com.example.videoeditor.VideoFilterPreset
import com.example.videoeditor.VideoProjectSerializer
import com.example.videoeditor.VideoTimelineEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class TemplatesEffectsStudioTest {

    @Test
    fun builtInCatalogCoversAllRequiredCategoriesWithLicensedAssets() {
        val presets = BuiltInStudioTemplates.presets
        val requiredCategories = listOf(
            TemplateStudioCategory.TRENDING,
            TemplateStudioCategory.PHOTO_SLIDESHOW,
            TemplateStudioCategory.BIRTHDAY,
            TemplateStudioCategory.GAMING,
            TemplateStudioCategory.SAD_STATUS,
            TemplateStudioCategory.LOVE_FRIENDSHIP,
        )

        requiredCategories.forEach { cat ->
            val matching = TemplatesCatalogFilter.filterTemplates(
                templates = presets,
                favoriteIds = emptySet(),
                category = cat,
                query = "",
            )
            assertTrue("Expected built-in templates for ${cat.label}", matching.isNotEmpty())
        }
        assertTrue(presets.all { it.isRightsConfirmed })
    }

    @Test
    fun searchAndCategoryFilteringMatchesTransitionsFiltersAndTextAnimations() {
        val presets = BuiltInStudioTemplates.presets

        val typewriterMatches = TemplatesCatalogFilter.filterTemplates(
            templates = presets,
            favoriteIds = emptySet(),
            category = TemplateStudioCategory.ALL,
            query = "Typewriter",
        )
        assertTrue(typewriterMatches.any { it.textAnimation == TextAnimationPreset.TYPEWRITER })

        val birthdayMatches = TemplatesCatalogFilter.filterTemplates(
            templates = presets,
            favoriteIds = emptySet(),
            category = TemplateStudioCategory.BIRTHDAY,
            query = "wish",
        )
        assertEquals(1, birthdayMatches.size)
        assertEquals(TemplateStudioCategory.BIRTHDAY, birthdayMatches.first().categoryGroup)
    }

    @Test
    fun favoriteTemplatesPersistAcrossStoreInstances() {
        val dir = Files.createTempDirectory("am_templates_fav_test").toFile()
        try {
            val store1 = LocalTemplatesCatalogStore(dir)
            val afterAdd = store1.toggleFavorite("tpl_birthday_bash")
            assertTrue("tpl_birthday_bash" in afterAdd)

            val store2 = LocalTemplatesCatalogStore(dir)
            assertEquals(setOf("tpl_birthday_bash"), store2.loadFavoriteIds())

            val favFiltered = TemplatesCatalogFilter.filterTemplates(
                templates = BuiltInStudioTemplates.presets,
                favoriteIds = store2.loadFavoriteIds(),
                category = TemplateStudioCategory.FAVORITES,
                query = "",
            )
            assertEquals(listOf("tpl_birthday_bash"), favFiltered.map { it.id })

            val afterRemove = store2.toggleFavorite("tpl_birthday_bash")
            assertTrue(afterRemove.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun uploadValidatorAndCustomTemplatePersistenceWorkCorrectly() {
        assertNotNull(
            TemplateUploadValidator.validate(
                title = "Hi",
                description = "Valid description",
                introTitle = "Intro",
                bpm = 120,
                clipsCount = 3,
                isRightsConfirmed = true,
            )
        )
        assertNotNull(
            TemplateUploadValidator.validate(
                title = "Valid Custom Cut",
                description = "Valid description here",
                introTitle = "Intro",
                bpm = 120,
                clipsCount = 3,
                isRightsConfirmed = false,
            )
        )
        assertNull(
            TemplateUploadValidator.validate(
                title = "Valid Custom Cut",
                description = "Valid description here",
                introTitle = "Intro",
                bpm = 120,
                clipsCount = 3,
                isRightsConfirmed = true,
            )
        )

        val dir = Files.createTempDirectory("am_custom_tpl_test").toFile()
        try {
            val store = LocalTemplatesCatalogStore(dir)
            val custom = StudioTemplatePreset(
                id = "tpl_custom_gaming_01",
                title = "Clutch Highlight Pro",
                category = "Gaming",
                categoryGroup = TemplateStudioCategory.GAMING,
                description = "Custom uploaded FPS montage preset",
                aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
                filterPreset = VideoFilterPreset.HIGH_CONTRAST,
                transition = ClipTransitionType.ZOOM_CUT,
                clipDurationsMs = listOf(1_600L, 1_600L, 2_000L),
                clipSpeeds = listOf(1.5f, 0.5f, 1.25f),
                introTitle = "CLUTCH MODE",
                subtitleCaption = "CUSTOM EDITION",
                textStyle = TextOverlayStyle.OUTLINE_BOLD,
                textAnimation = TextAnimationPreset.PULSE_GLOW,
                bpmSync = 136,
                isCustomUpload = true,
            )
            store.saveCustomTemplate(custom)
            val reloaded = store.loadCustomTemplates()
            assertEquals(1, reloaded.size)
            assertEquals(TextAnimationPreset.PULSE_GLOW, reloaded.first().textAnimation)
            assertEquals(ClipTransitionType.ZOOM_CUT, reloaded.first().transition)

            store.deleteCustomTemplate(custom.id)
            assertTrue(store.loadCustomTemplates().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun applyingTemplatePropagatesTextAnimationAndSerializesRoundtrip() {
        val preset = BuiltInStudioTemplates.presets.first { it.textAnimation == TextAnimationPreset.BOUNCE_POP }
        val starter = VideoTimelineEngine.createStarterProject()
        val applied = VideoTimelineEngine.applyTemplate(starter, preset, emptyList())

        assertEquals(TextAnimationPreset.BOUNCE_POP, applied.textOverlays.first().animationPreset)
        val json = VideoProjectSerializer.toJson(applied)
        val restored = VideoProjectSerializer.fromJson(json)
        assertNotNull(restored)
        assertEquals(TextAnimationPreset.BOUNCE_POP, restored!!.textOverlays.first().animationPreset)
    }
}
