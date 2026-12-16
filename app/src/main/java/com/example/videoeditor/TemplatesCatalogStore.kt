package com.example.videoeditor

import com.example.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object TemplateUploadValidator {
    fun validate(
        title: String,
        description: String,
        introTitle: String,
        bpm: Int,
        clipsCount: Int,
        isRightsConfirmed: Boolean,
    ): String? {
        if (title.trim().length < 3) return "Template title must be at least 3 characters."
        if (description.trim().length < 6) return "Add a short description (at least 6 characters)."
        if (introTitle.trim().isEmpty()) return "Provide an intro title or animated text caption."
        if (bpm !in 50..220) return "BPM sync must be between 50 and 220."
        if (clipsCount !in 1..8) return "Clip slots must be between 1 and 8."
        if (!isRightsConfirmed) return "Please confirm you own or hold proper license rights for all template assets."
        return null
    }
}

object TemplatesCatalogFilter {
    fun filterTemplates(
        templates: List<StudioTemplatePreset>,
        favoriteIds: Set<String>,
        category: TemplateStudioCategory,
        query: String,
    ): List<StudioTemplatePreset> {
        val cleanQuery = query.trim().lowercase()
        val byCategory = when (category) {
            TemplateStudioCategory.ALL -> templates
            TemplateStudioCategory.TRENDING -> templates.filter {
                it.categoryGroup == TemplateStudioCategory.TRENDING || it.isTrending
            }.sortedByDescending { it.usesCount }
            TemplateStudioCategory.FAVORITES -> templates.filter { it.id in favoriteIds }
            TemplateStudioCategory.CUSTOM -> templates.filter { it.isCustomUpload }
            else -> templates.filter { it.categoryGroup == category }
        }

        if (cleanQuery.isEmpty()) return byCategory
        return byCategory.filter { tpl ->
            tpl.title.lowercase().contains(cleanQuery) ||
                tpl.description.lowercase().contains(cleanQuery) ||
                tpl.category.lowercase().contains(cleanQuery) ||
                tpl.filterPreset.displayName.lowercase().contains(cleanQuery) ||
                tpl.transition.label.lowercase().contains(cleanQuery) ||
                tpl.textAnimation.label.lowercase().contains(cleanQuery) ||
                tpl.introTitle.lowercase().contains(cleanQuery)
        }
    }
}

class LocalTemplatesCatalogStore(private val rootDir: File) {

    init {
        if (!rootDir.exists()) {
            rootDir.mkdirs()
        }
    }

    private val favoritesFile: File get() = File(rootDir, "favorites.json")
    private val customTemplatesFile: File get() = File(rootDir, "custom_templates.json")

    fun loadFavoriteIds(): Set<String> {
        if (!favoritesFile.exists()) return emptySet()
        return runCatching {
            val arr = JSONArray(favoritesFile.readText(Charsets.UTF_8))
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun toggleFavorite(templateId: String): Set<String> {
        val current = loadFavoriteIds().toMutableSet()
        if (!current.add(templateId)) {
            current.remove(templateId)
        }
        saveFavorites(current)
        return current
    }

    private fun saveFavorites(ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        favoritesFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    fun loadCustomTemplates(): List<StudioTemplatePreset> {
        if (!customTemplatesFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(customTemplatesFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    parseTemplate(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomTemplate(template: StudioTemplatePreset): List<StudioTemplatePreset> {
        val sanitized = template.copy(
            id = template.id.ifBlank { "tpl_custom_${UUID.randomUUID().toString().take(8)}" },
            isCustomUpload = true,
            category = template.categoryGroup.label,
        )
        val existing = loadCustomTemplates().filterNot { it.id == sanitized.id }
        val updated = listOf(sanitized) + existing
        writeCustomTemplates(updated)
        return updated
    }

    fun deleteCustomTemplate(templateId: String): List<StudioTemplatePreset> {
        val updated = loadCustomTemplates().filterNot { it.id == templateId }
        writeCustomTemplates(updated)
        return updated
    }

    private fun writeCustomTemplates(list: List<StudioTemplatePreset>) {
        val arr = JSONArray()
        list.forEach { tpl -> arr.put(serializeTemplate(tpl)) }
        customTemplatesFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    private fun serializeTemplate(t: StudioTemplatePreset): JSONObject {
        return JSONObject().apply {
            put("id", t.id)
            put("title", t.title)
            put("category", t.category)
            put("categoryGroup", t.categoryGroup.name)
            put("description", t.description)
            put("aspectRatio", t.aspectRatio.name)
            put("filterPreset", t.filterPreset.name)
            put("transition", t.transition.name)
            put("clipDurationsMs", JSONArray(t.clipDurationsMs))
            put("clipSpeeds", JSONArray(t.clipSpeeds.map { it.toDouble() }))
            put("introTitle", t.introTitle)
            put("subtitleCaption", t.subtitleCaption)
            put("textStyle", t.textStyle.name)
            put("textAnimation", t.textAnimation.name)
            put("bpmSync", t.bpmSync)
            put("previewRes", t.previewRes)
            put("coverMediaUri", t.coverMediaUri ?: JSONObject.NULL)
            put("preferredTrackId", t.preferredTrackId ?: JSONObject.NULL)
            put("usesCount", t.usesCount)
            put("uploaderHandle", t.uploaderHandle)
            put("isCustomUpload", t.isCustomUpload)
            put("isTrending", t.isTrending)
            put("isRightsConfirmed", t.isRightsConfirmed)
        }
    }

    private fun parseTemplate(obj: JSONObject): StudioTemplatePreset? {
        return runCatching {
            val durArr = obj.optJSONArray("clipDurationsMs") ?: JSONArray()
            val durations = buildList {
                for (i in 0 until durArr.length()) add(durArr.optLong(i, 2_200L))
            }.ifEmpty { listOf(2_200L, 2_200L, 2_200L) }

            val spdArr = obj.optJSONArray("clipSpeeds") ?: JSONArray()
            val speeds = buildList {
                for (i in 0 until spdArr.length()) add(spdArr.optDouble(i, 1.0).toFloat())
            }.ifEmpty { listOf(1f, 1f, 1f) }

            StudioTemplatePreset(
                id = obj.getString("id"),
                title = obj.optString("title", "Custom Cut"),
                category = obj.optString("category", "Trending"),
                categoryGroup = TemplateStudioCategory.entries.find {
                    it.name == obj.optString("categoryGroup")
                } ?: TemplateStudioCategory.TRENDING,
                description = obj.optString("description", ""),
                aspectRatio = VideoAspectRatio.entries.find {
                    it.name == obj.optString("aspectRatio")
                } ?: VideoAspectRatio.PORTRAIT_9_16,
                filterPreset = VideoFilterPreset.entries.find {
                    it.name == obj.optString("filterPreset")
                } ?: VideoFilterPreset.NOIR_35MM,
                transition = ClipTransitionType.entries.find {
                    it.name == obj.optString("transition")
                } ?: ClipTransitionType.CROSSFADE,
                clipDurationsMs = durations,
                clipSpeeds = speeds,
                introTitle = obj.optString("introTitle", "AM STUDIO"),
                subtitleCaption = obj.optString("subtitleCaption", "CUSTOM TEMPLATE"),
                textStyle = TextOverlayStyle.entries.find {
                    it.name == obj.optString("textStyle")
                } ?: TextOverlayStyle.CRIMSON_BANNER,
                textAnimation = TextAnimationPreset.entries.find {
                    it.name == obj.optString("textAnimation")
                } ?: TextAnimationPreset.FADE_UP,
                bpmSync = obj.optInt("bpmSync", 120),
                previewRes = obj.optInt("previewRes", R.drawable.img_feed_cinema),
                coverMediaUri = obj.optString("coverMediaUri").takeIf { !obj.isNull("coverMediaUri") && it.isNotBlank() },
                preferredTrackId = obj.optString("preferredTrackId").takeIf { !obj.isNull("preferredTrackId") && it.isNotBlank() },
                usesCount = obj.optInt("usesCount", 1),
                uploaderHandle = obj.optString("uploaderHandle", "@creator"),
                isCustomUpload = obj.optBoolean("isCustomUpload", true),
                isTrending = obj.optBoolean("isTrending", false),
                isRightsConfirmed = obj.optBoolean("isRightsConfirmed", true),
            )
        }.getOrNull()
    }
}
