package com.mrboora.plate

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.mrboora.plate.data.*
import com.mrboora.plate.ui.screens.ProgressScreen
import com.mrboora.plate.ui.theme.PlateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Progress with a real month of data (water-only days, zero-kcal drinks, weigh-ins, selfies), scrolled to the end. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ProgressScrollTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun selfie(ctx: android.content.Context, day: Long) {
        val bmp = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF8A5A44.toInt())
        Selfies.file(ctx, day).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
    }

    @Test fun scrollsToTheEndWithoutCrashing() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val today = LocalDate.now().toEpochDay()
        val profile = Profile(name = "V", sex = Sex.MALE, age = 22, heightCm = 180f, weightKg = 110f, goalWeightKg = 85f,
            activity = Activity.LIGHT, goal = Goal.LOSE, paceKgPerWeek = 1f, waterGoalMl = 3000)
        val targets = Nutrition.targets(profile)
        fun e(day: Long, name: String, kcal: Float, p: Float = 0f) = FoodEntry(day = day, meal = Meal.LUNCH, name = name, brand = "", grams = 100f, kcal = kcal, protein = p, carbs = 0f, fat = 0f)
        val entries = (0 until 40).flatMap { i ->
            val d = today - i
            when (i % 6) {
                0 -> listOf(e(d, "Dal", 400f, 20f), e(d, "Roti", 300f, 9f))
                1 -> listOf(e(d, "Alcohol, whisky (40% alcohol by volume)", 651f))
                2 -> listOf(e(d, "Diet Coke", 0f))                 // a day with only a zero-kcal drink
                3 -> listOf(e(d, "Pizza", 2600f, 80f))              // way over
                4 -> emptyList()                                    // nothing logged
                else -> listOf(e(d, "Banana", 107f, 1f))
            }
        }
        val weights = listOf(WeightEntry(today - 30, 112f), WeightEntry(today - 10, 110f), WeightEntry(today, 109.5f))
        val history = History.summarise(entries, listOf(Water(today, 500), Water(today - 4, 2000)), weights, targets.kcal)
        val selfieDays = listOf(today, today - 1, today - 6, today - 13, today - 25)
        selfieDays.forEach { selfie(ctx, it) }
        rule.setContent {
            PlateTheme {
                ProgressScreen(
                    profile, targets, weights, history, PaddingValues(), {}, {},
                    selfieDays = selfieDays.toSet(), selfiesUnlocked = true, selfiesOpen = setOf(today - 1),
                )
            }
        }
        repeat(40) {
            rule.onRoot().performTouchInput { swipeUp() }
            rule.waitForIdle()
        }
    }

    /** A broken number in a day (not a number) shows as 0 instead of closing the app. */
    @Test fun aBrokenNumberDoesNotCrash() {
        val today = LocalDate.now().toEpochDay()
        val profile = Profile(name = "V", sex = Sex.MALE, age = 22, heightCm = 180f, weightKg = 110f, goalWeightKg = 85f,
            activity = Activity.LIGHT, goal = Goal.LOSE, paceKgPerWeek = 1f, waterGoalMl = 3000)
        val bad = DaySummary(today, Float.NaN, Float.NaN, 1f, Float.POSITIVE_INFINITY, 0, null, listOf("Mystery" to Float.NaN), DayStatus.ON_TARGET)
        rule.setContent { PlateTheme { ProgressScreen(profile, Nutrition.targets(profile), emptyList(), listOf(bad), PaddingValues(), {}, {}) } }
        repeat(5) { rule.onRoot().performTouchInput { swipeUp() }; rule.waitForIdle() }
    }

    @Test fun aCrashIsKeptOnceForTheReport() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        CrashLog.screen = "progress"
        java.io.File(ctx.filesDir, "last_crash.txt").writeText(CrashLog.report(ctx, Thread.currentThread(), IllegalStateException("boom")))
        val report = CrashLog.take(ctx)!!
        org.junit.Assert.assertTrue("boom" in report && "Screen: progress" in report && "Android" in report)
        org.junit.Assert.assertNull(CrashLog.take(ctx))
    }

    /** The crash from the phone: an over day whose biggest food has a % in its name ("Milk 2%"). */
    @Test fun aPercentInAFoodNameDoesNotCrash() {
        val today = LocalDate.now().toEpochDay()
        val profile = Profile(name = "V", sex = Sex.MALE, age = 22, heightCm = 180f, weightKg = 110f, goalWeightKg = 85f,
            activity = Activity.LIGHT, goal = Goal.LOSE, paceKgPerWeek = 1f, waterGoalMl = 3000)
        val targets = Nutrition.targets(profile)
        val entries = listOf(
            FoodEntry(day = today, meal = Meal.LUNCH, name = "Milk 2% (100% Canadian)", brand = "", grams = 3000f, kcal = 2400f, protein = 100f, carbs = 0f, fat = 0f),
            FoodEntry(day = today - 1, meal = Meal.LUNCH, name = "Greek yogurt 0%", brand = "", grams = 3000f, kcal = 2600f, protein = 300f, carbs = 0f, fat = 0f),
        )
        val history = History.summarise(entries, emptyList(), emptyList(), targets.kcal)
        rule.setContent { PlateTheme { ProgressScreen(profile, targets, emptyList(), history, PaddingValues(), {}, {}) } }
        repeat(6) { rule.onRoot().performTouchInput { swipeUp() }; rule.waitForIdle() }
    }

    /** No text inside a format pattern anywhere in the app: a name with "%" would crash it. */
    @Test fun noTextInsideFormatPatterns() {
        val bad = Regex(""""[^"]*\$[{a-zA-Z][^"]*"\s*\.format\(""")
        val hits = java.io.File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line -> if (bad.containsMatchIn(line)) "${f.name}:${i + 1}" else null }
        }.toList()
        org.junit.Assert.assertEquals(emptyList<String>(), hits)
    }
}
