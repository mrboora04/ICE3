package com.mrboora.plate

import com.mrboora.plate.data.CanadianFoods
import com.mrboora.plate.data.Country
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.RestaurantFoods
import com.mrboora.plate.data.Sources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where each number comes from (board 4): plain-word sources, "Numbers look off", other countries. */
class SourcesTest {
    private val canada = java.io.File("src/main/assets/canada_restaurants.csv").readLines().mapNotNull { RestaurantFoods.parseCanadianLine(it) }
    private val us = java.io.File("src/main/assets/restaurants.csv").readLines().mapNotNull { RestaurantFoods.parseLine(it) }
    private fun online(name: String, kcal: Float, p: Float, c: Float, f: Float, origin: String = "Open Food Facts") =
        FoodItem(name, "Brand", kcal, p, c, f, source = FoodItem.Source.ONLINE, origin = origin)

    @Test fun eachRowSaysWhoMeasuredIt() {
        val cnf = CanadianFoods.parseLine("\"Yogurt, Greek, plain, 2%\",73,9.9,3.9,2,175,3/4 cup,1")!!
        assertEquals("Health Canada", Sources.line(cnf))
        val timmies = canada.first { it.brand == "Tim Hortons" }
        assertEquals("Tim Hortons menu", Sources.line(timmies))
        assertTrue(Sources.namesBrand(timmies))
        assertEquals("From the label · Open Food Facts", Sources.line(online("Oikos", 110f, 9f, 12f, 3f)))
        assertEquals("USDA", Sources.line(online("Yogurt", 60f, 10f, 4f, 0.4f, origin = "USDA")))
        assertEquals("USDA", Sources.line(us.first()))
    }

    @Test fun onlyOnlineRowsThatDontAddUpAreFlaggedAndSortLast() {
        val good = online("Greek yogurt", 97f, 9f, 4f, 5f)
        val bad = online("Greek yogurt honey", 35f, 9f, 12f, 5f)
        assertEquals(Sources.Check.ADDS_UP, Sources.check(good))
        assertTrue(Sources.looksOff(bad))
        assertEquals(listOf(good, good.copy(name = "x")), Sources.offLast(listOf(bad, good, good.copy(name = "x"))).take(2))
        assertEquals(bad, Sources.offLast(listOf(bad, good)).last())
        // Beer's calories come partly from alcohol: Plate's own rows are never called out.
        assertFalse(Sources.looksOff(FoodItem("Beer", kcal100 = 43f, protein100 = 0.5f, carbs100 = 3.6f, fat100 = 0f)))
    }

    @Test fun aNoteWhenYourCountryHasNoMenuForIt() {
        val rows = RestaurantFoods.pick(canada, us, Country.CA).map { it.first }
        val applebees = rows.filter { it.brand == "Applebee's" }
        assertEquals(
            "No Canadian menu for this. Showing the US version, which can differ in size and recipe.",
            Sources.otherCountryNote(applebees, Country.CA),
        )
        // McDonald's has a Canadian menu: no note, even next to its US-only rows.
        assertNull(Sources.otherCountryNote(rows.filter { it.brand == "McDonald's" }, Country.CA))
        assertNull(Sources.otherCountryNote(applebees, ""))
    }
}
