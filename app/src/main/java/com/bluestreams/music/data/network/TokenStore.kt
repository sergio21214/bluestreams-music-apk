package com.bluestreams.music.data.network

import android.content.Context

/**
 * Persists the JWT access token returned by `/auth/login` so it can be injected
 * as an `Authorization: Bearer <token>` header into every API and stream request.
 */
object TokenStore {

    private const val PREFS_NAME = "auth_store"
    private const val KEY_TOKEN = "jwt_token"
    private const val KEY_USERNAME = "last_username"
    private const val KEY_PASSWORD = "last_password"

    fun saveToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TOKEN, token).apply()
    }

    fun getToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, null)
    }

    fun isLoggedIn(context: Context): Boolean =
        !getToken(context).isNullOrBlank()

    /**
     * Remembers the latest successful credentials so the user can be
     * auto-logged-in (or have the form prefilled) on the next launch.
     */
    fun saveCredentials(context: Context, username: String, password: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_PASSWORD, password)
            .apply()
    }

    fun getStoredUsername(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USERNAME, null)
    }

    fun getStoredPassword(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PASSWORD, null)
    }

    /** True if we have remembered credentials that can be used to auto-login. */
    fun hasStoredCredentials(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_USERNAME, null).isNullOrBlank() &&
            !prefs.getString(KEY_PASSWORD, null).isNullOrBlank()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USERNAME)
            .remove(KEY_PASSWORD)
            .apply()
    }
}
