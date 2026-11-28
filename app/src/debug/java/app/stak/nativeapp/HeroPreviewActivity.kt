package app.stak.nativeapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.ui.screens.HeroCarousel
import app.stak.nativeapp.ui.theme.StakBackground
import app.stak.nativeapp.ui.theme.StakTheme

/** Debug-only harness for looking at the hero carousel layout without a metadata key. */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
class HeroPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StakTheme {
                Box(Modifier.fillMaxSize().background(StakBackground)) {
                    androidx.compose.foundation.layout.Column {
                    app.stak.nativeapp.ui.screens.HomeMasthead({}, {})
                    HeroCarousel(
                        items = demo(),
                        onOpenTitle = {},
                        sharedScope = null,
                        animatedScope = null,
                        reducedMotion = false,
                        autoPlay = false
                    )
                    }
                }
            }
        }
    }

    private fun demo(): List<MediaItem> = listOf(
        MediaItem(id = "d1", name = "The Child", year = "2026", runtime = "106 min", genres = listOf("Drama"), certification = "PG-13", poster = "https://picsum.photos/seed/herop1/600/900"),
        MediaItem(id = "d2", name = "Avengers Doomsday", year = "2026", runtime = "165 min", genres = listOf("Sci-Fi"), certification = "PG-13", poster = "https://picsum.photos/seed/herop2/600/900"),
        MediaItem(id = "d3", name = "Blade Runner 2099", type = "series", year = "2026", season = 1, genres = listOf("Sci-Fi"), poster = "https://picsum.photos/seed/herop3/600/900"),
        MediaItem(id = "d4", name = "Arrival", year = "2016", runtime = "116 min", genres = listOf("Sci-Fi"), poster = "https://picsum.photos/seed/herop4/600/900"),
        MediaItem(id = "d5", name = "Sicario", year = "2015", runtime = "121 min", genres = listOf("Crime"), poster = "https://picsum.photos/seed/herop5/600/900")
    )
}
