package com.bluestreams.music.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.bluestreams.music.CrashStore
import com.bluestreams.music.FeatureFlags
import com.bluestreams.music.data.model.Album
import com.bluestreams.music.data.model.HistoryRequest
import com.bluestreams.music.data.model.Track
import com.bluestreams.music.data.network.NetworkModule
import com.bluestreams.music.data.network.ProfileHelper
import com.bluestreams.music.data.network.StreamUrlHelper
import com.bluestreams.music.data.network.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Bridges the [MusicPlaybackService]'s media session with the Compose UI.
 *
 * It connects a [MediaController] to the service — this controller binding is
 * what makes Media3 post the foreground media notification and expose lock-screen
 * / system media controls. Playback commands are sent through the controller,
 * and its state is mirrored into StateFlows the Now Playing UI observes.
 */
object MediaConnection : Player.Listener {

    private lateinit var appContext: Context

    @Volatile
    private var mediaController: MediaController? = null

    @Volatile
    private var controllerConnecting = false

    /** Playback requested before the controller finished connecting. */
    @Volatile
    private var pendingPlayback: PlaybackRequest? = null

    /**
     * Set while an album is playing so playback can continue into the artist's
     * next album once the current one finishes. Null for ad-hoc queues
     * (shuffle, single track, artist-wide mix).
     */
    @Volatile
    private var albumContext: AlbumContext? = null

    /** A queue to start, optionally linked to an artist/album continuation. */
    private data class PlaybackRequest(
        val tracks: List<Track>,
        val startIndex: Int,
        val albumContext: AlbumContext?
    )

    /** The artist whose albums are queued for continuous playback. */
    private data class AlbumContext(
        val artistName: String,
        val albums: List<Album>,
        val currentAlbumIndex: Int
    )

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _currentTitle = MutableStateFlow("")
    private val _currentArtist = MutableStateFlow("")
    private val _currentAlbum = MutableStateFlow("")
    private val _currentArtworkUrl = MutableStateFlow<String?>(null)
    private val _currentPositionMs = MutableStateFlow(0L)
    private val _currentDurationMs = MutableStateFlow(0L)
    private val _isPlaying = MutableStateFlow(false)
    private val _isBuffering = MutableStateFlow(false)
    private val _hasTrack = MutableStateFlow(false)
    private val _currentTrack = MutableStateFlow<Track?>(null)

    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()
    val currentArtist: StateFlow<String> = _currentArtist.asStateFlow()
    val currentAlbum: StateFlow<String> = _currentAlbum.asStateFlow()
    val currentArtworkUrl: StateFlow<String?> = _currentArtworkUrl.asStateFlow()
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()
    val currentDurationMs: StateFlow<Long> = _currentDurationMs.asStateFlow()
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()
    val hasTrack: StateFlow<Boolean> = _hasTrack.asStateFlow()

    /** The full [Track] currently loaded, so the UI can act on it (queue, navigation). */
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    // ---- Playback history tracking ----
    private val historyScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // MediaController must only be accessed from the main (application) thread,
    // so anything that queries it runs here.
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val historyTracks = mutableMapOf<Int, Track>()
    private var currentHistoryTrack: Track? = null
    private var currentHistoryPositionSec: Long = 0
    private var historySessionId = 0
    private var announcedHistorySessionId = 0
    private var lastPeriodicSaveMs = 0L
    private var lastRefreshAttemptMs = 0L
    @Volatile
    private var historyTimerStarted = false
    @Volatile
    private var tokenRefresherStarted = false

    private val HISTORY_SAVE_INTERVAL_MS = 15_000L

    fun init(context: Context) {
        appContext = context.applicationContext
        // Ensure the shared player is created so the service can wrap it.
        PlayerProvider.init(context)
        startHistoryTimer()
        startTokenRefresher()
    }

    /**
     * Background loop that posts periodic progress while a track is playing.
     * Runs on the main thread: it reads [MediaController.isPlaying] via the
     * mirrored [_isPlaying] state, and [recordHistoryProgress] reads live
     * position from the controller (main-thread only access).
     */
    private fun startHistoryTimer() {
        if (historyTimerStarted) return
        historyTimerStarted = true
        mainScope.launch {
            while (true) {
                delay(HISTORY_SAVE_INTERVAL_MS)
                if (!FeatureFlags.isEnabled(appContext, FeatureFlags.HISTORY)) continue
                if (currentHistoryTrack != null && historySessionId > 0 &&
                    _isPlaying.value
                ) {
                    recordHistoryProgress()
                }
            }
        }
    }

    /**
     * Keeps the access token fresh so stream requests never 401 mid-playback
     * (the media OkHttp client has no 401 retry). Refreshes when the JWT is
     * within 10 minutes of expiring.
     */
    private fun startTokenRefresher() {
        if (tokenRefresherStarted) return
        tokenRefresherStarted = true
        historyScope.launch {
            while (true) {
                maybeRefreshToken()
                delay(3 * 60_000L)
            }
        }
    }

    private fun maybeRefreshToken() {
        val ctx = appContext
        if (!TokenStore.isLoggedIn(ctx)) return
        val token = TokenStore.getToken(ctx) ?: return
        val exp = ProfileHelper.decodeExpiration(token)
        val nowMs = System.currentTimeMillis()
        val shouldRefresh = if (exp != null) {
            val secondsUntilExpiry = exp - nowMs / 1000
            secondsUntilExpiry < 600
        } else {
            // No readable `exp` claim: fall back to a wall-clock refresh so the
            // media client's token never goes stale mid-playback.
            nowMs - lastRefreshAttemptMs > 45 * 60_000L
        }
        if (shouldRefresh) {
            lastRefreshAttemptMs = nowMs
            historyScope.launch { NetworkModule.refreshOrReLogin(ctx) }
        }
    }

    /** Starts the foreground service and connects a MediaController to it. */
    fun startService() {
        val intent = Intent(appContext, MusicPlaybackService::class.java)
        ContextCompat.startForegroundService(appContext, intent)
        connectController()
    }

    fun stopService() {
        appContext.stopService(Intent(appContext, MusicPlaybackService::class.java))
    }

    private fun connectController() {
        if (mediaController != null || controllerConnecting) return
        controllerConnecting = true

        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, MusicPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        future.addListener({
            try {
                val controller = future.get()
                controller.addListener(this)
                mediaController = controller
                controllerConnecting = false
                _connected.value = true
                syncFromController(controller)
                // Flush any playback request that arrived while we were connecting.
                val pending = pendingPlayback
                pendingPlayback = null
                if (pending != null) {
                    albumContext = pending.albumContext
                    executePlayback(pending.tracks, pending.startIndex)
                }
            } catch (e: Exception) {
                controllerConnecting = false
                _connected.value = false
                pendingPlayback = null
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    /** Plays a queue of tracks via the controller, starting at [startIndex]. */
    fun playTracks(tracks: List<Track>, startIndex: Int) {
        startPlayback(PlaybackRequest(tracks, startIndex, albumContext = null))
    }

    /**
     * Plays an album and, once its last track ends, automatically continues
     * with the artist's next album.
     *
     * @param albumOrder all albums of the artist, in display order.
     * @param albumIndex index of [tracks]' album inside [albumOrder].
     */
    fun playAlbumWithContinuation(
        tracks: List<Track>,
        startIndex: Int,
        artistName: String,
        albumOrder: List<Album>,
        albumIndex: Int
    ) {
        val context = AlbumContext(artistName, albumOrder, albumIndex)
        startPlayback(PlaybackRequest(tracks, startIndex, context))
    }

    private fun startPlayback(request: PlaybackRequest) {
        albumContext = request.albumContext
        startService()
        val controller = mediaController
        if (controller == null) {
            // Controller still connecting; queue the request and flush when ready.
            pendingPlayback = request
            return
        }
        executePlayback(request.tracks, request.startIndex)
    }

    /**
     * Continues into the artist's next album after the current one finished.
     * Runs on the main thread (from [onPlaybackStateChanged]).
     */
    private fun advanceToNextAlbum() {
        val context = albumContext ?: return
        val albums = context.albums
        if (albums.isEmpty()) {
            albumContext = null
            return
        }
        // Look ahead for the next album that actually has tracks; wrap around
        // to the beginning so continuous playback never stops at the last album.
        var nextIndex = -1
        for (offset in 1..albums.size) {
            val idx = (context.currentAlbumIndex + offset) % albums.size
            if (albums[idx].sortedTracks.isNotEmpty()) {
                nextIndex = idx
                break
            }
        }
        if (nextIndex < 0) {
            albumContext = null
            return
        }
        val nextAlbum = albums[nextIndex]
        albumContext = context.copy(currentAlbumIndex = nextIndex)
        executePlayback(nextAlbum.sortedTracks, 0)
    }

    private fun executePlayback(tracks: List<Track>, startIndex: Int) {
        val controller = mediaController ?: return
        val mediaItems = tracks.map { track -> toMediaItem(track) }
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()

        // Remember which feature combination was active, in case the process
        // dies mid-playback (even via a native crash the Java handler can't see).
        CrashStore.writePlaybackFlags(appContext, FeatureFlags.snapshot(appContext))
        CrashStore.clear(appContext)

        // Start a new history session for this user-initiated play.
        historyTracks.clear()
        tracks.forEach { historyTracks[it.id] = it }
        historySessionId += 1
        currentHistoryTrack = tracks.getOrNull(startIndex)
        _currentTrack.value = currentHistoryTrack
        currentHistoryPositionSec = 0
        lastPeriodicSaveMs = 0
        maybeRefreshToken()
    }

    /** Builds the ExoPlayer [MediaItem] for a [track]. */
    private fun toMediaItem(track: Track): MediaItem {
        return MediaItem.Builder()
            .setUri(StreamUrlHelper.buildStreamUrl(track))
            .setMediaId(track.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.artist ?: track.displayTitle)
                    .setAlbumTitle(track.album ?: "")
                    .setArtworkUri(track.poster?.let { android.net.Uri.parse(it) })
                    .build()
            )
            .build()
    }

    /**
     * Inserts [track] to play immediately after the current one ("Play next"),
     * leaving the rest of the queue (and any album continuation) intact.
     */
    fun addToQueueNext(track: Track) {
        val controller = mediaController ?: return
        // Resolve metadata/history lookups for the queued track.
        historyTracks[track.id] = track
        val insertAt = (controller.currentMediaItemIndex + 1)
            .coerceIn(0, controller.mediaItemCount)
        controller.addMediaItem(insertAt, toMediaItem(track))
    }

    fun playSingle(track: Track) {
        playTracks(listOf(track), 0)
    }

    fun playPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun next() {
        mediaController?.seekToNextMediaItem()
    }

    fun previous() {
        mediaController?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
    }

    // ---- Player.Listener callbacks mirrored into state flows ----

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // Report the track we just left before moving on.
        val previous = currentHistoryTrack
        if (previous != null && historySessionId > 0) {
            val completed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                (previous.durationMs > 0 &&
                    currentHistoryPositionSec * 1000L >= previous.durationMs - 3000L)
            saveHistory(previous, currentHistoryPositionSec, completed, forcedPosition = false)
        }

        val meta = mediaItem?.mediaMetadata
        _currentTitle.value = meta?.title?.toString() ?: ""
        _currentArtist.value = meta?.artist?.toString() ?: ""
        _currentAlbum.value = meta?.albumTitle?.toString() ?: ""
        _currentArtworkUrl.value = meta?.artworkUri?.toString()
        _currentPositionMs.value = 0L

        currentHistoryTrack = mediaItem?.mediaId?.let { historyTracks[it.toIntOrNull()] }
        _currentTrack.value = currentHistoryTrack
        currentHistoryPositionSec = 0
        lastPeriodicSaveMs = 0
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        _isPlaying.value = isPlaying
        _hasTrack.value = isPlaying || (mediaController?.mediaItemCount ?: 0) > 0
        if (!isPlaying) {
            val track = currentHistoryTrack
            if (track != null && historySessionId > 0) {
                refreshHistoryPosition()
                val durationSec = track.durationMs / 1000
                val nearEnd = durationSec > 0 && currentHistoryPositionSec >= durationSec - 3
                if (currentHistoryPositionSec > 0 && !nearEnd) {
                    saveHistory(track, currentHistoryPositionSec, completed = false, forcedPosition = true)
                }
            }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        _isBuffering.value = playbackState == Player.STATE_BUFFERING
        syncFromController()
        if (playbackState == Player.STATE_ENDED) {
            val track = currentHistoryTrack
            if (track != null && historySessionId > 0) {
                refreshHistoryPosition()
                saveHistory(track, currentHistoryPositionSec, completed = true, forcedPosition = false)
            }
            currentHistoryTrack = null
            currentHistoryPositionSec = 0
            // Keep the artist's albums rolling when an album reaches its end.
            advanceToNextAlbum()
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        _isPlaying.value = false
    }

    override fun onEvents(player: Player, events: Player.Events) {
        syncFromController()
    }

    private fun syncFromController(controller: Player? = mediaController) {
        controller ?: return
        _currentPositionMs.value = controller.currentPosition.coerceAtLeast(0)
        val dur = controller.duration
        if (dur > 0) _currentDurationMs.value = dur
        if (controller.mediaItemCount > 0) _hasTrack.value = true

        // Keep the current Track in sync so queue/navigation actions have data
        // even right after (re)connecting.
        val currentId = controller.currentMediaItem?.mediaId?.toIntOrNull()
        _currentTrack.value = currentId?.let { historyTracks[it] }

        // Populate metadata on (re)connection so the now-playing bar shows the
        // currently loaded track even if no transition fires again.
        val meta = controller.mediaMetadata
        val title = meta.title?.toString()
        if (!title.isNullOrEmpty()) {
            _currentTitle.value = title
            _currentArtist.value = meta.artist?.toString() ?: ""
            _currentAlbum.value = meta.albumTitle?.toString() ?: ""
            _currentArtworkUrl.value = meta.artworkUri?.toString()
        }
        refreshHistoryPosition()
    }

    /** Polled from the UI to keep the progress bar moving smoothly. */
    fun updatePosition() {
        val c = mediaController ?: return
        _currentPositionMs.value = c.currentPosition.coerceAtLeast(0)
        val dur = c.duration
        if (dur > 0) _currentDurationMs.value = dur
        refreshHistoryPosition()
    }

    // ---- Playback history reporting (mirrors the web player's saveHistory) ----

    private fun refreshHistoryPosition() {
        val c = mediaController ?: return
        if (currentHistoryTrack != null) {
            currentHistoryPositionSec = c.currentPosition.coerceAtLeast(0) / 1000
        }
    }

    /** Posts periodic progress for the currently playing track. */
    private fun recordHistoryProgress() {
        val track = currentHistoryTrack ?: return
        refreshHistoryPosition()
        val durationSec = track.durationMs / 1000
        // Leave the last few seconds to the transition/end handlers so they can
        // report `completed` exactly once.
        if (durationSec > 0 && currentHistoryPositionSec >= durationSec - 3) return
        if (System.currentTimeMillis() - lastPeriodicSaveMs < HISTORY_SAVE_INTERVAL_MS) return
        lastPeriodicSaveMs = System.currentTimeMillis()
        saveHistory(track, currentHistoryPositionSec, completed = false, forcedPosition = false)
    }

    private fun saveHistory(
        track: Track,
        positionSeconds: Long,
        completed: Boolean,
        forcedPosition: Boolean
    ) {
        if (historySessionId == 0) return
        if (!FeatureFlags.isEnabled(appContext, FeatureFlags.HISTORY)) return
        val profileId = ProfileHelper.getProfileId(appContext) ?: return
        if (!forcedPosition && !completed && positionSeconds < 5) return
        val newSession = announcedHistorySessionId != historySessionId
        if (newSession) announcedHistorySessionId = historySessionId
        val request = HistoryRequest(
            mediaId = track.id.toLong(),
            positionSeconds = positionSeconds.coerceAtLeast(0),
            completed = completed,
            newSession = newSession
        )
        historyScope.launch {
            runCatching {
                NetworkModule.getApi(appContext).saveHistory(profileId, request)
            }
        }
    }
}
