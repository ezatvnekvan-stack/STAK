package app.stak.nativeapp.data.catalog
import com.google.gson.JsonParser
import app.stak.nativeapp.data.net.text

data class HomeSection(val id: String, val title: String, val type: String = "movie", val category: String = "trending", val enabled: Boolean = true, val year: Int? = null)

object HomeSections {
    fun defaults(): List<HomeSection> {
        val year = java.time.LocalDate.now().year
        return listOf(
            HomeSection("continue", "Up next"),
            HomeSection("coming_up", "Coming up"),
            HomeSection("most_anticipated", "Most anticipated"),
            HomeSection("for_you", "Recently added"),
            HomeSection("trending_movie", "Trending · Top 10"),
            HomeSection("watchlist", "Your watchlist", enabled = false),
            HomeSection("trending_series", "Trending series", "series", enabled = false),
            HomeSection("anticipated_movie", "Most anticipated movies", category="anticipated", enabled = false),
            HomeSection("anticipated_series", "Most anticipated series", "series", "anticipated", false),
            HomeSection("top_movie", "Top rated movies", category = "top", enabled = false),
            HomeSection("new_movie", "Released in $year · movies", category = "new", year = year, enabled = false),
            HomeSection("top_series", "Top rated series", "series", "top", false),
            HomeSection("new_series", "Released in $year · series", "series", "new", false, year)
        )
    }

    fun read(json: String?): List<HomeSection> {
        val defaults = defaults()
        if (json.isNullOrBlank()) return defaults
        return try {
            val flags = JsonParser.parseString(json).asJsonArray.mapNotNull { entry ->
                val item = entry.asJsonObject
                val id = item.text("id") ?: return@mapNotNull null
                id to (item.get("on")?.asBoolean ?: true)
            }.toMap()
            // Rows saved before the 6th-step Home redesign do not know the new
            // primary sections; give those installs the new defaults once.
            if ("most_anticipated" !in flags) return defaults
            defaults.map { it.copy(enabled = flags[it.id] ?: it.enabled) }
        } catch (_: RuntimeException) { defaults }
    }
}
