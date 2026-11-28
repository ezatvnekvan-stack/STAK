package app.stak.nativeapp.data
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.net.MdbListRatings

class MdbListRatingsTest {
    private fun json(s: String) = JsonParser.parseString(s).asJsonObject
    @Test fun mapsCriticScoresAndReusesTheCache() = runBlocking {
        var calls = 0
        val client = MdbListRatings({ "synthetic-key" }, { _, _, _ ->
            calls++
            json("""{"ratings":[{"source":"imdb","value":8.5},{"source":"tomatoes","value":94,"votes":412},{"source":"metacritic","value":82,"votes":58}]}""")
        })
        val first = client.get("tt1234567", "movie")
        assertEquals(94, first.tomatoes); assertEquals(412, first.tomatoesReviews)
        assertEquals(82, first.metacritic); assertEquals(58, first.metacriticReviews)
        assertEquals(8.5, first.imdb!!, .001)
        client.get("tt1234567", "movie")
        assertEquals(1, calls)
    }
    @Test fun missingScoresStayNullAndAreNeverInvented() = runBlocking {
        val client = MdbListRatings({ "synthetic-key" }, { _, _, _ -> json("""{"ratings":[]}""") })
        val empty = client.get("tt7654321", "series")
        assertNull(empty.tomatoes); assertNull(empty.metacritic); assertTrue(empty.isEmpty)
        assertEquals(null, empty.imdb)
    }
    @Test fun zeroAndOutOfRangeValuesAreIgnored() = runBlocking {
        val client = MdbListRatings({ "synthetic-key" }, { _, _, _ ->
            json("""{"ratings":[{"source":"tomatoes","value":0},{"source":"metacritic","value":140}]}""")
        })
        val r = client.get("tt3333333", "movie")
        assertNull(r.tomatoes); assertNull(r.metacritic)
    }
    @Test fun blankKeySkipsTheRequestEntirely() = runBlocking {
        var calls = 0
        val client = MdbListRatings({ "" }, { _, _, _ -> calls++; json("{}") })
        assertTrue(client.get("tt2222222", "movie").isEmpty)
        assertEquals(0, calls)
    }
    @Test fun providerFailureSurfacesAsIOException() = runBlocking {
        val client = MdbListRatings({ "synthetic-key" }, { _, _, _ -> throw java.io.IOException("down") })
        try { client.get("tt1111111", "movie"); fail("Expected a failure") } catch (_: java.io.IOException) { }
    }
}
