package com.bluestreams.music.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bluestreams.music.data.network.TokenStore
import com.bluestreams.music.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Success(val username: String) : LoginUiState
    data class Error(val message: String) : LoginUiState
}

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = RepositoryProvider.getAuthRepository(application)

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.value = LoginUiState.Error("Please enter username and password")
            return
        }
        doLogin(username.trim(), password)
    }

    private fun doLogin(username: String, password: String) {
        viewModelScope.launch {
            _uiState.value = LoginUiState.Loading
            authRepository.login(username, password).fold(
                onSuccess = {
                    TokenStore.saveCredentials(getApplication(), username, password)
                    _uiState.value = LoginUiState.Success(username)
                },
                onFailure = { e ->
                    // If auto-login fails (e.g. offline), fall back to the login
                    // form with the fields prefilled so the user can retry.
                    _uiState.value = LoginUiState.Error(e.message ?: "Login failed")
                }
            )
        }
    }

    fun resetState() {
        _uiState.value = LoginUiState.Idle
    }
}
