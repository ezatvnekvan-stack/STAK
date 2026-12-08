package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.data.MediaItem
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

    @Test fun theHeroPoolSkipsEpisodesWhenWholeTitlesExist() {
        val movie = MediaItem(id = "movie", name = "Movie")
        val episode = MediaItem(id = "episode", name = "Show", jellyfinSeriesId = "series-1")
        val hero = homeHeroBase(listOf(movie, episode), emptyList(), seed = 7)
        assertEquals(listOf("movie"), hero.map { it.id })
    }

    @Test fun theHeroPoolDoesNotRepeatTheContinueSeries() {
        val inProgress = MediaItem(id = "series", name = "Show", jellyfinId = "series-1")
        val other = MediaItem(id = "other", name = "Other")
        val episode = MediaItem(id = "episode", name = "Show", jellyfinSeriesId = "series-1")
        val hero = homeHeroBase(listOf(inProgress, other), listOf(episode), seed = 7)
        assertEquals(listOf("other"), hero.map { it.id })
    }

    @Test fun theHeroPoolFallsBackWhenEveryTitleIsInProgress() {
        val inProgress = MediaItem(id = "series", name = "Show", jellyfinId = "series-1")
        val episode = MediaItem(id = "episode", name = "Show", jellyfinSeriesId = "series-1")
        val hero = homeHeroBase(listOf(inProgress), listOf(episode), seed = 7)
        assertEquals(listOf("series"), hero.map { it.id })
    }

    @Test fun theHeroOrderIsStableForTheSameSeed() {
        val items = (1..6).map { MediaItem(id = "title-$it", name = "Title $it") }
        assertEquals(
            homeHeroBase(items, emptyList(), seed = 42).map { it.id },
            homeHeroBase(items, emptyList(), seed = 42).map { it.id }
        )
    }

    @Test fun theHeroPoolIsTheWholeLibraryNotJustFive() {
        val items = (1..8).map { MediaItem(id = "title-$it", name = "Title $it") }
        assertEquals(8, homeHeroBase(items, emptyList(), seed = 5).size)
    }
}
