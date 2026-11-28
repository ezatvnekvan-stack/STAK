package app.stak.nativeapp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Startup plus the first Home scrolls; the paths users hit every session. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startupAndHome() = baselineProfileRule.collect(packageName = "app.stak.nativeapp") {
        killProcess()
        // startActivityAndWait can wait forever on this immersive activity; a shell
        // start still warms the same process and lets the profile rule collect.
        device.executeShellCommand("am start -W -n app.stak.nativeapp/app.stak.nativeapp.MainActivity")
        device.wait(Until.hasObject(By.pkg("app.stak.nativeapp").depth(0)), 10_000)
        device.waitForIdle()
        repeat(3) {
            device.swipe(
                device.displayWidth / 2,
                (device.displayHeight * 0.8f).toInt(),
                device.displayWidth / 2,
                (device.displayHeight * 0.3f).toInt(),
                12
            )
            device.waitForIdle()
        }
    }
}
