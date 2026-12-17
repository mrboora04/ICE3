package com.mrboora.plate

import com.mrboora.plate.data.Activity
import com.mrboora.plate.data.Nutrition
import com.mrboora.plate.data.WeekBurn
import com.mrboora.plate.data.WeekBurn.Level
import com.mrboora.plate.data.WeekBurn.Setup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** "Burn from your real week" (premium, Dec 16): workday / day off levels, steps pick the level. */
class WeekBurnTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val saturday = LocalDate.of(2026, 12, 19)
    private val light = Activity.LIGHT.factor

    @Test fun nothingChangesUntilTheyAnswer() {
        val s = Setup()
        assertEquals(light, WeekBurn.factorFor(monday, s, light), 0f)
        assertEquals(light, WeekBurn.factorFor(saturday, s, light), 0f)
        assertEquals(light, WeekBurn.weekFactor(s, light), 1e-5f)
    }

    @Test fun eachKindOfDayHasItsOwnLevel() {
        val s = Setup(workdayFactor = Level.SITTING.factor, dayOffFactor = Level.ACTIVE.factor)
        assertEquals(1.2f, WeekBurn.factorFor(monday, s, light), 0f)
        assertEquals(1.6f, WeekBurn.factorFor(saturday, s, light), 0f)
        assertEquals((5 * 1.2f + 2 * 1.6f) / 7f, WeekBurn.weekFactor(s, light), 1e-5f)
    }

    @Test fun anyDayCanBeSwapped() {
        val s = Setup(daysOff = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY), workdayFactor = 1.8f, dayOffFactor = 1.2f)
        assertEquals(1.2f, WeekBurn.factorFor(monday, s, light), 0f)
        assertEquals(1.8f, WeekBurn.factorFor(saturday, s, light), 0f)
    }

    @Test fun stepsMapToLevels() {
        assertEquals(Level.SITTING, Level.fromSteps(4_999))
        assertEquals(Level.ON_FEET, Level.fromSteps(5_000))
        assertEquals(Level.ACTIVE, Level.fromSteps(7_500))
        assertEquals(Level.VERY, Level.fromSteps(10_001))
    }

    @Test fun stepsPickTheLevelOnlyWhenOnAndEnoughDays() {
        val steps = (1..28).associate { monday.minusDays(it.toLong()) to if (monday.minusDays(it.toLong()).dayOfWeek.value >= 6) 11_000L else 3_000L }
        val on = Setup(stepsOn = true, workdayFactor = 1.4f, dayOffFactor = 1.4f)
        val avg = WeekBurn.averages(steps, monday, on)
        assertEquals(3_000, avg.workday)
        assertEquals(11_000, avg.dayOff)
        assertEquals(1.2f, WeekBurn.factorFor(monday, on, light, avg), 0f)
        assertEquals(1.8f, WeekBurn.factorFor(saturday, on, light, avg), 0f)
        // Off: their answers stand.
        assertEquals(1.4f, WeekBurn.factorFor(monday, on.copy(stepsOn = false), light, avg), 0f)
        // Too few days with steps: their answers stand.
        val few = WeekBurn.averages(steps.entries.take(3).associate { it.toPair() }, monday, on)
        assertNull(few.workday)
        assertEquals(1.4f, WeekBurn.factorFor(monday, on, light, few), 0f)
    }

    @Test fun oneBigDayMovesBurnByTenPercentAtMost() {
        val on = Setup(stepsOn = true)
        val avg = WeekBurn.StepAverages(workday = 3_000, dayOff = null)
        assertEquals(1.2f * 1.1f, WeekBurn.factorToday(monday, on, light, avg, 25_000L), 1e-5f)
        // A quiet day so far doesn't lower today.
        assertEquals(1.2f, WeekBurn.factorToday(monday, on, light, avg, 500L), 0f)
    }

    @Test fun targetsUseTheDayLevelAndKeepTheFloor() {
        val p = com.mrboora.plate.data.Profile(
            name = "", sex = com.mrboora.plate.data.Sex.FEMALE, age = 30, heightCm = 160f, weightKg = 55f,
            goalWeightKg = 50f, activity = Activity.LIGHT, goal = com.mrboora.plate.data.Goal.LOSE, paceKgPerWeek = 1f,
        )
        val sitting = Nutrition.targets(p, 1f, 1.2f)
        val active = Nutrition.targets(p, 1f, 1.6f)
        assertTrue(active.tdee > sitting.tdee)
        assertEquals(1200, sitting.kcal)
        assertEquals(Nutrition.targets(p).kcal, Nutrition.targets(p, 1f, p.activity.factor).kcal)
    }

    @Test fun askingRules() {
        val s = Setup()
        val fresh = WeekBurn.AskState()
        assertTrue(WeekBurn.shouldAsk(fresh, s, 100, premiumJustOn = true, featureNeedsIt = false))
        assertFalse(WeekBurn.shouldAsk(fresh, s, 100, premiumJustOn = false, featureNeedsIt = false))
        val once = WeekBurn.AskState(lastAskDay = 100, askedOnce = true)
        assertFalse(WeekBurn.shouldAsk(once, s, 105, premiumJustOn = true, featureNeedsIt = true))
        assertTrue(WeekBurn.shouldAsk(once, s, 114, premiumJustOn = false, featureNeedsIt = true))
        assertFalse(WeekBurn.shouldAsk(once, s, 200, premiumJustOn = false, featureNeedsIt = false))
        assertFalse(WeekBurn.shouldAsk(once.copy(never = true), s, 300, premiumJustOn = false, featureNeedsIt = true))
        assertFalse(WeekBurn.shouldAsk(fresh, s.copy(stepsOn = true), 100, premiumJustOn = true, featureNeedsIt = true))
    }

    @Test fun forecastUsesEachDaysLevelAndNoWorkouts() {
        val p = com.mrboora.plate.data.Profile(
            name = "", sex = com.mrboora.plate.data.Sex.MALE, age = 35, heightCm = 175f, weightKg = 80f,
            goalWeightKg = 75f, activity = Activity.LIGHT, goal = com.mrboora.plate.data.Goal.LOSE, paceKgPerWeek = 0.5f,
        )
        val today = monday.toEpochDay()
        val s = Setup(workdayFactor = 1.2f, dayOffFactor = 1.6f)
        val levels = { d: Long -> WeekBurn.factorFor(LocalDate.ofEpochDay(d), s, light) }
        val week = com.mrboora.plate.data.Forecast.week(p, 80f, 2200f, today, levels)
        val bmr = Nutrition.bmr(p.sex, 80f, p.heightCm, p.age)
        assertEquals(bmr * 1.2f, week.burn, 0.5f) // Monday is a workday
        // Same intake, everyday 1.2 with no workouts: the week with active days off loses more.
        val flat = com.mrboora.plate.data.Forecast.today(p, 80f, 2200f, 0f, today)
        assertTrue(week.in12Weeks < flat.in12Weeks)
        // Settles where resting × the week's average level = intake.
        val avg = (5 * 1.2f + 2 * 1.6f) / 7f
        assertEquals(com.mrboora.plate.data.Forecast.settlingKgAt(p, 2200f, avg), week.settlesKg, 0.01f)
    }
}
