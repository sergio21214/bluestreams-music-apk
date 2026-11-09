package com.bluestreams.music

import android.content.Context

/**
 * Runtime feature toggles so the user can isolate which new feature
 * causes the crash, without needing separate APK builds.
 */
object FeatureFlags {

    private const val PREFS = "feature_flags"

    const val AUTH_REFRESH = "auth_refresh"
    const val HISTORY = "history"
    const val NEW_ICON = "new_icon"

    /** Defaults: ON (production behavior). */
    fun isEnabled(context: Context, flag: String, default: Boolean = true): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(flag, default)
    }

    fun setEnabled(context: Context, flag: String, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(flag, enabled).apply()
    }

    /** Compact snapshot of the current feature states, e.g. "auth=off history=on icon=off". */
    fun snapshot(context: Context): String {
        fun s(flag: String) = if (isEnabled(context, flag)) "on" else "off"
        return "auth=${s(AUTH_REFRESH)} history=${s(HISTORY)} icon=${s(NEW_ICON)}"
    }
}
