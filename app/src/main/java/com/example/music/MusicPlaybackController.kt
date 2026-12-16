package com.example.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.MusicRepeatMode
import com.example.model.MusicTrack
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MusicPlaybackSnapshot(
    val activeTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val autoplayNext: Boolean = true,
    val errorMessage: String? = null,
)

class MusicPlaybackController(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val onTrackStarted: (MusicTrack) -> Unit,
    private val onPlaybackError: (String) -> Unit,
) {
    private val _state = MutableStateFlow(MusicPlaybackSnapshot())
    val state: StateFlow<MusicPlaybackSnapshot> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var pendingPlayRequest: Pair<MusicTrack, List<MusicTrack>>? = null
    private var lastReportedTrackId: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else syncProgressOnce()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update { it.copy(isBuffering = buffering) }
            syncProgressOnce()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            val matched = _state.value.queue.find { it.id == id }
            if (matched != null) {
                val fallbackDuration = matched.durationSec.toLong().coerceAtLeast(1L) * 1000L
                val playerDuration = mediaController?.duration?.takeIf { it > 0L } ?: fallbackDuration
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && !_state.value.autoplayNext) {
                    mediaController?.pause()
                }
                _state.update {
                    it.copy(
                        activeTrack = matched,
                        positionMs = 0L,
                        durationMs = playerDuration,
                        isPlaying = if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && !_state.value.autoplayNext) false else it.isPlaying,
                        errorMessage = null,
                    )
                }
                if (lastReportedTrackId != matched.id &&
                    !(reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && !_state.value.autoplayNext)
                ) {
                    lastReportedTrackId = matched.id
                    onTrackStarted(matched)
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> MusicRepeatMode.ONE
                Player.REPEAT_MODE_ALL -> MusicRepeatMode.ALL
                else -> MusicRepeatMode.OFF
            }
            _state.update { it.copy(repeatMode = mapped) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val msg = error.localizedMessage ?: "Unable to play this audio track"
            _state.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = msg) }
            onPlaybackError(msg)
        }
    }

    init {
        connectController()
    }

    private fun connectController() {
        val token = SessionToken(appContext, ComponentName(appContext, AMMusicPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    controller.volume = _state.value.volume
                    controller.repeatMode = toMedia3Repeat(_state.value.repeatMode)
                    controller.shuffleModeEnabled = _state.value.shuffleEnabled
                    controller.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
                    pendingPlayRequest?.let { (track, queue) ->
                        pendingPlayRequest = null
                        loadAndPlay(controller, track, queue)
                    }
                }.onFailure { err ->
                    onPlaybackError("Audio service unavailable: ${err.message ?: "init failed"}")
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun playTrack(track: MusicTrack, queue: List<MusicTrack>) {
        val effectiveQueue = queue.ifEmpty { listOf(track) }
            .let { list -> if (list.any { it.id == track.id }) list else listOf(track) + list }
        if (track.audioUrl.isNullOrBlank()) {
            onPlaybackError("Audio stream URL is missing for \"${track.title}\"")
            return
        }

        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = track to effectiveQueue
            _state.update {
                it.copy(
                    activeTrack = track,
                    queue = effectiveQueue,
                    isBuffering = true,
                    durationMs = track.durationSec.toLong().coerceAtLeast(1L) * 1000L,
                    positionMs = 0L,
                    errorMessage = null,
                )
            }
            if (controllerFuture?.isDone == true) connectController()
            return
        }

        loadAndPlay(controller, track, effectiveQueue)
    }

    fun togglePlayPause(fallbackTrack: MusicTrack? = null, queue: List<MusicTrack> = emptyList()) {
        val controller = mediaController
        val active = _state.value.activeTrack
        if (active == null && fallbackTrack != null) {
            playTrack(fallbackTrack, queue)
            return
        }
        if (controller == null) {
            if (active != null) {
                playTrack(active, _state.value.queue)
            }
            return
        }
        if (controller.mediaItemCount == 0 && active != null) {
            loadAndPlay(controller, active, _state.value.queue.ifEmpty { listOf(active) })
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun playNext() {
        val controller = mediaController
        val queue = _state.value.queue
        if (queue.isEmpty()) return
        if (controller != null && controller.mediaItemCount > 0) {
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            } else {
                val nextIndex = 0
                controller.seekTo(nextIndex, 0L)
                controller.play()
            }
            return
        }
        val currentIdx = queue.indexOfFirst { it.id == _state.value.activeTrack?.id }
        val nextTrack = queue.getOrElse((currentIdx + 1) % queue.size) { queue.first() }
        playTrack(nextTrack, queue)
    }

    fun playPrevious() {
        val controller = mediaController
        val queue = _state.value.queue
        if (queue.isEmpty()) return
        if (controller != null && controller.mediaItemCount > 0) {
            if (controller.currentPosition > 3_000L) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
            } else {
                controller.seekTo(queue.lastIndex.coerceAtLeast(0), 0L)
            }
            controller.play()
            return
        }
        val currentIdx = queue.indexOfFirst { it.id == _state.value.activeTrack?.id }.coerceAtLeast(0)
        val prevIdx = if (currentIdx - 1 < 0) queue.lastIndex else currentIdx - 1
        playTrack(queue[prevIdx], queue)
    }

    fun seekToMs(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        mediaController?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _state.update { it.copy(volume = clamped) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            MusicRepeatMode.OFF -> MusicRepeatMode.ALL
            MusicRepeatMode.ALL -> MusicRepeatMode.ONE
            MusicRepeatMode.ONE -> MusicRepeatMode.OFF
        }
        mediaController?.repeatMode = toMedia3Repeat(next)
        _state.update { it.copy(repeatMode = next) }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        mediaController?.setPlaybackParameters(PlaybackParameters(clamped))
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        _state.update { it.copy(autoplayNext = enabled) }
    }

    fun skipToQueueIndex(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        val target = queue[index]
        val controller = mediaController
        if (controller != null && index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.play()
            _state.update {
                it.copy(
                    activeTrack = target,
                    positionMs = 0L,
                    durationMs = target.durationSec.toLong().coerceAtLeast(1L) * 1000L,
                    errorMessage = null,
                )
            }
            if (lastReportedTrackId != target.id) {
                lastReportedTrackId = target.id
                onTrackStarted(target)
            }
            startProgressPolling()
            return
        }
        playTrack(target, queue)
    }

    fun playShuffled(tracks: List<MusicTrack>) {
        val playable = tracks.filter { !it.audioUrl.isNullOrBlank() }
        if (playable.isEmpty()) {
            onPlaybackError("No playable tracks in this list.")
            return
        }
        val shuffled = playable.shuffled()
        mediaController?.shuffleModeEnabled = true
        _state.update { it.copy(shuffleEnabled = true) }
        val first = shuffled.first()
        val controller = mediaController
        if (controller == null) {
            playTrack(first, shuffled)
        } else {
            loadAndPlay(controller, first, shuffled, toggleIfSame = false)
        }
    }

    fun playNextInQueue(track: MusicTrack): Boolean {
        if (track.audioUrl.isNullOrBlank()) {
            onPlaybackError("Audio stream URL is missing for \"${track.title}\"")
            return false
        }
        val currentQueue = _state.value.queue.toMutableList()
        if (_state.value.activeTrack == null || currentQueue.isEmpty()) {
            playTrack(track, listOf(track))
            return true
        }
        val activeId = _state.value.activeTrack?.id
        if (activeId == track.id) return false

        val controller = mediaController
        val existingIdx = currentQueue.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            currentQueue.removeAt(existingIdx)
            if (controller != null && existingIdx in 0 until controller.mediaItemCount) {
                controller.removeMediaItem(existingIdx)
            }
        }
        val activeIdx = currentQueue.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        val insertIdx = (activeIdx + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertIdx, track)
        if (controller != null) {
            val safeInsert = insertIdx.coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(safeInsert, toMediaItem(track))
        }
        _state.update { it.copy(queue = currentQueue) }
        return true
    }

    fun addToQueue(track: MusicTrack): Boolean {
        if (track.audioUrl.isNullOrBlank()) {
            onPlaybackError("Audio stream URL is missing for \"${track.title}\"")
            return false
        }
        val currentQueue = _state.value.queue.toMutableList()
        if (_state.value.activeTrack == null || currentQueue.isEmpty()) {
            playTrack(track, listOf(track))
            return true
        }
        if (currentQueue.any { it.id == track.id }) {
            return false
        }
        currentQueue.add(track)
        mediaController?.addMediaItem(toMediaItem(track))
        _state.update { it.copy(queue = currentQueue) }
        return true
    }

    fun removeFromQueue(index: Int): Boolean {
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return false
        val target = currentQueue[index]
        val isActive = _state.value.activeTrack?.id == target.id
        if (currentQueue.size <= 1 && isActive) {
            stopAndClear()
            return true
        }
        currentQueue.removeAt(index)
        val controller = mediaController
        if (controller != null && index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
        }
        if (isActive) {
            val nextIdx = index.coerceIn(0, currentQueue.lastIndex)
            val nextTrack = currentQueue[nextIdx]
            _state.update {
                it.copy(
                    queue = currentQueue,
                    activeTrack = nextTrack,
                    positionMs = 0L,
                    durationMs = nextTrack.durationSec.toLong().coerceAtLeast(1L) * 1000L,
                )
            }
            if (controller != null && nextIdx in 0 until controller.mediaItemCount) {
                controller.seekTo(nextIdx, 0L)
                controller.play()
            } else {
                playTrack(nextTrack, currentQueue)
            }
        } else {
            _state.update { it.copy(queue = currentQueue) }
        }
        return true
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int): Boolean {
        val currentQueue = _state.value.queue.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) {
            return false
        }
        val moved = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, moved)
        val controller = mediaController
        if (controller != null &&
            fromIndex in 0 until controller.mediaItemCount &&
            toIndex in 0 until controller.mediaItemCount
        ) {
            controller.moveMediaItem(fromIndex, toIndex)
        }
        _state.update { it.copy(queue = currentQueue) }
        return true
    }

    fun clearUpcomingQueue(): Boolean {
        val active = _state.value.activeTrack ?: return false
        val currentQueue = _state.value.queue
        if (currentQueue.size <= 1) return false
        val controller = mediaController
        if (controller != null && controller.mediaItemCount > 1) {
            val currentIdx = currentQueue.indexOfFirst { it.id == active.id }.coerceAtLeast(0)
            if (currentIdx + 1 < controller.mediaItemCount) {
                controller.removeMediaItems(currentIdx + 1, controller.mediaItemCount)
            }
            if (currentIdx > 0) {
                controller.removeMediaItems(0, currentIdx)
            }
        }
        _state.update { it.copy(queue = listOf(active)) }
        return true
    }

    fun syncCatalogUpdates(tracks: List<MusicTrack>) {
        val tracksById = tracks.associateBy { it.id }
        _state.update { cur ->
            val updatedActive = cur.activeTrack?.let { active -> tracksById[active.id] ?: active }
            val updatedQueue = cur.queue.mapNotNull { queued -> tracksById[queued.id] }
            cur.copy(
                activeTrack = updatedActive,
                queue = updatedQueue,
            )
        }
    }

    fun stopAndClear() {
        progressJob?.cancel()
        mediaController?.stop()
        mediaController?.clearMediaItems()
        lastReportedTrackId = null
        _state.update {
            it.copy(
                activeTrack = null,
                queue = emptyList(),
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                errorMessage = null,
            )
        }
    }

    fun release() {
        progressJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun loadAndPlay(
        controller: MediaController,
        track: MusicTrack,
        queue: List<MusicTrack>,
        toggleIfSame: Boolean = true,
    ) {
        val currentLoadedId = controller.currentMediaItem?.mediaId
        if (toggleIfSame && currentLoadedId == track.id && controller.mediaItemCount > 0) {
            if (!controller.isPlaying) {
                if (controller.playbackState == Player.STATE_ENDED) {
                    controller.seekTo(0L)
                }
                controller.play()
            } else {
                controller.pause()
            }
            return
        }

        val mediaItems = queue.filter { !it.audioUrl.isNullOrBlank() }.map { toMediaItem(it) }
        val startIndex = mediaItems.indexOfFirst { it.mediaId == track.id }.coerceAtLeast(0)
        if (mediaItems.isEmpty()) {
            onPlaybackError("No playable audio items found in queue.")
            return
        }

        _state.update {
            it.copy(
                activeTrack = track,
                queue = queue,
                positionMs = 0L,
                durationMs = track.durationSec.toLong().coerceAtLeast(1L) * 1000L,
                errorMessage = null,
            )
        }
        controller.volume = _state.value.volume
        controller.repeatMode = toMedia3Repeat(_state.value.repeatMode)
        controller.shuffleModeEnabled = _state.value.shuffleEnabled
        controller.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()

        if (lastReportedTrackId != track.id) {
            lastReportedTrackId = track.id
            onTrackStarted(track)
        }
        startProgressPolling()
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                syncProgressOnce()
                val playing = mediaController?.isPlaying == true
                if (!playing) break
                delay(180L)
            }
        }
    }

    private fun syncProgressOnce() {
        val controller = mediaController ?: return
        val activeFallbackDuration = (_state.value.activeTrack?.durationSec?.toLong() ?: 12L) * 1000L
        val rawDuration = controller.duration.takeIf { it > 0L } ?: activeFallbackDuration
        val pos = controller.currentPosition.coerceIn(0L, rawDuration.coerceAtLeast(1L))
        _state.update {
            it.copy(
                positionMs = pos,
                durationMs = rawDuration,
                isPlaying = controller.isPlaying,
            )
        }
    }

    private fun toMediaItem(item: MusicTrack): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.artist)
            .setAlbumTitle(item.albumName)
        if (!item.artworkUrl.isNullOrBlank()) {
            metadataBuilder.setArtworkUri(Uri.parse(item.artworkUrl))
        }
        return MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(Uri.parse(item.audioUrl.orEmpty()))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun toMedia3Repeat(mode: MusicRepeatMode): Int = when (mode) {
        MusicRepeatMode.OFF -> Player.REPEAT_MODE_OFF
        MusicRepeatMode.ALL -> Player.REPEAT_MODE_ALL
        MusicRepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }
}
