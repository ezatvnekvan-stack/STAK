package app.stak.nativeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.catalog.ReleaseEvent
import app.stak.nativeapp.ui.theme.DisplayFont
import app.stak.nativeapp.ui.theme.StakBackground
import java.time.LocalDate
import app.stak.nativeapp.ui.theme.StakText
import app.stak.nativeapp.ui.theme.StakTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.checkRoboAccessibility
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The visual harness for the UI pass. Each test renders a fixed slice of the
 * shared surface language at the A059 width (411 dp), so a change can be
 * compared as an image instead of by reading code.
 *
 * Record:  .\gradlew-local.cmd :app:recordRoborazziDebug --tests "*DesignGalleryScreenshotTest"
 * Verify:  .\gradlew-local.cmd :app:verifyRoborazziDebug --tests "*DesignGalleryScreenshotTest"
 * Output:  app/build/screenshots/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class DesignGalleryScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun galleryTilesAndRows() {
        compose.setContent { StakTheme { GalleryTilesAndRows() } }
        compose.onRoot().captureRoboImage("src/test/screenshots/gallery-tiles-rows.png")
    }

    @Test
    fun galleryStates() {
        compose.setContent { StakTheme { GalleryStates() } }
        compose.onRoot().captureRoboImage("src/test/screenshots/gallery-states.png")
    }

    @Test
    fun galleryComingUpBox() {
        val today = LocalDate.of(2026, 11, 30)
        val dated = listOf(
            Triple(25, "series", "Harry Potter"),
            Triple(31, "series", "Neuromancer"),
            Triple(38, "movie", "Film")
        ).mapIndexed { index, (offset, kind, name) ->
            val series = kind == "series"
            ReleaseEvent(
                media = MediaItem(
                    id = "event-$index", name = name,
                    type = kind, year = "2026", runtime = if (series) null else "2h 10m"
                ),
                date = today.plusDays(offset.toLong()),
                title = if (series) "Episode 1" else name,
                season = if (series) 2 else null,
                episode = if (series) 1 else null,
                releaseLabel = if (series) null else "US · In cinemas"
            )
        }
        val undated = ReleaseEvent(
            media = MediaItem(id = "event-tba", name = "Announced later", type = "series"),
            date = today.plusDays(400), title = "Episode 1", season = 1, episode = 1
        )
        val events = dated + undated
        val titles = events.map { it.media }
        compose.setContent {
            StakTheme {
                Column(
                    Modifier.fillMaxSize().background(StakBackground)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    ComingUpShelf(
                        titles = titles, events = events.dropLast(1), today = today,
                        loading = false, error = null, retry = {}, onOpen = {}
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/gallery-coming-up.png")
    }

    /**
     * ATF checks on the same surface: missing labels, unlabelled clickables and
     * other errors fail; contrast warnings are reported but do not break the
     * suite (LATEST preset, Error level).
     */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun galleryTilesAccessibility() {
        compose.setContent { StakTheme { GalleryTilesAndRows() } }
        compose.onRoot().checkRoboAccessibility(
            RoborazziATFAccessibilityCheckOptions(
                checker = RoborazziATFAccessibilityChecker(),
                failureLevel = RoborazziATFAccessibilityChecker.CheckLevel.Error
            )
        )
    }

    @Composable
    private fun GalleryTilesAndRows() {
        Column(
            Modifier.fillMaxSize().background(StakBackground)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text("STAK / UI GALLERY", fontFamily = DisplayFont, fontSize = 20.sp, color = StakText)
            Spacer(Modifier.height(10.dp))
            StakGroupHeader("TILES", 3)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(112.dp)) {
                    StakPosterTile(
                        poster = null,
                        title = "The Lord of the Rings: The Fellowship of the Ring",
                        meta = "2001 · 4K",
                        watched = false,
                        progress = 0.42f,
                        onClick = {}
                    )
                }
                Box(Modifier.width(112.dp)) {
                    StakPosterTile(
                        poster = null,
                        title = "Severance",
                        meta = "2022 · S02",
                        watched = true,
                        progress = 0f,
                        onClick = {}
                    )
                }
                Box(Modifier.width(112.dp)) {
                    StakPosterTile(
                        poster = null,
                        title = "Dune: Part Two",
                        meta = "2024 · 1080p",
                        watched = false,
                        progress = 0f,
                        onClick = {}
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            StakGroupHeader("ROWS", 2)
            StakRow(
                poster = null,
                title = "Project Hail Mary",
                meta = listOf("2026", "Sci-Fi", "2h 20m"),
                onClick = {}
            )
            StakRow(
                poster = null,
                title = "Andor",
                meta = listOf("2022", "S02", "12 episodes"),
                onClick = {},
                selected = true
            )
        }
    }

    @Composable
    private fun GalleryStates() {
        Column(
            Modifier.fillMaxSize().background(StakBackground)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text("STAK / UI GALLERY", fontFamily = DisplayFont, fontSize = 20.sp, color = StakText)
            Spacer(Modifier.height(10.dp))
            StakGroupHeader("STATES", 2)
            StakState(
                title = "Nothing here yet",
                body = "Add a source and STAK will build the library for you.",
                action = "FIND SOURCES",
                onAction = {}
            )
            StakState(
                title = "The server did not answer",
                body = "The library is cached. Try again when the connection is back.",
                action = "RETRY",
                onAction = {}
            )
            Spacer(Modifier.height(8.dp))
            StakGroupHeader("SKELETON", 3)
            StakSkeleton(3)
        }
    }

}
