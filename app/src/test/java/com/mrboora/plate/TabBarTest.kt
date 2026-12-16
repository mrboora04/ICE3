package com.mrboora.plate

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    private var addKind by mutableIntStateOf(0)
    private val picks = com.mrboora.plate.ui.components.TabIconPicks(kotlin.random.Random(16))

    private fun bar(start: Int = 0) {
        pick = start
        rule.mainClock.autoAdvance = false
        rule.setContent {
            PlateTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(Plate.colors.ground)) {
                    PlateTabBar(pick, { pick = it }, Modifier.align(Alignment.BottomCenter), from = start, still = still, picks = picks, addKind = addKind, letter = 'B')
                }
            }
        }
        rule.mainClock.advanceTimeBy(2500)
    }

    /** Lets the bar see a change made from the test thread before the clock moves on. */
    private fun settle() { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeByFrame() }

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
            settle()
            rule.mainClock.advanceTimeBy(2500)
            save("tabbar_$i")
        }
    }

    @Test fun midSlideAndSteam() {
        bar(0)
        pick = 2
        settle()
        rule.mainClock.advanceTimeBy(250)
        save("tabbar_mid_slide")
        pick = 0
        settle()
        rule.mainClock.advanceTimeBy(700)
        save("tabbar_steam_mid")
    }

    @Test fun darkToday() {
        dark = true
        bar(0)
        save("tabbar_dark_0")
    }

    @Test fun iconsChangeOnlyForTheTabsThatMoved() {
        bar(0)
        val before = picks.now.toList()
        pick = 2
        settle()
        rule.mainClock.advanceTimeBy(2500)
        val after = picks.now.toList()
        org.junit.Assert.assertNotEquals(before[0], after[0])
        org.junit.Assert.assertNotEquals(before[2], after[2])
        assertEquals(before[3], after[3])
    }

    @Test fun tappingTheTabYouAreOnDoesNothing() {
        var taps = 0
        pick = 2
        rule.mainClock.autoAdvance = false
        rule.setContent { PlateTheme { PlateTabBar(pick, { taps++; pick = it }, picks = picks, letter = 'B') } }
        rule.mainClock.advanceTimeBy(2500)
        val before = picks.now.toList()
        rule.onNodeWithText("Progress").performClick()
        rule.mainClock.advanceTimeBy(2500)
        assertEquals(0, taps)
        assertEquals(before, picks.now.toList())
    }

    @Test fun addFoodFollowsTheHabit() {
        bar(1)
        for (k in 0..4) { addKind = k; settle(); rule.mainClock.advanceTimeBy(2500); save("tabbar_add_$k") }
    }

    @Test @Config(qualifiers = "w411dp-h900dp-xxhdpi") fun allTwentyIcons() {
        rule.setContent {
            PlateTheme {
                val c = Plate.colors
                androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().background(c.card).padding(16.dp_)) {
                    com.mrboora.plate.ui.components.TabIconData.ALL.forEachIndexed { tab, set ->
                        androidx.compose.material3.Text(com.mrboora.plate.ui.components.TabBar.LABELS[tab])
                        androidx.compose.foundation.layout.Row(Modifier.padding(vertical = 8.dp_)) {
                            set.forEach { icon ->
                                androidx.compose.foundation.layout.Column(Modifier.padding(end = 10.dp_)) {
                                    androidx.compose.foundation.Canvas(Modifier.size(36.dp_)) {
                                        with(com.mrboora.plate.ui.components.TabArt) {
                                            drawIcon(icon, 0f, 0f, 1f, com.mrboora.plate.ui.components.TabArt.Colors(c.muted, c.card, c.card, androidx.compose.ui.graphics.Color.White, c.accent, false), 'B')
                                        }
                                    }
                                    Box(Modifier.padding(top = 6.dp_).size(36.dp_).background(c.accent, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                                        androidx.compose.foundation.Canvas(Modifier.size(24.dp_)) {
                                            with(com.mrboora.plate.ui.components.TabArt) {
                                                drawIcon(icon, 1f, com.mrboora.plate.ui.components.TabArt.TOUCH_MS, 1f, com.mrboora.plate.ui.components.TabArt.Colors(androidx.compose.ui.graphics.Color.White, c.accent, c.card, androidx.compose.ui.graphics.Color.White, c.accent, false), 'B')
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        save("tabbar_all_icons")
    }

    @Test fun reduceMotion() {
        still = true
        bar(2)
        save("tabbar_still_2")
    }
}

private val Int.dp_ get() = androidx.compose.ui.unit.Dp(this.toFloat())
