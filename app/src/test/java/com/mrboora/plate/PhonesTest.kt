package com.mrboora.plate

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.mrboora.plate.data.Activity
import com.mrboora.plate.data.FoodCatalog
import com.mrboora.plate.data.FoodEntry
import com.mrboora.plate.data.Goal
import com.mrboora.plate.data.History
import com.mrboora.plate.data.Meal
import com.mrboora.plate.data.Numbers
import com.mrboora.plate.data.Nutrition
import com.mrboora.plate.data.Profile
import com.mrboora.plate.data.Sex
import com.mrboora.plate.data.Water
import com.mrboora.plate.data.WeightEntry
import com.mrboora.plate.ui.screens.AddFoodScreen
import com.mrboora.plate.ui.screens.ProfileScreen
import com.mrboora.plate.ui.screens.ProgressScreen
import com.mrboora.plate.ui.screens.TodayScreen
import com.mrboora.plate.ui.screens.toNumber
import com.mrboora.plate.ui.theme.Plate
import com.mrboora.plate.ui.theme.PlateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Plate on other phones: other languages (German decimal comma, Arabic right-to-left with its own
 * digits, Hindi, Turkish), very large text, and a small screen. Each screen must draw without a
 * crash and numbers must stay 0-9. Pictures go to build/screenshots/phones for a look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PhonesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val profile = Profile(
        name = "Vishal", sex = Sex.MALE, age = 27, heightCm = 175f, weightKg = 82f, goalWeightKg = 74f,
        activity = Activity.LIGHT, goal = Goal.LOSE, paceKgPerWeek = 0.5f, waterGoalMl = 2500,
    )
    private val today = LocalDate.now().toEpochDay()
    private val weights = listOf(82f, 81.6f, 81.1f, 80.6f, 80.2f).mapIndexed { i, kg -> WeightEntry(today - (4 - i) * 5L, kg) }
    private val targets = Nutrition.targets(profile.copy(weightKg = weights.last().kg))
    private fun entry(meal: Meal, name: String, g: Float): FoodEntry {
        val f = FoodCatalog.foods.first { it.name == name }
        return FoodEntry(0, today, meal, f.name, "", g, f.kcalFor(g), f.proteinFor(g), f.carbsFor(g), f.fatFor(g))
    }
    private val entries = listOf(
        entry(Meal.BREAKFAST, "Poha", 200f), entry(Meal.BREAKFAST, "Chai with milk & sugar", 150f),
        entry(Meal.LUNCH, "Roti / chapati", 80f), entry(Meal.LUNCH, "Dal (lentil curry)", 220f),
        entry(Meal.SNACK, "Banana", 120f),
    )
    private val pad = PaddingValues(top = Dp(24f), bottom = Dp(16f))

    /** What the phone would do: the app's own start-up (numbers) and MainActivity's left-to-right. */
    private fun screens(tag: String, fontScale: Float, only: String? = null) {
        Numbers.apply()
        RuntimeEnvironment.setFontScale(fontScale)
        val all = listOf<Pair<String, @Composable () -> Unit>>(
            "today" to { TodayScreen(profile, targets, today, entries, 1250, pad, {}, {}, {}, {}, {}) },
            "profile" to { ProfileScreen(profile, targets, weights.last().kg, weights.first().kg, pad, {}, {}) },
            "progress" to {
                val h = History.summarise(entries + entries.map { it.copy(day = today - 1) }, listOf(Water(today, 1750)), weights, targets.kcal)
                ProgressScreen(profile, targets, weights, h, pad, {}, {})
            },
            "add" to {
                AddFoodScreen(
                    Meal.LUNCH, "Today", FoodCatalog.foods.filter { it.name in setOf("Roti / chapati", "Dal (lentil curry)", "Paneer") },
                    { emptyList() }, { Result.success(emptyList()) }, { Result.success(null) }, { emptyList() }, { emptyList() }, { emptyList() }, { null }, { _, _, _ -> }, {}, {}, { _, _ -> }, {},
                )
            },
        ).filter { if (only == null) it.first != "add" else it.first == only }
        var which by androidx.compose.runtime.mutableStateOf(0).let { s -> object { var v get() = s.value; set(x) { s.value = x } } }.let { o -> o::v }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                PlateTheme { Box(Modifier.fillMaxSize().background(Plate.colors.ground)) { all[which].second() } }
            }
        }
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots", "phones").apply { mkdirs() }
        all.indices.forEach { i ->
            which = i
            rule.mainClock.advanceTimeBy(3000)
            Thread.sleep(400)
            rule.mainClock.advanceTimeBy(100)
            val bmp = capture(rule.activity)
            File(dir, "${tag}_${all[i].first}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test @Config(qualifiers = "de-rDE-w360dp-h740dp-xhdpi") fun german() {
        screens("de", 1f)
        assertEquals("1.250", "%,d".format(1250))      // the region's thousands mark, Latin digits
        assertEquals(1.5f, "1,5".toNumber())
    }

    @Test @Config(qualifiers = "ar-rEG-w360dp-h740dp-xhdpi") fun arabic() {
        screens("ar", 1f)
        val s = "%,d".format(1250)
        assertTrue("digits must be 0-9: $s", s.all { it.code < 128 })
        assertEquals(250f, "٢٥٠".toNumber())
        assertEquals(2.5f, "٢٫٥".toNumber())
    }

    @Test @Config(qualifiers = "hi-rIN-w360dp-h740dp-xhdpi") fun hindiLargeText() {
        screens("hi_large", 1.3f)
        assertTrue("%,d".format(1250).all { it.code < 128 })
        assertEquals(250f, "२५०".toNumber())
    }

    @Test @Config(qualifiers = "tr-rTR-w360dp-h740dp-xhdpi") fun turkish() = screens("tr", 1f)

    @Test @Config(qualifiers = "fa-rIR-w360dp-h740dp-xhdpi") fun persian() {
        screens("fa", 1f)
        assertEquals(250f, "۲۵۰".toNumber())
    }

    @Test @Config(qualifiers = "ar-rEG-w360dp-h740dp-xhdpi") fun arabicAdd() = screens("ar", 1f, only = "add")
    @Test @Config(qualifiers = "en-rCA-w320dp-h640dp-xhdpi") fun smallPhoneHugeTextAdd() = screens("small_huge", 2f, only = "add")

    /** The biggest text Android allows, on a small phone. */
    @Test @Config(qualifiers = "en-rCA-w320dp-h640dp-xhdpi") fun smallPhoneHugeText() = screens("small_huge", 2f)
}
