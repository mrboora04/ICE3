package com.mrboora.plate

import com.mrboora.plate.data.AddHabit
import com.mrboora.plate.data.FoodEntry
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Meal
import com.mrboora.plate.data.Sources
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Add food tab's picture: what you usually add at this time of day (Dec 16). */
class AddHabitTest {
    private fun e(day: Long, hour: Int, kind: String, kcal: Float = 300f) =
        FoodEntry(day = day, meal = Meal.forNow(hour), name = "x$kind", brand = "", grams = 100f, kcal = kcal,
            protein = 0f, carbs = 0f, fat = 0f, createdAt = day * 100 + hour, kind = kind)
    private val hourOf = { t: Long -> (t % 100).toInt() }

    @Test fun kindsFromTheFood() {
        assertEquals(AddHabit.OUT, AddHabit.kindOf(FoodItem("Big Mac", "McDonald's", 250f, 12f, 20f, 12f, 200f, origin = Sources.MENU)))
        assertEquals(AddHabit.PACKAGED, AddHabit.kindOf(FoodItem("Rice pudding", "Hans", 120f, 3f, 20f, 3f, 100f, origin = "Label")))
        assertEquals(AddHabit.HOME, AddHabit.kindOf(FoodItem("Dal", "Homemade", 150f, 9f, 20f, 4f, 200f)))
        assertEquals(AddHabit.POT, AddHabit.kindOf(FoodItem("Sabji", "Homemade", 150f, 4f, 10f, 8f, 200f, perItem = true), fromPot = true))
    }

    @Test fun plateUntilThereIsEnough() {
        val few = (1L..5L).map { e(it, 8, AddHabit.DRINK) }
        assertEquals(0, AddHabit.iconFor(few, 8, hourOf))
    }

    @Test fun followsTheHabitForThatTimeOfDay() {
        val log = (1L..10L).flatMap { listOf(e(it, 8, AddHabit.DRINK), e(it, 13, AddHabit.OUT), e(it, 19, AddHabit.HOME)) }
        assertEquals(AddHabit.ICON.indexOf(AddHabit.DRINK), AddHabit.iconFor(log, 9, hourOf))
        assertEquals(AddHabit.ICON.indexOf(AddHabit.OUT), AddHabit.iconFor(log, 12, hourOf))
        assertEquals(0, AddHabit.iconFor(log, 20, hourOf))
    }

    @Test fun aDayCountsOnceByItsBiggestKind() {
        // Three small coffees don't outweigh one dinner out on the same day.
        val log = (1L..8L).flatMap { d -> listOf(e(d, 18, AddHabit.DRINK, 40f), e(d, 18, AddHabit.DRINK, 40f), e(d, 18, AddHabit.DRINK, 40f), e(d, 19, AddHabit.OUT, 800f)) }
        assertEquals(AddHabit.ICON.indexOf(AddHabit.OUT), AddHabit.iconFor(log, 18, hourOf))
    }

    @Test fun oldRowsWithoutAKindDontCount() {
        val log = (1L..10L).map { e(it, 8, "") }
        assertEquals(0, AddHabit.iconFor(log, 8, hourOf))
    }
}
