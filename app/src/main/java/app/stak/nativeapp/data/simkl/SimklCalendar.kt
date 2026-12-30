package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ReleaseEvent
import com.google.gson.JsonObject
import java.time.Instant
import java.time.ZoneId

data class SimklCalendarEntry(
    val simklId: Long,
    val kind: SimklKind,
    val dateMillis: Long,
    val hasTime: Boolean,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val showTitle: String,
    val posterUrl: String?,
    val finaleType: Int?,
)

/** Convert a Simkl calendar entry into the existing Home/Calendar release event shape. */
fun SimklCalendarEntry.toReleaseEvent(): ReleaseEvent {
    val zone = when {
        hasTime -> ZoneId.systemDefault()
        kind == SimklKind.ANIME -> ZoneId.of("Asia/Tokyo")
        else -> ZoneId.of("America/New_York")
    }
    val date = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
    val media = MediaItem(
        id = "simkl:$simklId",
        type = if (kind == SimklKind.MOVIE) "movie" else "series",
        name = showTitle,
        poster = posterUrl,
        background = posterUrl,
    )
    return ReleaseEvent(
        media = media,
        date = date,
        title = episodeTitle?.takeIf { it.isNotBlank() } ?: showTitle,
        season = season,
        episode = episode,
        artwork = posterUrl,
    )
}

/** Parse a Simkl v2 calendar data file (calendar[] + metadata{} keyed by simkl_id). */
fun parseSimklCalendar(obj: JsonObject, kind: SimklKind): List<SimklCalendarEntry> {
    val metadata = obj.getAsJsonObject("metadata") ?: return emptyList()
    val calendar = obj.get("calendar")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
    val out = mutableListOf<SimklCalendarEntry>()
    for (element in calendar) {
        val row = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        val simklId = SimklParser.parseId(row.get("simkl_id")) ?: continue
        val meta = metadata.get(simklId.toString())?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        val date = SimklTime.parseMillis(row.get("date")?.takeIf { it.isJsonPrimitive }?.asString) ?: continue
        val episode = row.getAsJsonObject("episode")
        val hasTime = row.get("has_time")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: true
        val posterFragment = meta.get("poster")?.takeIf { it.isJsonPrimitive }?.asString
        out += SimklCalendarEntry(
            simklId = simklId,
            kind = kind,
            dateMillis = date,
            hasTime = hasTime,
            season = episode?.let { runCatching { it.get("season")?.asInt }.getOrNull() },
            episode = episode?.let { runCatching { it.get("episode")?.asInt }.getOrNull() },
            episodeTitle = episode?.get("title")?.takeIf { it.isJsonPrimitive }?.asString,
            showTitle = meta.get("title")?.takeIf { it.isJsonPrimitive }?.asString ?: "Untitled",
            posterUrl = SimklParser.posterUrl(posterFragment),
            finaleType = runCatching { row.get("finale_type")?.takeIf { !it.isJsonNull }?.asInt }.getOrNull(),
        )
    }
    return out
}
