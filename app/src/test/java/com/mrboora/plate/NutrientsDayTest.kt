package com.mrboora.plate

import com.mrboora.plate.data.FoodEntry
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Meal
import com.mrboora.plate.data.Micro
import com.mrboora.plate.data.MissedDays
import com.mrboora.plate.data.NutrientsDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The lighter Nutrients card (board NutriLite, Dec 16): words, rounding, no info, tips. */
class NutrientsDayTest {
    private val day = 20_000L
    private fun e(name: String, micros: String, d: Long = day, unit: String = "g", kcal: Float = 200f) =
        FoodEntry(day = d, meal = Meal.LUNCH, name = name, brand = "", grams = 100f, kcal = kcal, protein = 0f, carbs = 0f, fat = 0f, unit = unit, micros = micros)

    @Test fun roundsToFivePercent() {
        assertEquals(25, NutrientsDay.pct(Micro.VIT_D, 5.2f)) // 26% → 25%
        assertEquals("about 85% of a day's worth", NutrientsDay.worth(NutrientsDay.pct(Micro.SODIUM, 1950f)))
    }

    @Test fun foodsWithNoInfoAreNamedNotCountedAsZero() {
        val t = NutrientsDay.today(listOf(e("Dal", "iron=3"), e("Chicken wrap", ""), e("Samosa", ""), e("≈", "", unit = MissedDays.UNIT)))
        assertEquals("Counted from 1 of 3 foods. Chicken wrap and 1 more: no info.", NutrientsDay.coverage(t))
    }

    @Test fun leastIsTheLowestShareOfADay() {
        val t = NutrientsDay.today(listOf(e("Milk", Micro.entries.filter { !it.limit }.joinToString(";") { "${it.key}=${it.dv}" }.replace("vitD=20", "vitD=2"))))
        assertEquals(Micro.VIT_D, NutrientsDay.least(t))
        assertNull(NutrientsDay.least(NutrientsDay.today(listOf(e("Wrap", "")))))
    }

    @Test fun limitsOnlyShowNearADaysWorth() {
        val t = NutrientsDay.today(listOf(e("Chips", "sodium=1900;sugars=10")))
        assertEquals(listOf(Micro.SODIUM to 85), NutrientsDay.nearLimits(t))
    }

    @Test fun rangesLeaveOutEstimatedAndEmptyDays() {
        val log = listOf(
            e("Milk", "calcium=1400", d = day), e("Milk", "calcium=600", d = day - 1),
            e("≈", "", d = day - 2, unit = MissedDays.UNIT), e("Chips", "sodium=2500", d = day - 3),
        )
        val r = NutrientsDay.range(log, day, 7)
        assertEquals(3, r.days)
        assertEquals(1, r.estimated)
        assertEquals(1, r.enough[Micro.CALCIUM])
        assertEquals(1, r.over[Micro.SODIUM])
        assertTrue(NutrientsDay.footer(r.estimated).endsWith("1 estimated day (≈) is left out of the counts."))
    }

    @Test fun tipFitsTheDayAndDoesNotAddSalt() {
        val milk = FoodItem("Milk, 3.25%", "", 60f, 3f, 5f, 3f, 250f, drink = true, micros = mapOf("vitD" to 1f, "calcium" to 110f))
        val ham = FoodItem("Ham", "", 150f, 20f, 1f, 6f, 60f, micros = mapOf("vitD" to 2f, "sodium" to 1200f))
        val cake = FoodItem("Cake", "", 400f, 4f, 50f, 20f, 100f, micros = mapOf("vitD" to 3f))
        val t = NutrientsDay.today(listOf(e("Chips", "sodium=1500")))
        val tip = NutrientsDay.tip(Micro.VIT_D, t, listOf(milk to 250f, ham to 100f, cake to 200f), kcalLeft = 300f)
        assertEquals("Milk, 3.25%", tip?.food?.name) // ham pushes salt over, cake doesn't fit 300 kcal
        assertEquals(15, tip?.adds)
    }

    @Test fun unknownIsNotZero() {
        val t = NutrientsDay.today(listOf(e("Dal", "iron=3;fibre=8")))
        val zinc = Micro.entries.first { it.key == "zinc" }
        val iron = Micro.entries.first { it.key == "iron" }
        assertEquals(NutrientsDay.NO_INFO, NutrientsDay.value(zinc, t))
        assertEquals("about 15% of a day's worth", NutrientsDay.value(iron, t))
        // The gap is never a nutrient nobody has a number for.
        assertEquals(iron, NutrientsDay.least(t))
        assertEquals("0 of 1 day", NutrientsDay.ofDays(0, 1))
        assertEquals("2 of 6 days", NutrientsDay.ofDays(2, 6))
    }
}
