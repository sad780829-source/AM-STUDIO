package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabaseClient
import com.example.music.MusicCatalogHelper
import com.example.music.MusicUploadValidationInput
import com.example.music.MusicUploadValidationResult
import com.example.music.MusicUploadValidator
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

class AnimatedMusicPlayerTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val testKey = "sb_publishable_amstudio_player_test"
    private val testToken = "jwt_user_token_player"

    private var simulateMissingLyricsColumn = false
    private var lastCapturedBody: String? = null

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/rest/v1/music_tracks") { exchange ->
            val raw = exchange.requestBody.bufferedReader().readText()
            lastCapturedBody = raw
            val req = if (raw.isBlank()) JSONObject() else JSONObject(raw)

            if (simulateMissingLyricsColumn && req.has("lyrics")) {
                val errBody = """{"code":"PGRST204","message":"Could not find the 'lyrics' column of 'music_tracks'"}"""
                    .toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(400, errBody.size.toLong())
                exchange.responseBody.use { it.write(errBody) }
                return@createContext
            }

            val resp = JSONObject()
                .put("id", "trk_supa_101")
                .put("uploader_id", req.optString("uploader_id", "user-creator-1"))
                .put("title", req.optString("title", "Noir Skyline"))
                .put("artist_name", req.optString("artist_name", "AM Creator"))
                .put("album_name", req.optString("album_name", "Singles"))
                .put("category", req.optString("category", "Electronic"))
                .put("description", req.optString("description", ""))
                .put("bpm", req.optInt("bpm", 118))
                .put("duration_sec", req.optInt("duration_sec", 45))
                .put("audio_url", req.optString("audio_url", "https://cdn.example/track.mp3"))
                .put("license_type", req.optString("license_type", "ORIGINAL"))
                .put("is_rights_confirmed", true)
                .put("plays_count", 12)
                .put("release_year", 2026)
                .put("created_at", "2026-12-08T07:50:00Z")
                .put("lyrics", req.optString("lyrics", ""))

            val bytes = JSONArray().put(resp).toString().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }

        server.start()
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        client = SupabaseClient(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { testKey },
            keyKindProvider = { "Publishable Key" },
        )
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `1_parse_authorized_lyrics_supports_lrc_timestamps_and_plain_lines`() {
        val raw = """
            [00:00] Midnight tape rolling
            [00:04.50] Crimson light across the lens
            [00:09] Hold until dawn
        """.trimIndent()

        val parsed = MusicCatalogHelper.parseAuthorizedLyrics(raw)
        assertEquals(3, parsed.size)
        assertEquals(0L, parsed[0].timestampMs)
        assertEquals("Midnight tape rolling", parsed[0].text)
        assertEquals(4500L, parsed[1].timestampMs)
        assertEquals(9000L, parsed[2].timestampMs)

        assertEquals(0, MusicCatalogHelper.findActiveLyricIndex(parsed, 1200L, 12000L))
        assertEquals(1, MusicCatalogHelper.findActiveLyricIndex(parsed, 4600L, 12000L))
        assertEquals(2, MusicCatalogHelper.findActiveLyricIndex(parsed, 9500L, 12000L))

        val plain = MusicCatalogHelper.parseAuthorizedLyrics("First stanza line\nSecond stanza line")
        assertEquals(2, plain.size)
        assertEquals(0, MusicCatalogHelper.findActiveLyricIndex(plain, 2000L, 10000L))
        assertEquals(1, MusicCatalogHelper.findActiveLyricIndex(plain, 8000L, 10000L))
        assertTrue(MusicCatalogHelper.parseAuthorizedLyrics("   ").isEmpty())
    }

    @Test
    fun `2_upload_validator_enforces_authorized_lyrics_limit`() {
        val validInput = MusicUploadValidationInput(
            title = "Neon Tape",
            artistName = "Elena Vance",
            albumName = "Sessions",
            category = "Electronic",
            description = "Original synth stem",
            bpm = 118,
            audioUri = "content://media/audio/1",
            audioMimeType = "audio/mpeg",
            audioFileName = "neon.mp3",
            audioSizeBytes = 1024L,
            artworkUri = null,
            artworkMimeType = null,
            artworkSizeBytes = -1L,
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
            lyrics = "[00:00] Authorized studio lyrics",
        )
        assertEquals(MusicUploadValidationResult.Valid, MusicUploadValidator.validate(validInput))

        val oversized = validInput.copy(lyrics = "a".repeat(4001))
        val invalidResult = MusicUploadValidator.validate(oversized)
        assertTrue(invalidResult is MusicUploadValidationResult.Invalid)
    }

    @Test
    fun `3_supabase_music_track_persists_lyrics_and_falls_back_cleanly`() = runBlocking {
        simulateMissingLyricsColumn = false
        val created = client.createMusicTrack(
            accessToken = testToken,
            uploaderId = "user-creator-1",
            title = "Noir Skyline",
            artistName = "Elena Vance",
            albumName = "Nocturne Tape Loops",
            category = "Electronic",
            description = "Original",
            bpm = 120,
            durationSec = 45,
            audioUrl = "https://cdn.example/noir.mp3",
            artworkUrl = null,
            audioStoragePath = null,
            artworkStoragePath = null,
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
            lyrics = "[00:00] Red signal glow",
        ).getOrThrow()

        assertEquals("[00:00] Red signal glow", created.lyrics)

        val updated = client.updateMusicTrack(
            accessToken = testToken,
            trackId = created.id,
            title = "Noir Skyline (Edit)",
            artistName = "Elena Vance",
            albumName = "Nocturne Tape Loops",
            category = "Electronic",
            description = "Updated",
            bpm = 122,
            lyrics = "[00:02] Updated authorized line",
        ).getOrThrow()
        assertEquals("[00:02] Updated authorized line", updated.lyrics)

        // Verify graceful fallback when legacy Supabase schema lacks lyrics column
        simulateMissingLyricsColumn = true
        val fallbackUpdated = client.updateMusicTrack(
            accessToken = testToken,
            trackId = created.id,
            title = "Noir Skyline (Legacy DB)",
            artistName = "Elena Vance",
            albumName = "Nocturne Tape Loops",
            category = "Electronic",
            description = "Legacy fallback",
            bpm = 122,
            lyrics = "[00:00] Fallback test",
        ).getOrThrow()
        assertEquals("Noir Skyline (Legacy DB)", fallbackUpdated.title)
    }

    @Test
    fun `4_seed_tracks_have_authorized_lyrics_and_schema_declares_lyrics_column`() {
        val repo = DemoStudioRepository()
        assertTrue(repo.musicTracks.value.all { it.lyrics.isNotBlank() && it.isRightsConfirmed })

        val first = repo.musicTracks.value.first()
        repo.updateMusicTrackMetadata(
            trackId = first.id,
            title = first.title,
            artist = first.artist,
            albumName = first.albumName,
            genre = first.genre,
            description = first.description,
            bpm = first.bpm,
            lyrics = "[00:00] Revised original lyrics",
        )
        val updated = repo.musicTracks.value.first { it.id == first.id }
        assertEquals("[00:00] Revised original lyrics", updated.lyrics)

        val schemaFile = listOf(File("supabase/schema.sql"), File("../supabase/schema.sql"))
            .firstOrNull { it.exists() }
        val sql = schemaFile?.readText().orEmpty()
        assertTrue("schema.sql should define lyrics column", sql.contains("lyrics text not null default ''"))
        assertTrue(
            "schema.sql should include alter table migration for lyrics",
            sql.contains("alter table public.music_tracks add column if not exists lyrics"),
        )
    }
}
