package com.mrboora.plate

import com.mrboora.plate.data.DishPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Dish pack 1 (nutrition thread, Dec 15): by portion of the pot, lines kept, numbers add up. */
class DishPackTest {
    private fun read(f: String) = File("src/main/assets/dishes/$f").readLines().drop(1)
    private val dishes = DishPack.parse(read(DishPack.DISHES), read(DishPack.LINES))

    @Test
    fun seventeenDishesWithTheirLines() {
        assertEquals(17, dishes.size)
        assertTrue(dishes.all { it.lines.isNotEmpty() })
        // Dish 62 was a copy of 22 and stays out.
        assertTrue(dishes.none { it.id == 62 })
    }

    @Test
    fun linesAddUpToThePot() {
        for (d in dishes) {
            val sum = d.lines.sumOf { it.kcal.toDouble() }.toFloat()
            assertTrue("${d.name}: lines $sum vs pot ${d.potKcal}", kotlin.math.abs(sum - d.potKcal) <= d.potKcal * 0.02f + 5f)
        }
    }

    @Test
    fun portionOfThePot() {
        val t = dishes.first { it.name == "Tandoori chicken" }
        assertEquals(420f, t.portion().kcal100, 0.5f)
        assertEquals("1 of 4 portions", t.portion().servingLabel)
        assertEquals(280f, t.portion(6).kcal100, 0.5f)
        assertTrue(t.portion().isEstimate)
    }
}
