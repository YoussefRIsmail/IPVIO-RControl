package com.ipvio.rcontrol.network

import android.net.Uri
import com.ipvio.rcontrol.data.ApiResult
import com.ipvio.rcontrol.data.CategoryItem
import com.ipvio.rcontrol.data.ColourKeySlot
import com.ipvio.rcontrol.data.ColourKeysConfig
import com.ipvio.rcontrol.data.EpisodeItem
import com.ipvio.rcontrol.data.MediaItem
import com.ipvio.rcontrol.data.PlaybackState
import com.ipvio.rcontrol.data.PlaylistItem
import com.ipvio.rcontrol.data.RemoteKey
import com.ipvio.rcontrol.data.SearchResponse
import com.ipvio.rcontrol.data.TitleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class IpvioClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    var host: String = ""
        private set

    @Volatile
    var port: Int = DEFAULT_PORT
        private set

    @Volatile
    var code: String = ""
        private set

    val baseUrl: String
        get() = if (host.isBlank()) "" else "http://$host:$port"

    fun configure(host: String, port: Int, code: String) {
        this.host = host.trim()
        this.port = port.coerceIn(1, 65535)
        this.code = code.trim()
    }

    fun clear() {
        this.host = ""
        this.port = DEFAULT_PORT
        this.code = ""
    }

    private suspend fun getApi(
        path: String,
        params: Map<String, String> = emptyMap()
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val base = baseUrl
        if (base.isBlank()) return@withContext ApiResult.Error("Not connected")
        val urlBuilder = "$base/api/$path".toHttpUrlOrNull()?.newBuilder()
            ?: return@withContext ApiResult.Error("Invalid URL")
        urlBuilder.addQueryParameter("code", code)
        for ((k, v) in params) {
            urlBuilder.addQueryParameter(k, v)
        }
        val startNs = System.nanoTime()
        runCatching {
            val req = Request.Builder()
                .url(urlBuilder.build())
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                when (resp.code) {
                    403 -> ApiResult.WrongCode
                    429 -> ApiResult.RateLimited
                    in 200..299 -> ApiResult.Success(resp.body?.string().orEmpty(), elapsedMs)
                    404 -> ApiResult.Error("Not supported on TV", 404)
                    else -> ApiResult.Error("HTTP ${resp.code}", resp.code)
                }
            }
        }.getOrElse { e ->
            ApiResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun getState(): ApiResult<PlaybackState> = when (val r = getApi("state")) {
        is ApiResult.Success -> runCatching {
            val o = JSONObject(r.data)
            ApiResult.Success(
                PlaybackState(
                    active = o.optBoolean("a", o.optBoolean("active", false)),
                    title = o.optString("t", o.optString("title", "")),
                    playing = o.optBoolean("p", o.optBoolean("playing", false)),
                    posSec = o.optLong("pos", 0L),
                    durSec = o.optLong("dur", 0L),
                    live = o.optBoolean("l", o.optBoolean("live", false)),
                    latencyMs = r.latencyMs
                ),
                latencyMs = r.latencyMs
            )
        }.getOrElse { ApiResult.Error("Invalid state response") }
        is ApiResult.WrongCode -> r
        is ApiResult.RateLimited -> r
        is ApiResult.Error -> r
    }

    suspend fun sendKey(key: RemoteKey, repeat: Int = 0, hold: Boolean = false): ApiResult<Boolean> {
        val params = mutableMapOf("k" to key.wire)
        if (repeat > 0) params["r"] = repeat.toString()
        if (hold) params["hold"] = "1"
        return when (val r = getApi("key", params)) {
            is ApiResult.Success -> ApiResult.Success(r.data.contains("true") || r.data.isNotBlank(), r.latencyMs)
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }
    }

    suspend fun control(cmd: String, value: String = ""): ApiResult<Boolean> {
        val params = mutableMapOf("c" to cmd)
        if (value.isNotEmpty()) params["v"] = value
        return when (val r = getApi("ctl", params)) {
            is ApiResult.Success -> ApiResult.Success(true, r.latencyMs)
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }
    }

    suspend fun search(query: String): ApiResult<SearchResponse> =
        when (val r = getApi("search", mapOf("q" to query))) {
            is ApiResult.Success -> runCatching {
                val o = JSONObject(r.data)
                if (o.optBoolean("loading", false)) {
                    ApiResult.Success(SearchResponse(loading = true), r.latencyMs)
                } else {
                    ApiResult.Success(
                        SearchResponse(
                            movies = parseItems(o.optJSONArray("m") ?: o.optJSONArray("movies"), "m"),
                            series = parseItems(o.optJSONArray("s") ?: o.optJSONArray("series"), "s"),
                            live = parseItems(o.optJSONArray("l") ?: o.optJSONArray("live"), "l"),
                            loading = false
                        ),
                        r.latencyMs
                    )
                }
            }.getOrElse { ApiResult.Error("Invalid search response") }
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun getBrowseCategories(kind: String): ApiResult<List<CategoryItem>> =
        when (val r = getApi("browse", mapOf("k" to kind))) {
            is ApiResult.Success -> runCatching {
                val arr = JSONArray(r.data)
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    CategoryItem(group = o.optString("g"), count = o.optInt("n", 0))
                }
                ApiResult.Success(list, r.latencyMs)
            }.getOrElse { ApiResult.Error("Invalid categories") }
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun getBrowseItems(kind: String, group: String, cursor: String = ""): ApiResult<Pair<List<MediaItem>, String?>> {
        val params = mutableMapOf("k" to kind, "g" to group)
        if (cursor.isNotEmpty()) params["o"] = cursor
        return when (val r = getApi("browse", params)) {
            is ApiResult.Success -> runCatching {
                val o = JSONObject(r.data)
                val items = parseItems(o.optJSONArray("i"), kind)
                val next = o.optString("n").takeIf { it.isNotBlank() && it != "null" }
                ApiResult.Success(items to next, r.latencyMs)
            }.getOrElse { ApiResult.Error("Invalid browse page") }
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }
    }

    suspend fun getFavorites(): ApiResult<List<MediaItem>> = when (val r = getApi("favs")) {
        is ApiResult.Success -> runCatching {
            ApiResult.Success(parseItems(JSONArray(r.data), "l"), r.latencyMs)
        }.getOrElse { ApiResult.Error("Invalid favorites") }
        is ApiResult.WrongCode -> r
        is ApiResult.RateLimited -> r
        is ApiResult.Error -> r
    }

    suspend fun toggleFavorite(id: String): ApiResult<Boolean> =
        when (val r = getApi("fav", mapOf("id" to id))) {
            is ApiResult.Success -> runCatching {
                ApiResult.Success(JSONObject(r.data).optBoolean("f", false), r.latencyMs)
            }.getOrElse { ApiResult.Success(true, r.latencyMs) }
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun getInfo(id: String): ApiResult<TitleInfo> =
        when (val r = getApi("info", mapOf("id" to id))) {
            is ApiResult.Success -> runCatching {
                val o = JSONObject(r.data)
                val gnArr = o.optJSONArray("gn")
                val genres = if (gnArr != null) {
                    (0 until gnArr.length()).mapNotNull { gnArr.optString(it).takeIf { s -> s.isNotBlank() } }
                } else emptyList()
                ApiResult.Success(
                    TitleInfo(
                        id = o.optString("id", id),
                        title = o.optString("t", o.optString("title", "")),
                        kind = o.optString("k", "m"),
                        year = o.optInt("y", 0),
                        poster = o.optString("p"),
                        backdrop = o.optString("b"),
                        overview = o.optString("o", o.optString("overview", "")),
                        rating = o.optDouble("r", 0.0),
                        genres = genres,
                        runtimeMin = o.optInt("rt", 0),
                        pct = o.optInt("pc", 0),
                        season = o.optInt("s", 0),
                        episode = o.optInt("e", 0)
                    ),
                    r.latencyMs
                )
            }.getOrElse { ApiResult.Error("Invalid title info") }
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun getEpisodes(id: String): ApiResult<List<EpisodeItem>> =
        when (val r = getApi("eps", mapOf("id" to id))) {
            is ApiResult.Success -> runCatching {
                val arr = JSONArray(r.data)
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    EpisodeItem(
                        season = o.optInt("s", 1),
                        episode = o.optInt("e", o.optInt("n", i + 1)),
                        title = o.optString("t", "Episode ${i + 1}")
                    )
                }
                ApiResult.Success(list, r.latencyMs)
            }.getOrElse { ApiResult.Success(emptyList(), r.latencyMs) }
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun play(id: String, season: Int = 0, episode: Int = 0): ApiResult<Boolean> {
        val params = mutableMapOf("id" to id)
        if (season > 0) params["s"] = season.toString()
        if (episode > 0) params["e"] = episode.toString()
        return when (val r = getApi("play", params)) {
            is ApiResult.Success -> ApiResult.Success(true, r.latencyMs)
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }
    }

    suspend fun getColourKeys(): ApiResult<ColourKeysConfig> = when (val r = getApi("ckeys")) {
        is ApiResult.Success -> runCatching {
            val o = JSONObject(r.data)
            fun slot(key: String): ColourKeySlot {
                val s = o.optJSONObject(key)
                return if (s != null) {
                    ColourKeySlot(
                        tapLabel = s.optString("tap", s.optString("t", "")),
                        holdLabel = s.optString("hold", s.optString("h", ""))
                    )
                } else ColourKeySlot()
            }
            ApiResult.Success(
                ColourKeysConfig(
                    red = slot("red"),
                    green = slot("green"),
                    yellow = slot("yellow"),
                    blue = slot("blue")
                ),
                r.latencyMs
            )
        }.getOrElse { ApiResult.Success(ColourKeysConfig(), r.latencyMs) }
        is ApiResult.WrongCode -> r
        is ApiResult.RateLimited -> r
        is ApiResult.Error -> r
    }

    suspend fun getPlaylists(): ApiResult<List<PlaylistItem>> = when (val r = getApi("pls")) {
        is ApiResult.Success -> runCatching {
            val arr = JSONArray(r.data)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PlaylistItem(
                    index = o.optInt("i", i),
                    name = o.optString("n", "Playlist ${i + 1}"),
                    host = o.optString("h", ""),
                    activeOnTv = o.optBoolean("a", false),
                    isXtream = o.optBoolean("x", false),
                    server = o.optString("s", ""),
                    user = o.optString("u", "")
                )
            }
            ApiResult.Success(list, r.latencyMs)
        }.getOrElse { ApiResult.Error("Invalid playlists response") }
        is ApiResult.WrongCode -> r
        is ApiResult.RateLimited -> r
        is ApiResult.Error -> r
    }

    suspend fun setMainPlaylist(index: Int): ApiResult<Boolean> =
        when (val r = getApi("plmain", mapOf("i" to index.toString()))) {
            is ApiResult.Success -> ApiResult.Success(true, r.latencyMs)
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun renamePlaylist(index: Int, name: String): ApiResult<Boolean> =
        when (val r = getApi("plren", mapOf("i" to index.toString(), "n" to name.trim()))) {
            is ApiResult.Success -> ApiResult.Success(true, r.latencyMs)
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun deletePlaylist(index: Int): ApiResult<Boolean> =
        when (val r = getApi("pldel", mapOf("i" to index.toString()))) {
            is ApiResult.Success -> ApiResult.Success(true, r.latencyMs)
            is ApiResult.WrongCode -> r
            is ApiResult.RateLimited -> r
            is ApiResult.Error -> r
        }

    suspend fun sendM3uPlaylist(url: String, name: String = ""): ApiResult<Boolean> =
        withContext(Dispatchers.IO) {
            val base = baseUrl
            if (base.isBlank()) return@withContext ApiResult.Error("Not connected")
            val formBuilder = FormBody.Builder()
                .add("code", code)
                .add("url", url.trim())
            if (name.isNotBlank()) {
                formBuilder.add("name", name.trim())
            }
            runCatching {
                val req = Request.Builder()
                    .url("$base/send")
                    .post(formBuilder.build())
                    .build()
                client.newCall(req).execute().use { resp ->
                    when (resp.code) {
                        403 -> ApiResult.WrongCode
                        429 -> ApiResult.RateLimited
                        in 200..299 -> ApiResult.Success(true)
                        else -> ApiResult.Error("HTTP ${resp.code}", resp.code)
                    }
                }
            }.getOrElse { e -> ApiResult.Error(e.message ?: "Network error") }
        }

    private fun parseItems(arr: JSONArray?, defaultKind: String): List<MediaItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            MediaItem(
                id = o.optString("id"),
                title = o.optString("t", o.optString("title", "")),
                year = o.optInt("y", 0),
                quality = o.optString("q"),
                group = o.optString("g"),
                poster = o.optString("p"),
                rating = o.optDouble("r", 0.0),
                kind = defaultKind,
                isFav = o.optBoolean("f", false),
                nowPlaying = o.optString("np")
            )
        }
    }

    companion object {
        const val DEFAULT_PORT = 8765

        data class ParsedRemoteUrl(val host: String, val port: Int, val code: String)

        fun parseRemoteUrl(raw: String?): ParsedRemoteUrl? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val uri = Uri.parse(raw.trim())
                val host = uri.host ?: return null
                val port = if (uri.port > 0) uri.port else DEFAULT_PORT
                val code = uri.getQueryParameter("code").orEmpty().filter { it.isDigit() }
                ParsedRemoteUrl(host, port, code)
            }.getOrNull()
        }
    }
}
