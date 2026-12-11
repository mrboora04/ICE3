package com.mrboora.plate

import com.mrboora.plate.data.FoodCatalog
import com.mrboora.plate.data.Portions
import com.mrboora.plate.data.WaterContainers
import com.mrboora.plate.data.WaterContainers.Container
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "My katori" (Dec 11): the person's own bowl, kept with the water bottles but never mixed up with them. */
class MyBowlTest {
    private val mine = listOf(Container("Bottle", 500), Container("Glass", 250), Container("Katori", 175, bowl = true))

    @Test
    fun bowlsSaveAndLoadWithTheBottles() {
        val raw = WaterContainers.encode(mine)
        assertEquals("Bottle:500|Glass:250|Katori:175:b", raw)
        assertEquals(mine, WaterContainers.decode(raw))
        // Older saves (no kind) are all drinks.
        assertEquals(listOf(Container("Bottle", 500)), WaterContainers.decode("Bottle:500"))
    }

    @Test
    fun aBowlIsNeverAWaterButton() {
        assertEquals(listOf("+ Bottle 500 ml", "+ Glass 250 ml", "½ Bottle"), WaterContainers.buttons(mine).map { it.label })
    }

    @Test
    fun bowlsShowOnDalNotOnMilk() {
        val dal = FoodCatalog.foods.first { it.name.startsWith("Dal") }
        val milk = FoodCatalog.foods.first { it.name.startsWith("Milk") }
        val bowls = Portions.myBowls(dal, mine)
        assertEquals(listOf("Katori"), bowls.map { it.name })
        assertTrue(bowls[0].grams in 150f..200f)
        assertTrue(Portions.myBowls(milk, mine).isEmpty())
        assertTrue(Portions.drinkSizes(milk, mine).none { it.name.contains("katori", ignoreCase = true) })
        assertTrue(Portions.kitchen(milk, mine).none { it.name.contains("katori", ignoreCase = true) })
    }
}
