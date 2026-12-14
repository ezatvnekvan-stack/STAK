package app.stak.nativeapp.data.tracking

import app.stak.nativeapp.data.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Removing an entry has to suppress both the watch event and the raw Jellyfin row, otherwise the
 * History list rebuilds the removed item from the server state on the next sync.
 */
class HistorySuppressionTest {
    private fun episode(watchedAt: Long) = JournalEntry(
        MediaItem(
            id = "jellyfin:ep1",
            type = "episode",
            name = "Mr. Robot",
            season = 1,
            episode = 1,
            jellyfinId = "ep1",
        ),
        watchedAt,
        true,
        "Jellyfin",
        watchedAt,
        "scope",
    )

    @Test fun aSuppressedEntryLeavesTheHistory() {
        val entry = episode(1_000L)
        assertEquals(1, serverViewingHistory("scope", emptyList(), listOf(entry)).size)
        assertTrue(serverViewingHistory("scope", emptyList(), listOf(entry), entry.aliases()).isEmpty())
    }

    @Test fun anotherTimeIsNotSuppressed() {
        val entry = episode(1_000L)
        val other = episode(2_000L)
        assertEquals(1, serverViewingHistory("scope", emptyList(), listOf(other), entry.aliases()).size)
    }

    @Test fun theEventAndTheRowShareTheSameAliases() {
        val entry = episode(1_000L)
        val event = WatchEvent(entry.aliases().first(), entry.media, entry.watchedAt, "Jellyfin", "scope")
        assertEquals(entry.aliases(), event.journal().aliases())
    }
}
