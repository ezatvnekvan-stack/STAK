package app.stak.nativeapp.data.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncStatusParseTest {
    @Test fun readsThePascalCaseLastBlock() {
        val status = parseSyncStatus(
            """{"moviesPath":"/media/Movies","hasKey":true,"last":{"FinishedUtc":"2026-12-04T09:00:18.5934934Z","Ok":true,"Added":2,"LibrariesScanned":2,"Message":"27 movies"}}"""
        )
        assertNotNull(status)
        assertEquals("2026-12-04T09:00:18.5934934Z", status!!.finishedUtc)
        assertTrue(status.ok)
        assertEquals(2, status.added)
        assertEquals(2, status.librariesScanned)
        assertEquals("27 movies", status.message)
    }

    @Test fun missingLastBlockIsNull() {
        assertNull(parseSyncStatus("""{"hasKey":true}"""))
    }

    @Test fun brokenBodyIsNull() {
        assertNull(parseSyncStatus("<html>not the plugin</html>"))
    }

    @Test fun missingFieldsFallBackToSafeDefaults() {
        val status = parseSyncStatus("""{"last":{"FinishedUtc":"2026-12-04T09:00:18Z"}}""")!!
        assertFalse(status.ok)
        assertEquals(0, status.added)
        assertEquals(0, status.librariesScanned)
    }
}
