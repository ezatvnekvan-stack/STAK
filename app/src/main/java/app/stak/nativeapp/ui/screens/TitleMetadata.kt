@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.stak.nativeapp.ui.screens

import app.stak.nativeapp.ui.components.FrostedSurface
import app.stak.nativeapp.ui.components.LocalReducedMotion
import app.stak.nativeapp.ui.components.StakRatingBadge
import app.stak.nativeapp.ui.components.StakMotion
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.data.catalog.titleStatusLabel
import app.stak.nativeapp.ui.theme.*
import app.stak.nativeapp.data.tracking.runtimeMinutes

/**
 * The facts panel under the wordmark, as one spec sheet: the genre row, then year / length and
 * status / rating in two columns, then the scores. The plate is frosted glass, so it takes the
 * title's own colour instead of sitting on the page as a black box.
 */
@Composable
internal fun TitleMetadata(
    media: MediaItem,
    details: TitleDetails?,
    modifier: Modifier = Modifier,
    ratingsLoading: Boolean = false
) {
    val runtime = media.runtime?.takeIf { it.isNotBlank() }?.let(::runtimeMinutes)
    val seasonCount = details?.seasons?.count { it > 0 }?.takeIf { it > 0 }
    val certification = (details?.certification ?: media.certification)?.takeIf { it.isNotBlank() }
    val status = titleStatusLabel(details?.status, details?.seriesType, media.isSeries)?.takeIf { it.isNotBlank() }
    val reduced = LocalReducedMotion.current
    val genre = media.genres.take(3).joinToString(" · ").takeIf { it.isNotBlank() }
    val lengthLabel = if (media.isSeries) "SEASONS" else "RUNTIME"
    val lengthValue = if (media.isSeries) seasonCount?.toString() else runtime
    val year = media.year?.takeIf { it.isNotBlank() }
    val panel = RoundedCornerShape(12.dp)
    Column(
        modifier.fillMaxWidth()
            .animateContentSize(if (reduced) snap() else tween(StakMotion.Standard, easing = StakMotion.Ease))
            .testTag("title-metadata"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FrostedSurface(Modifier.fillMaxWidth(), shape = panel) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (genre != null) {
                    Row(Modifier.fillMaxWidth().testTag("title-genres"), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "GENRE", Modifier.weight(1f),
                            fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.4.sp, color = StakTextMuted
                        )
                        Text(
                            genre,
                            fontFamily = TextFont, fontSize = 10.sp, letterSpacing = .2.sp, color = StakTextSoft,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End
                        )
                    }
                    FactsHairline()
                }
                if (year != null || lengthValue != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FactsCell("YEAR", year, Modifier.weight(1f))
                        FactsCell(lengthLabel, lengthValue, Modifier.weight(1f))
                    }
                }
                if (status != null || certification != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FactsCell("STATUS", status, Modifier.weight(1f))
                        FactsRatingCell(certification, Modifier.weight(1f))
                    }
                }
                FactsHairline()
                // The rating slot keeps its height before the scores arrive, so the hero does not
                // grow under the reader once the metadata lands.
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 20.dp).testTag("title-rating-slot"),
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
}

/** One spec cell: a small label over the value, so the eye scans in columns. */
@Composable
private fun FactsCell(label: String, value: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.4.sp, color = StakTextMuted, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(
            value.orEmpty(),
            fontFamily = TextFont, fontSize = 10.5.sp, letterSpacing = .2.sp, color = StakText,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

/** The same cell, but its value is the hairline rating mark. */
@Composable
private fun FactsRatingCell(value: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text("RATED", fontFamily = TextFont, fontSize = 7.sp, letterSpacing = 1.4.sp, color = StakTextMuted, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        if (value != null) StakRatingBadge(value, size = 9.sp) else Spacer(Modifier.height(15.dp))
    }
}

@Composable
private fun FactsHairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .09f)))
}
