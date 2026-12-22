package com.ipvio.rcontrol.data

enum class ConnectionState {
    OFFLINE,
    SCANNING,
    CONNECTING,
    CONNECTED,
    AUTH_REQUIRED,
    RATE_LIMITED
}

enum class AppThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class AppLanguage(val code: String) {
    EN("en"),
    AR("ar"),
    SYSTEM("system");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/**
 * Verified wire keys supported by the IPVIO TV HTTP server (/api/key?k=...).
 * Note: Volume uses /api/ctl?c=vol&v=1|-1, Stop uses /api/ctl?c=stop,
 * and Pause during active playback uses /api/ctl?c=pause.
 */
enum class RemoteKey(val wire: String) {
    UP("up"),
    DOWN("down"),
    LEFT("left"),
    RIGHT("right"),
    OK("ok"),
    BACK("back"),
    PLAY_PAUSE("playpause"),
    MUTE("mute"),
    CH_UP("chup"),
    CH_DOWN("chdown"),
    LIVE("live"),
    GUIDE("guide"),
    MOVIES("movies"),
    SERIES("series"),
    SPORT("sport"),
    RED("red"),
    GREEN("green"),
    YELLOW("yellow"),
    BLUE("blue")
}

data class SavedDevice(
    val host: String,
    val port: Int = 8765,
    val code: String = "",
    val label: String = "",
    val lastConnectedMs: Long = 0L
) {
    val id: String get() = "$host:$port"
    val displayName: String get() = label.ifBlank { host }
}

data class DiscoveredDevice(
    val host: String,
    val port: Int,
    val latencyMs: Long,
    val name: String = "IPVIO TV",
    val source: String = "LAN"
) {
    val id: String get() = "$host:$port"
}

sealed class ScanEvent {
    data class Progress(val scanned: Int, val total: Int, val message: String = "") : ScanEvent()
    data class Found(val device: DiscoveredDevice) : ScanEvent()
    data class Finished(val foundCount: Int) : ScanEvent()
}

data class PlaybackState(
    val active: Boolean = false,
    val title: String = "",
    val playing: Boolean = false,
    val posSec: Long = 0L,
    val durSec: Long = 0L,
    val live: Boolean = false,
    val latencyMs: Long = 0L
)

data class MediaItem(
    val id: String,
    val title: String,
    val year: Int = 0,
    val quality: String = "",
    val group: String = "",
    val poster: String = "",
    val rating: Double = 0.0,
    val kind: String = "m",
    val isFav: Boolean = false,
    val nowPlaying: String = ""
)

data class TitleInfo(
    val id: String,
    val title: String,
    val kind: String = "m",
    val year: Int = 0,
    val poster: String = "",
    val backdrop: String = "",
    val overview: String = "",
    val rating: Double = 0.0,
    val genres: List<String> = emptyList(),
    val runtimeMin: Int = 0,
    val pct: Int = 0,
    val season: Int = 0,
    val episode: Int = 0
)

data class EpisodeItem(
    val season: Int,
    val episode: Int,
    val title: String
)

data class CategoryItem(
    val group: String,
    val count: Int = 0
)

data class SearchResponse(
    val movies: List<MediaItem> = emptyList(),
    val series: List<MediaItem> = emptyList(),
    val live: List<MediaItem> = emptyList(),
    val loading: Boolean = false
)

data class ColourKeySlot(
    val tapLabel: String = "",
    val holdLabel: String = ""
)

data class ColourKeysConfig(
    val red: ColourKeySlot = ColourKeySlot(),
    val green: ColourKeySlot = ColourKeySlot(),
    val yellow: ColourKeySlot = ColourKeySlot(),
    val blue: ColourKeySlot = ColourKeySlot()
)

data class PlaylistItem(
    val index: Int,
    val name: String,
    val host: String = "",
    val activeOnTv: Boolean = false,
    val isXtream: Boolean = false,
    val server: String = "",
    val user: String = ""
)

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val latencyMs: Long = 0L) : ApiResult<T>()
    data object WrongCode : ApiResult<Nothing>()
    data object RateLimited : ApiResult<Nothing>()
    data class Error(val message: String, val httpCode: Int = 0) : ApiResult<Nothing>()
}
