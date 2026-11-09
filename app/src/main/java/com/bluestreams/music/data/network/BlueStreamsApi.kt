package com.bluestreams.music.data.network

import com.bluestreams.music.data.model.AdminUser
import com.bluestreams.music.data.model.CreateAdminUserRequest
import com.bluestreams.music.data.model.DownloadJob
import com.bluestreams.music.data.model.DownloadRequest
import com.bluestreams.music.data.model.DownloadResponse
import com.bluestreams.music.data.model.HistoryRequest
import com.bluestreams.music.data.model.LibraryResponse
import com.bluestreams.music.data.model.LoginRequest
import com.bluestreams.music.data.model.LoginResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface BlueStreamsApi {

    @POST("auth/login")
    suspend fun login(@Body loginRequest: LoginRequest): Response<LoginResponse>

    @GET("music/library")
    suspend fun getLibrary(@Query("genre") genre: String? = null): Response<LibraryResponse>

    @GET("media/music/genres")
    suspend fun getGenres(): Response<List<String>>

    @POST("music/history")
    suspend fun saveHistory(
        @retrofit2.http.Header("X-Profile-Id") profileId: String,
        @Body body: HistoryRequest
    ): Response<Unit>

    @GET("music/download/jobs")
    suspend fun getDownloadJobs(): Response<List<DownloadJob>>

    @POST("music/download")
    suspend fun startDownload(@Body body: DownloadRequest): Response<DownloadResponse>

    @GET("admin/users")
    suspend fun getAdminUsers(): Response<List<AdminUser>>

    @POST("admin/users")
    suspend fun createAdminUser(
        @Body body: CreateAdminUserRequest
    ): Response<AdminUser>

    @DELETE("admin/users/{id}")
    suspend fun deleteAdminUser(
        @Path("id") id: Long
    ): Response<Unit>
}
