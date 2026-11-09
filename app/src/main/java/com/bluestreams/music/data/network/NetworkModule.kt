package com.bluestreams.music.data.network

import android.content.Context
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import org.json.JSONObject

object NetworkModule {

    const val BASE_URL = "https://api.bluestreams.uk/"
    const val REFRESH_URL = "https://api.bluestreams.uk/auth/refresh"
    const val LOGIN_URL = "https://api.bluestreams.uk/auth/login"

    @Volatile
    private var instance: BlueStreamsApi? = null

    // One persistent cookie jar shared by the API client, the media client and
    // the refresh client, so the `refreshToken` cookie set by login is available
    // to the HTTPS refresh request.
    @Volatile
    private var cookieJar: PersistentCookieJar? = null

    /**
     * Adds the stored JWT as `Authorization: Bearer <token>` if present.
     * Shared so both the Retrofit client and the ExoPlayer media client attach
     * the authenticated header to every request.
     */
    private fun authInterceptor(context: Context): Interceptor = Interceptor { chain ->
        val appContext = context.applicationContext
        val token = TokenStore.getToken(appContext)
        val request = if (!token.isNullOrBlank()) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }
        chain.proceed(request)
    }

    private fun getCookieJar(context: Context): PersistentCookieJar =
        cookieJar ?: synchronized(this) {
            cookieJar ?: PersistentCookieJar(context.applicationContext).also { cookieJar = it }
        }

    private fun loggingInterceptor(): HttpLoggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    fun getApi(context: Context): BlueStreamsApi {
        return instance ?: synchronized(this) {
            instance ?: buildApi(context).also { instance = it }
        }
    }

    private fun buildApi(context: Context): BlueStreamsApi {
        val appContext = context.applicationContext
        val builder = OkHttpClient.Builder()
            .cookieJar(getCookieJar(appContext))
            .addInterceptor(authInterceptor(appContext))
            .addInterceptor(loggingInterceptor())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .authenticator(TokenAuthenticator(appContext))

        val client = builder.build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BlueStreamsApi::class.java)
    }

    /**
     * Builds the [OkHttpClient] used by ExoPlayer. It carries the persistent
     * cookie jar and injects the Bearer access token so protected stream
     * requests authenticate correctly. NOTE: no `Authenticator` here — a token
     * refresh is handled proactively by [TokenRefresher] so stream requests
     * never hit a 401 mid-playback.
     */
    fun createMediaHttpClient(context: Context): OkHttpClient {
        return OkHttpClient.Builder()
            .cookieJar(getCookieJar(context))
            .addInterceptor(authInterceptor(context))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Minimal HTTP client used *only* for token refresh / re-login attempts.
     * No auth interceptor and no authenticator, so the refresh flow can never
     * recurse into itself.
     */
    private fun getRefreshClientInternal(context: Context): OkHttpClient = synchronized(this) {
        refreshClients[context] ?: OkHttpClient.Builder()
            .cookieJar(getCookieJar(context))
            .addInterceptor(loggingInterceptor())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
            .also { refreshClients[context] = it }
    }

    private val refreshClients = mutableMapOf<Context, OkHttpClient>()

    @JvmStatic
    internal fun getRefreshClient(context: Context): OkHttpClient =
        getRefreshClientInternal(context.applicationContext)

    @JvmStatic
    internal fun refreshOrReLogin(context: Context): Boolean =
        TokenAuthenticator(context.applicationContext).refresh()
}

/**
 * Refreshes the access token whenever a request comes back 401.
 *
 * Strategy:
 *  1. `POST https://…/auth/refresh` reusing the persistent `refreshToken` cookie
 *     (the cookie is flagged `Secure`, so it only travels over HTTPS).
 *  2. If that fails, re-login with the remembered credentials via `/auth/login`.
 *  3. The original request is then retried once with the fresh token.
 */
class TokenAuthenticator(private val context: Context) : okhttp3.Authenticator {

    private val appContext = context.applicationContext
    private val client: OkHttpClient = NetworkModule.getRefreshClient(appContext)

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Attempts to obtain a fresh token (refresh endpoint first, then credential
     * re-login). Returns true if a usable token is now stored.
     */
    fun refresh(): Boolean {
        if (!TokenStore.isLoggedIn(appContext)) return false

        // 1) Try the refresh endpoint (uses the persistent refreshToken cookie).
        if (refreshViaEndpoint()) return true

        // 2) Fall back to a fresh login with the remembered credentials.
        val username = TokenStore.getStoredUsername(appContext)
        val password = TokenStore.getStoredPassword(appContext)
        if (username != null && password != null) {
            return relogin(username, password)
        }
        return false
    }

    private fun refreshViaEndpoint(): Boolean {
        return try {
            val request = Request.Builder()
                .url(NetworkModule.REFRESH_URL)
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    val token = parseToken(body)
                    if (!token.isNullOrBlank()) {
                        TokenStore.saveToken(appContext, token)
                        true
                    } else false
                } else false
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun relogin(username: String, password: String): Boolean {
        return try {
            val payload = JSONObject()
                .put("username", username)
                .put("password", password)
                .toString()
            val request = Request.Builder()
                .url(NetworkModule.LOGIN_URL)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    val token = parseToken(body)
                    if (!token.isNullOrBlank()) {
                        TokenStore.saveToken(appContext, token)
                        true
                    } else false
                } else false
            }
        } catch (e: Exception) {
            false
        }
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        synchronized(this) {
            val fresh = refresh()
            if (!fresh) return null
        }
        val newToken = TokenStore.getToken(appContext) ?: return null
        return response.request.newBuilder()
            .header("Authorization", "Bearer $newToken")
            .build()
    }

    private fun parseToken(body: String?): String? {
        if (body.isNullOrBlank()) return null
        return try {
            JSONObject(body).optString("token").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}