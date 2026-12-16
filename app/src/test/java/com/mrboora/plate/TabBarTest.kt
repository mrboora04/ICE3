package com.mrboora.plate

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mrboora.plate.ui.components.PlateTabBar
import com.mrboora.plate.ui.theme.Plate
import com.mrboora.plate.ui.theme.PlateTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The new tab bar (boards "One tab to the next" + "Tab icons"): taps pick the right tab, TalkBack
 * hears which one is selected, and frames are rendered to docs/screenshots/review/ for the design check.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h220dp-xxhdpi")
class TabBarTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var pick by mutableIntStateOf(0)
    private var still by mutableStateOf(false)
    private var dark by mutableStateOf(false)

    private fun bar(start: Int = 0) {
        pick = start
        rule.mainClock.autoAdvance = false
        rule.setContent {
            PlateTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(Plate.colors.ground)) {
                    PlateTabBar(pick, { pick = it }, Modifier.align(Alignment.BottomCenter), from = start, still = still)
                }
            }
        }
        rule.mainClock.advanceTimeBy(2500)
    }

    private fun save(name: String) {
        rule.mainClock.advanceTimeBy(16)
        val bmp = capture(rule.activity)
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots", "review").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun tapsPickTheTab() {
        bar()
        rule.onNodeWithText("Progress").performClick()
        assertEquals(2, pick)
        rule.onNodeWithText("Profile").performClick()
        assertEquals(3, pick)
        rule.onNodeWithText("Add food").performClick()
        assertEquals(1, pick)
    }

    @Test fun talkBackHearsSelected() {
        bar(2)
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)
        assertEquals(4, rule.onAllNodes(tab).fetchSemanticsNodes().size)
        rule.onNode(tab.and(androidx.compose.ui.test.hasText("Progress"))).assertIsSelected()
        rule.onNode(tab.and(androidx.compose.ui.test.hasText("Today"))).assertIsNotSelected()
    }

    @Test fun eachTabSelected() {
        bar(0)
        for (i in 0..3) {
            pick = i
            rule.mainClock.advanceTimeBy(2500)
            save("tabbar_$i")
        }
    }

    @Test fun midSlideAndSteam() {
        bar(0)
        pick = 2
        rule.mainClock.advanceTimeBy(250)
        save("tabbar_mid_slide")
        pick = 0
        rule.mainClock.advanceTimeBy(700)
        save("tabbar_steam_mid")
    }

    @Test fun darkToday() {
        dark = true
        bar(0)
        save("tabbar_dark_0")
    }

    @Test fun reduceMotion() {
        still = true
        bar(2)
        save("tabbar_still_2")
    }
}
