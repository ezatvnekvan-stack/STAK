package app.stak.nativeapp.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.SeasonCard
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.ui.components.GlassAlertDialog
import app.stak.nativeapp.ui.components.GlassBarDivider
import app.stak.nativeapp.ui.components.GlassBarSurface
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakButton
import app.stak.nativeapp.ui.components.StakButtonVariant
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.theme.StakSurface
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTextMuted
import app.stak.nativeapp.ui.theme.StakTextSoft
import app.stak.nativeapp.ui.theme.TextFont

/** Simkl's bar already carries WATCHED/COMPLETED; the About movie block must not repeat it. */
internal fun showMovieProgressBlock(simklConnected: Boolean, titleWatched: Boolean): Boolean =
    !(simklConnected && titleWatched)

@Composable
internal fun DetailAboutTab(
    media: MediaItem,
    data: TitleDetails?,
    episodes: List<Episode>,
    synopsisExpanded: Boolean,
    onToggleSynopsis: () -> Unit,
    onOpenParental: () -> Unit,
    onOpenSeasons: () -> Unit,
    simklConnected: Boolean,
    titleWatched: Boolean,
    movieProgress: Float,
    movieMinutesLeft: Int?,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (media.isSeries) {
            if (simklConnected) SimklNextEpisodeCard(media, episodes, onOpenSeasons)
        } else if (showMovieProgressBlock(simklConnected, titleWatched)) {
            // The Simkl bar above already carries WATCHED + COMPLETED; do not print a second
            // "Watched" label. In-progress playback still gets the remaining-time row.
            DetailMovieProgressBlock(progress = movieProgress, watched = titleWatched, minutesLeft = movieMinutesLeft)
        }
        Column(Modifier.fillMaxWidth().animateContentSize()) {
            Text(
                media.overview ?: "No synopsis available yet.",
                fontFamily = TextFont, fontSize = 13.sp, lineHeight = 20.sp, color = StakTextSoft,
                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
            )
            if (media.overview.orEmpty().length > 160) {
                StakButton(
                    if (synopsisExpanded) "Read less" else "Read more",
                    onToggleSynopsis, compact = true, variant = StakButtonVariant.Ghost,
                )
            }
        }
        data?.parental?.let { guide -> ParentalGuideEntry(guide, onOpenParental) }
    }
}

@Composable
internal fun DetailSeasonsTab(
    data: TitleDetails?,
    episodes: List<Episode>,
    selectedSeason: Int,
    seasonEpisodes: List<Episode>,
    seasonLoading: Boolean,
    seasonError: String?,
    onSelectSeason: (Int) -> Unit,
    onArtwork: (Int) -> Unit,
    onEpisode: (Episode) -> Unit,
    onEpisodeArtwork: (Episode) -> Unit,
    onRetry: () -> Unit,
    simklConnected: Boolean,
    onToggleEpisodeWatched: (Episode) -> Unit,
    onSetSeasonWatched: (Int, Boolean) -> Unit,
    headingNumber: Int? = null,
    watchedDates: Map<Pair<Int, Int>, Long?> = emptyMap(),
) {
    var confirmClearSeason by remember(selectedSeason) { mutableStateOf<Int?>(null) }
    // Cinemeta fallback has episodes and a season list but no TMDb season cards; synthesise the
    // cards so the season selector and the watched ring stay available without a TMDb key.
    val cards = remember(data?.seasonCards, data?.seasons, selectedSeason, seasonEpisodes.size) {
        data?.seasonCards.orEmpty().ifEmpty {
            data?.seasons.orEmpty().map { number ->
                SeasonCard(
                    number = number,
                    name = "",
                    episodeCount = if (number == selectedSeason && seasonEpisodes.isNotEmpty()) seasonEpisodes.size else null,
                )
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        if (headingNumber != null) {
            Box(Modifier.padding(horizontal = 16.dp)) { ExtrasHeadingRow("Seasons", null, null, headingNumber) }
            Spacer(Modifier.height(10.dp))
        }
        Box(Modifier.padding(horizontal = 16.dp)) {
            SeasonSelector(
                cards = cards,
                selectedSeason = selectedSeason,
                onSelect = onSelectSeason,
                onArtwork = onArtwork,
            )
        }
        SeasonEpisodesSection(
            season = cards.firstOrNull { it.number == selectedSeason },
            episodes = seasonEpisodes,
            loading = seasonLoading,
            failed = seasonError != null,
            onRetry = onRetry,
            onEpisode = onEpisode,
            onEpisodeArtwork = onEpisodeArtwork,
            onArtwork = onArtwork,
            simklConnected = simklConnected,
            onToggleEpisodeWatched = onToggleEpisodeWatched,
            watchedDates = watchedDates,
            onSeasonWatchedToggle = {
                val watchedCount = seasonEpisodes.count { it.watched }
                if (seasonEpisodes.isNotEmpty() && watchedCount >= seasonEpisodes.size) confirmClearSeason = selectedSeason
                else onSetSeasonWatched(selectedSeason, true)
            },
        )
    }
    confirmClearSeason?.let { season ->
        GlassAlertDialog(
            onDismissRequest = { confirmClearSeason = null },
            containerColor = StakSurface,
            title = { Text("Clear watched episodes of ${seasonLabel(season)}?") },
            text = { Text("Every watched episode in this season is unmarked on Simkl.", fontFamily = TextFont, fontSize = 12.sp, lineHeight = 19.sp) },
            confirmButton = {
                StakButton("Clear season", {
                    confirmClearSeason = null
                    onSetSeasonWatched(season, false)
                }, compact = true, variant = StakButtonVariant.Destructive)
            },
            dismissButton = { StakButton("Cancel", { confirmClearSeason = null }, compact = true) },
        )
    }
}
