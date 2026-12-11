package app.stak.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.stak.nativeapp.data.catalog.titleStatusLabel

class AwardsTest {
    @Test fun readsTheMdbListSentence() {
        val sentence = "Won: Best Performance by an Actress in a Supporting Role in a Series, " +
            "Limited Series or a Motion Picture Made for Television (Oscars, 2018). " +
            "Plus 3 more Oscars, 4 Golden Globes, 8 Emmys."
        val awards = parseAwards(sentence)

        val byName = awards.associateBy { it.organisation }
        assertEquals(4, byName["Oscars"]!!.count)
        assertEquals(2018, byName["Oscars"]!!.year)
        assertEquals(4, byName["Golden Globes"]!!.count)
        assertEquals(8, byName["Emmys"]!!.count)
        // Highest count first, so the block reads best on the page.
        assertEquals("Emmys", awards.first().organisation)
    }

    @Test fun readsATallyWithoutThePlusPrefix() {
        val awards = parseAwards("Won 6 Oscars and 2 BAFTAs")
        val byName = awards.associateBy { it.organisation }
        assertEquals(6, byName["Oscars"]!!.count)
        assertEquals(2, byName["BAFTAs"]!!.count)
    }

    @Test fun neverInventsAnOrganisation() {
        assertTrue(parseAwards("Won: Best Film at the Ljubljana Festival").isEmpty())
        assertTrue(parseAwards(null).isEmpty())
        assertTrue(parseAwards("   ").isEmpty())
    }

    @Test fun readsAlternateNames() {
        val byName = parseAwards("Won 3 Academy Awards and 2 Screen Actors Guild awards").associateBy { it.organisation }
        assertEquals(3, byName["Oscars"]!!.count)
        assertEquals(2, byName["SAG Awards"]!!.count)
    }

    @Test fun dropsTheLeadingWonFromTheSentence() {
        assertEquals("Best Film (Cannes, 2019).", awardSentence("Won: Best Film (Cannes, 2019)."))
        assertNull(awardSentence("Won:"))
        assertNull(awardSentence(null))
    }

    @Test fun statusWordsForSeries() {
        assertEquals("Returning", titleStatusLabel("Returning Series", "Scripted", true))
        assertEquals("Ended", titleStatusLabel("Ended", "Scripted", true))
        assertEquals("Canceled", titleStatusLabel("Canceled", "Scripted", true))
        assertEquals("Limited", titleStatusLabel("Ended", "Miniseries", true))
        assertEquals("Limited", titleStatusLabel("Ended", "Limited Series", true))
    }

    @Test fun releasedFilmsDoNotRepeatTheYear() {
        assertNull(titleStatusLabel("Released", null, false))
        assertEquals("Post production", titleStatusLabel("Post Production", null, false))
    }
}
