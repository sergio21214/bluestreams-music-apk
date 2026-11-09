package com.bluestreams.music.data.network

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/**
 * Resolves the `X-Profile-Id` header used by the playback-history endpoint.
 *
 * The API has no profiles endpoint, but it accepts numeric ids; the server's
 * JWT carries a `userId` claim which the backend accepts as the profile id.
 */
object ProfileHelper {

    const val PROFILE_HEADER = "X-Profile-Id"

    fun getProfileId(context: Context): String? {
        val token = TokenStore.getToken(context) ?: return null
        return decodeUserId(token)?.toString()
    }

    fun decodeUserId(jwt: String): Int? {
        val payload = decodePayload(jwt) ?: return null
        return payload.optInt("userId").takeIf { it > 0 }
    }

    /**
     * True only when the JWT clearly grants the ADMIN role.
     *
     * SmallRye / MicroProfile JWT carries the user's role in the `groups` claim
     * (the backend gates the admin endpoints with RolesAllowed("ADMIN") against
     * it), so that is the authoritative source. Anything that doesn't explicitly
     * grant admin is treated as non-admin so the admin-only "Download music"
     * entry stays hidden for regular users.
     */
    fun couldBeAdmin(context: Context): Boolean {
        val token = TokenStore.getToken(context) ?: return false
        val payload = decodePayload(token) ?: return false
        return claimContainsAdmin(payload.opt("groups")) ||
            claimContainsAdmin(payload.opt("roles")) ||
            isAdminRole(payload.optString("role", "")) ||
            isAdminRole(payload.optString("type", "")) ||
            payload.optBoolean("admin", false) ||
            payload.optBoolean("isAdmin", false)
    }

    private fun isAdminRole(value: String): Boolean {
        val v = value.trim().lowercase()
        return v == "admin" || v == "role_admin"
    }

    /** Handles a role claim encoded as a string, a JSON array, or an object. */
    private fun claimContainsAdmin(claim: Any?): Boolean = when (claim) {
        null -> false
        is String -> claim
            .split(',', ' ', '[', ']', '"')
            .any { isAdminRole(it) }
        is JSONArray -> (0 until claim.length()).any { claimContainsAdmin(claim.opt(it)) }
        is JSONObject -> claimContainsAdmin(claim.opt("roles"))
        else -> false
    }

    /** The JWT `exp` claim in epoch seconds, or null when unavailable. */
    fun decodeExpiration(jwt: String): Long? {
        val payload = decodePayload(jwt) ?: return null
        return payload.optLong("exp").takeIf { it > 0 }
    }

    private fun decodePayload(jwt: String): JSONObject? {
        val parts = jwt.split(".")
        if (parts.size < 2) return null
        val payloadBytes = try {
            Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP)
        } catch (_: Exception) {
            return null
        }
        return try {
            JSONObject(String(payloadBytes, Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }
}