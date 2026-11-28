package app.stak.nativeapp

import app.stak.nativeapp.data.catalog.Acting
import app.stak.nativeapp.data.catalog.Appearance
import app.stak.nativeapp.data.catalog.Directing
import app.stak.nativeapp.data.catalog.Writing
import app.stak.nativeapp.data.catalog.mapPersonPage
import app.stak.nativeapp.data.catalog.mapPersonSummary
import app.stak.nativeapp.data.catalog.personNameMatches
import app.stak.nativeapp.data.catalog.personPortrait
import app.stak.nativeapp.data.catalog.personThumb
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.stak.nativeapp.data.settings.summary

class PersonMappingTest {
    private fun json(value: String) = JsonParser.parseString(value).asJsonObject

    private fun page(profile: String, credits: String) =
        mapPersonPage("1", json(profile), json(credits))

    private val director = """{"name":"Denis Villeneuve","known_for_department":"Directing","birthday":"1967-10-03","place_of_birth":"Trois-Rivières, Canada"}"""
    private val actor = """{"name":"Zendaya","known_for_department":"Acting","birthday":"1996-09-01"}"""

    @Test
    fun searchResultCarriesTheFactsTheRowShows() {
        val summary = mapPersonSummary(
            json(
                """{"id":137427,"name":"Denis Villeneuve","known_for_department":"Directing",
                   "profile_path":"/zd.jpg","popularity":42.5,
                   "known_for":[{"title":"Dune"},{"title":"Arrival"},{"title":"Blade Runner 2049"}]}"""
            )
        )!!
        assertEquals("137427", summary.id)
        assertEquals("Directing", summary.department)
        assertEquals("https://image.tmdb.org/t/p/w185/zd.jpg", summary.profile)
        assertEquals("Dune, Arrival", summary.knownFor)
        assertEquals(42.5, summary.popularity, 0.001)
    }

    @Test
    fun nameMatchingIsStrictEnoughToKeepThePeopleTabQuiet() {
        assertTrue(personNameMatches("villeneuve", "Denis Villeneuve"))
        assertTrue(personNameMatches("VILLENEUVE", "denis villeneuve"))
        assertTrue(personNameMatches("zend", "Zendaya"))
        assertTrue(personNameMatches("zendya", "Zendaya"))
        assertTrue(personNameMatches("denis villeneuve", "Denis Villeneuve"))
        assertFalse(personNameMatches("dune", "Denis Villeneuve"))
        assertFalse(personNameMatches("villeneuve", "Christopher Nolan"))
        assertFalse(personNameMatches("zz", "Zendaya"))
        assertFalse(personNameMatches("villeneuve", ""))
    }

    @Test
    fun diacriticsDoNotHideAMatch() {
        assertTrue(personNameMatches("garci", "García"))
        assertTrue(personNameMatches("del toro", "Guillermo del Toro"))
    }

    @Test
    fun aDirectorGetsDirectingFirstAndDoesNotShowSelfAppearancesAsActing() {
        val page = page(
            director,
            """
            {"cast":[
              {"id":603,"media_type":"movie","title":"Dune","release_date":"2021-09-15","character":"Himself","order":4,"popularity":60,"vote_count":9000},
              {"id":78,"media_type":"tv","name":"Talk Show","first_air_date":"2020-01-01","character":"Self","order":1,"popularity":90,"vote_count":10}
            ],
            "crew":[
              {"id":329865,"media_type":"movie","title":"Arrival","release_date":"2016-11-10","job":"Director","popularity":55,"vote_count":8000},
              {"id":438631,"media_type":"movie","title":"Dune","release_date":"2021-09-15","job":"Director","popularity":65,"vote_count":9000},
              {"id":438631,"media_type":"movie","title":"Dune","release_date":"2021-09-15","job":"Writer","popularity":65,"vote_count":9000},
              {"id":5,"media_type":"movie","title":"Thanks Only","release_date":"2010-01-01","job":"Thanks","popularity":1,"vote_count":1}
            ]}
            """
        )
        assertEquals(Directing, page.roles.first().id)
        assertEquals(2, page.creditsByRole[Directing]?.size)
        assertEquals(listOf("Director", "Writer"), page.creditsByRole[Directing]!!.first { it.item.name == "Dune" }.roles)
        assertNull(page.creditsByRole[Acting])
        assertEquals(2, page.appearances.size)
        assertTrue(page.creditsByRole.values.flatten().none { it.item.name == "Thanks Only" })
        assertEquals("Dune", page.knownFor.first().item.name)
    }

    @Test
    fun anActorKeepsTheWholeCareerButStillHidesSelfShots() {
        val page = page(
            actor,
            """
            {"cast":[
              {"id":1,"media_type":"movie","title":"Dune: Part Two","release_date":"2024-02-27","character":"Chani","order":1,"popularity":80,"vote_count":12000},
              {"id":2,"media_type":"movie","title":"Small Part","release_date":"2022-01-01","character":"Barista","order":30,"popularity":10,"vote_count":100},
              {"id":3,"media_type":"tv","name":"Interview Show","first_air_date":"2023-01-01","character":"Self","order":1,"popularity":30,"vote_count":10}
            ],"crew":[]}
            """
        )
        assertEquals(Acting, page.roles.first().id)
        assertEquals(2, page.creditsByRole[Acting]?.size)
        assertEquals(1, page.appearances.size)
        assertEquals("Self", page.appearances.first().character ?: "Self")
        assertEquals("as Chani", page.creditsByRole[Acting]!!.first().character?.let { "as $it" })
    }

    @Test
    fun aOneSceneCameoOfANonActorDoesNotPoseAsActing() {
        val page = page(
            director,
            """
            {"cast":[{"id":9,"media_type":"movie","title":"Cameo","release_date":"2019-01-01","character":"Man at party","order":25,"popularity":5,"vote_count":50}],
             "crew":[{"id":10,"media_type":"movie","title":"Real Film","release_date":"2018-01-01","job":"Director","popularity":20,"vote_count":900}]}
            """
        )
        assertNull(page.creditsByRole[Acting])
        assertEquals(1, page.appearances.size)
        assertEquals(Directing, page.creditsByRole.keys.first())
    }

    @Test
    fun knownForUsesOnlyThePrimaryRoleAndSortsByScore() {
        val page = page(
            director,
            """
            {"cast":[],
             "crew":[
               {"id":1,"media_type":"movie","title":"A","release_date":"2020-01-01","job":"Director","popularity":10,"vote_count":100},
               {"id":2,"media_type":"movie","title":"B","release_date":"2021-01-01","job":"Director","popularity":50,"vote_count":100},
               {"id":3,"media_type":"movie","title":"C","release_date":"2022-01-01","job":"Writer","popularity":99,"vote_count":999}
             ]}
            """
        )
        assertEquals(listOf("B", "A"), page.knownFor.map { it.item.name })
        assertEquals(Writing, page.roles.last().id)
    }

    @Test
    fun imageUrlsStayOnTheOriginalHost() {
        assertNull(personThumb(null))
        assertNull(personPortrait("  "))
        assertEquals("https://image.tmdb.org/t/p/w185/a.jpg", personThumb("a.jpg"))
        assertEquals("https://image.tmdb.org/t/p/w342/a.jpg", personPortrait("/a.jpg"))
    }
}
