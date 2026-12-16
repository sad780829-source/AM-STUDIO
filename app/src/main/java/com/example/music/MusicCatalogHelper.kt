package com.example.music

import com.example.model.CreatorUser
import com.example.model.LyricLine
import com.example.model.MusicAlbum
import com.example.model.MusicArtistProfile
import com.example.model.MusicTrack

object MusicCatalogHelper {

    fun trendingScore(track: MusicTrack): Long {
        return track.playsCount.toLong() + (track.usesCount.toLong() / 2L) + if (track.isTrending) 250L else 0L
    }

    fun rankTrendingTracks(
        tracks: List<MusicTrack>,
        category: String = "All",
        query: String = "",
    ): List<MusicTrack> {
        val cleanQuery = query.trim().lowercase()
        return tracks
            .filter { category == "All" || it.genre.equals(category, ignoreCase = true) }
            .filter {
                cleanQuery.isEmpty() ||
                    it.title.lowercase().contains(cleanQuery) ||
                    it.artist.lowercase().contains(cleanQuery) ||
                    it.albumName.lowercase().contains(cleanQuery) ||
                    it.genre.lowercase().contains(cleanQuery)
            }
            .sortedWith(
                compareByDescending<MusicTrack> { trendingScore(it) }
                    .thenByDescending { it.playsCount }
                    .thenByDescending { it.createdAtMillis }
            )
    }

    fun rankNewReleases(
        tracks: List<MusicTrack>,
        category: String = "All",
        query: String = "",
    ): List<MusicTrack> {
        val cleanQuery = query.trim().lowercase()
        return tracks
            .filter { category == "All" || it.genre.equals(category, ignoreCase = true) }
            .filter {
                cleanQuery.isEmpty() ||
                    it.title.lowercase().contains(cleanQuery) ||
                    it.artist.lowercase().contains(cleanQuery) ||
                    it.albumName.lowercase().contains(cleanQuery) ||
                    it.genre.lowercase().contains(cleanQuery)
            }
            .filter { it.isNewRelease || it.createdAtMillis > 0L }
            .sortedByDescending { it.createdAtMillis }
    }

    fun buildAlbums(tracks: List<MusicTrack>): List<MusicAlbum> {
        return tracks
            .groupBy { it.albumName.trim().ifBlank { "Singles" } }
            .map { (albumTitle, albumTracks) ->
                val sorted = albumTracks.sortedByDescending { it.playsCount }
                val lead = sorted.first()
                MusicAlbum(
                    id = "alb_${albumTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}",
                    title = albumTitle,
                    artist = lead.artist,
                    releaseYear = lead.releaseYear,
                    genre = lead.genre,
                    artworkUrl = sorted.firstNotNullOfOrNull { it.artworkUrl },
                    artworkRes = sorted.firstNotNullOfOrNull { it.artworkRes },
                    tracks = sorted,
                )
            }
            .sortedByDescending { it.totalPlays }
    }

    fun buildArtists(
        tracks: List<MusicTrack>,
        users: List<CreatorUser>,
        currentUserId: String,
    ): List<MusicArtistProfile> {
        return tracks
            .groupBy { it.artist.trim().ifBlank { "AM Creator" } }
            .map { (artistName, artistTracks) ->
                val sortedTracks = artistTracks.sortedByDescending { it.playsCount }
                val linked = users.find { user ->
                    user.displayName.equals(artistName, ignoreCase = true) ||
                        user.id == sortedTracks.firstOrNull()?.uploaderId
                }
                MusicArtistProfile(
                    id = "art_${artistName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}",
                    name = artistName,
                    handle = linked?.handle ?: "@${artistName.lowercase().replace(Regex("[^a-z0-9]"), "")}",
                    bio = linked?.bio?.takeIf { it.isNotBlank() }
                        ?: "AM Studio Music Creator • ${sortedTracks.size} licensed studio releases",
                    avatarUrl = linked?.avatarUri ?: sortedTracks.firstNotNullOfOrNull { it.artworkUrl },
                    avatarRes = linked?.avatarRes ?: sortedTracks.firstNotNullOfOrNull { it.artworkRes },
                    isVerified = linked?.isVerified ?: true,
                    isFollowing = linked?.isFollowing ?: false,
                    linkedUserId = linked?.id?.takeIf { it != currentUserId },
                    followersCount = linked?.followersCount ?: (sortedTracks.sumOf { it.playsCount } / 25).coerceAtLeast(12),
                    tracks = sortedTracks,
                    totalPlays = sortedTracks.sumOf { it.playsCount },
                )
            }
            .sortedByDescending { it.totalPlays }
    }

    fun findAlbumByName(albums: List<MusicAlbum>, albumName: String): MusicAlbum? {
        return albums.find { it.title.equals(albumName.trim(), ignoreCase = true) }
    }

    @JvmName("findAlbumByNameFromTracks")
    fun findAlbumByName(tracks: List<MusicTrack>, albumName: String): MusicAlbum? {
        return findAlbumByName(buildAlbums(tracks), albumName)
    }

    fun findArtistByName(artists: List<MusicArtistProfile>, artistName: String): MusicArtistProfile? {
        return artists.find { it.name.equals(artistName.trim(), ignoreCase = true) }
    }

    fun findArtistByName(
        tracks: List<MusicTrack>,
        users: List<CreatorUser>,
        currentUserId: String,
        artistName: String,
    ): MusicArtistProfile? {
        return findArtistByName(buildArtists(tracks, users, currentUserId), artistName)
    }

    fun formatTotalDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            "${hours}h ${mins}m"
        } else if (mins > 0) {
            "${mins}m ${secs}s"
        } else {
            "${secs}s"
        }
    }

    private val lrcLineRegex = Regex("""^\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)$""")

    fun parseAuthorizedLyrics(rawLyrics: String): List<LyricLine> {
        if (rawLyrics.isBlank()) return emptyList()
        return rawLyrics
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val match = lrcLineRegex.matchEntire(line)
                if (match != null) {
                    val mins = match.groupValues[1].toLongOrNull() ?: 0L
                    val secs = match.groupValues[2].toLongOrNull() ?: 0L
                    val frac = match.groupValues[3]
                    val millisPart = when (frac.length) {
                        0 -> 0L
                        1 -> (frac.toLongOrNull() ?: 0L) * 100L
                        2 -> (frac.toLongOrNull() ?: 0L) * 10L
                        else -> (frac.take(3).toLongOrNull() ?: 0L)
                    }
                    val totalMs = (mins * 60_000L) + (secs * 1_000L) + millisPart
                    val body = match.groupValues[4].trim().ifEmpty { "♪" }
                    LyricLine(timestampMs = totalMs, text = body)
                } else {
                    LyricLine(timestampMs = null, text = line)
                }
            }
            .toList()
    }

    fun findActiveLyricIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        durationMs: Long = 0L,
    ): Int {
        if (lines.isEmpty()) return -1
        val syncedIndices = lines.mapIndexedNotNull { idx, line ->
            line.timestampMs?.let { ts -> idx to ts }
        }
        if (syncedIndices.isNotEmpty()) {
            var activeIdx = syncedIndices.first().first
            for ((idx, ts) in syncedIndices) {
                if (ts <= positionMs + 150L) {
                    activeIdx = idx
                } else {
                    break
                }
            }
            return activeIdx
        }
        if (durationMs <= 0L) return 0
        val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 0.999f)
        return (progress * lines.size).toInt().coerceIn(0, lines.lastIndex)
    }
}
