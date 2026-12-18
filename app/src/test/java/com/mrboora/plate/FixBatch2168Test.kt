package com.mrboora.plate

import com.mrboora.plate.data.CanadianFoods
import com.mrboora.plate.data.DishPack
import com.mrboora.plate.data.MealIdeas
import com.mrboora.plate.data.Spelling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Boora's 2.16.8 phone test found (testing/findings-2.16.5.md, Z to AC). */
class FixBatch2168Test {
    private val cnf = java.io.File("src/main/assets/cnf_foods.csv").readLines().mapNotNull { CanadianFoods.parseLine(it) }
        .associateBy { it.name }
    private fun read(f: String) = java.io.File("src/main/assets/dishes/$f").readLines().drop(1)
    private val dishes = DishPack.parse(read(DishPack.DISHES), read(DishPack.LINES))

    @Test fun homeRecipesCarryVitaminsAndMinerals() {
        dishes.forEach { d ->
            val pot = d.potMicros { cnf[it] }
            assertTrue("${d.name} has no iron", "iron" in pot)
            val one = d.portion(potMicros = pot)
            assertEquals(pot.getValue("iron") / d.servings, one.micros.getValue("iron"), 1e-3f)
        }
        // A nutrient only counts when the ingredients that list it hold most of the pot's calories.
        val d = dishes.first()
        assertTrue(d.potMicros { null }.isEmpty())
        val small = d.lines.minBy { it.kcal }.plateFood
        assertTrue(d.potMicros { name -> if (name == small) cnf[name] else null }.isEmpty())
    }

    @Test fun noDidYouMeanWhenTheResultsHaveIt() {
        // AA: "mong dal" found Moong Dal, so no "long dal".
        assertTrue(Spelling.foundAll("mong dal", listOf("Indian Dishes Moong Dal")))
        assertFalse(Spelling.foundAll("mong dal", listOf("Lentils, boiled")))
        // A tie goes to the word with the same first letter.
        assertEquals("moong dal", Spelling.suggest("mong dal", setOf("long", "moong", "dal")))
    }

    @Test fun sizedThingsArePlural() {
        // AC: "2½ medium banana".
        assertEquals("medium bananas", MealIdeas.plural("medium banana", 2.5f))
        assertEquals("medium banana", MealIdeas.plural("medium banana", 1f))
        assertEquals("large tomatoes", MealIdeas.plural("large tomato", 2f))
        assertEquals("small peaches", MealIdeas.plural("small peach", 2f))
        assertEquals("roti", MealIdeas.plural("roti", 2f))
        assertEquals("1 sandwich, 1 Medium", MealIdeas.plural("1 sandwich, 1 Medium", 2f))
    }
}
