package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.library.TorviaLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryStateTest {
    private fun item(
        name: String = "Film",
        year: String? = "2024",
        type: String = "movie",
        watched: Boolean = false,
        progress: Float = 0f
    ) = MediaItem(id = "id-$name", type = type, name = name, year = year, watched = watched, progress = progress)

    @Test fun anEmptyLibraryAndAnEmptyFilterReadDifferently() {
        val empty = libraryEmptyState(rawIsEmpty = true)
        assertEquals("Nothing here yet", empty.title)
        assertEquals("Jellyfin returned an empty library.", empty.summary)
        assertNull(empty.action)

        val filtered = libraryEmptyState(rawIsEmpty = false)
        assertEquals("No matching titles", filtered.title)
        assertEquals("Try another search or clear the filters.", filtered.summary)
        assertEquals("Clear filters", filtered.action)
    }

    @Test fun theCountLineOnlyMentionsLoadingWhenARefreshIsRunning() {
        assertEquals("12 titles", libraryCountLabel(12, loading = false, total = 40))
        assertEquals("12 titles", libraryCountLabel(12, loading = true, total = null))
        assertEquals("12 titles · loading", libraryCountLabel(12, loading = true, total = 40))
    }

    @Test fun watchedPercentClampsWeirdJellyfinValues() {
        assertEquals(0, watchedPercent(Float.NaN))
        assertEquals(0, watchedPercent(-0.2f))
        assertEquals(42, watchedPercent(0.42f))
        assertEquals(100, watchedPercent(1f))
        assertEquals(100, watchedPercent(1.4f))
    }

    @Test fun aRowShowsYearTypeThenTheWatchedState() {
        assertEquals(listOf("2024 · Movie"), libraryRowMeta(item()))
        assertEquals(listOf("2024 · Movie", "Watched"), libraryRowMeta(item(watched = true)))
        assertEquals(listOf("2024 · Movie", "42% watched"), libraryRowMeta(item(progress = 0.42f)))
        assertEquals(listOf("2024 · Series"), libraryRowMeta(item(type = "series")))
    }

    @Test fun aRowWithoutAYearKeepsTheTypeAndSkipsTheEmptyFactLine() {
        assertEquals(listOf("Movie"), libraryRowMeta(item(year = null)))
    }

    @Test fun versionsAreCountedInUpperCase() {
        assertEquals("3 VERSIONS", libraryVersionsLabel(3))
    }

    @Test fun theHeaderMirrorsTheSharedSyncChain() {
        assertEquals(JellyfinSyncState.Idle, jellyfinSyncState(TorviaLibrary.SyncState.Idle))
        assertEquals(JellyfinSyncState.Syncing, jellyfinSyncState(TorviaLibrary.SyncState.Syncing))
        assertEquals(JellyfinSyncState.Done, jellyfinSyncState(TorviaLibrary.SyncState.Done))
        assertEquals(JellyfinSyncState.Failed, jellyfinSyncState(TorviaLibrary.SyncState.Failed))
    }
}
