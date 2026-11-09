package com.bluestreams.music.data.network

import com.bluestreams.music.data.model.Track

object StreamUrlHelper {

    private const val BASE_URL = "https://api.bluestreams.uk/"

    /**
     * Builds the playable stream URL for a [Track]. The audio is served from the
     * authenticated `/music/stream/{id}` endpoint (the `filePath` is an internal
     * server path and cannot be used directly as a URL).
     *
     * The `Authorization: Bearer <token>` header is added automatically by the
     * media [okhttp3.OkHttpClient] shared with ExoPlayer.
     */
    fun buildStreamUrl(track: Track): String {
        val filePath = track.filePath.trim()
        // If the filePath happens to already be an absolute http URL, use it directly.
        if (filePath.startsWith("http://") || filePath.startsWith("https://")) {
            return filePath
        }
        return "${BASE_URL}music/stream/${track.id}"
    }
}
