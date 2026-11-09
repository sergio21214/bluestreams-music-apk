package com.bluestreams.music.data.model

import com.google.gson.annotations.SerializedName

data class AdminUser(
    @SerializedName("id") val id: Long,
    @SerializedName("username") val username: String?,
    @SerializedName("email") val email: String?,
    @SerializedName("role") val role: String?,
    @SerializedName("enabled") val enabled: Boolean?
)

data class CreateAdminUserRequest(
    @SerializedName("username") val username: String,
    @SerializedName("email") val email: String?,
    @SerializedName("password") val password: String,
    @SerializedName("role") val role: String
)
