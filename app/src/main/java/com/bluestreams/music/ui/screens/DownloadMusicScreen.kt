package com.bluestreams.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bluestreams.music.data.model.DownloadJob
import com.bluestreams.music.data.network.NetworkModule
import com.bluestreams.music.ui.components.AppBackground
import com.bluestreams.music.ui.components.GlassSurface
import com.bluestreams.music.ui.components.GradientPillButton
import com.bluestreams.music.ui.components.SectionHeader
import com.bluestreams.music.ui.components.TrackArtwork
import com.bluestreams.music.ui.theme.BluePrimary
import com.bluestreams.music.ui.theme.BlueTertiary
import com.bluestreams.music.ui.theme.CardBorder
import com.bluestreams.music.ui.theme.Error
import com.bluestreams.music.ui.theme.Success
import com.bluestreams.music.ui.theme.Surface
import com.bluestreams.music.ui.theme.SurfaceVariant
import com.bluestreams.music.ui.theme.TextMuted
import com.bluestreams.music.ui.theme.TextSecondary
import com.bluestreams.music.ui.viewmodel.DownloadViewModel
import kotlinx.coroutines.delay
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

private val StatusColors = mapOf(
    "COMPLETED" to Success,
    "FAILED" to Error,
    "DOWNLOADING" to Color(0xFF38BDF8),
    "PROCESSING" to Color(0xFFA78BFA),
    "QUEUED" to Color(0xFFFBBF24)
)

private fun statusColor(status: String): Color =
    StatusColors[status] ?: Color(0xFF94A3B8)

private fun statusLabel(status: String): String = when (status) {
    "QUEUED" -> "Queued"
    "DOWNLOADING" -> "Downloading"
    "PROCESSING" -> "Processing"
    "COMPLETED" -> "Completed"
    "FAILED" -> "Failed"
    else -> status
}

private fun formatDuration(seconds: Int?): String {
    if (seconds == null) return ""
    val minutes = seconds / 60
    val remaining = seconds % 60
    return "$minutes:${remaining.toString().padStart(2, '0')}"
}

private fun formatDate(value: String): String {
    return try {
        val odt = OffsetDateTime.parse(value)
        odt.toLocalDateTime()
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm"))
    } catch (_: Exception) {
        value
    }
}

private fun resolveUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return if (url.startsWith("http")) url
    else NetworkModule.BASE_URL.trimEnd('/') + url
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadMusicScreen(
    viewModel: DownloadViewModel,
    onClose: () -> Unit
) {
    val loading by viewModel.loading.collectAsState()
    val jobs by viewModel.jobs.collectAsState()
    val submitting by viewModel.submitting.collectAsState()
    val url by viewModel.url.collectAsState()
    val message by viewModel.message.collectAsState()
    val error by viewModel.error.collectAsState()

    val hasActiveJobs = jobs.any { it.isActive }

    LaunchedEffect(hasActiveJobs) {
        if (hasActiveJobs) {
            while (true) {
                delay(2_000)
                viewModel.loadJobs()
            }
        }
    }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Music Downloader",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Queue music from YouTube",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(
                                imageVector =
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.loadJobs() }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = Color.White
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 40.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Add music",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Paste a YouTube or YouTube Music URL, or a playlist link.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                            )

                            OutlinedTextField(
                                value = url,
                                onValueChange = viewModel::setUrl,
                                placeholder = {
                                    Text("https://youtube.com/watch?v=...")
                                },
                                singleLine = true,
                                enabled = !submitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BluePrimary,
                                    unfocusedBorderColor = CardBorder,
                                    cursorColor = BlueTertiary,
                                    focusedContainerColor = Surface.copy(alpha = 0.7f),
                                    unfocusedContainerColor = Surface.copy(alpha = 0.7f)
                                )
                            )

                            Spacer(Modifier.height(12.dp))

                            GradientPillButton(
                                onClick = { viewModel.submit(url) },
                                enabled = !submitting && url.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (submitting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "Download",
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            message?.let {
                                Text(
                                    text = it,
                                    color = Success,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 10.dp)
                                )
                            }
                            error?.let {
                                Text(
                                    text = it,
                                    color = Error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 10.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Recent downloads",
                        subtitle = "${jobs.size} recent jobs",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                when {
                    loading && jobs.isEmpty() -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = BluePrimary)
                            }
                        }
                    }

                    jobs.isEmpty() -> {
                        item {
                            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "No downloads yet.",
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(jobs, key = { it.id }) { job ->
                            DownloadJobRow(job)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadJobRow(job: DownloadJob) {
    GlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(
                    url = resolveUrl(job.thumbnailUrl),
                    size = 56.dp,
                    corner = 14.dp
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = job.title ?: "Unknown title",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = statusLabel(job.status),
                            color = statusColor(job.status),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    statusColor(job.status).copy(alpha = 0.15f)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = listOfNotNull(job.artist, job.album)
                            .joinToString(" • ")
                            .ifBlank { "Unknown artist" },
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        val duration = formatDuration(job.durationSeconds)
                        if (duration.isNotBlank()) {
                            Text(
                                text = duration,
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = formatDate(job.createdAt),
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (job.status == "FAILED" &&
                job.errorMessage?.isNotBlank() == true
            ) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = SurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Text(
                    text = "Show error",
                    color = Error,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = job.errorMessage,
                    color = Error,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}
