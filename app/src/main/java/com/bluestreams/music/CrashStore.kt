package com.bluestreams.music

import android.content.Context

/**
 * Persists the last uncaught exception (thread name, build info, stack trace)
 * so it can be shown to the user the next time the app launches. This lets the
 * crash be diagnosed without needing `adb`/USB access.
 */
object CrashStore {

    private const val PREFS = "crash_store"
    private const val KEY = "last_crash"
    private const val KEY_PLAYBACK_FLAGS = "last_playback_flags"

    fun save(context: Context, text: String) {
        // commit() (not apply()) so the write is synchronous and guaranteed to
        // hit disk before the process dies in the default handler.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, text).commit()
    }

    fun read(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    /**
     * Records the feature-flag combination active when a playback session
     * starts. Surfaced on next launch if the process died (even a native crash
     * that the Java uncaught-exception handler never sees).
     */
    fun writePlaybackFlags(context: Context, flags: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PLAYBACK_FLAGS, flags).commit()
    }

    fun readPlaybackFlags(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PLAYBACK_FLAGS, null)
    }

    fun clearPlaybackFlags(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_PLAYBACK_FLAGS).apply()
    }
}