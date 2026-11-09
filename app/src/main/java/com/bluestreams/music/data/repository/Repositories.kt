package com.bluestreams.music.data.repository

import android.content.Context
import com.bluestreams.music.data.model.AdminUser
import com.bluestreams.music.data.model.CreateAdminUserRequest
import com.bluestreams.music.data.model.DownloadJob
import com.bluestreams.music.data.model.DownloadRequest
import com.bluestreams.music.data.model.DownloadResponse
import com.bluestreams.music.data.model.LibraryResponse
import com.bluestreams.music.data.model.LoginRequest
import com.bluestreams.music.data.model.LoginResponse
import com.bluestreams.music.data.network.BlueStreamsApi
import com.bluestreams.music.data.network.NetworkModule
import com.bluestreams.music.data.network.TokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuthRepository(
    private val api: BlueStreamsApi,
    private val appContext: Context
) {

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    suspend fun login(username: String, password: String): Result<Unit> {
        return try {
            val response = api.login(LoginRequest(username, password))
            if (response.isSuccessful) {
                val token = response.body()?.token
                if (token.isNullOrBlank()) {
                    return Result.failure(Exception("Login succeeded but no token was returned"))
                }
                TokenStore.saveToken(appContext, token)
                _isLoggedIn.value = true
                Result.success(Unit)
            } else {
                Result.failure(Exception("Login failed: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        TokenStore.clear(appContext)
        _isLoggedIn.value = false
    }
}

class LibraryRepository(private val api: BlueStreamsApi) {

    suspend fun fetchLibrary(genre: String? = null): Result<LibraryResponse> {
        return try {
            val response = api.getLibrary(genre)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Failed to load library: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchGenres(): List<String> {
        return try {
            api.getGenres().body() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}

/**
 * Admin music downloader: lists the recent YouTube / YouTube Music import jobs
 * and enqueues new downloads. The server rejects non-admin accounts with 403.
 */
class DownloadRepository(private val api: BlueStreamsApi) {

    suspend fun fetchJobs(): Result<List<DownloadJob>> {
        return try {
            val response = api.getDownloadJobs()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Failed to load download jobs (${response.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startDownload(url: String): Result<DownloadResponse> {
        return try {
            val response = api.startDownload(DownloadRequest(url))
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val body = response.errorBody()?.string()
                Result.failure(
                    Exception(
                        body?.takeIf { it.isNotBlank() }
                            ?: "Download request failed (${response.code()})"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Admin-only user management. Backed by the /admin/users endpoints, which the
 * server protects with the ADMIN role.
 */
class AdminUsersRepository(private val api: BlueStreamsApi) {

    suspend fun fetchUsers(): Result<List<AdminUser>> {
        return try {
            val response = api.getAdminUsers()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(
                    Exception(errorMessage(response.errorBody()?.string(), response.code()))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createUser(
        username: String,
        email: String?,
        password: String,
        role: String
    ): Result<AdminUser> {
        return try {
            val response = api.createAdminUser(
                CreateAdminUserRequest(
                    username = username,
                    email = email,
                    password = password,
                    role = role
                )
            )
            if (response.isSuccessful) {
                val user = response.body()
                if (user != null) {
                    Result.success(user)
                } else {
                    Result.failure(Exception("User created, but the server returned no data."))
                }
            } else {
                Result.failure(
                    Exception(errorMessage(response.errorBody()?.string(), response.code()))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUser(id: Long): Result<Unit> {
        return try {
            val response = api.deleteAdminUser(id)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(
                    Exception(errorMessage(response.errorBody()?.string(), response.code()))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun errorMessage(body: String?, code: Int): String {
        val message = body?.takeIf { it.isNotBlank() }
        return when {
            code == 401 || message?.contains("401") == true ->
                "Unauthorized (HTTP 401)"
            code == 403 || message?.contains("403") == true ->
                "This page is for the admin profile only."
            message != null -> message
            else -> "Request failed (HTTP $code)"
        }
    }
}

/**
 * Simple dependency container so both repositories share the same API instance
 * (and therefore the same cookie jar).
 */
object RepositoryProvider {

    @Volatile
    private var authRepository: AuthRepository? = null
    @Volatile
    private var libraryRepository: LibraryRepository? = null
    @Volatile
    private var downloadRepository: DownloadRepository? = null
    @Volatile
    private var adminUsersRepository: AdminUsersRepository? = null

    fun getAuthRepository(context: Context): AuthRepository =
        authRepository ?: synchronized(this) {
            val appContext = context.applicationContext
            authRepository ?: AuthRepository(
                NetworkModule.getApi(appContext),
                appContext
            ).also { authRepository = it }
        }

    fun getLibraryRepository(context: Context): LibraryRepository =
        libraryRepository ?: synchronized(this) {
            libraryRepository ?: LibraryRepository(
                NetworkModule.getApi(context.applicationContext)
            ).also { libraryRepository = it }
        }

    fun getDownloadRepository(context: Context): DownloadRepository =
        downloadRepository ?: synchronized(this) {
            downloadRepository ?: DownloadRepository(
                NetworkModule.getApi(context.applicationContext)
            ).also { downloadRepository = it }
        }

    fun getAdminUsersRepository(context: Context): AdminUsersRepository =
        adminUsersRepository ?: synchronized(this) {
            adminUsersRepository ?: AdminUsersRepository(
                NetworkModule.getApi(context.applicationContext)
            ).also { adminUsersRepository = it }
        }
}
