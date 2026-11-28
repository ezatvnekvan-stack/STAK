package app.stak.nativeapp.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import app.stak.nativeapp.data.net.number

/**
 * Keeps the Nothing palette in charge of the UI.
 *
 * [Color.kt] is the only place that may define literal colours. Everywhere else a screen takes a
 * token (`StakSurface2`, `StakHairline`, `StakSuccess`, ...), so a theme change is one edit instead of
 * forty. The budget below is a ratchet: it may only go down. When you migrate a screen, lower the
 * number; if the test fails because the total grew, replace the new literal with a token instead of
 * raising the budget.
 */
class PaletteBudgetTest {
    private val budget = 118

    private val uiDirectory: File? = listOf(
        "src/main/java/app/stak/nativeapp/ui",
        "app/src/main/java/app/stak/nativeapp/ui"
    ).map(::File).firstOrNull { it.isDirectory }

    @Test fun screensKeepTheSharedPalette() {
        val directory = uiDirectory
        assumeTrue("UI sources were not found from ${File(".").absolutePath}", directory != null)

        val offenders = directory!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filterNot { it.path.replace('\\', '/').contains("/ui/theme/") }
            .mapNotNull { file ->
                val count = Regex("""Color\(0x""").findAll(file.readText()).count()
                if (count == 0) null else file to count
            }
            .sortedByDescending { it.second }
        val total = offenders.sumOf { it.second }

        val top = offenders.take(8).joinToString(", ") { "${it.first.name} (${it.second})" }
        assertTrue(
            "Raw Color(0x...) literals outside ui/theme: $total, budget $budget. " +
                "Use a StakColors token instead. Worst files: $top",
            total <= budget
        )
    }
}
