package app.stak.nativeapp.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Keeps every animation on the shared motion scale.
 *
 * [app.stak.nativeapp.ui.components.StakMotion] owns the durations. A bare number passed to
 * `tween` is how the app ended up with twenty different timings (140, 150, 160, 180, 200, 240, ...)
 * for the same intent. `tween(0)` stays allowed: it is the reduced-motion snap. Anything else must
 * name a token, so a timing change is one edit and not a sweep.
 */
class MotionBudgetTest {
    private val uiDirectory: File? = listOf(
        "src/main/java/app/stak/nativeapp/ui",
        "app/src/main/java/app/stak/nativeapp/ui"
    ).map(::File).firstOrNull { it.isDirectory }

    private val numericDuration = Regex("""tween\(\s*(\d[\d_]*)""")
    private val conditionalDuration = Regex("""tween\(\s*if""")

    @Test fun animationsUseTheMotionScale() {
        val directory = uiDirectory
        assumeTrue("UI sources were not found from ${File(".").absolutePath}", directory != null)

        val offenders = directory!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    val bareNumber = numericDuration.findAll(line)
                        .any { it.groupValues[1].replace("_", "") != "0" }
                    val conditionalWithoutToken = conditionalDuration.containsMatchIn(line) &&
                        !line.contains("StakMotion")
                    if (bareNumber || conditionalWithoutToken) {
                        "${file.name}:${index + 1}: ${line.trim().take(140)}"
                    } else null
                }
            }
            .toList()

        assertTrue(
            "Hardcoded durations outside StakMotion (${offenders.size}):\n" + offenders.joinToString("\n"),
            offenders.isEmpty()
        )
    }
}
