package app.stak.nativeapp.data.catalog

import app.stak.nativeapp.data.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The person page derives its counts, chart buckets and groupings locally from the credits, so
 * these rules are worth pinning down: a wrong lead-role count or a year group in the wrong place
 * is visible on every single person page.
 */
class PeopleTest {
    private fun credit(
        id: String,
        name: String,
        type: String = "movie",
        year: String = "2019",
        department: String = Acting,
        order: Int = 0,
        score: Double = 1.0,
        episodes: Int? = null,
    ) = PersonCredit(
        item = MediaItem(id = "tmdb:$id", type = type, name = name, year = year),
        department = department,
        roles = if (department == Acting) emptyList() else listOf(departmentLabelForTest(department)),
        character = if (department == Acting) "Role" else null,
        year = year,
        order = order,
        score = score,
        episodes = episodes,
    )

    private fun departmentLabelForTest(department: String) = when (department) {
        Directing -> "Director"
        Writing -> "Writer"
        else -> "Producer"
    }

    @Test
    fun `stats split films and series and find the active span`() {
        val stats = personStats(
            listOf(
                credit("1", "A", "movie", "2014"),
                credit("2", "B", "series", "2017"),
                credit("3", "C", "movie", "2023"),
            )
        )
        assertEquals(3, stats.credits)
        assertEquals(2, stats.films)
        assertEquals(1, stats.series)
        assertEquals(2014, stats.firstYear ?: 0)
        assertEquals(2023, stats.lastYear ?: 0)
        assertEquals(listOf("2010s" to 2, "2020s" to 1), stats.decades)
    }

    @Test
    fun `busiest year prefers the newer year on a tie`() {
        val stats = personStats(
            listOf(
                credit("1", "A", year = "2019"),
                credit("2", "B", year = "2023"),
                credit("3", "C", year = "2023"),
                credit("4", "D", year = "2019"),
            )
        )
        assertEquals(2023, stats.busiestYear ?: 0)
        assertEquals(2, stats.busiestCount)
    }

    @Test
    fun `lead roles only count acting credits inside the first four billings`() {
        val stats = personStats(
            listOf(
                credit("1", "Lead", order = 0),
                credit("2", "Second", order = 3),
                credit("3", "Small", order = 9),
                credit("4", "Directed", department = Directing),
            )
        )
        assertEquals(2, stats.leadRoles)
    }

    @Test
    fun `newest sorting is year first and score second`() {
        val old = credit("1", "Old", year = "2010", score = 99.0)
        val newLow = credit("2", "New low", year = "2024", score = 2.0)
        val newHigh = credit("3", "New high", year = "2024", score = 8.0)
        val sorted = sortedPersonCredits(listOf(old, newLow, newHigh), newestFirst = true)
        assertEquals(listOf("New high", "New low", "Old"), sorted.map { it.item.name })
    }

    @Test
    fun `popular order is left untouched`() {
        val first = credit("1", "First", score = 9.0)
        val second = credit("2", "Second", score = 1.0)
        assertEquals(listOf(first, second), sortedPersonCredits(listOf(first, second), newestFirst = false))
    }

    @Test
    fun `year groups run newest first with unknown years last`() {
        val groups = personYearGroups(
            listOf(
                credit("1", "A", year = "2018"),
                credit("2", "B", year = "2022"),
                credit("3", "C", year = ""),
                credit("4", "D", year = "2022"),
            )
        )
        assertEquals(listOf("2022", "2018", "TBA"), groups.map { it.first })
        assertEquals(2, groups.first().second.size)
    }

    @Test
    fun `type filter keeps all titles for all and narrows otherwise`() {
        val credits = listOf(
            credit("1", "Film", type = "movie"),
            credit("2", "Show", type = "series"),
        )
        assertEquals(2, filterPersonCredits(credits, "all").size)
        assertEquals(listOf("Film"), filterPersonCredits(credits, "movie").map { it.item.name })
        assertEquals(listOf("Show"), filterPersonCredits(credits, "series").map { it.item.name })
    }

    @Test
    fun `empty credits produce empty stats without crashing`() {
        val stats = personStats(emptyList())
        assertEquals(0, stats.credits)
        assertNull(stats.firstYear)
        assertTrue(stats.decades.isEmpty())
    }

    @Test
    fun `episodes are kept for television credits`() {
        val show = credit("1", "Show", type = "series", episodes = 24)
        assertEquals(24, show.episodes ?: 0)
    }
}
