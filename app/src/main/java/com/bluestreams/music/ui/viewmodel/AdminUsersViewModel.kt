package com.bluestreams.music.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bluestreams.music.data.model.AdminUser
import com.bluestreams.music.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Admin-only user management: lists accounts, creates users and removes them.
 * The server hashes passwords and creates a default profile for every new user.
 */
class AdminUsersViewModel(application: Application) :
    AndroidViewModel(application) {

    private val repository =
        RepositoryProvider.getAdminUsersRepository(application)

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _users = MutableStateFlow<List<AdminUser>>(emptyList())
    val users: StateFlow<List<AdminUser>> = _users.asStateFlow()

    private val _creating = MutableStateFlow(false)
    val creating: StateFlow<Boolean> = _creating.asStateFlow()

    private val _deletingId = MutableStateFlow<Long?>(null)
    val deletingId: StateFlow<Long?> = _deletingId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    fun loadUsers() {
        viewModelScope.launch {
            _loading.value = true
            repository.fetchUsers().fold(
                onSuccess = {
                    _users.value = it.sortedBy { user -> user.id }
                    _loading.value = false
                },
                onFailure = {
                    _loading.value = false
                    handleFailure(it)
                }
            )
        }
    }

    fun createUser(
        username: String,
        email: String,
        password: String,
        role: String
    ) {
        val trimmedUsername = username.trim()
        val trimmedEmail = email.trim()

        if (trimmedUsername.isBlank() || password.isBlank()) {
            _error.value = "Username and password are required."
            return
        }

        viewModelScope.launch {
            _creating.value = true
            _message.value = null
            _error.value = null

            repository.createUser(
                username = trimmedUsername,
                email = trimmedEmail.ifBlank { null },
                password = password,
                role = role
            ).fold(
                onSuccess = {
                    _message.value =
                        "User created. The password was hashed and a default profile was added."
                    loadUsers()
                },
                onFailure = { handleFailure(it) }
            )

            _creating.value = false
        }
    }

    fun deleteUser(user: AdminUser) {
        viewModelScope.launch {
            _deletingId.value = user.id
            _message.value = null
            _error.value = null

            repository.deleteUser(user.id).fold(
                onSuccess = {
                    _message.value = "User \"${user.username ?: user.id}\" deleted."
                    _users.value = _users.value.filterNot { it.id == user.id }
                },
                onFailure = { handleFailure(it) }
            )

            _deletingId.value = null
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
            message.contains("admin profile only") ->
                _error.value = message
            else -> _error.value = message
        }
    }
}
