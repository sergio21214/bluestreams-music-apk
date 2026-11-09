package com.bluestreams.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.bluestreams.music.data.network.TokenStore
import com.bluestreams.music.ui.components.NowPlayingBar
import com.bluestreams.music.ui.screens.AdminUsersScreen
import com.bluestreams.music.ui.screens.DownloadMusicScreen
import com.bluestreams.music.ui.screens.LibraryScreen
import com.bluestreams.music.ui.screens.LoginScreen
import com.bluestreams.music.ui.screens.NowPlayingScreen
import com.bluestreams.music.ui.theme.BlueStreamsTheme
import com.bluestreams.music.ui.viewmodel.AdminUsersViewModel
import com.bluestreams.music.ui.viewmodel.DownloadViewModel
import com.bluestreams.music.ui.viewmodel.LibraryViewModel
import com.bluestreams.music.ui.viewmodel.LoginViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    // Requests the POST_NOTIFICATIONS permission on Android 13+ so the media
    // notification and controls are shown.
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result ignored; Media3 handles being denied gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        requestNotificationPermission()

        // Remembered credentials enable automatic login on launch (fresh token
        // each time, avoiding any stale-token "stuck" state).
        val rememberedUsername = TokenStore.getStoredUsername(this)
        val rememberedPassword = TokenStore.getStoredPassword(this)
        val hasStoredCredentials = TokenStore.hasStoredCredentials(this)

        setContent {
            BlueStreamsTheme {
                var username by remember { mutableStateOf<String?>(rememberedUsername ?: null) }
                var isLoggedIn by remember { mutableStateOf(false) }
                var showNowPlaying by remember { mutableStateOf(false) }
                var showDownloads by remember { mutableStateOf(false) }
                var showManageUsers by remember { mutableStateOf(false) }

                val loginViewModel: LoginViewModel = viewModel()
                val libraryViewModel: LibraryViewModel = viewModel()
                val downloadViewModel: DownloadViewModel = viewModel()
                val adminUsersViewModel: AdminUsersViewModel = viewModel()

                // If the stored JWT expires (401 on any request), force log out.
                val sessionExpired by libraryViewModel.sessionExpired.collectAsState()
                val downloadSessionExpired by downloadViewModel.sessionExpired.collectAsState()
                val adminSessionExpired by adminUsersViewModel.sessionExpired.collectAsState()
                androidx.compose.runtime.LaunchedEffect(
                    sessionExpired, downloadSessionExpired, adminSessionExpired
                ) {
                    if ((sessionExpired || downloadSessionExpired || adminSessionExpired) && isLoggedIn) {
                        TokenStore.clear(this@MainActivity)
                        username = null
                        isLoggedIn = false
                        showNowPlaying = false
                        showDownloads = false
                        showManageUsers = false
                        loginViewModel.resetState()
                        libraryViewModel.acknowledgeSessionExpired()
                        downloadViewModel.acknowledgeSessionExpired()
                        adminUsersViewModel.acknowledgeSessionExpired()
                    }
                }

                // Show the previous crash's stack trace (if any) so it can be
                // reported without needing a USB cable / adb.
                CrashReportDialog(onClose = {
                    CrashStore.clear(this@MainActivity)
                })

                Box(modifier = Modifier.fillMaxSize()) {
                    if (!isLoggedIn) {
                        LoginScreen(
                            viewModel = loginViewModel,
                            initialUsername = rememberedUsername ?: "",
                            initialPassword = rememberedPassword ?: "",
                            autoLogin = hasStoredCredentials,
                            onLoginSuccess = { user ->
                                username = user
                                isLoggedIn = true
                                // Fresh library load now that the session exists.
                                libraryViewModel.loadLibrary()
                                libraryViewModel.loadGenres()
                            }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (showManageUsers) {
                                AdminUsersScreen(
                                    viewModel = adminUsersViewModel,
                                    onClose = { showManageUsers = false }
                                )
                            } else if (showDownloads) {
                                DownloadMusicScreen(
                                    viewModel = downloadViewModel,
                                    onClose = { showDownloads = false }
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LibraryScreen(
                                        viewModel = libraryViewModel,
                                        username = username ?: "",
                                        onLogout = {
                                            TokenStore.clear(this@MainActivity)
                                            loginViewModel.resetState()
                                            isLoggedIn = false
                                            username = null
                                            showNowPlaying = false
                                            showDownloads = false
                                            showManageUsers = false
                                        },
                                        onDownloadMusic = { showDownloads = true },
                                        onManageUsers = { showManageUsers = true }
                                    )
                                    // Persistent Now Playing bar pinned above the nav area.
                                    NowPlayingBar(
                                        onClick = { showNowPlaying = true },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                    )
                                }
                            }
                        }
                    }
                }

                // Full-screen now playing view opened from the bottom bar.
                if (showNowPlaying && isLoggedIn && !showDownloads && !showManageUsers) {
                    NowPlayingScreen(
                        onClose = { showNowPlaying = false },
                        onGoToAlbum = { artistName, albumName ->
                            libraryViewModel.requestNavigateToAlbum(artistName, albumName)
                        },
                        onGoToArtist = { artistName ->
                            libraryViewModel.requestNavigateToArtist(artistName)
                        }
                    )
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

/** Shows the last recorded crash report (if any) with copy / share buttons. */
@Composable
private fun CrashReportDialog(onClose: () -> Unit) {
    var report by remember { mutableStateOf<String?>(null) }
    var playbackFlags by remember { mutableStateOf<String?>(null) }
    val appContextLocal = LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        report = CrashStore.read(appContextLocal)
        if (report == null) {
            playbackFlags = CrashStore.readPlaybackFlags(appContextLocal)
        }
    }
    report?.let { text ->
        val clipboard = LocalClipboardManager.current
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { report = null; onClose() },
            title = { Text("App crashed earlier") },
            text = {
                Text(
                    text = text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .heightIn(max = 360.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(text))
                    report = null
                    onClose()
                }) {
                    Text("Copy to clipboard")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(send, "Share crash report"))
                }) {
                    Text("Share report")
                }
            }
        )
    } ?: playbackFlags?.let { flags ->
        // No Java crash recorded, but a playback session started and the process
        // never lived to report a clean end (likely a native crash or ANR that
        // Android's own dialog surfaced instead).
        AlertDialog(
            onDismissRequest = { playbackFlags = null; onClose() },
            title = { Text("Playback session ended unexpectedly") },
            text = {
                Text(
                    text = "The app stopped during a playback session.\n\n" +
                        "Features that were ACTIVE when playback started:\n$flags\n\n" +
                        "If Android showed a 'keeps stopping' dialog but no stack " +
                        "trace, the crash is native (not in app Java code). " +
                        "Please tell me which features above were 'on'.",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(onClick = {
                    playbackFlags = null
                    CrashStore.clearPlaybackFlags(appContextLocal)
                    onClose()
                }) {
                    Text("OK")
                }
            }
        )
    }
}
