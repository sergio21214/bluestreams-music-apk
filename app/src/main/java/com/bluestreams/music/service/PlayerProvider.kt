package com.bluestreams.music.service

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.bluestreams.music.data.model.Track
import com.bluestreams.music.data.network.NetworkModule
import com.bluestreams.music.data.network.StreamUrlHelper
import okhttp3.OkHttpClient

/**
 * Owns the [ExoPlayer] instance and exposes a [androidx.media3.common.Player]
 * for both the [MusicPlaybackService] and the Compose UI.
 *
 * The ExoPlayer is backed by an [OkHttpDataSource] built on top of the
 * authenticated [OkHttpClient] (which holds the session cookie jar), so
 * protected stream requests carry the login session automatically.
 */
class PlayerProvider private constructor(context: Context) {

    private val appContext = context.applicationContext

    // The OkHttp client holding the persistent cookie jar for the session.
    private val mediaHttpClient: OkHttpClient = NetworkModule.createMediaHttpClient(appContext)

    // OkHttp-backed data source factory that forwards the cookies to ExoPlayer.
    private val okHttpDataSourceFactory = OkHttpDataSource.Factory(mediaHttpClient)
        .setUserAgent("BlueStreams/1.0")

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(appContext).setDataSourceFactory(okHttpDataSourceFactory)
        )
        .build()
        .apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
        }

    /**
     * Replaces the current playlist with [tracks] and starts playback at
     * [startIndex].
     */
    fun playTracks(tracks: List<Track>, startIndex: Int) {
        val mediaItems = tracks.map { track ->
            MediaItem.Builder()
                .setUri(StreamUrlHelper.buildStreamUrl(track))
                .setMediaId(track.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.displayTitle)
                        .setArtist(track.artist ?: track.displayTitle)
                        .setAlbumTitle(track.album ?: "")
                        .build()
                )
                .build()
        }
        player.setMediaItems(mediaItems, startIndex, 0L)
        player.prepare()
        player.play()
    }

    fun playSingle(track: Track) {
        playTracks(listOf(track), 0)
    }

    companion object {
        @Volatile
        private var instance: PlayerProvider? = null

        fun init(context: Context): PlayerProvider {
            return instance ?: synchronized(this) {
                instance ?: PlayerProvider(context).also { instance = it }
            }
        }

        fun get(): PlayerProvider {
            return checkNotNull(instance) { "PlayerProvider not initialized" }
        }
    }
}
