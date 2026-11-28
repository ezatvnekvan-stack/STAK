package app.stak.nativeapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeStateTest {
    @Test fun continueRailWinsWheneverThereIsSomethingToResume() {
        assertEquals(
            HomeContinueState.Content,
            homeContinueState(hasItems = true, jellyfinConnected = false, loading = false, hasError = false)
        )
        assertEquals(
            HomeContinueState.Content,
            homeContinueState(hasItems = true, jellyfinConnected = true, loading = true, hasError = true)
        )
    }

    @Test fun withoutJellyfinTheConnectRowComesFirst() {
        assertEquals(
            HomeContinueState.Disconnected,
            homeContinueState(hasItems = false, jellyfinConnected = false, loading = false, hasError = true)
        )
    }

    @Test fun aConnectedButIdleJellyfinShowsThePlaceholder() {
        assertEquals(
            HomeContinueState.Placeholder,
            homeContinueState(hasItems = false, jellyfinConnected = true, loading = true, hasError = false)
        )
        assertEquals(
            HomeContinueState.Placeholder,
            homeContinueState(hasItems = false, jellyfinConnected = true, loading = false, hasError = false)
        )
    }

    @Test fun onlyAFailedRefreshShowsTheEmptySlot() {
        assertEquals(
            HomeContinueState.Empty,
            homeContinueState(hasItems = false, jellyfinConnected = true, loading = false, hasError = true)
        )
    }

    @Test fun thePlaceholderExplainsWhetherItIsLoading() {
        assertEquals("Loading from Jellyfin…", homeContinueText(loading = true))
        assertEquals("Nothing to resume in Jellyfin.", homeContinueText(loading = false))
    }

    @Test fun aFirstLoadShowsASkeleton() {
        assertEquals(
            HomeShelfSlot.Skeleton,
            homeShelfSlot(loading = true, hasItems = false, hasError = false, provider = "TMDb", hasTrakt = false)
        )
    }

    @Test fun aLoadedRowBecomesAShelfEvenWhileAnotherSectionRefreshes() {
        assertEquals(
            HomeShelfSlot.Shelf,
            homeShelfSlot(loading = true, hasItems = true, hasError = false, provider = "TMDb", hasTrakt = false)
        )
    }

    @Test fun anErrorWithARetryStaysVisible() {
        assertEquals(
            HomeShelfSlot.Shelf,
            homeShelfSlot(loading = false, hasItems = false, hasError = true, provider = "TMDb", hasTrakt = false)
        )
    }

    @Test fun traktRowsWaitForTrakt() {
        assertEquals(
            HomeShelfSlot.Hidden,
            homeShelfSlot(loading = false, hasItems = true, hasError = false, provider = "Trakt", hasTrakt = false)
        )
        assertEquals(
            HomeShelfSlot.Shelf,
            homeShelfSlot(loading = false, hasItems = true, hasError = false, provider = "Trakt", hasTrakt = true)
        )
    }

    @Test fun anEmptyRowWithoutAnErrorIsHidden() {
        assertEquals(
            HomeShelfSlot.Hidden,
            homeShelfSlot(loading = false, hasItems = false, hasError = false, provider = "TMDb", hasTrakt = false)
        )
    }
}
