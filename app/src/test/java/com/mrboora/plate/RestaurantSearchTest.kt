package com.mrboora.plate

import androidx.test.core.app.ApplicationProvider
import com.mrboora.plate.data.RestaurantFoods
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** On-phone restaurant search. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestaurantSearchTest {
    private val foods = RestaurantFoods(ApplicationProvider.getApplicationContext())

    /** 2.15.26 test (Boora, Dec 8): "popeyes burger" found nothing; Popeyes calls them chicken sandwiches. */
    @Test fun burgerFindsAChainsSandwiches() {
        val found = foods.search("popeyes burger")
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { it.brand == "Popeyes" })
        assertTrue(found.any { it.name.contains("Sandwich") })
    }

    /** A chain that does sell burgers still shows them before its sandwiches. */
    @Test fun realBurgersStillComeFirst() {
        val found = foods.search("mcdonalds burger")
        assertTrue(found.isNotEmpty())
        assertTrue(found.first().name.contains("burger", ignoreCase = true))
    }
}
