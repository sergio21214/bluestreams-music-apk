package com.bluestreams.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bluestreams.music.FeatureFlags
import com.bluestreams.music.R
import com.bluestreams.music.data.model.Album
import com.bluestreams.music.data.model.Artist
import com.bluestreams.music.data.model.Track
import com.bluestreams.music.data.network.ProfileHelper
import com.bluestreams.music.service.MediaConnection
import com.bluestreams.music.ui.components.AppBackground
import com.bluestreams.music.ui.components.GlassSurface
import com.bluestreams.music.ui.components.GradientPillButton
import com.bluestreams.music.ui.components.NowPlayingIndicator
import com.bluestreams.music.ui.components.SectionHeader
import com.bluestreams.music.ui.components.SoftPill
import com.bluestreams.music.ui.components.TrackArtwork
import com.bluestreams.music.ui.theme.BluePrimary
import com.bluestreams.music.ui.theme.BlueSecondary
import com.bluestreams.music.ui.theme.BlueTertiary
import com.bluestreams.music.ui.theme.CardBorder
import com.bluestreams.music.ui.theme.GradientEnd
import com.bluestreams.music.ui.theme.GradientStart
import com.bluestreams.music.ui.theme.Surface
import com.bluestreams.music.ui.theme.TextMuted
import com.bluestreams.music.ui.theme.TextSecondary
import com.bluestreams.music.ui.viewmodel.LibraryUiState
import com.bluestreams.music.ui.viewmodel.LibraryViewModel

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    username: String,
    onLogout: () -> Unit,
    onDownloadMusic: () -> Unit,
    onManageUsers: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val genres by viewModel.genres.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    var selectedArtist by remember { mutableStateOf<Artist?>(null) }
    var selectedAlbum by remember { mutableStateOf<Album?>(null) }
    var showDebugMenu by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val debugContext = LocalContext.current.applicationContext
    val navigateToAlbum by viewModel.navigateToAlbum.collectAsState()
    val navigateToArtist by viewModel.navigateToArtist.collectAsState()

    LaunchedEffect(navigateToAlbum, uiState) {
        val target = navigateToAlbum ?: return@LaunchedEffect
        val state = uiState
        if (state is LibraryUiState.Success) {
            state.artists
                .firstOrNull { it.name.equals(target.first, ignoreCase = true) }
                ?.let { artist ->
                    selectedArtist = artist
                    selectedAlbum = artist.albums.firstOrNull {
                        it.name.equals(target.second, ignoreCase = true)
                    }
                }
            viewModel.consumeNavigateToAlbum()
        }
    }

    LaunchedEffect(navigateToArtist, uiState) {
        val target = navigateToArtist ?: return@LaunchedEffect
        val state = uiState
        if (state is LibraryUiState.Success) {
            state.artists
                .firstOrNull { it.name.equals(target, ignoreCase = true) }
                ?.let { artist ->
                    selectedArtist = artist
                    selectedAlbum = null
                }
            viewModel.consumeNavigateToArtist()
        }
    }

    when (val state = uiState) {
        is LibraryUiState.Loading -> {
            AppBackground {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        is LibraryUiState.Error -> {
            AppBackground {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassSurface(modifier = Modifier.padding(24.dp)) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(state.message, color = TextSecondary)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Retry",
                                color = BlueTertiary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    viewModel.loadLibrary()
                                }
                            )
                        }
                    }
                }
            }
        }

        is LibraryUiState.Success -> {
            val allArtists = state.artists
            val artists = viewModel.filteredArtists(allArtists, searchQuery)

            val shuffleTracks: List<Track> = when {
                selectedAlbum != null -> selectedAlbum!!.sortedTracks
                selectedArtist != null ->
                    selectedArtist!!.albums.flatMap { it.sortedTracks }
                searchQuery.isNotBlank() ->
                    artists.flatMap { a ->
                        a.albums.flatMap { it.sortedTracks }
                    }
                else ->
                    allArtists.flatMap { a ->
                        a.albums.flatMap { it.sortedTracks }
                    }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                AppBackground {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clip(
                                            RoundedCornerShape(10.dp)
                                        )
                                    ) {
                                        if (FeatureFlags.isEnabled(
                                                debugContext,
                                                FeatureFlags.NEW_ICON
                                            )
                                        ) {
                                            Image(
                                                painter = painterResource(
                                                    id = R.drawable.logo
                                                ),
                                                contentDescription =
                                                    "BlueStreams logo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(
                                                        RoundedCornerShape(8.dp)
                                                    )
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }

                                        Column {
                                            Text(
                                                text = when {
                                                    selectedAlbum != null ->
                                                        selectedAlbum!!.name
                                                    selectedArtist != null ->
                                                        selectedArtist!!.name
                                                    else -> "Your Library"
                                                },
                                                maxLines = 1,
                                                overflow =
                                                    TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = when {
                                                    selectedAlbum != null ->
                                                        "Album"
                                                    selectedArtist != null ->
                                                        "Artist"
                                                    else ->
                                                        "BlueStreams music"
                                                },
                                                style =
                                                    MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                    }
                                },
                                navigationIcon = {
                                    val canGoBack =
                                        selectedAlbum != null || selectedArtist != null
                                    if (canGoBack) {
                                        IconButton(onClick = {
                                            when {
                                                selectedAlbum != null ->
                                                    selectedAlbum = null
                                                selectedArtist != null ->
                                                    selectedArtist = null
                                            }
                                        }) {
                                            Icon(
                                                imageVector =
                                                    Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back",
                                                tint = Color.White
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(onClick = {
                                        menuExpanded = true
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = "Menu",
                                            tint = Color.White
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = {
                                            menuExpanded = false
                                        }
                                    ) {
                                        Text(
                                            text = username,
                                            color = TextSecondary,
                                            style =
                                                MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(
                                                horizontal = 16.dp,
                                                vertical = 8.dp
                                            )
                                        )
                                        if (ProfileHelper.couldBeAdmin(
                                                debugContext
                                            )
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text("Manage users")
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onManageUsers()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text("Download music")
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onDownloadMusic()
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Diagnostics") },
                                            onClick = {
                                                menuExpanded = false
                                                showDebugMenu = true
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Logout") },
                                            onClick = {
                                                menuExpanded = false
                                                onLogout()
                                            }
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    titleContentColor = Color.White
                                )
                            )
                        }
                    ) { padding ->
                        if (showDebugMenu) {
                            DebugMenuDialog(
                                context = debugContext,
                                onDismiss = { showDebugMenu = false }
                            )
                        }

                        when {
                            selectedAlbum != null -> TrackList(
                                tracks = selectedAlbum!!.sortedTracks,
                                contentPadding = padding,
                                onPlayTrack = { track ->
                                    viewModel.playAlbum(
                                        artist = selectedArtist!!,
                                        album = selectedAlbum!!,
                                        startIndex =
                                            selectedAlbum!!.sortedTracks
                                                .indexOf(track)
                                    )
                                },
                                onPlayNext = { track ->
                                    MediaConnection.addToQueueNext(track)
                                }
                            )

                            selectedArtist != null -> AlbumList(
                                artist = selectedArtist!!,
                                contentPadding = padding,
                                onAlbumClick = { selectedAlbum = it }
                            )

                            else -> ArtistListRoot(
                                artists = artists,
                                genres = genres,
                                selectedGenre = selectedGenre,
                                searchQuery = searchQuery,
                                contentPadding = padding,
                                onSearchChange = {
                                    viewModel.setSearchQuery(it)
                                },
                                onClearSearch = {
                                    viewModel.setSearchQuery("")
                                },
                                onGenreSelect = {
                                    viewModel.selectGenre(it)
                                },
                                onArtistClick = { selectedArtist = it }
                            )
                        }
                    }
                }

                val hasTrack by MediaConnection.hasTrack.collectAsState()
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = 18.dp,
                            bottom = if (hasTrack) 98.dp else 20.dp
                        )
                        .size(60.dp)
                        .shadow(16.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(GradientStart, GradientEnd)
                            )
                        )
                        .clickable {
                            viewModel.playRandom(shuffleTracks)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Play random songs",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistListRoot(
    artists: List<Artist>,
    genres: List<String>,
    selectedGenre: String?,
    searchQuery: String,
    contentPadding: PaddingValues,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onGenreSelect: (String?) -> Unit,
    onArtistClick: (Artist) -> Unit
) {
    val albumCount = artists.sumOf { it.albums.size }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 6.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = "Your Library",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "${artists.size} artists · $albumCount albums",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search artists, albums, tracks...") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = onClearSearch) {
                            Icon(
                                Icons.Filled.Clear,
                                contentDescription = "Clear",
                                tint = TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BluePrimary,
                    unfocusedBorderColor = CardBorder,
                    focusedContainerColor = Surface.copy(alpha = 0.75f),
                    unfocusedContainerColor = Surface.copy(alpha = 0.75f),
                    cursorColor = BlueTertiary,
                    focusedLabelColor = BluePrimary,
                    unfocusedPlaceholderColor = TextMuted,
                    focusedPlaceholderColor = TextMuted
                )
            )
        }

        if (genres.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoftPill(
                        text = "All",
                        selected = selectedGenre == null,
                        onClick = { onGenreSelect(null) }
                    )
                    genres.forEach { genre ->
                        SoftPill(
                            text = genre,
                            selected = selectedGenre == genre,
                            onClick = { onGenreSelect(genre) }
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = selectedGenre?.let { "Artists · $it" } ?: "Artists",
                subtitle = "${artists.size} artists",
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
            )
        }

        if (artists.isEmpty()) {
            item {
                GlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No artists found", color = TextMuted)
                    }
                }
            }
        } else {
            items(artists, key = { it.name }) { artist ->
                ArtistRow(artist = artist) { onArtistClick(artist) }
            }
        }
    }
}

@Composable
private fun ArtistRow(artist: Artist, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface.copy(alpha = 0.72f))
            .border(1.dp, CardBorder, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(BluePrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            if (!artist.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artist.coverUrl,
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = BlueSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${artist.albums.size} albums",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(BluePrimary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open artist",
                tint = BlueSecondary
            )
        }
    }
}

@Composable
private fun AlbumList(
    artist: Artist,
    contentPadding: PaddingValues,
    onAlbumClick: (Album) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        url = artist.coverUrl,
                        size = 64.dp,
                        corner = 32.dp
                    )

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${artist.albums.size} albums",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        items(artist.albums, key = { it.name }) { album ->
            AlbumRow(album = album) { onAlbumClick(album) }
        }
    }
}

@Composable
private fun AlbumRow(album: Album, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface.copy(alpha = 0.7f))
            .border(1.dp, CardBorder, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(url = album.coverUrl, size = 58.dp, corner = 14.dp)

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${album.tracks.size} tracks",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open album",
            tint = TextMuted
        )
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    contentPadding: PaddingValues,
    onPlayTrack: (Track) -> Unit,
    onPlayNext: (Track) -> Unit
) {
    val currentTitle by MediaConnection.currentTitle.collectAsState()
    val currentArtist by MediaConnection.currentArtist.collectAsState()

    val headerTrack = tracks.firstOrNull()

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackArtwork(
                            url = headerTrack?.poster,
                            size = 92.dp,
                            corner = 20.dp
                        )

                        Spacer(Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headerTrack?.album ?: "Album",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = headerTrack?.artist
                                    ?: "Unknown artist",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BlueTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tracks.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GradientPillButton(
                            onClick = {
                                headerTrack?.let(onPlayTrack)
                            },
                            enabled = headerTrack != null
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Play",
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Tracks",
                subtitle = "Tap a song to play it",
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
            )
        }

        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val isCurrent =
                currentTitle.equals(track.displayTitle, ignoreCase = true) &&
                    (currentArtist.isBlank() ||
                        currentArtist.equals(
                            track.artist ?: "",
                            ignoreCase = true
                        ))

            TrackRow(
                track = track,
                position = index + 1,
                isCurrent = isCurrent,
                onClick = { onPlayTrack(track) },
                onPlayNext = { onPlayNext(track) }
            )
        }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    position: Int,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isCurrent) {
                    BluePrimary.copy(alpha = 0.12f)
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isCurrent) {
                NowPlayingIndicator()
            } else {
                Text(
                    text = position.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        TrackArtwork(
            url = track.poster,
            size = 46.dp,
            corner = 12.dp
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isCurrent) {
                    FontWeight.Bold
                } else {
                    FontWeight.Medium
                },
                color = if (isCurrent) BlueTertiary else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    track.artist?.takeIf { it.isNotBlank() },
                    track.genre?.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Song options",
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Play next") },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
            }
        }
    }
}

@Composable
private fun DebugMenuDialog(
    context: android.content.Context,
    onDismiss: () -> Unit
) {
    val ctx = context.applicationContext

    var history by remember {
        mutableStateOf(FeatureFlags.isEnabled(ctx, FeatureFlags.HISTORY))
    }
    var newIcon by remember {
        mutableStateOf(FeatureFlags.isEnabled(ctx, FeatureFlags.NEW_ICON))
    }

    @Composable
    fun flagSwitchRow(
        label: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Diagnostics") },
        text = {
            Column {
                Text(
                    text = "Feature toggles. Turn a feature off to isolate behavior.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Spacer(Modifier.height(8.dp))
                flagSwitchRow(
                    label = "History upload",
                    checked = history
                ) { on ->
                    history = on
                    FeatureFlags.setEnabled(ctx, FeatureFlags.HISTORY, on)
                }
                flagSwitchRow(
                    label = "New icon",
                    checked = newIcon
                ) { on ->
                    newIcon = on
                    FeatureFlags.setEnabled(ctx, FeatureFlags.NEW_ICON, on)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
