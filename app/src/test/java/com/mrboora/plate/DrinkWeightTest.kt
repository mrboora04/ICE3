package com.mrboora.plate

import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Portions
import org.junit.Assert.assertEquals
import org.junit.Test

/** Drinks are poured in ml, but Health Canada gives values per 100 g: 250 ml of milk is 258 g. */
class DrinkWeightTest {
    // As in cnf_foods.csv: 47 kcal per 100 g, 1 cup = 250 ml = 257.8 g.
    private val milk = FoodItem("Milk, fluid, partly skimmed, 2% M.F.", kcal100 = 47f, protein100 = 3.3f,
        carbs100 = 4.4f, fat100 = 1.8f, servingG = 257.8f, servingLabel = "250 ml")

    @Test fun milkCupIs258Grams() {
        assertEquals(1.031f, Portions.gramsPerMl(milk), 0.001f)
        assertEquals(257.8f, Portions.weight(milk, 250f), 0.1f)
        assertEquals(121f, milk.kcalFor(Portions.weight(milk, 250f)), 0.5f)   // not 117.5 (250 × 0.47)
    }

    @Test fun usualMilkIsOneCupInMl() {
        val (label, amount) = Portions.usual(milk)
        assertEquals(250f, amount)
        assertEquals("1 cup · 250 ml", label)
    }

    @Test fun onlineDrinksPer100mlStayAsIs() {
        val cola = FoodItem("Cola", kcal100 = 42f, protein100 = 0f, carbs100 = 10.6f, fat100 = 0f, drink = true)
        assertEquals(1f, Portions.gramsPerMl(cola))
    }

    @Test fun foodsAreNotChanged() {
        val rice = FoodItem("Rice, white, cooked", kcal100 = 130f, protein100 = 2.7f, carbs100 = 28f, fat100 = 0.3f)
        assertEquals(150f, Portions.weight(rice, 150f))
    }
}
