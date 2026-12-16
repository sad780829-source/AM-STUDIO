package com.example

import com.example.data.DemoStudioRepository
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseParsers
import com.example.model.StoryReaction
import com.example.model.StoryViewer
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

class SupabaseStoriesAndVideosTest {

    private lateinit var server: HttpServer
    private lateinit var client: SupabaseClient
    private val testKey = "sb_publishable_amstudio_stories_videos_test"
    private val testToken = "jwt_user_token_xyz"

    private var lastStoryCreateBody: String? = null
    private var lastStoryViewUpsertBody: String? = null
    private var lastStoryReactionUpsertBody: String? = null
    private var lastStoryReactionDeleteQuery: String? = null
    private var lastPostCreateBody: String? = null
    private var lastShareRpcBody: String? = null
    private var lastLikeBody: String? = null
    private var lastCommentBody: String? = null
    private var lastFollowBody: String? = null

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        server.createContext("/rest/v1/stories") { exchange ->
            if (exchange.requestMethod == "POST") {
                lastStoryCreateBody = exchange.requestBody.bufferedReader().readText()
                val reqObj = JSONObject(lastStoryCreateBody!!)
                val respObj = JSONObject()
                    .put("id", "story-uuid-1")
                    .put("user_id", reqObj.optString("user_id"))
                    .put("media_url", reqObj.optString("media_url"))
                    .put("is_video", reqObj.optBoolean("is_video", false))
                    .put("caption", reqObj.optString("caption"))
                    .put("created_at", "2026-12-06T11:00:00Z")
                    .put("expires_at", "2026-12-07T11:00:00Z")
                val body = JSONArray().put(respObj).toString().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(201, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                val body = """
                    [
                      {
                        "id":"story-uuid-1",
                        "user_id":"user-creator",
                        "media_url":"https://cdn.example/am-stories/user-creator/clip.mp4",
                        "is_video":true,
                        "caption":"Midnight edit pass",
                        "created_at":"2026-12-06T11:00:00Z",
                        "expires_at":"2026-12-07T11:00:00Z"
                      }
                    ]
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }

        server.createContext("/rest/v1/story_views") { exchange ->
            if (exchange.requestMethod == "POST") {
                lastStoryViewUpsertBody = exchange.requestBody.bufferedReader().readText()
                exchange.sendResponseHeaders(201, -1)
            } else {
                val body = """
                    [
                      {
                        "story_id":"story-uuid-1",
                        "viewer_id":"user-follower-1",
                        "viewed_at":"2026-12-06T11:05:00Z"
                      }
                    ]
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }

        server.createContext("/rest/v1/story_reactions") { exchange ->
            when (exchange.requestMethod) {
                "POST" -> {
                    lastStoryReactionUpsertBody = exchange.requestBody.bufferedReader().readText()
                    exchange.sendResponseHeaders(201, -1)
                }
                "DELETE" -> {
                    lastStoryReactionDeleteQuery = exchange.requestURI.query
                    exchange.sendResponseHeaders(204, -1)
                }
                else -> {
                    val body = """
                        [
                          {
                            "id":"react-uuid-1",
                            "story_id":"story-uuid-1",
                            "user_id":"user-follower-1",
                            "emoji":"🔥",
                            "created_at":"2026-12-06T11:06:00Z"
                          }
                        ]
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
        }

        server.createContext("/rest/v1/posts") { exchange ->
            if (exchange.requestMethod == "POST") {
                lastPostCreateBody = exchange.requestBody.bufferedReader().readText()
                val reqObj = JSONObject(lastPostCreateBody!!)
                val respObj = JSONObject()
                    .put("id", "post-uuid-1")
                    .put("author_id", reqObj.optString("author_id"))
                    .put("caption", reqObj.optString("caption"))
                    .put("tags", reqObj.optJSONArray("tags") ?: JSONArray())
                    .put("media_url", reqObj.optString("media_url"))
                    .put("is_video", reqObj.optBoolean("is_video", true))
                    .put("duration_sec", reqObj.optInt("duration_sec", 15))
                    .put("music_track_id", reqObj.optString("music_track_id"))
                    .put("music_title", reqObj.optString("music_title"))
                    .put("filter_style", reqObj.optString("filter_style"))
                    .put("status", "PUBLISHED")
                    .put("shares_count", 0)
                    .put("created_at", "2026-12-06T11:00:00Z")
                val body = JSONArray().put(respObj).toString().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(201, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                val body = """
                    [
                      {
                        "id":"post-uuid-1",
                        "author_id":"user-creator",
                        "caption":"Noir skyline reel #tokyo #noir",
                        "tags":["tokyo","noir"],
                        "media_url":"https://cdn.example/am-media/user-creator/reel.mp4",
                        "is_video":true,
                        "duration_sec":18,
                        "music_track_id":"trk_1",
                        "music_title":"Midnight Asphalt • Elena Vance",
                        "filter_style":"35mm Noir",
                        "status":"PUBLISHED",
                        "shares_count":7,
                        "created_at":"2026-12-06T11:00:00Z"
                      }
                    ]
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }

        server.createContext("/rest/v1/rpc/increment_post_share") { exchange ->
            lastShareRpcBody = exchange.requestBody.bufferedReader().readText()
            val body = "8".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        server.createContext("/rest/v1/post_likes") { exchange ->
            lastLikeBody = exchange.requestBody.bufferedReader().readText()
            exchange.sendResponseHeaders(201, -1)
        }

        server.createContext("/rest/v1/post_comments") { exchange ->
            lastCommentBody = exchange.requestBody.bufferedReader().readText()
            val reqObj = JSONObject(lastCommentBody!!)
            val respObj = JSONObject()
                .put("id", "comment-uuid-1")
                .put("post_id", reqObj.optString("post_id"))
                .put("user_id", reqObj.optString("user_id"))
                .put("body", reqObj.optString("body"))
                .put("created_at", "2026-12-06T11:10:00Z")
            val body = JSONArray().put(respObj).toString().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(201, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        server.createContext("/rest/v1/follows") { exchange ->
            lastFollowBody = exchange.requestBody.bufferedReader().readText()
            exchange.sendResponseHeaders(201, -1)
        }

        server.start()
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        client = SupabaseClient(baseUrlProvider = { baseUrl }, apiKeyProvider = { testKey })
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun photoAndVideoStoryCreationAnd24HourExpiryParsing() = runBlocking {
        val videoStoryRes = client.createStory(
            accessToken = testToken,
            userId = "user-creator",
            caption = "Midnight edit pass",
            mediaUrl = "https://cdn.example/am-stories/user-creator/clip.mp4",
            isVideo = true,
        )
        assertTrue(videoStoryRes.isSuccess)
        val created = videoStoryRes.getOrThrow()
        assertTrue(created.isVideo)
        assertEquals(24 * 3600 * 1000L, created.expiresAtMillis - created.createdAtMillis)
        assertTrue(JSONObject(lastStoryCreateBody!!).getBoolean("is_video"))

        val photoStoryRes = client.createStory(
            accessToken = testToken,
            userId = "user-creator",
            caption = "Film contact sheet",
            mediaUrl = "https://cdn.example/am-stories/user-creator/frame.jpg",
            isVideo = false,
        )
        assertTrue(photoStoryRes.isSuccess)
        assertFalse(JSONObject(lastStoryCreateBody!!).getBoolean("is_video"))

        val activeStories = client.fetchActiveStories(testToken).getOrThrow()
        assertEquals(1, activeStories.size)
        assertTrue(activeStories.first().isVideo)
    }

    @Test
    fun storyViewerListRecordingFetchingAndRepositoryTracking() = runBlocking {
        val recRes = client.recordStoryView(testToken, "story-uuid-1", "user-follower-1")
        assertTrue(recRes.isSuccess)
        val payload = JSONObject(lastStoryViewUpsertBody!!)
        assertEquals("story-uuid-1", payload.getString("story_id"))
        assertEquals("user-follower-1", payload.getString("viewer_id"))

        val views = client.fetchStoryViews(testToken).getOrThrow()
        assertEquals(1, views.size)
        assertEquals("user-follower-1", views.first().viewerId)

        val repo = DemoStudioRepository()
        val targetStory = repo.stories.value.first { !it.isOwnStory }
        val beforeCount = targetStory.viewsCount
        repo.markStoryViewed(targetStory.id)
        val afterMark = repo.stories.value.first { it.id == targetStory.id }
        assertTrue(afterMark.isViewed)
        assertEquals(beforeCount + 1, afterMark.viewsCount)

        repo.appendRealtimeStoryViewer(
            storyId = targetStory.id,
            viewer = StoryViewer(
                userId = "user-live-9",
                displayName = "Elena Vance",
                handle = "@elena.sound",
                viewedAtLabel = "Just now",
            ),
        )
        val afterRealtime = repo.stories.value.first { it.id == targetStory.id }
        assertEquals(beforeCount + 2, afterRealtime.viewsCount)
        assertTrue(afterRealtime.viewers.any { it.userId == "user-live-9" })
    }

    @Test
    fun storyReactionsToggleAndRealtimeAppend() = runBlocking {
        val addRes = client.setStoryReaction(testToken, "story-uuid-1", "user-follower-1", "🔥", add = true)
        assertTrue(addRes.isSuccess)
        val addJson = JSONObject(lastStoryReactionUpsertBody!!)
        assertEquals("🔥", addJson.getString("emoji"))

        val removeRes = client.setStoryReaction(testToken, "story-uuid-1", "user-follower-1", "🔥", add = false)
        assertTrue(removeRes.isSuccess)
        assertNotNull(lastStoryReactionDeleteQuery)
        assertTrue(lastStoryReactionDeleteQuery!!.contains("story_id=eq.story-uuid-1"))

        val reactions = client.fetchStoryReactions(testToken).getOrThrow()
        assertEquals(1, reactions.size)
        assertEquals("🔥", reactions.first().emoji)

        val repo = DemoStudioRepository()
        val story = repo.stories.value.first { !it.isOwnStory }
        repo.reactToStory(story.id, "🎬")
        assertTrue(repo.stories.value.first { it.id == story.id }.reactions.any { it.emoji == "🎬" })
        // Toggle off same emoji
        repo.reactToStory(story.id, "🎬")
        assertFalse(
            repo.stories.value.first { it.id == story.id }.reactions.any {
                it.userId == repo.currentUser.value.id && it.emoji == "🎬"
            }
        )

        repo.appendRealtimeStoryReaction(
            storyId = story.id,
            reaction = StoryReaction(
                id = "sr-live-1",
                userId = "user-sora",
                displayName = "Sora",
                handle = "@sora.visuals",
                emoji = "⚡",
                timestampLabel = "Just now",
            ),
        )
        assertTrue(repo.stories.value.first { it.id == story.id }.reactions.any { it.emoji == "⚡" })
    }

    @Test
    fun shortVideoFeedCreationCommentsLikesFollowAndShareRpc() = runBlocking {
        val created = client.createPost(
            accessToken = testToken,
            authorId = "user-creator",
            caption = "Noir skyline reel #tokyo #noir",
            tags = listOf("tokyo", "noir"),
            mediaUrl = "https://cdn.example/am-media/user-creator/reel.mp4",
            isVideo = true,
            musicTrackId = "trk_1",
            musicTitle = "Midnight Asphalt • Elena Vance",
            templateName = null,
            filterStyle = "35mm Noir",
        ).getOrThrow()
        assertTrue(created.isVideo)
        assertEquals(listOf("tokyo", "noir"), created.tags)

        val feed = client.fetchPosts(testToken).getOrThrow()
        assertEquals(1, feed.size)
        assertEquals(7, feed.first().sharesCount)

        assertTrue(client.setPostLike(testToken, "post-uuid-1", "user-creator", like = true).isSuccess)
        assertEquals("post-uuid-1", JSONObject(lastLikeBody!!).getString("post_id"))

        val comment = client.addComment(testToken, "post-uuid-1", "user-creator", "Crisp frame!").getOrThrow()
        assertEquals("Crisp frame!", comment.body)

        assertTrue(client.setFollow(testToken, "user-me", "user-creator", follow = true).isSuccess)
        assertEquals("user-creator", JSONObject(lastFollowBody!!).getString("following_id"))

        val updatedShares = client.incrementPostShare(testToken, "post-uuid-1").getOrThrow()
        assertEquals(8, updatedShares)
        assertEquals("post-uuid-1", JSONObject(lastShareRpcBody!!).getString("target_post_id"))
    }

    @Test
    fun schemaSqlEnforcesStoryViewsReactionsRlsAndShareRpc() {
        val schemaFile = File("../supabase/schema.sql").takeIf { it.exists() }
            ?: File("supabase/schema.sql")
        assertTrue("supabase/schema.sql must exist", schemaFile.exists())
        val sql = schemaFile.readText()

        assertTrue(sql.contains("create table if not exists public.story_views"))
        assertTrue(sql.contains("alter table public.story_views enable row level security"))
        assertTrue(sql.contains("create policy \"story_views_select_owner_or_self\""))
        assertTrue(sql.contains("create table if not exists public.story_reactions"))
        assertTrue(sql.contains("alter table public.story_reactions enable row level security"))
        assertTrue(sql.contains("create or replace function public.increment_post_share(target_post_id uuid)"))
        assertTrue(sql.contains("grant execute on function public.increment_post_share(uuid) to authenticated"))
        assertTrue(sql.contains("'am-stories'"))
        assertTrue(sql.contains("'am-media'"))
        assertTrue(sql.contains("add table public.story_views"))
        assertTrue(sql.contains("add table public.story_reactions"))
    }
}
