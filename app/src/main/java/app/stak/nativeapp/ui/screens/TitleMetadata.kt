@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakMotion
import app.stak.nativeapp.ui.components.StakRatingBadge
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.data.catalog.titleFactsLine
import app.stak.nativeapp.data.catalog.titleStatusLabel
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.tracking.runtimeMinutes

/**
 * Genres first, then one compact line for film and series facts, then the scores. The rating sits
 * next to that line as the hairline mark - it is not a word in the sentence, and it is not a spec
 * panel either: the block stays a quiet, centred stack under the wordmark.
 */
@Composable
internal fun TitleMetadata(
    media: MediaItem,
    details: TitleDetails?,
    modifier: Modifier = Modifier,
    ratingsLoading: Boolean = false
) {
    val runtime = media.runtime?.takeIf { it.isNotBlank() }?.let(::runtimeMinutes)
    val seasons = if (media.isSeries && runtime == null) {
        details?.seasons?.count { it > 0 }?.takeIf { it > 0 }?.let { "$it ${if (it == 1) "season" else "seasons"}" }
    } else null
    val certification = (details?.certification ?: media.certification)?.takeIf { it.isNotBlank() }
    val status = titleStatusLabel(details?.status, details?.seriesType, media.isSeries)
    val facts = titleFactsLine(media.year, runtime ?: seasons, null, status)
    val reduced = LocalReducedMotion.current
    Column(
        modifier.fillMaxWidth()
            .animateContentSize(if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease))
            .testTag("title-metadata"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (media.genres.isNotEmpty()) {
            Text(
                media.genres.take(3).joinToString(" · "), Modifier.testTag("title-genres"),
                fontFamily = TextFont, fontSize = 11.sp, lineHeight = 19.sp, color = StakTextMuted,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
        Column(
            Modifier.fillMaxWidth().testTag("title-facts"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (facts.isNotBlank() || certification != null) {
                Row(
                    Modifier.testTag("title-facts-line"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (facts.isNotBlank()) {
                        Text(
                            facts,
                            fontFamily = TextFont, fontSize = 11.5.sp, lineHeight = 20.sp, color = StakTextSoft,
                            textAlign = TextAlign.Center
                        )
                    }
                    StakRatingBadge(certification, size = 10.sp, filled = true)
                }
            }
            // The rating slot keeps its height before the scores arrive, so the hero
            // does not grow under the reader once the metadata lands.
            Row(
                Modifier.heightIn(min = 20.dp).testTag("title-rating-slot"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    details != null,
                    enter = if (reduced) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(tween(StakMotion.Standard)),
                    exit = if (reduced) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut(tween(StakMotion.Quick))
                ) {
                    details?.let { TitleScoreRow(it, ratingsLoading) }
                }
            }
        }
    }
}
