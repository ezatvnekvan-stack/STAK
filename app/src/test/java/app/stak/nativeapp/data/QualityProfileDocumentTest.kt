package app.stak.nativeapp.data

import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.rules.WatchModes
import app.stak.nativeapp.data.settings.QualityChoice
import app.stak.nativeapp.data.settings.QualityPresets
import app.stak.nativeapp.data.settings.QualityProfileCodec
import app.stak.nativeapp.data.settings.QualityProfileDocument

class QualityProfileDocumentTest {
    private val empty = QualityProfileDocument()

    @Test fun aFreshInstallStartsFromTheFirstPreset() {
        assertEquals("4K first", empty.defaultName("movie"))
        assertEquals("4K first", empty.defaultName("series"))
        assertEquals(QualityChoice(), empty.choiceFor("movie"))
        assertEquals(listOf("4K first", "HDR/DV first", "Balanced", "Small files"), empty.names())
    }

    @Test fun aSavedProfileCanBecomeTheDefaultForOneKind() {
        val strict = QualityChoice(resolution = WatchModes.RESOLUTION_2160_ONLY, waitHours = 0, preferDynamicRange = true)
        val document = empty.withSaved("4K only", strict).withDefault("4K only", "movie")
        assertEquals(strict, document.choiceFor("movie"))
        assertEquals(QualityChoice(), document.choiceFor("series"))
        assertTrue(document.isDefault("4K only", "movie"))
        assertFalse(document.isDefault("4K only", "series"))
        assertEquals("4K only", document.nameFor(strict))
    }

    @Test fun savingTheSameNameOverwritesInsteadOfDuplicating() {
        val first = empty.withSaved("Mine", QualityChoice(waitHours = 0))
        val second = first.withSaved("Mine", QualityChoice(waitHours = 168))
        assertEquals(1, second.saved().size)
        assertEquals(168, second.saved().single().choice.waitHours)
    }

    @Test fun presetNamesAndBlankNamesAreRefused() {
        assertEquals(empty, empty.withSaved("4K first", QualityChoice()))
        assertEquals(empty, empty.withSaved("   ", QualityChoice()))
        assertEquals(empty, empty.withSaved("x".repeat(60), QualityChoice()))
        assertNotNull(empty.checkName("4K first"))
        assertNull(empty.checkName("My own 4K"))
    }

    @Test fun theProfileListIsBoundedAndSaysWhy() {
        var document = empty
        repeat(QualityProfileDocument.MAX_SAVED) { index ->
            document = document.withSaved("P$index", QualityChoice(checkMinutes = 30))
        }
        assertEquals(QualityProfileDocument.MAX_SAVED, document.saved().size)
        assertEquals("At most ${QualityProfileDocument.MAX_SAVED} profiles. Delete one first.",
            document.checkName("One more"))
        assertSame(document, document.withSaved("One more", QualityChoice()))
        // Overwriting an existing name still works at the limit.
        assertEquals(QualityProfileDocument.MAX_SAVED,
            document.withSaved("P0", QualityChoice(waitHours = 24)).saved().size)
    }

    @Test fun renamingMovesTheDefaultToo() {
        val document = empty.withSaved("Mine", QualityChoice()).withDefault("Mine", "series")
        val renamed = document.renamed("Mine", "Series pick")
        assertNotNull(renamed.savedNamed("Series pick"))
        assertNull(renamed.savedNamed("Mine"))
        assertEquals("Series pick", renamed.defaultSeries)
        assertEquals("4K first", renamed.defaultMovie)
        assertNotNull(renamed.checkName("4K first", renaming = "Series pick"))
        assertNull(renamed.checkName("Series pick", renaming = "Series pick"))
    }

    @Test fun deletingTheDefaultFallsBackToTheFirstPreset() {
        val document = empty.withSaved("Mine", QualityChoice()).withDefault("Mine", "movie").deleted("Mine")
        assertTrue(document.saved().isEmpty())
        assertEquals("4K first", document.defaultMovie)
        assertEquals("4K first", document.defaultSeries)
    }

    @Test fun choosingAProfileKeepsTheTitlesOwnScope() {
        val document = empty.withSaved("4K waiting", QualityChoice(waitHours = 168))
        val current = QualityChoice(allSeasons = false, seasons = setOf(2), includeSpecials = true, onlyNew = true)
        val applied = document.appliedTo("4K waiting", current)
        assertEquals(168, applied.waitHours)
        assertFalse(applied.allSeasons)
        assertEquals(setOf(2), applied.seasons)
        assertTrue(applied.includeSpecials)
        assertTrue(applied.onlyNew)
        // An unknown profile name changes nothing.
        assertEquals(current, document.appliedTo("nope", current))
    }

    @Test fun anUnknownCombinationIsCalledCustom() {
        assertEquals(QualityProfileDocument.CUSTOM, empty.nameFor(QualityChoice(waitHours = 6)))
        assertEquals("Custom", QualityPresets.nameFor(QualityChoice(waitHours = 6)))
    }

    @Test fun copyNamesStayUnique() {
        assertEquals("Mine copy", empty.copyNameOf("Mine"))
        assertEquals("4K first copy", empty.copyNameOf("4K first"))
        val document = empty.withSaved("Mine", QualityChoice()).withSaved("Mine copy", QualityChoice())
        assertEquals("Mine copy 2", document.copyNameOf("Mine"))
    }

    @Test fun encodedProfilesRoundTrip() {
        val document = empty
            .withSaved("A", QualityChoice(preferDynamicRange = true, maxGb = 12.0))
            .withSaved("B", QualityChoice(resolution = WatchModes.RESOLUTION_1080_ONLY))
            .withDefault("A", "series")
        assertEquals(document, QualityProfileCodec.decode(QualityProfileCodec.encode(document)))
    }

    @Test fun decodingToleratesBrokenOrPartialJson() {
        assertEquals(empty, QualityProfileCodec.decode(null))
        assertEquals(empty, QualityProfileCodec.decode(""))
        assertEquals(empty, QualityProfileCodec.decode("{"))
        val partial = QualityProfileCodec.decode("""{"profiles":[{"name":"X"}],"defaultMovie":"X"}""")
        assertEquals("X", partial.saved().single().name)
        assertEquals(QualityChoice(), partial.saved().single().choice)
        assertEquals("X", partial.defaultMovie)
        assertEquals("4K first", partial.defaultSeries)
    }
}
