package com.bluestreams.music.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bluestreams.music.data.model.Album
import com.bluestreams.music.data.model.Artist
import com.bluestreams.music.data.model.Track
import com.bluestreams.music.data.network.TokenStore
import com.bluestreams.music.data.repository.RepositoryProvider
import com.bluestreams.music.service.MediaConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Success(val artists: List<Artist>) : LibraryUiState
    data class Error(val message: String) : LibraryUiState
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val libraryRepository = RepositoryProvider.getLibraryRepository(application)

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _genres = MutableStateFlow<List<String>>(emptyList())
    val genres: StateFlow<List<String>> = _genres.asStateFlow()

    private val _selectedGenre = MutableStateFlow<String?>(null)
    val selectedGenre: StateFlow<String?> = _selectedGenre.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    /**
     * A pending "jump to this album in the library" request (artist name to
     * album name), set from outside the [LibraryScreen] (e.g. the now-playing
     * menu) and consumed once the screen has navigated to it.
     */
    private val _navigateToAlbum = MutableStateFlow<Pair<String, String>?>(null)
    val navigateToAlbum: StateFlow<Pair<String, String>?> = _navigateToAlbum.asStateFlow()

    /**
     * A pending "jump to this artist in the library" request, consumed once the
     * screen has navigated to the artist's album list.
     */
    private val _navigateToArtist = MutableStateFlow<String?>(null)
    val navigateToArtist: StateFlow<String?> = _navigateToArtist.asStateFlow()

    init {
        // Only auto-load if a session already exists (e.g. restored process).
        // After a fresh login, MainActivity triggers loadLibrary() explicitly so
        // the pre-login 401 never surfaces as a "stuck" library/error state.
        if (TokenStore.isLoggedIn(getApplication())) {
            loadLibrary()
            loadGenres()
        }
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _uiState.value = LibraryUiState.Loading
            libraryRepository.fetchLibrary(_selectedGenre.value).fold(
                onSuccess = { response ->
                    _uiState.value = LibraryUiState.Success(response.artists)
                },
                onFailure = { e ->
                    val msg = e.message ?: "Failed to load library"
                    if (msg.contains("401") && TokenStore.isLoggedIn(getApplication())) {
                        _sessionExpired.value = true
                        _uiState.value = LibraryUiState.Error("Session expired. Please log in again.")
                    } else {
                        _uiState.value = LibraryUiState.Error(msg)
                    }
                }
            )
        }
    }

    fun loadGenres() {
        viewModelScope.launch {
            _genres.value = libraryRepository.fetchGenres()
        }
    }

    /** Applies a genre filter and reloads the library from the server. */
    fun selectGenre(genre: String?) {
        if (_selectedGenre.value != genre) {
            _selectedGenre.value = genre
            loadLibrary()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /** Called after a session-expiry logout so the flag doesn't re-trigger. */
    fun acknowledgeSessionExpired() {
        _sessionExpired.value = false
    }

    /** The artists to show, filtered by the search query. */
    fun filteredArtists(artists: List<Artist>, query: String): List<Artist> {
        val q = query.trim()
        if (q.isEmpty()) return artists
        val lower = q.lowercase()
        return artists.filter { artist ->
            artist.name.lowercase().contains(lower) ||
                artist.albums.any { album ->
                    album.name.lowercase().contains(lower) ||
                        album.tracks.any { it.displayTitle.lowercase().contains(lower) }
                }
        }
    }

    /** Starts playback of an [album]'s tracks, continuing into the artist's next album. */
    fun playAlbum(artist: Artist, album: Album, startIndex: Int) {
        MediaConnection.playAlbumWithContinuation(
            tracks = album.sortedTracks,
            startIndex = startIndex,
            artistName = artist.name,
            albumOrder = artist.albums,
            albumIndex = artist.albums.indexOf(album)
        )
    }

    /** Plays a single [track]. */
    fun playTrack(track: Track) {
        MediaConnection.playSingle(track)
    }

    /** Plays [tracks] in random order, starting at the first one. */
    fun playRandom(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        MediaConnection.playTracks(tracks.shuffled(), 0)
    }

    /** Asks the library to open the album with [albumName] by [artistName]. */
    fun requestNavigateToAlbum(artistName: String, albumName: String) {
        if (artistName.isBlank()) return
        _navigateToAlbum.value = artistName to albumName
    }

    /** Clears a consumed navigation request so it doesn't re-trigger. */
    fun consumeNavigateToAlbum() {
        _navigateToAlbum.value = null
    }

    /** Asks the library to open [artistName]'s album list. */
    fun requestNavigateToArtist(artistName: String) {
        if (artistName.isBlank()) return
        _navigateToArtist.value = artistName
    }

    /** Clears a consumed artist navigation request so it doesn't re-trigger. */
    fun consumeNavigateToArtist() {
        _navigateToArtist.value = null
    }
}
