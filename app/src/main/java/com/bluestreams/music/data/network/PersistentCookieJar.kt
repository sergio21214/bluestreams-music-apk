package com.bluestreams.music.data.network

import android.content.Context
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * A [CookieJar] that persists cookies to SharedPreferences so that the session
 * cookie survives process death and is automatically injected into all future
 * requests (including ExoPlayer stream requests).
 */
class PersistentCookieJar(context: Context) : CookieJar {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cookieCache = mutableMapOf<String, MutableList<Cookie>>()
    private val lock = Any()

    init {
        loadCookiesFromPrefs()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            cookieCache.getOrPut(url.host) { mutableListOf() }
                .also { list ->
                    cookies.forEach { incoming ->
                        list.removeAll { it.name == incoming.name }
                        list.add(incoming)
                    }
                }
            persistCookiesToPrefs()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            return cookieCache[url.host]
                ?.filter { it.expiresAt > System.currentTimeMillis() }
                ?: emptyList()
        }
    }

    private fun persistCookiesToPrefs() {
        val flattened = cookieCache.values.flatten()
        prefs.edit().putString(KEY_COOKIES, CookieEncoder.encode(flattened)).apply()
    }

    private fun loadCookiesFromPrefs() {
        val jsonString = prefs.getString(KEY_COOKIES, null) ?: return
        val cookies = CookieEncoder.decode(jsonString)
        cookieCache.clear()
        cookies.forEach { cookie ->
            cookieCache.getOrPut(cookie.domain) { mutableListOf() }.add(cookie)
        }
    }

    companion object {
        private const val PREFS_NAME = "cookie_store"
        private const val KEY_COOKIES = "cookies"
    }
}
