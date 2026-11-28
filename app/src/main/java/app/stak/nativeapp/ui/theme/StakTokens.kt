package app.stak.nativeapp.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.net.text

/**
 * The layout scale every screen should draw from.
 *
 * These are the values the app already uses most often, named so a new screen
 * does not invent a fourth gutter or a fifth corner radius. When a screen needs
 * something outside the scale, add it here first and say why in the PR.
 */
object StakSpace {
    /** Hairline dividers and borders. */
    val Hairline = 1.dp
    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val XL = 20.dp
    val XXL = 28.dp
    /** Horizontal screen inset for lists, copy and section headings. */
    val Screen = 16.dp
    /** Vertical gap between two shelves or blocks. */
    val Section = 28.dp
    /** Gap between cards inside a rail or grid. */
    val CardGap = 12.dp
}

object StakRadius {
    /** Poster and still corners. */
    val Poster = 3.dp
    val Chip = 8.dp
    /** Landscape cards, the bottom dock and glass bars. */
    val Card = 12.dp
    /** Dialogs and sheets. */
    val Sheet = 18.dp
}

object StakLine {
    /** Border alpha over dark artwork and surfaces. */
    const val HairlineAlpha = 0.10f
    /** Stronger divider when it carries structure. */
    const val DividerAlpha = 0.16f
}

/**
 * The type scale. Space Mono carries the text, Doto only display and headings.
 * Sizes assume the monospaced face: it is wider per character than a sans, so the
 * body tops out at 12.5 sp and labels stay at 9.5 sp with wide tracking.
 */
object StakType {
    val Display = TextStyle(
        fontFamily = DotoFont, fontWeight = FontWeight.Black,
        fontSize = 30.sp, lineHeight = 36.sp
    )
    val Section = TextStyle(
        fontFamily = DotoFont, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 26.sp
    )
    val Group = TextStyle(
        fontFamily = DotoFont, fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.675.sp
    )
    val Title = TextStyle(
        fontFamily = SpaceMonoFont, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 19.sp
    )
    val Body = TextStyle(
        fontFamily = SpaceMonoFont, fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp, lineHeight = 19.sp
    )
    val BodyWide = TextStyle(
        fontFamily = SpaceMonoFont, fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp, lineHeight = 20.sp
    )
    val Meta = TextStyle(
        fontFamily = SpaceMonoFont, fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp, lineHeight = 15.sp
    )
    val Label = TextStyle(
        fontFamily = SpaceMonoFont, fontWeight = FontWeight.Medium,
        fontSize = 9.5.sp, lineHeight = 13.sp, letterSpacing = 0.9.sp
    )
}
