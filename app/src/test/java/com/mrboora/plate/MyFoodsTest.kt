package com.mrboora.plate

import com.mrboora.plate.data.MyFoods
import com.mrboora.plate.data.SavedFood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Your own food first: any word order, small typos, and a check before a request (Boora, Dec 8). */
class MyFoodsTest {
    private fun saved(name: String, brand: String = "", custom: Boolean = true, used: Long = 0) =
        SavedFood(name.lowercase(), name, brand, 100f, 3f, 15f, 4f, 250f, custom, used)

    private val sabji = saved("Aloo gajar sabji", used = 5)
    private val all = listOf(
        sabji,
        saved("Masala chai", used = 9),
        saved("Banana shake", used = 3),
        saved("Carrot cake", "Tim Hortons", custom = false, used = 7),
    )

    @Test fun anyWordOrderAndSmallTyposFindTheDish() {
        for (q in listOf("aloo gajar", "gajar aloo", "aloo gajr", "gajar", "Aloo Gajar Sabzi")) {
            assertEquals(q, sabji, MyFoods.search(q, all).firstOrNull())
        }
    }

    @Test fun unrelatedWordsDontMatch() {
        assertTrue(MyFoods.search("methi thepla", all).isEmpty())
        assertTrue(MyFoods.search("chicken burger", all).isEmpty())
    }

    @Test fun requestForSomethingYouMadeIsCaught() {
        assertEquals(sabji, MyFoods.alreadyHave("homemade", "gajar aloo sabji", all))
        assertEquals(sabji, MyFoods.alreadyHave("", "aloo gajar", all))
    }

    @Test fun aRestaurantItemNeedsTheSamePlace() {
        assertNull(MyFoods.alreadyHave("Starbucks", "carrot cake", all))
        assertEquals("Carrot cake", MyFoods.alreadyHave("Tim Hortons", "carrot cake", all)?.name)
        assertNull(MyFoods.alreadyHave("Popeyes", "chicken sandwich", all))
    }

    @Test fun dishesAreYourOwnMostLoggedFirst() {
        val counts = mapOf(MyFoods.countKey("Banana shake", "") to 12, MyFoods.countKey("Masala chai", "") to 4)
        assertEquals(listOf("Banana shake", "Masala chai", "Aloo gajar sabji"), MyFoods.dishes(all, counts).map { it.name })
    }
}
