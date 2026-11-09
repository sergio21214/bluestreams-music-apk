package com.bluestreams.music.data.model

import com.google.gson.annotations.SerializedName

data class LibraryResponse(
    @SerializedName("artists") val artists: List<Artist>
)

/** Payload sent to `POST /music/history` to record a playback event. */
data class HistoryRequest(
    @SerializedName("mediaId") val mediaId: Long,
    @SerializedName("positionSeconds") val positionSeconds: Long,
    @SerializedName("completed") val completed: Boolean,
    @SerializedName("newSession") val newSession: Boolean
)

/** A YouTube / YouTube Music import job, as returned by the admin download API. */
data class DownloadJob(
    @SerializedName("id") val id: Int,
    @SerializedName("url") val url: String,
    @SerializedName("status") val status: String,
    @SerializedName("title") val title: String? = null,
    @SerializedName("artist") val artist: String? = null,
    @SerializedName("album") val album: String? = null,
    @SerializedName("youtubeId") val youtubeId: String? = null,
    @SerializedName("thumbnailUrl") val thumbnailUrl: String? = null,
    @SerializedName("durationSeconds") val durationSeconds: Int? = null,
    @SerializedName("outputPath") val outputPath: String? = null,
    @SerializedName("thumbnailPath") val thumbnailPath: String? = null,
    @SerializedName("errorMessage") val errorMessage: String? = null,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("startedAt") val startedAt: String? = null,
    @SerializedName("completedAt") val completedAt: String? = null
) {
    val isActive: Boolean
        get() = status == "QUEUED" || status == "DOWNLOADING" || status == "PROCESSING"
}

/** Payload sent to `POST /music/download`. */
data class DownloadRequest(
    @SerializedName("url") val url: String
)

/** Response from `POST /music/download` (a queued playlist or single job). */
data class DownloadResponse(
    @SerializedName("jobs") val jobs: List<DownloadJob>? = null,
    @SerializedName("playlist") val playlist: Boolean? = null,
    @SerializedName("total") val total: Int? = null
)

data class Artist(
    @SerializedName("name") val name: String,
    @SerializedName("albums") val albums: List<Album>
) {
    /** Best-effort cover image for the artist: artwork of a song that has a poster. */
    val coverUrl: String?
        get() = albums.firstNotNullOfOrNull { album ->
            album.coverUrl
        }
}

data class Album(
    @SerializedName("name") val name: String,
    @SerializedName("artwork") val artwork: String? = null,
    @SerializedName("tracks") val tracks: List<Track>
) {
    /**
     * Tracks ordered by [Track.trackNumber] (albums whose tracks carry no
     * track number keep their server order). Using this everywhere keeps the
     * list, the playlist, and the playback order consistent.
     */
    val sortedTracks: List<Track>
        get() = tracks.sortedWith(
            compareBy<Track> { it.trackNumber ?: Int.MAX_VALUE }
        )

    /** Cover for the album: its own artwork, else the first song that has a poster. */
    val coverUrl: String?
        get() = artwork ?: tracks.firstOrNull { it.poster != null }?.poster
}

data class Track(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String? = null,
    @SerializedName("filename") val filename: String = "",
    @SerializedName("artist") val artist: String? = null,
    @SerializedName("album") val album: String? = null,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("filePath") val filePath: String = "",
    @SerializedName("genre") val genre: String? = null,
    @SerializedName("poster") val poster: String? = null,
    @SerializedName("trackNumber") val trackNumber: Int? = null,
    @SerializedName("mediaType") val mediaType: String? = null,
    @SerializedName("folderName") val folderName: String? = null
) {
    /** Best-effort display title, falling back to the filename. */
    val displayTitle: String
        get() = title?.trim().takeIf { !it.isNullOrEmpty() }
            ?: filename.trim().takeIf { it.isNotEmpty() }
                ?.substringBeforeLast('.')
            ?: "Track ${id}"
}
