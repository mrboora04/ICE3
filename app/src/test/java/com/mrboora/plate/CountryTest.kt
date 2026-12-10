package com.mrboora.plate

import com.mrboora.plate.data.Country
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.RestaurantFoods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Results from the person's own country first (Boora, Dec 9: country from phone settings). */
class CountryTest {
    private val canada = java.io.File("src/main/assets/canada_restaurants.csv").readLines().mapNotNull { RestaurantFoods.parseCanadianLine(it) }
    private val us = java.io.File("src/main/assets/restaurants.csv").readLines().mapNotNull { RestaurantFoods.parseLine(it) }
    private fun bigMacs(country: String) = RestaurantFoods.pick(canada, us, country).map { it.first }
        .filter { it.brand == "McDonald's" && it.name == "Big Mac" }

    @Test fun aCanadianBigMacForSomeoneInCanada() {
        val macs = bigMacs(Country.CA)
        assertEquals(1, macs.size)
        // The Canadian menu's own number, whatever the latest refresh says (570 as of Dec 2026).
        val row = canada.single { it.brand == "McDonald's" && it.name == "Big Mac" }
        assertEquals(row.kcalFor(1f), macs.single().kcalFor(1f))
        assertEquals(setOf(Country.CA), macs.single().countries)
    }

    @Test fun anAmericanBigMacForSomeoneInTheUs() {
        val macs = bigMacs(Country.US)
        assertEquals(1, macs.size)
        assertEquals(setOf(Country.US), macs.single().countries)
    }

    @Test fun anotherCountrysRowOnlyWhenYoursHasNoneAndItSaysSo() {
        val rows = RestaurantFoods.pick(canada, us, Country.CA).map { it.first }
        // Applebee's has no Canadian menu, so its US rows stay, marked.
        val applebees = rows.first { it.brand == "Applebee's" }
        assertEquals("US version", Country.versionLabel(applebees, Country.CA))
        assertNull(Country.versionLabel(rows.first { it.brand == "Tim Hortons" }, Country.CA))
        // The US McDonald's Big Mac without sauce has no Canadian twin, so it stays too.
        assertTrue(rows.any { it.brand == "McDonald's" && it.name.startsWith("Big Mac (without") })
    }

    @Test fun unknownOrOtherCountryKeepsTheOldOrder() {
        for (c in listOf("", "IN")) {
            val rows = RestaurantFoods.pick(canada, us, c).map { it.first }
            // A chain with a Canadian menu uses only that, as before.
            assertTrue(rows.none { it.brand == "McDonald's" && Country.US in it.countries })
            assertNull(Country.versionLabel(rows.first { it.brand == "Applebee's" }, c))
        }
    }

    @Test fun onlineProductsSoldHereComeFirstAndNothingIsDropped() {
        fun item(n: String, vararg c: String) = FoodItem(n, kcal100 = 100f, protein100 = 0f, carbs100 = 0f, fat100 = 0f, countries = c.toSet())
        val list = listOf(item("a", "US"), item("b", "CA"), item("c"), item("d", "CA", "US"))
        assertEquals(listOf("b", "d", "a", "c"), Country.firstFor(list, Country.CA).map { it.name })
        assertEquals(listOf("a", "d", "b", "c"), Country.firstFor(list, Country.US).map { it.name })
        assertEquals(list, Country.firstFor(list, "IN"))
        assertEquals(setOf(Country.CA, Country.US), Country.fromTags(listOf("en:canada", "en:united-states", "en:france")))
    }
}
