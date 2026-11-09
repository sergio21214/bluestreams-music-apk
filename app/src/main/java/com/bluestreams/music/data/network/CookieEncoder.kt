package com.bluestreams.music.data.network

import okhttp3.Cookie

/**
 * Simple serializer for OkHttp [Cookie] objects so they can be persisted
 * to SharedPreferences and restored across process restarts.
 */
object CookieEncoder {

    private const val SEP = "\u0001"
    private const val FIELD_SEP = "\u0002"

    fun encode(cookies: List<Cookie>): String =
        cookies.joinToString(SEP) { cookie ->
            listOf(
                cookie.name,
                cookie.value,
                cookie.expiresAt.toString(),
                cookie.domain,
                cookie.path,
                cookie.secure.toString(),
                cookie.httpOnly.toString()
            ).joinToString(FIELD_SEP)
        }

    fun decode(encoded: String): List<Cookie> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(SEP).map { entry ->
            val parts = entry.split(FIELD_SEP)
            if (parts.size < 7) {
                null
            } else {
                val builder = Cookie.Builder()
                    .name(parts[0])
                    .value(parts[1])
                    .expiresAt(parts[2].toLongOrNull() ?: Long.MAX_VALUE)
                    .domain(parts[3])
                    .path(parts[4])
                if (parts[5].toBoolean()) builder.secure()
                if (parts[6].toBoolean()) builder.httpOnly()
                try {
                    builder.build()
                } catch (e: Exception) {
                    null
                }
            }
        }.filterNotNull()
    }
}
