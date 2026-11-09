package com.bluestreams.music.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.bluestreams.music.MainActivity

/**
 * Foreground [MediaSessionService] that keeps music playing when the app is
 * backgrounded or the screen is locked. It exposes the shared [ExoPlayer] via
 * a [MediaSession], which drives the standard Android media notification
 * (track title, artist, transport controls) and lock-screen/media controls.
 */
class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        // Tapping the media notification / lock-screen control opens the app.
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Wrap the shared player (owned by PlayerProvider) in the session.
        // NOTE: we do NOT own the player, so we must not release it here.
        mediaSession = MediaSession.Builder(this, PlayerProvider.get().player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val player = mediaSession?.player
        // Stop the service (and playback) when the user swipes the app away,
        // but only if nothing is actively playing.
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // Release only the session wrapper, not the shared ExoPlayer which is
        // owned by PlayerProvider and still bound to the Compose UI.
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
