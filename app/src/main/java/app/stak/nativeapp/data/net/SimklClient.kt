package app.stak.nativeapp.data.net

import android.content.Context
import app.stak.nativeapp.BuildConfig
import app.stak.nativeapp.data.StakLog
import app.stak.nativeapp.data.simkl.SimklError
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder

/** Narrow HTTP seam so the Simkl API can be exercised by pure JVM tests without a network. */
interface SimklHttp {
    suspend fun execute(method: String, url: String, headers: Map<String, String>, body: String?, contentType: String?): SimklHttpResult
}

data class SimklHttpResult(val code: Int, val body: String, val headers: Map<String, String> = emptyMap())

class OkHttpSimklHttp(private val client: OkHttpClient) : SimklHttp {
    override suspend fun execute(method: String, url: String, headers: Map<String, String>, body: String?, contentType: String?): SimklHttpResult =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url)
            headers.forEach { (name, value) -> builder.header(name, value) }
            val media = contentType?.toMediaType()
            when (method.uppercase()) {
                "GET" -> builder.get()
                "DELETE" -> builder.delete()
                "POST" -> builder.post((body ?: "").toRequestBody(media))
                "PUT" -> builder.put((body ?: "").toRequestBody(media))
                else -> builder.method(method.uppercase(), (body ?: "").toRequestBody(media))
            }
            try {
                client.newCall(builder.build()).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    val responseHeaders = buildMap {
                        response.headers.forEach { (name, value) -> put(name.lowercase(), value) }
                    }
                    StakLog.d("simkl", "${response.code} ${method.uppercase()} ${url.toHttpUrl().encodedPath}")
                    SimklHttpResult(response.code, responseBody, responseHeaders)
                }
            } catch (error: IOException) {
                StakLog.e("simkl", "network failure ${method.uppercase()}", error)
                throw SimklError.Network(error)
            }
        }
}

/**
 * Simkl API transport. Handles required query parameters, authorization headers and HTTP error mapping.
 * All user-scoped calls take the access token explicitly; token refresh lives in [app.stak.nativeapp.data.simkl.SimklGateway].
 */
class SimklClient(
    private val http: SimklHttp,
    private val clientId: String,
    private val appName: String = "stak",
    private val appVersion: String = BuildConfig.VERSION_NAME,
) {
    val configured: Boolean get() = clientId.isNotBlank()
    private val userAgent = "$appName/$appVersion (Android)"

    private fun apiUrl(path: String, query: Map<String, String?> = emptyMap()): String {
        val builder = ("$API_BASE$path").toHttpUrl().newBuilder()
        builder.addQueryParameter("client_id", clientId)
        builder.addQueryParameter("app-name", appName)
        builder.addQueryParameter("app-version", appVersion)
        query.forEach { (key, value) -> if (value != null) builder.addQueryParameter(key, value) }
        return builder.build().toString()
    }

    private fun cdnUrl(path: String): String = ("$CDN_BASE$path").toHttpUrl().newBuilder()
        .addQueryParameter("client_id", clientId)
        .addQueryParameter("app-name", appName)
        .addQueryParameter("app-version", appVersion)
        .build().toString()

    private fun oauthUrl(path: String): String = "$API_BASE$path"

    private fun jsonHeaders(token: String? = null): Map<String, String> = buildMap {
        put("Accept", "application/json")
        put("User-Agent", userAgent)
        if (token != null) put("Authorization", "Bearer $token")
    }

    private fun formHeaders(): Map<String, String> = mapOf("Accept" to "application/json", "User-Agent" to userAgent)

    private fun formBody(values: Map<String, String>): String = values.entries.joinToString("&") { (key, value) ->
        "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
    }

    private fun parseJson(body: String): JsonElement = runCatching { JsonParser.parseString(body) }.getOrElse { throw SimklError.Api("Simkl returned an unreadable response.") }

    private fun parseObject(body: String): JsonObject = parseJson(body).takeIf { it.isJsonObject }?.asJsonObject
        ?: throw SimklError.Api("Simkl returned an unexpected response.")

    private fun fail(result: SimklHttpResult): Nothing {
        val obj = runCatching { parseObject(result.body) }.getOrNull()
        val error = obj?.stringOrNull("error")
        val message = obj?.stringOrNull("message") ?: error ?: "Simkl request failed (${result.code})."
        val retry = result.headers["retry-after"]?.toLongOrNull()
        when (result.code) {
            401 -> throw SimklError.Unauthorized(message, error, retry)
            403 -> when (error) {
                "insufficient_scope" -> throw SimklError.InsufficientScope(message)
                "premium_only" -> throw SimklError.PremiumOnly(message)
                else -> throw SimklError.Api(message, result.code, error)
            }
            412 -> throw SimklError.InvalidClient(message)
            429 -> throw SimklError.RateLimited(message, retry, error == "user_limit_exceeded" || error == "app_limit_exceeded")
            in 500..599 -> throw SimklError.Server(message, result.code, retry)
            else -> throw SimklError.Api(message, result.code, error)
        }
    }

    private fun decoded(result: SimklHttpResult): JsonElement {
        if (result.code !in 200..299) fail(result)
        if (result.body.isBlank()) return JsonObject()
        val element = parseJson(result.body)
        // A free account reading a custom list gets HTTP 200 with a premium_only body instead of items.
        if (element.isJsonObject && element.asJsonObject.stringOrNull("error") == "premium_only") {
            throw SimklError.PremiumOnly(element.asJsonObject.stringOrNull("message") ?: "This is a Simkl PRO/VIP feature.")
        }
        return element
    }

    private fun decodedObject(result: SimklHttpResult): JsonObject = decoded(result).takeIf { it.isJsonObject }?.asJsonObject
        ?: JsonObject()

    private suspend fun getJson(path: String, query: Map<String, String?> = emptyMap(), token: String? = null): JsonElement =
        decoded(http.execute("GET", apiUrl(path, query), jsonHeaders(token), null, null))

    private suspend fun getObject(path: String, query: Map<String, String?> = emptyMap(), token: String? = null): JsonObject =
        decodedObject(http.execute("GET", apiUrl(path, query), jsonHeaders(token), null, null))

    private suspend fun postJson(path: String, body: JsonObject, token: String, query: Map<String, String?> = emptyMap()): JsonObject =
        decodedObject(http.execute("POST", apiUrl(path, query), jsonHeaders(token) + ("Content-Type" to "application/json"), body.toString(), "application/json"))

    private suspend fun postJsonElement(path: String, body: JsonObject, token: String, query: Map<String, String?> = emptyMap()): JsonElement =
        decoded(http.execute("POST", apiUrl(path, query), jsonHeaders(token) + ("Content-Type" to "application/json"), body.toString(), "application/json"))

    /** Generic authenticated call used by the persistent write outbox. */
    suspend fun call(method: String, path: String, query: Map<String, String?> = emptyMap(), body: JsonObject? = null, token: String): JsonElement {
        val url = apiUrl(path, query)
        return when (method.uppercase()) {
            "GET" -> decoded(http.execute("GET", url, jsonHeaders(token), null, null))
            "DELETE" -> decoded(http.execute("DELETE", url, jsonHeaders(token), null, null))
            "POST" -> decoded(http.execute("POST", url, jsonHeaders(token) + ("Content-Type" to "application/json"), (body ?: JsonObject()).toString(), "application/json"))
            else -> decoded(http.execute(method.uppercase(), url, jsonHeaders(token) + ("Content-Type" to "application/json"), (body ?: JsonObject()).toString(), "application/json"))
        }
    }

    // ---------------------------------------------------------------- OAuth (AUTH V2)

    suspend fun requestDeviceCode(scope: String): JsonObject {
        val result = http.execute(
            "POST", oauthUrl("/oauth2/device"), formHeaders(),
            formBody(mapOf("client_id" to clientId, "scope" to scope)), "application/x-www-form-urlencoded"
        )
        if (result.code !in 200..299) fail(result)
        return parseObject(result.body)
    }

    suspend fun pollDeviceToken(deviceCode: String): SimklHttpResult = http.execute(
        "POST", oauthUrl("/oauth2/token"), formHeaders(),
        formBody(
            mapOf(
                "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                "client_id" to clientId,
                "device_code" to deviceCode,
            )
        ),
        "application/x-www-form-urlencoded"
    )

    suspend fun refreshToken(refreshToken: String): SimklHttpResult = http.execute(
        "POST", oauthUrl("/oauth2/token"), formHeaders(),
        formBody(mapOf("grant_type" to "refresh_token", "client_id" to clientId, "refresh_token" to refreshToken)),
        "application/x-www-form-urlencoded"
    )

    suspend fun revokeToken(token: String): SimklHttpResult = http.execute(
        "POST", oauthUrl("/oauth2/revoke"), formHeaders(),
        formBody(mapOf("client_id" to clientId, "token" to token)),
        "application/x-www-form-urlencoded"
    )

    // ---------------------------------------------------------------- User data

    suspend fun settings(token: String): JsonObject = getObject("/users/settings", token = token)

    suspend fun activities(token: String): JsonObject = getObject("/sync/activities", token = token)

    suspend fun allItems(
        token: String,
        type: String? = null,
        status: String? = null,
        dateFrom: String? = null,
        extended: String? = "full",
        includeAllEpisodes: Boolean = false,
        episodeWatchedAt: Boolean = false,
        nextWatchInfo: Boolean = true,
        memos: Boolean = true,
        episodeRuntime: Boolean = true,
    ): JsonObject {
        val path = buildString {
            append("/sync/all-items")
            if (type != null) append("/$type")
            if (status != null) append("/$status")
        }
        val query = buildMap<String, String?> {
            put("date_from", dateFrom)
            put("extended", extended)
            if (includeAllEpisodes) put("include_all_episodes", "yes")
            if (episodeWatchedAt) put("episode_watched_at", "yes")
            if (nextWatchInfo) put("next_watch_info", "yes")
            if (memos) put("memos", "yes")
            if (episodeRuntime && extended == "full") put("episode_runtime", "yes")
        }
        return getObject(path, query, token)
    }

    suspend fun idsOnly(token: String): JsonObject = getObject("/sync/all-items", mapOf("extended" to "simkl_ids_only"), token)

    suspend fun ratingsDelta(token: String, dateFrom: String, type: String? = null): JsonObject =
        getObject(if (type == null) "/sync/ratings" else "/sync/ratings/$type", mapOf("date_from" to dateFrom), token)

    suspend fun playback(token: String): JsonElement = getJson("/sync/playback", token = token)

    suspend fun stats(userId: Long, token: String): JsonObject = getObject("/users/$userId/stats", token = token)

    // ---------------------------------------------------------------- Writes

    suspend fun postHistory(token: String, body: JsonObject, skipAutoWatching: Boolean = true, allowRewatch: Boolean = false): JsonObject =
        postJson(
            "/sync/history", body, token,
            buildMap {
                if (skipAutoWatching) put("skip_auto_watching", "yes")
                if (allowRewatch) put("allow_rewatch", "yes")
            }
        )

    suspend fun removeHistory(token: String, body: JsonObject): JsonObject = postJson("/sync/history/remove", body, token)

    suspend fun editDates(token: String, body: JsonObject): JsonObject = postJson("/sync/history/edit-dates", body, token)

    suspend fun addToList(token: String, body: JsonObject): JsonObject = postJson("/sync/add-to-list", body, token)

    suspend fun addRatings(token: String, body: JsonObject): JsonObject = postJson("/sync/ratings", body, token)

    suspend fun removeRatings(token: String, body: JsonObject): JsonObject = postJson("/sync/ratings/remove", body, token)

    suspend fun deletePlayback(token: String, playbackId: Long): JsonElement =
        decoded(http.execute("DELETE", apiUrl("/sync/playback/$playbackId"), jsonHeaders(token), null, null))

    // ---------------------------------------------------------------- Custom lists (PRO/VIP)

    suspend fun userLists(token: String, userId: Long, page: Int = 1, limit: Int = 500, followed: Boolean = false, collaborants: Boolean = false): JsonObject =
        getObject(
            "/lists/user/$userId",
            buildMap {
                put("page", page.toString())
                put("limit", limit.toString())
                if (followed) put("followed", "true")
                if (collaborants) put("collaborants", "true")
            },
            token
        )

    suspend fun list(token: String, listId: Long, page: Int = 1, limit: Int = 500): JsonObject =
        getObject("/lists/$listId", mapOf("page" to page.toString(), "limit" to limit.toString()), token)

    suspend fun createList(token: String, body: JsonObject): JsonObject = postJson("/lists", body, token)

    suspend fun updateList(token: String, listId: Long, body: JsonObject): JsonObject = postJson("/lists/$listId", body, token)

    suspend fun deleteList(token: String, listId: Long): JsonElement =
        decoded(http.execute("DELETE", apiUrl("/lists/$listId"), jsonHeaders(token), null, null))

    suspend fun addListItems(token: String, listId: Long, body: JsonObject, allowReorder: Boolean = false): JsonObject =
        postJson("/lists/$listId/items", body, token, if (allowReorder) mapOf("allow_reorder" to "yes") else emptyMap())

    suspend fun removeListItems(token: String, listId: Long, body: JsonObject): JsonObject = postJson("/lists/$listId/items/remove", body, token)

    suspend fun addFavorite(token: String, body: JsonObject): JsonObject = postJson("/lists/favorites", body, token)

    suspend fun removeFavorite(token: String, body: JsonObject): JsonObject = postJson("/lists/favorites/remove", body, token)

    // ---------------------------------------------------------------- Calendar CDN (public)

    suspend fun calendar(fileName: String, year: Int? = null, month: Int? = null): JsonObject {
        val path = when {
            year != null && month != null -> "/calendar/v2/$year/${month.toString().padStart(2, '0')}/$fileName"
            else -> "/calendar/v2/$fileName"
        }
        return decodedObject(http.execute("GET", cdnUrl(path), jsonHeaders(), null, "application/json"))
    }

    companion object {
        const val API_BASE = "https://api.simkl.com"
        const val CDN_BASE = "https://data.simkl.in"
        const val SCOPE = "media:read media:write"

        fun production(clientId: String = BuildConfig.SIMKL_CLIENT_ID): SimklClient =
            SimklClient(OkHttpSimklHttp(HttpNetwork.base.newBuilder().build()), clientId)
    }
}

internal fun JsonObject.stringOrNull(name: String): String? {
    val value = get(name) ?: return null
    if (value.isJsonNull) return null
    return runCatching { value.asString }.getOrNull()
}
