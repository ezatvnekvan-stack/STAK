package app.stak.nativeapp.data.catalog
import kotlin.math.roundToInt
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.net.number

/**
 * One colour band of the episode rating grid. Bands are half-open from [min]:
 * a 9.5+ episode is Absolute Cinema, 9.0–9.4 Awesome, and so on.
 *
 * The colours follow the reference grid the owner sent, slightly darkened inks
 * for the light fills so the numbers stay readable on the dark app.
 */
data class RatingBand(val label: String, val fill: Long, val ink: Long, val min: Double)

object EpisodeRatingBands {
    val all = listOf(
        RatingBand("Absolute Cinema", 0xFF3B9DE8, 0xFFFFFFFF, 9.5),
        RatingBand("Awesome", 0xFF1F7A4D, 0xFFFFFFFF, 9.0),
        RatingBand("Great", 0xFF2ECC71, 0xFF08120C, 8.0),
        RatingBand("Good", 0xFFF1D11A, 0xFF141200, 7.0),
        RatingBand("Regular", 0xFFF39C12, 0xFF1A0E00, 6.0),
        RatingBand("Bad", 0xFFE74C3C, 0xFF180604, 5.0),
        RatingBand("Garbage", 0xFF8E44AD, 0xFFFFFFFF, 0.0)
    )

    /** Rounds to one decimal first, so 8.95 is a 9.0 episode. */
    fun round(rating: Double): Double = (rating * 10.0).roundToInt() / 10.0

    fun of(rating: Double?): RatingBand? {
        val value = rating?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val rounded = round(value)
        return all.firstOrNull { rounded >= it.min }
    }

    fun label(rating: Double?): String? = of(rating)?.label
}

/** One season/episode cell; the rating may be unknown (not synced yet). */
data class EpisodeCell(val season: Int, val episode: Int, val rating: Double?)

/**
 * The grid is season columns by episode rows, so uneven seasons simply leave
 * empty cells instead of shifting everything.
 */
data class EpisodeGrid(
    val seasons: List<Int>,
    val maxEpisodes: Int,
    val cells: Map<String, Double?>,
    val averages: Map<Int, Double?>,
    val present: Set<String> = emptySet()
) {
    fun cell(season: Int, episode: Int): Double? = cells[key(season, episode)]

    fun exists(season: Int, episode: Int): Boolean = key(season, episode) in present

    fun hasRatings(): Boolean = cells.values.any { it != null }

    companion object {
        fun key(season: Int, episode: Int) = "$season:$episode"

        /** Specials (season 0) stay out of the grid. */
        fun build(episodes: List<Episode>, maxEpisodes: Int = 60, rating: (Int, Int) -> Double?): EpisodeGrid {
            val seasons = episodes.map { it.season }.filter { it > 0 }.distinct().sorted()
            if (seasons.isEmpty()) return EpisodeGrid(emptyList(), 0, emptyMap(), emptyMap())
            val highest = episodes.filter { it.season > 0 }.maxOfOrNull { it.episode } ?: 1
            val rows = maxEpisodes.coerceAtMost(maxOf(highest, 1))
            val cells = HashMap<String, Double?>()
            val present = HashSet<String>()
            val averages = LinkedHashMap<Int, Double?>()
            for (season in seasons) {
                val numbers = episodes.filter { it.season == season }.map { it.episode }.filter { it in 1..rows }
                val scores = ArrayList<Double>()
                for (number in 1..rows) {
                    if (number !in numbers) continue
                    present += key(season, number)
                    val value = rating(season, number)?.takeIf { it > 0.0 }
                    cells[key(season, number)] = value
                    value?.let { scores += it }
                }
                averages[season] = scores.takeIf { it.isNotEmpty() }?.average()?.let { EpisodeRatingBands.round(it) }
            }
            return EpisodeGrid(seasons, rows, cells, averages, present)
        }
    }
}
