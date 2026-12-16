package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseParsers
import com.example.model.MusicPlaylist
import com.example.model.MusicTrack
import com.example.music.MusicUploadValidationInput
import com.example.music.MusicUploadValidationResult
import com.example.music.MusicUploadValidator
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

class SupabaseMusicPlatformTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val testKey = "sb_publishable_amstudio_music_test"
    private val testToken = "jwt_user_token_music"

    private var lastTrackCreateBody: String? = null
    private var lastTrackPatchBody: String? = null
    private var lastTrackDeleteQuery: String? = null
    private var lastFavoritePostBody: String? = null
    private var lastFavoriteDeleteQuery: String? = null
    private var lastPlaylistCreateBody: String? = null
    private var lastPlaylistTrackPostBody: String? = null
    private var lastRecentlyPlayedPostBody: String? = null

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/rest/v1/music_tracks") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastTrackCreateBody = raw
                    val req = JSONObject(raw)
                    val resp = JSONObject()
                        .put("id", "trk-uuid-777")
                        .put("uploader_id", req.optString("uploader_id"))
                        .put("title", req.optString("title"))
                        .put("artist_name", req.optString("artist_name"))
                        .put("album_name", req.optString("album_name", "Singles"))
                        .put("category", req.optString("category"))
                        .put("description", req.optString("description"))
                        .put("bpm", req.optInt("bpm", 120))
                        .put("duration_sec", req.optInt("duration_sec", 42))
                        .put("audio_url", req.optString("audio_url"))
                        .put("artwork_url", req.opt("artwork_url") ?: JSONObject.NULL)
                        .put("audio_storage_path", req.opt("audio_storage_path") ?: JSONObject.NULL)
                        .put("artwork_storage_path", req.opt("artwork_storage_path") ?: JSONObject.NULL)
                        .put("license_type", req.optString("license_type", "ORIGINAL"))
                        .put("is_rights_confirmed", req.optBoolean("is_rights_confirmed", false))
                        .put("plays_count", 0)
                        .put("uses_count", 0)
                        .put("release_year", 2026)
                        .put("is_trending", false)
                        .put("created_at", "2026-12-07T12:00:00Z")
                    val body = JSONArray().put(resp).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(201, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                "PATCH" -> {
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastTrackPatchBody = raw
                    val req = JSONObject(raw)
                    val resp = JSONObject()
                        .put("id", "trk-uuid-777")
                        .put("uploader_id", "user-creator-1")
                        .put("title", req.optString("title"))
                        .put("artist_name", req.optString("artist_name"))
                        .put("album_name", req.optString("album_name"))
                        .put("category", req.optString("category"))
                        .put("description", req.optString("description"))
                        .put("bpm", req.optInt("bpm", 122))
                        .put("duration_sec", 42)
                        .put("audio_url", "https://cdn.amstudio.test/audio/trk-uuid-777.mp3")
                        .put("license_type", "ORIGINAL")
                        .put("is_rights_confirmed", true)
                        .put("plays_count", 15)
                        .put("uses_count", 2)
                        .put("release_year", 2026)
                        .put("created_at", "2026-12-07T12:00:00Z")
                    val body = JSONArray().put(resp).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                "DELETE" -> {
                    lastTrackDeleteQuery = exchange.requestURI.query
                    val body = ByteArray(0)
                    exchange.sendResponseHeaders(204, -1)
                    exchange.responseBody.use { it.write(body) }
                }
                else -> {
                    val body = """
                        [
                          {
                            "id":"trk-uuid-777",
                            "uploader_id":"user-creator-1",
                            "title":"Crimson Signal",
                            "artist_name":"Sora",
                            "album_name":"Noir Stems",
                            "category":"Electronic",
                            "description":"Original analog modular recording",
                            "bpm":124,
                            "duration_sec":42,
                            "audio_url":"https://cdn.amstudio.test/audio/crimson.mp3",
                            "artwork_url":"https://cdn.amstudio.test/art/crimson.png",
                            "audio_storage_path":"user-creator-1/crimson.mp3",
                            "artwork_storage_path":"user-creator-1/crimson.png",
                            "license_type":"ORIGINAL",
                            "is_rights_confirmed":true,
                            "plays_count":18,
                            "uses_count":4,
                            "release_year":2026,
                            "is_trending":true,
                            "created_at":"2026-12-07T12:00:00Z"
                          }
                        ]
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/rpc/increment_music_play") { exchange ->
            val body = "19".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        server.createContext("/rest/v1/music_favorites") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    lastFavoritePostBody = exchange.requestBody.bufferedReader().readText()
                    exchange.sendResponseHeaders(201, -1)
                    exchange.responseBody.close()
                }
                "DELETE" -> {
                    lastFavoriteDeleteQuery = exchange.requestURI.query
                    exchange.sendResponseHeaders(204, -1)
                    exchange.responseBody.close()
                }
                else -> {
                    val body = """[{"track_id":"trk-uuid-777"},{"track_id":"trk_1"}]""".toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/music_recently_played") { exchange ->
            if (exchange.requestMethod == "POST") {
                lastRecentlyPlayedPostBody = exchange.requestBody.bufferedReader().readText()
                exchange.sendResponseHeaders(201, -1)
                exchange.responseBody.close()
            } else {
                val body = """[{"track_id":"trk-uuid-777"},{"track_id":"trk_2"},{"track_id":"trk-uuid-777"}]""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }

        server.createContext("/rest/v1/music_playlists") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastPlaylistCreateBody = raw
                    val req = JSONObject(raw)
                    val resp = JSONObject()
                        .put("id", "pl-uuid-101")
                        .put("owner_id", req.optString("owner_id"))
                        .put("title", req.optString("title"))
                        .put("description", req.optString("description"))
                        .put("is_public", false)
                        .put("created_at", "2026-12-07T12:10:00Z")
                    val body = JSONArray().put(resp).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(201, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                "DELETE" -> {
                    exchange.sendResponseHeaders(204, -1)
                    exchange.responseBody.close()
                }
                else -> {
                    val body = """
                        [
                          {
                            "id":"pl-uuid-101",
                            "owner_id":"user-creator-1",
                            "title":"Midnight Set",
                            "description":"High-contrast stems",
                            "is_public":false,
                            "created_at":"2026-12-07T12:10:00Z"
                          }
                        ]
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/music_playlist_tracks") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    lastPlaylistTrackPostBody = exchange.requestBody.bufferedReader().readText()
                    exchange.sendResponseHeaders(201, -1)
                    exchange.responseBody.close()
                }
                "DELETE" -> {
                    exchange.sendResponseHeaders(204, -1)
                    exchange.responseBody.close()
                }
                else -> {
                    val body = """[{"playlist_id":"pl-uuid-101","track_id":"trk-uuid-777","position":0}]""".toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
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
    fun `1_upload_validator_enforces_metadata_rights_and_file_limits`() {
        val baseValid = MusicUploadValidationInput(
            title = "Red Velvet Pulse",
            artistName = "AM Creator",
            albumName = "Studio Sessions",
            category = "Electronic",
            description = "Original modular synth groove.",
            bpm = 122,
            audioUri = "content://media/external/audio/123",
            audioMimeType = "audio/mpeg",
            audioFileName = "red_velvet.mp3",
            audioSizeBytes = 2_400_000L,
            artworkUri = "content://media/picker/image/9",
            artworkMimeType = "image/png",
            artworkSizeBytes = 650_000L,
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
        )
        assertTrue(MusicUploadValidator.validate(baseValid) is MusicUploadValidationResult.Valid)

        val noRights = MusicUploadValidator.validate(baseValid.copy(isRightsConfirmed = false))
        assertTrue(noRights is MusicUploadValidationResult.Invalid)
        assertTrue((noRights as MusicUploadValidationResult.Invalid).reason.contains("original, public-domain", ignoreCase = true))

        val badMime = MusicUploadValidator.validate(
            baseValid.copy(audioMimeType = "application/pdf", audioFileName = "score.pdf")
        )
        assertTrue(badMime is MusicUploadValidationResult.Invalid)

        val oversizedAudio = MusicUploadValidator.validate(
            baseValid.copy(audioSizeBytes = MusicUploadValidator.MAX_AUDIO_BYTES + 1L)
        )
        assertTrue(oversizedAudio is MusicUploadValidationResult.Invalid)

        val oversizedArt = MusicUploadValidator.validate(
            baseValid.copy(artworkSizeBytes = MusicUploadValidator.MAX_ARTWORK_BYTES + 1L)
        )
        assertTrue(oversizedArt is MusicUploadValidationResult.Invalid)

        val badBpm = MusicUploadValidator.validate(baseValid.copy(bpm = 15))
        assertTrue(badBpm is MusicUploadValidationResult.Invalid)
    }

    @Test
    fun `2_supabase_music_crud_favorites_recent_and_playlists_work`() = runBlocking {
        val created = client.createMusicTrack(
            accessToken = testToken,
            uploaderId = "user-creator-1",
            title = "Crimson Signal",
            artistName = "Sora",
            albumName = "Noir Stems",
            category = "Electronic",
            description = "Original analog modular recording",
            bpm = 124,
            durationSec = 42,
            audioUrl = "https://cdn.amstudio.test/audio/crimson.mp3",
            artworkUrl = "https://cdn.amstudio.test/art/crimson.png",
            audioStoragePath = "user-creator-1/crimson.mp3",
            artworkStoragePath = "user-creator-1/crimson.png",
            licenseType = "ORIGINAL",
            isRightsConfirmed = true,
        ).getOrThrow()

        assertEquals("trk-uuid-777", created.id)
        assertTrue(created.isRightsConfirmed)
        assertEquals("Crimson Signal", created.title)
        assertTrue(JSONObject(lastTrackCreateBody!!).getBoolean("is_rights_confirmed"))

        val updated = client.updateMusicTrack(
            accessToken = testToken,
            trackId = created.id,
            title = "Crimson Signal (VIP)",
            artistName = "Sora",
            albumName = "Noir Stems Vol. 2",
            category = "Minimal Techno",
            description = "Updated master mix",
            bpm = 126,
        ).getOrThrow()
        assertEquals("Crimson Signal (VIP)", updated.title)
        assertEquals(126, JSONObject(lastTrackPatchBody!!).getInt("bpm"))

        val tracks = client.fetchMusicTracks(testToken).getOrThrow()
        assertEquals(1, tracks.size)
        assertEquals("https://cdn.amstudio.test/audio/crimson.mp3", tracks.first().audioUrl)

        val playCount = client.incrementMusicPlay(testToken, created.id).getOrThrow()
        assertEquals(19, playCount)

        client.setMusicFavorite(testToken, "user-creator-1", created.id, isFavorite = true).getOrThrow()
        assertEquals(created.id, JSONObject(lastFavoritePostBody!!).getString("track_id"))
        client.setMusicFavorite(testToken, "user-creator-1", created.id, isFavorite = false).getOrThrow()
        assertTrue(lastFavoriteDeleteQuery!!.contains("track_id=eq.${created.id}"))

        val favIds = client.fetchMusicFavorites(testToken, "user-creator-1").getOrThrow()
        assertTrue("trk-uuid-777" in favIds)
        assertTrue("trk_1" in favIds)

        client.recordRecentlyPlayed(testToken, "user-creator-1", created.id).getOrThrow()
        assertEquals(created.id, JSONObject(lastRecentlyPlayedPostBody!!).getString("track_id"))
        val recents = client.fetchRecentlyPlayed(testToken, "user-creator-1").getOrThrow()
        assertEquals(listOf("trk-uuid-777", "trk_2"), recents)

        val playlist = client.createMusicPlaylist(testToken, "user-creator-1", "Midnight Set", "Noir").getOrThrow()
        assertEquals("pl-uuid-101", playlist.id)
        assertEquals("Midnight Set", JSONObject(lastPlaylistCreateBody!!).getString("title"))

        client.setPlaylistTrack(testToken, playlist.id, created.id, add = true, position = 0).getOrThrow()
        assertEquals(created.id, JSONObject(lastPlaylistTrackPostBody!!).getString("track_id"))

        val playlists = client.fetchMusicPlaylists(testToken).getOrThrow()
        assertEquals(1, playlists.size)
        assertEquals(listOf("trk-uuid-777"), playlists.first().trackIds)

        client.setPlaylistTrack(testToken, playlist.id, created.id, add = false).getOrThrow()
        client.deleteMusicPlaylist(testToken, playlist.id).getOrThrow()
        client.deleteMusicTrack(testToken, created.id).getOrThrow()
        assertTrue(lastTrackDeleteQuery!!.contains("id=eq.${created.id}"))
    }

    @Test
    fun `3_repository_music_favorites_recents_playlists_and_upload_lifecycle`() {
        val repo = DemoStudioRepository()
        val firstTrack = repo.musicTracks.value.first()

        // Favorite toggle syncs set & isSaved flag
        val wasFav = firstTrack.id in repo.favoriteTrackIds.value
        repo.toggleFavoriteTrack(firstTrack.id)
        assertEquals(!wasFav, firstTrack.id in repo.favoriteTrackIds.value)
        assertEquals(!wasFav, repo.musicTracks.value.first { it.id == firstTrack.id }.isSaved)

        // Recently played moves to front and increments playsCount
        val beforePlays = repo.musicTracks.value.first { it.id == "trk_4" }.playsCount
        repo.recordRecentlyPlayed("trk_4")
        assertEquals("trk_4", repo.recentlyPlayedTrackIds.value.first())
        assertEquals(beforePlays + 1, repo.musicTracks.value.first { it.id == "trk_4" }.playsCount)

        // Upload, playlist add, update, and remove cascades cleanly
        val uploaded = MusicTrack(
            id = "local_trk_test",
            title = "Velvet Monochrome",
            artist = "Elena Vance",
            genre = "Lo-Fi Noir",
            bpm = 96,
            durationSec = 45,
            usesCount = 0,
            isSaved = false,
            waveformSeed = 31,
            uploaderId = repo.currentUser.value.id,
            albumName = "Late Tape",
            description = "Creator original stem",
            audioUrl = "file:///tmp/velvet.wav",
            isRightsConfirmed = true,
            isNewRelease = true,
        )
        repo.addUploadedMusicTrack(uploaded)
        assertTrue(repo.musicTracks.value.any { it.id == "local_trk_test" })

        val plId = repo.createMusicPlaylist("Night Rotation", "Warm analog mixes")
        repo.addTrackToPlaylist(plId, "local_trk_test")
        assertTrue("local_trk_test" in repo.musicPlaylists.value.first { it.id == plId }.trackIds)

        repo.updateMusicTrackMetadata(
            trackId = "local_trk_test",
            title = "Velvet Monochrome (Edit)",
            artist = "Elena Vance",
            albumName = "Late Tape Deluxe",
            genre = "Electronic",
            description = "Updated description",
            bpm = 104,
        )
        val edited = repo.musicTracks.value.first { it.id == "local_trk_test" }
        assertEquals("Velvet Monochrome (Edit)", edited.title)
        assertEquals(104, edited.bpm)

        repo.removeUploadedMusicTrack("local_trk_test")
        assertFalse(repo.musicTracks.value.any { it.id == "local_trk_test" })
        assertFalse("local_trk_test" in repo.musicPlaylists.value.first { it.id == plId }.trackIds)

        repo.deleteMusicPlaylist(plId)
        assertFalse(repo.musicPlaylists.value.any { it.id == plId })

        // Verify realtime parser & snapshot
        val parsed = SupabaseParsers.parseMusicTrack(
            JSONObject(
                """
                {
                  "id":"rt-trk-1",
                  "uploader_id":"u-1",
                  "title":"Crimson Dawn",
                  "artist_name":"Sora",
                  "album_name":"Single",
                  "category":"Electronic",
                  "description":"Live synth",
                  "bpm":120,
                  "duration_sec":55,
                  "audio_url":"https://cdn.amstudio.test/rt.mp3",
                  "license_type":"CC_LICENSED",
                  "is_rights_confirmed":true,
                  "plays_count":10,
                  "uses_count":1,
                  "release_year":2026
                }
                """.trimIndent()
            )
        )
        assertEquals("Crimson Dawn", parsed.title)
        assertEquals("CC_LICENSED", parsed.licenseType)
        val mappedTrack = MusicTrack(
            id = parsed.id,
            title = parsed.title,
            artist = parsed.artistName,
            genre = parsed.category,
            bpm = parsed.bpm,
            durationSec = parsed.durationSec,
            usesCount = 0,
            isSaved = false,
            waveformSeed = 17,
            uploaderId = parsed.uploaderId,
            albumName = parsed.albumName,
            description = parsed.description,
            audioUrl = parsed.audioUrl,
            licenseType = parsed.licenseType,
            isRightsConfirmed = parsed.isRightsConfirmed,
            playsCount = parsed.playsCount,
            releaseYear = parsed.releaseYear,
        )
        repo.applySupabaseSnapshot(
            me = repo.currentUser.value,
            users = repo.users.value,
            posts = emptyList(),
            stories = emptyList(),
            conversations = emptyList(),
            uploadedTracks = listOf(mappedTrack),
            playlists = listOf(MusicPlaylist(id = "pl-1", ownerId = "u-1", title = "Synced", trackIds = listOf("rt-trk-1"))),
            favoriteTrackIds = setOf("rt-trk-1"),
            recentlyPlayedTrackIds = listOf("rt-trk-1"),
        )
        assertTrue(repo.musicTracks.value.any { it.id == "rt-trk-1" && it.isSaved })
        repo.signOut()
        assertFalse(repo.musicTracks.value.any { it.id == "rt-trk-1" })
    }

    @Test
    fun `4_supabase_schema_defines_music_tables_rls_buckets_and_preserves_existing_tables`() {
        val candidates = listOf(
            File("supabase/schema.sql"),
            File("../supabase/schema.sql"),
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected supabase/schema.sql to exist", schemaFile)
        val sql = schemaFile!!.readText()

        // Preserve pre-existing tables
        assertTrue(sql.contains("create table if not exists public.profiles"))
        assertTrue(sql.contains("create table if not exists public.posts"))
        assertTrue(sql.contains("create table if not exists public.stories"))
        assertTrue(sql.contains("create table if not exists public.messages"))
        assertTrue(sql.contains("create table if not exists public.call_sessions"))
        assertTrue(sql.contains("create table if not exists public.call_signals"))

        // Music platform tables, RLS, RPC, realtime & storage buckets
        assertTrue(sql.contains("create table if not exists public.music_tracks"))
        assertTrue(sql.contains("create table if not exists public.music_favorites"))
        assertTrue(sql.contains("create table if not exists public.music_recently_played"))
        assertTrue(sql.contains("create table if not exists public.music_playlists"))
        assertTrue(sql.contains("create table if not exists public.music_playlist_tracks"))
        assertTrue(sql.contains("alter table public.music_tracks enable row level security"))
        assertTrue(sql.contains("is_rights_confirmed = true"))
        assertTrue(sql.contains("music_tracks_insert_own"))
        assertTrue(sql.contains("music_tracks_update_own"))
        assertTrue(sql.contains("music_tracks_delete_own"))
        assertTrue(sql.contains("public.increment_music_play"))
        assertTrue(sql.contains("alter publication supabase_realtime add table public.music_tracks"))
        assertTrue(sql.contains("am-music-audio"))
        assertTrue(sql.contains("am-music-art"))
    }
}
