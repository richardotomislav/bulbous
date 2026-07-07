package com.rtapps.bulbous.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the baseline profile for app startup plus the bulb-list scroll journey.
 *
 * Run (downloads an AOSP API 34 system image on first use):
 *   ./gradlew :baselineprofile:pixel6Api34BaselineProfileAndroidTest
 * or the aggregate task that also copies the profile into composeApp:
 *   ./gradlew :composeApp:generateBaselineProfile
 */
@RunWith(AndroidJUnit4::class)
class StartupProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.rtapps.bulbous") {
        pressHome()
        startActivityAndWait()

        // Let the bulb list settle (discovery kicks off async), then exercise scroll —
        // covers LazyColumn, BulbCard, and the collapsing header paths. Startup alone
        // still yields a valid (if smaller) profile when no scrollable appears in time.
        if (device.wait(Until.hasObject(By.scrollable(true)), 5_000)) {
            device.findObject(By.scrollable(true))?.let { list ->
                list.setGestureMargin(device.displayWidth / 5)
                repeat(2) { list.fling(Direction.DOWN) }
                repeat(2) { list.fling(Direction.UP) }
            }
        }
    }
}
