package com.mrboora.plate

import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.CanadianFoods
import com.mrboora.plate.data.Spelling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchCloseTest {
    @Test fun oneExtraWordStillFinds() {
        val hay = "tim hortons chocolate cruller donut"
        val terms = listOf("chocolate", "honey", "cruller")
        assertEquals(2, Spelling.matched(hay, terms))
        assertTrue(Spelling.enough(2, 3))
    }

    @Test fun twoWordsMustBothMatch() {
        assertFalse(Spelling.enough(1, 2))
    }

    @Test fun fullMatchesComeFirst() {
        val a = FoodItem("Donut, chocolate cruller", kcal100 = 400f, protein100 = 4f, carbs100 = 50f, fat100 = 20f)
        val b = FoodItem("Donut, honey cruller chocolate glazed", kcal100 = 420f, protein100 = 4f, carbs100 = 50f, fat100 = 20f)
        val out = CanadianFoods.rank(listOf(a, b), "chocolate honey cruller", 10)
        assertEquals(listOf(b, a), out)
    }

    @Test fun numbersStillHaveToMatch() {
        assertEquals(0, Spelling.matched("barqs root beer 355 ml", listOf("6")))
    }
}
