package app.stak.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import app.stak.nativeapp.data.catalog.titleStatusLabel

class TitleStatusTest {
    @Test fun statusWordsForSeries() {
        assertEquals("Returning", titleStatusLabel("Returning Series", "Scripted", true))
        assertEquals("Ended", titleStatusLabel("Ended", "Scripted", true))
        assertEquals("Canceled", titleStatusLabel("Canceled", "Scripted", true))
        assertEquals("Limited", titleStatusLabel("Ended", "Miniseries", true))
        assertEquals("Limited", titleStatusLabel("Ended", "Limited Series", true))
        assertEquals("In production", titleStatusLabel("In Production", "Scripted", true))
        assertEquals("Planned", titleStatusLabel("Planned", "Scripted", true))
    }

    @Test fun releasedFilmsDoNotRepeatTheYear() {
        assertNull(titleStatusLabel("Released", null, false))
        assertEquals("Post production", titleStatusLabel("Post Production", null, false))
        assertEquals("Rumored", titleStatusLabel("Rumored", null, false))
    }

    @Test fun unknownStatusIsPassedThroughAndEmptyIsNull() {
        assertEquals("On hiatus", titleStatusLabel("On hiatus", null, true))
        assertNull(titleStatusLabel(null, null, true))
        assertNull(titleStatusLabel("   ", null, true))
    }
}
