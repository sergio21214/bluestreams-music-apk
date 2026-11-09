package com.bluestreams.music.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bluestreams.music.data.model.DownloadJob
import com.bluestreams.music.data.network.TokenStore
import com.bluestreams.music.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Admin music downloader: enqueues YouTube / YouTube Music URLs and mirrors the
 * server's recent import jobs. Backs the "Download music" admin screen.
 */
class DownloadViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RepositoryProvider.getDownloadRepository(application)

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _jobs = MutableStateFlow<List<DownloadJob>>(emptyList())
    val jobs: StateFlow<List<DownloadJob>> = _jobs.asStateFlow()

    private val _submitting = MutableStateFlow(false)
    val submitting: StateFlow<Boolean> = _submitting.asStateFlow()

    private val _url = MutableStateFlow("")
    val url: StateFlow<String> = _url.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    init {
        if (TokenStore.isLoggedIn(application)) {
            loadJobs()
        }
    }

    fun setUrl(value: String) {
        _url.value = value
        _message.value = null
        _error.value = null
    }

    fun loadJobs() {
        viewModelScope.launch {
            _loading.value = true
            repository.fetchJobs().fold(
                onSuccess = { jobs ->
                    _jobs.value = jobs
                    _loading.value = false
                },
                onFailure = { e ->
                    _loading.value = false
                    handleFailure(e)
                }
            )
        }
    }

    fun submit(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            _error.value = "Please enter a YouTube or YouTube Music URL."
            return
        }
        viewModelScope.launch {
            _submitting.value = true
            _error.value = null
            _message.value = null
            repository.startDownload(trimmed).fold(
                onSuccess = { response ->
                    _url.value = ""
                    _message.value = if (response.playlist == true) {
                        "Playlist queued: ${response.total ?: 0} songs."
                    } else {
                        response.jobs?.firstOrNull()?.title?.let {
                            "Download queued: $it"
                        } ?: "Download queued successfully."
                    }
                    loadJobs()
                },
                onFailure = { e -> handleFailure(e) }
            )
            _submitting.value = false
        }
    }

    /** Called from MainActivity after a session-expiry logout. */
    fun acknowledgeSessionExpired() {
        _sessionExpired.value = false
    }

    private fun handleFailure(e: Throwable) {
        val message = e.message ?: "Something went wrong."
        when {
            message.contains("401") -> _sessionExpired.value = true
            message.contains("403") ->
                _error.value = "This page is for the admin profile only."
            else -> _error.value = message
        }
    }
}