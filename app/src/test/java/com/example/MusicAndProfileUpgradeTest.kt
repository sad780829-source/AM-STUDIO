package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabaseClient
import com.example.model.CreatorUser
import com.example.model.MusicTrack
import com.example.music.MusicCatalogHelper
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

class MusicAndProfileUpgradeTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val testKey = "sb_publishable_amstudio_upgrade_test"
    private val testToken = "jwt_user_token_upgrade"

    private var lastUpsertSettingsBody: String? = null
    private var lastRecentDeleteQuery: String? = null

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/rest/v1/user_settings") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    val raw = exchange.requestBody.bufferedReader().readText()
                    lastUpsertSettingsBody = raw
                    val req = JSONObject(raw)
                    val resp = JSONObject()
                        .put("user_id", req.optString("user_id"))
                        .put("dark_theme", req.optBoolean("dark_theme", true))
                        .put("default_playback_speed", req.optDouble("default_playback_speed", 1.0))
                        .put("autoplay_next", req.optBoolean("autoplay_next", true))
                        .put("high_quality_audio", req.optBoolean("high_quality_audio", true))
                        .put("save_listening_history", req.optBoolean("save_listening_history", true))
                        .put("show_online_status", req.optBoolean("show_online_status", true))
                        .put("notify_likes_comments", req.optBoolean("notify_likes_comments", true))
                        .put("notify_followers", req.optBoolean("notify_followers", true))
                        .put("notify_messages_calls", req.optBoolean("notify_messages_calls", true))
                    val body = JSONArray().put(resp).toString().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                else -> {
                    val body = """
                        [
                          {
                            "user_id":"user-creator-1",
                            "dark_theme":false,
                            "default_playback_speed":1.25,
                            "autoplay_next":false,
                            "high_quality_audio":true,
                            "save_listening_history":false,
                            "show_online_status":false,
                            "notify_likes_comments":true,
                            "notify_followers":false,
                            "notify_messages_calls":true
                          }
                        ]
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/music_recently_played") { exchange ->
            if (exchange.requestMethod == "DELETE") {
                lastRecentDeleteQuery = exchange.requestURI.query
                exchange.sendResponseHeaders(204, -1)
                exchange.responseBody.close()
            } else {
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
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
    fun `1_music_catalog_helper_ranks_trending_builds_albums_and_artists`() {
        val tracks = listOf(
            MusicTrack(
                id = "t1",
                title = "Midnight Pulse",
                artist = "Sora",
                genre = "Electronic",
                bpm = 124,
                durationSec = 90,
                usesCount = 200,
                playsCount = 900,
                isTrending = true,
                albumName = "Noir Horizon",
                releaseYear = 2026,
                isNewRelease = true,
                createdAtMillis = 2000L,
            ),
            MusicTrack(
                id = "t2",
                title = "Rainy Analog",
                artist = "Sora",
                genre = "Electronic",
                bpm = 110,
                durationSec = 120,
                usesCount = 40,
                playsCount = 500,
                isTrending = false,
                albumName = "Noir Horizon",
                releaseYear = 2026,
                isNewRelease = true,
                createdAtMillis = 4000L,
            ),
            MusicTrack(
                id = "t3",
                title = "Velvet Acoustic",
                artist = "Mina",
                genre = "Acoustic",
                bpm = 88,
                durationSec = 150,
                usesCount = 60,
                playsCount = 1400,
                isTrending = true,
                albumName = "Pure Strings",
                releaseYear = 2025,
                isNewRelease = false,
                createdAtMillis = 1000L,
            ),
        )

        val rankedAll = MusicCatalogHelper.rankTrendingTracks(tracks)
        assertEquals(listOf("t3", "t1", "t2"), rankedAll.map { it.id })

        val rankedElec = MusicCatalogHelper.rankTrendingTracks(tracks, category = "Electronic")
        assertEquals(listOf("t1", "t2"), rankedElec.map { it.id })

        val rankedQuery = MusicCatalogHelper.rankTrendingTracks(tracks, query = "analog")
        assertEquals(listOf("t2"), rankedQuery.map { it.id })

        val newReleases = MusicCatalogHelper.rankNewReleases(tracks)
        assertEquals("t2", newReleases.first().id)

        val albums = MusicCatalogHelper.buildAlbums(tracks)
        assertEquals(2, albums.size)
        val noirAlbum = MusicCatalogHelper.findAlbumByName(albums, "Noir Horizon")
        assertNotNull(noirAlbum)
        assertEquals(210, noirAlbum!!.totalDurationSec)
        assertEquals(1400, noirAlbum.totalPlays)
        assertEquals("3m 30s", MusicCatalogHelper.formatTotalDuration(noirAlbum.totalDurationSec))

        val users = listOf(
            CreatorUser(
                id = "u_sora",
                handle = "@sora",
                displayName = "Sora",
                bio = "Analog electronic producer",
                followersCount = 12_400,
                followingCount = 180,
                postsCount = 1,
                isFollowing = true,
                isVerified = true,
            ),
        )
        val artists = MusicCatalogHelper.buildArtists(tracks, users, currentUserId = "user_me")
        val sora = MusicCatalogHelper.findArtistByName(artists, "Sora")
        assertNotNull(sora)
        assertEquals(12_400, sora!!.followersCount)
        assertEquals(1400, sora.totalPlays)
        assertTrue(sora.isFollowing)
        assertEquals("u_sora", sora.linkedUserId)
    }

    @Test
    fun `2_supabase_user_settings_upsert_fetch_and_clear_recently_played_work`() = runBlocking {
        val upserted = client.upsertUserSettings(
            accessToken = testToken,
            userId = "user-creator-1",
            darkTheme = false,
            defaultPlaybackSpeed = 1.25f,
            autoplayNext = false,
            highQualityAudio = true,
            saveListeningHistory = false,
            showOnlineStatus = false,
            notifyLikesComments = true,
            notifyFollowers = false,
            notifyMessagesCalls = true,
        ).getOrThrow()

        assertFalse(upserted.darkTheme)
        assertEquals(1.25f, upserted.defaultPlaybackSpeed, 0.001f)
        assertFalse(upserted.autoplayNext)
        assertFalse(upserted.saveListeningHistory)
        assertFalse(upserted.showOnlineStatus)

        val payload = JSONObject(lastUpsertSettingsBody!!)
        assertEquals(false, payload.getBoolean("dark_theme"))
        assertEquals(1.25, payload.getDouble("default_playback_speed"), 0.01)
        assertEquals(false, payload.getBoolean("autoplay_next"))
        assertEquals(true, payload.getBoolean("high_quality_audio"))
        assertEquals(false, payload.getBoolean("save_listening_history"))
        assertEquals(false, payload.getBoolean("show_online_status"))
        assertEquals(true, payload.getBoolean("notify_likes_comments"))
        assertEquals(false, payload.getBoolean("notify_followers"))
        assertEquals(true, payload.getBoolean("notify_messages_calls"))

        val fetched = client.fetchUserSettings(testToken, "user-creator-1").getOrThrow()
        assertNotNull(fetched)
        assertEquals(1.25f, fetched!!.defaultPlaybackSpeed, 0.001f)
        assertFalse(fetched.notifyFollowers)

        client.clearRecentlyPlayed(testToken, "user-creator-1").getOrThrow()
        assertNotNull(lastRecentDeleteQuery)
        assertTrue(lastRecentDeleteQuery!!.contains("user_id=eq.user-creator-1"))
    }

    @Test
    fun `3_repository_clear_recently_played_and_profile_update_propagation`() {
        val repo = DemoStudioRepository()

        repo.recordRecentlyPlayed("trk_3")
        assertEquals("trk_3", repo.recentlyPlayedTrackIds.value.first())

        repo.clearRecentlyPlayed()
        assertTrue(repo.recentlyPlayedTrackIds.value.isEmpty())

        repo.updateProfile(
            displayName = "Aria Noir",
            bio = "Updated studio director bio",
            isPrivate = true,
            avatarUri = "content://media/picker/avatar_99",
        )
        val me = repo.currentUser.value
        assertEquals("Aria Noir", me.displayName)
        assertTrue(me.isPrivateAccount)
        assertEquals("content://media/picker/avatar_99", me.avatarUri)
        val syncedInUsers = repo.users.value.find { it.id == me.id }
        assertNotNull(syncedInUsers)
        assertEquals("Aria Noir", syncedInUsers!!.displayName)
    }

    @Test
    fun `4_supabase_schema_includes_user_settings_table_and_rls_while_preserving_existing_tables`() {
        val schemaFile = listOf(
            File("supabase/schema.sql"),
            File("../supabase/schema.sql"),
        ).firstOrNull { it.exists() }
        assertNotNull("Expected supabase/schema.sql to exist", schemaFile)
        val sql = schemaFile!!.readText()

        assertTrue(sql.contains("create table if not exists public.user_settings"))
        assertTrue(sql.contains("default_playback_speed"))
        assertTrue(sql.contains("alter table public.user_settings enable row level security"))
        assertTrue(sql.contains("user_settings_own"))
        assertTrue(sql.contains("create table if not exists public.music_tracks"))
        assertTrue(sql.contains("create table if not exists public.music_recently_played"))
        assertTrue(sql.contains("create table if not exists public.profiles"))
    }
}
