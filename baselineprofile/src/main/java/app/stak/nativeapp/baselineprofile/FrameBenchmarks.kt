package app.stak.nativeapp.baselineprofile

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame timing for the two journeys that decide how the app feels: the first Home
 * scrolls with the shipped baseline profile, and opening a title from a poster.
 */
@RunWith(AndroidJUnit4::class)
class FrameBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun homeScrollFrames() = rule.measureRepeated(
        packageName = "app.stak.nativeapp",
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial()
    ) {
        startActivityAndWait()
        repeat(3) {
            device.swipe(
                device.displayWidth / 2,
                (device.displayHeight * 0.75f).toInt(),
                device.displayWidth / 2,
                (device.displayHeight * 0.30f).toInt(),
                16
            )
            device.waitForIdle()
        }
    }

    @Test
    fun detailsOpenFrames() = rule.measureRepeated(
        packageName = "app.stak.nativeapp",
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial()
    ) {
        startActivityAndWait()
        // The hero opens the details screen without depending on a shelf position.
        device.click(device.displayWidth / 2, (device.displayHeight * 0.30f).toInt())
        device.waitForIdle()
        pressBack()
        device.waitForIdle()
    }
}
