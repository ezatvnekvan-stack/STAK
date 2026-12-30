package app.stak.nativeapp.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import app.stak.nativeapp.data.catalog.Appearance
import app.stak.nativeapp.data.net.text

// STAK Nothing palette — mirrors src/index.css tokens.
val StakBackground = Color(0xFF080808)
val StakBackgroundAlt = Color(0xFF0C0C0C)
val StakSurface = Color(0xFF111111)
val StakSurface2 = Color(0xFF101010)
val StakSurface3 = Color(0xFF191919)
val StakBorder = Color(0xFF2A2A2A)
val StakBorderSoft = Color(0xFF222222)
val StakText = Color(0xFFF4F4F2)
val StakTextSoft = Color(0xFFD4D4D2)
val StakTextMuted = Color(0xFFA0A0A0)
val StakTextFaint = Color(0xFF707070)

/**
 * Accent is a single snapshot state so the Appearance setting can re-tint the
 * whole native UI without threading a theme object through every screen.
 */
var StakAccent by mutableStateOf(Color(0xFFD71921))
val StakAccentSoft: Color get() = StakAccent.copy(alpha = 0.20f)

/**
 * One accent, everywhere. The selected accent is the same colour for fills, rings,
 * small text and icons; only `StakAccentSoft` is a tinted background. The default
 * stays STAK red.
 */
val StakAccentInk: Color get() = StakAccent

/** One selectable accent. The palette lives here so the Settings swatches stay tokens. */
data class StakAccentChoice(val label: String, val argb: Long, val color: Color)

val StakAccentChoices: List<StakAccentChoice> = listOf(
    StakAccentChoice("Red", 0xFFD71921, Color(0xFFD71921)),
    StakAccentChoice("Orange", 0xFFFF6B35, Color(0xFFFF6B35)),
    StakAccentChoice("Amber", 0xFFE9B949, Color(0xFFE9B949)),
    StakAccentChoice("Lime", 0xFFA3E635, Color(0xFFA3E635)),
    StakAccentChoice("Green", 0xFF4ADE80, Color(0xFF4ADE80)),
    StakAccentChoice("Teal", 0xFF2DD4BF, Color(0xFF2DD4BF)),
    StakAccentChoice("Cyan", 0xFF38BDF8, Color(0xFF38BDF8)),
    StakAccentChoice("Blue", 0xFF5A78FF, Color(0xFF5A78FF)),
    StakAccentChoice("Violet", 0xFFA78BFA, Color(0xFFA78BFA)),
    StakAccentChoice("Pink", 0xFFF472B6, Color(0xFFF472B6)),
    StakAccentChoice("White", 0xFFFFFFFF, Color(0xFFFFFFFF)),
)

val StakSuccess = Color(0xFF10B981)
val StakWarning = Color(0xFFF5A623)
val StakGold = Color(0xFFE9B949)

/**
 * The rating stamp: an off-white plate with near-black letters, so a classification reads at a
 * glance over any artwork. It is information, never the accent.
 */
val StakStamp = Color(0xFFF2F2F0)
val StakStampInk = Color(0xFF0B0B0C)

/** The page's own base: what a dissolving hero has to end on. */
val StakPage = Color(0xFF080808)

/** The ink wash inside a frosted surface: 52% of the bar colour, so the blur stays visible. */
val StakGlassScrim = Color(0x850C0D0F)
val StakGlass = Color(0xB3111111)
val StakGlassStrong = Color(0xCC101010)
val StakOverlay = Color(0xB3000000)

/** The panel tint used by settings cards and the dock: 38% of #0A0C10 over the page. */
val StakCardTint = Color(0x600A0C10)

/** The 14% white hairline that separates panels, rows and the dock. */
val StakHairline = Color(0x24FFFFFF)

val StakOnAccent:Color get() = if(StakAccent.red*.299f+StakAccent.green*.587f+StakAccent.blue*.114f>.56f)StakSurface else Color.White

// Home wall surfaces and scrims (PROJEKTOR).
val StakTilePlaceholder = Color(0xFF141519)
val StakWallBand = Color(0xFF0B0C0F)
val StakTopScrim = Color(0xEB06070A)

/** Letterboxd's three-circle mark keeps its own brand colours, like the rating marks. */
val StakLetterboxdOrange = Color(0xFFFF8000)
val StakLetterboxdGreen = Color(0xFF00E054)
val StakLetterboxdBlue = Color(0xFF40BCF4)
val StakTopScrimFade = Color(0xA806070A)
val StakChipScrim = Color(0x8C06070A)
val StakActionScrim = Color(0xC706070A)
val StakCaptionFade = Color(0xE6040506)
val StakCaptionMid = Color(0x8C040506)
val StakContinueFade = Color(0xDB040506)
val StakContinueMid = Color(0x59040506)