package com.mrboora.plate

import com.mrboora.plate.data.BeerList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Canadian beer list (nutrition thread, Dec 15): aliases, sizes, and the strength math. */
class BeerListTest {
    private val beers = BeerList.parse(File("src/main/assets/beer_canada.csv").readLines().asSequence().drop(1))

    @Test
    fun everyRowLoads() {
        assertEquals(42, beers.size)
        assertTrue(beers.all { it.sizesMl.isNotEmpty() && it.defaultMl > 0 && it.food.drink })
    }

    @Test
    fun theWayPeopleSayItFindsIt() {
        assertEquals("Alexander Keith's India Pale Ale", BeerList.find(beers, "keiths").first().food.name)
        assertEquals("Busch Ice", BeerList.find(beers, "bush ice").first().food.name)
        assertTrue(BeerList.find(beers, "root beer").isEmpty())
    }

    @Test
    fun tallCanAtSixPercent() {
        val kcal = 473 * BeerList.kcalPer100(6f, 3.9f) / 100f
        assertTrue("was $kcal", kcal in 220f..235f)
        val busch = BeerList.find(beers, "busch ice").first()
        assertTrue(473 in busch.sizesMl)
        assertTrue(473 * busch.food.kcal100 / 100f in 220f..235f)
    }

    @Test
    fun blankSugarIsNoDataNotZero() {
        val keiths = BeerList.find(beers, "keiths").first()
        assertNull(keiths.food.micros["sugars"])
        assertEquals("1 bottle (341 ml)", keiths.food.servingLabel)
    }

    @Test
    fun weakSourcesShowTheApproxSignAndBuschSaysUsLabel() {
        val busch = BeerList.find(beers, "busch ice").first().food
        assertEquals("US label", busch.origin)
        assertTrue(beers.filter { "recheck" in File("src/main/assets/beer_canada.csv").readLines().first { l -> l.startsWith(it.food.name + ",") }.lowercase() }.all { it.food.isEstimate })
    }
}
