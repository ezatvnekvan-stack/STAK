package app.stak.nativeapp.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.R
import app.stak.nativeapp.data.NativeRuntime
import app.stak.nativeapp.data.TitleDetails
import app.stak.nativeapp.ui.theme.*
import java.util.Locale
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.net.text
import app.stak.nativeapp.data.catalog.ImdbRating

/**
 * The ratings line: the real brand marks, followed by their score, separated by
 * one hairline rule.
 *
 * IMDb and Rotten Tomatoes are the official vector paths
 * (`ic_rating_imdb`, `ic_rating_tomatoes`); Metacritic is its badge built from
 * the official glyph path - yellow ring, black disc, white "m" - so the mark is
 * optically centred rather than sitting on a text baseline.
 *
 * Sizes are fixed: 18 dp marks, 13.5 sp scores, 1 x 14 dp rules.
 */

/** Metacritic's official mark path, 24 x 24 units. */
private const val METACRITIC_PATH =
    "M11.99 0A12 12 0 1 0 24 12v-.014A12 12 0 0 0 11.99 0Zm-.055 2.564a9.399 9.399 0 0 1 9.407 9.389v.01a9.399 9.399 0 1 1-9.408-9.399Zm-1.61 17.198 2.046-2.046-3.94-3.94c-.165-.166-.345-.373-.442-.608-.221-.47-.318-1.203.221-1.742.664-.664 1.548-.387 2.406.47l3.788 3.788 2.046-2.046-3.954-3.954a2.48 2.48 0 0 1-.456-.622c-.263-.539-.25-1.216.235-1.7.677-.678 1.562-.429 2.544.553l3.677 3.677 2.046-2.046-3.982-3.982c-2.018-2.018-3.912-1.949-5.212-.65-.498.499-.802 1.024-.954 1.618a4.026 4.026 0 0 0-.055 1.686l-.027.028c-.996-.414-2.13-.166-3 .705-1.162 1.161-1.12 2.392-.982 3.11l-.042.043-1.009-.816-1.77 1.77c1.749 1.45 1.689 1.481 2.213 2.1z"

@Composable private fun ImdbMark() {
    // The 2016 wordmark: the yellow tile with the real letter paths on it.
    Box(
        Modifier.width(30.dp).height(17.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFF5C518)),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(R.drawable.ic_rating_imdb_mark), null, Modifier.width(25.dp).height(10.dp))
    }
}

@Composable private fun TomatoMark() {
    Image(painterResource(R.drawable.ic_rating_tomatoes), null, Modifier.size(18.dp))
}

@Composable private fun MetacriticMark() {
    val glyph = remember { PathParser().parsePathString(METACRITIC_PATH).toPath() }
    androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
        val unit = size.minDimension / 24f
        withTransform({ scale(unit, unit, pivot = Offset.Zero) }) {
            drawCircle(Color(0xFF0E0E0E), radius = 9.4f, center = Offset(12f, 12f))
            drawPath(glyph, Color.White)
            drawCircle(Color(0xFFF3C33C), radius = 10.7f, center = Offset(12f, 12f), style = Stroke(width = 2.6f))
        }
    }
}

@Composable private fun Score(text: String) {
    Text(text, fontFamily = TextFont, fontSize = 13.5.sp, lineHeight = 18.sp, color = StakText, maxLines = 1)
}

@Composable private fun RatingDivider() {
    Box(Modifier.width(1.dp).height(14.dp).background(Color.White.copy(alpha = .20f)))
}

@Composable private fun LetterboxdMark() {
    // The official three-circle mark. The circles are equal and their intersections are cut
    // out (transparent), which is what separates it from three overlapping discs.
    androidx.compose.foundation.Canvas(Modifier.width(40.dp).height(18.dp)) {
        val radius = size.height / 2f
        val step = (size.width - 2 * radius) / 2f
        val y = size.height / 2f
        val left = Offset(radius, y)
        val middle = Offset(radius + step, y)
        val right = Offset(radius + 2 * step, y)
        drawIntoCanvas { canvas ->
            val layerPaint = androidx.compose.ui.graphics.Paint()
            canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), layerPaint)
            drawCircle(StakLetterboxdOrange, radius, left)
            drawCircle(StakLetterboxdGreen, radius, middle)
            drawCircle(StakLetterboxdBlue, radius, right)
            // Punch the two lenses so the overlap reads as background, like the real logo.
            clipPath(androidx.compose.ui.graphics.Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(middle.x - radius, 0f, middle.x + radius, size.height))
            }) {
                drawCircle(StakLetterboxdOrange, radius, left, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
            }
            clipPath(androidx.compose.ui.graphics.Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(right.x - radius, 0f, right.x + radius, size.height))
            }) {
                drawCircle(StakLetterboxdGreen, radius, middle, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
            }
            canvas.restore()
        }
    }
}

@Composable private fun RatingItem(description: String, mark: @Composable () -> Unit, value: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        mark()
        Score(value)
    }
}

/**
 * IMDb plus the two critic sources, honouring the per-source switches in
 * Metadata & ratings. Empty sources are simply absent - never a dash, never an
 * empty divider.
 */
@Composable fun TitleRatingRow(details: TitleDetails, modifier: Modifier = Modifier) {
    val imdb = details.imdbRating?.takeIf { it.isFinite() && it > 0 && it <= 10 }
    val showImdb = NativeRuntime.settings.ratingImdbEnabled && imdb != null
    val tomatoes = details.tomatoes?.takeIf { it in 0..100 }
    val showTomatoes = NativeRuntime.settings.ratingTomatoesEnabled && tomatoes != null
    val metacritic = details.metacritic?.takeIf { it in 0..100 }
    val showMetacritic = NativeRuntime.settings.ratingMetacriticEnabled && metacritic != null
    val letterboxd = details.letterboxd?.takeIf { it.isFinite() && it > 0 && it <= 5 }
    val showLetterboxd = NativeRuntime.settings.ratingLetterboxdEnabled && letterboxd != null
    if (!showImdb && !showTomatoes && !showMetacritic && !showLetterboxd) return
    Row(modifier.testTag("title-ratings"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        var first = true
        if (showImdb) {
            RatingItem("IMDb ${String.format(Locale.US, "%.1f", imdb)}", { ImdbMark() }, String.format(Locale.US, "%.1f", imdb))
            first = false
        }
        if (showTomatoes) {
            if (!first) RatingDivider()
            RatingItem("Rotten Tomatoes $tomatoes%", { TomatoMark() }, "$tomatoes%")
            first = false
        }
        if (showMetacritic) {
            if (!first) RatingDivider()
            RatingItem("Metacritic $metacritic", { MetacriticMark() }, "$metacritic")
            first = false
        }
        if (showLetterboxd) {
            if (!first) RatingDivider()
            val score = String.format(Locale.US, "%.1f", letterboxd)
            RatingItem("Letterboxd $score of 5", { LetterboxdMark() }, score)
        }
    }
}

/** IMDb on its own (episode panel, legacy call sites). */
@Composable fun RatingBadge(value: Double?, modifier: Modifier = Modifier) {
    val score = value?.takeIf { it.isFinite() && it > 0 && it <= 10 } ?: return
    if (!NativeRuntime.settings.ratingImdbEnabled) return
    RatingItem("IMDb ${String.format(Locale.US, "%.1f", score)}", { ImdbMark() }, String.format(Locale.US, "%.1f", score))
}

/** Legacy signature retained; only IMDb call sites remain. */
@Composable fun RatingStrip(imdb: Double?, rt: String?, mc: String?) { RatingBadge(imdb) }
