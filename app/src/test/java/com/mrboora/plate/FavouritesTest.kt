package com.mrboora.plate

import com.mrboora.plate.data.Favourites
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Meal
import com.mrboora.plate.data.MealIdeas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "+ More" and Edit under Your favourites (board FavMore, Dec 16): edits sit on top of the log. */
class FavouritesTest {
    private val dal = FoodItem("Dal", "Homemade", 150f, 9f, 20f, 4f, 200f)
    private val roti = FoodItem("Roti", "Homemade", 120f, 3.5f, 20f, 3f, 40f, servingLabel = "1 roti", perItem = true)
    private val rajma = FoodItem("Rajma", "Homemade", 140f, 8f, 20f, 3f, 180f)
    private val rice = FoodItem("Rice, white, cooked", "", 130f, 2.7f, 28f, 0.3f, 160f)
    private val egg = FoodItem("Egg", "", 70f, 6f, 0.5f, 5f, 50f, perItem = true)

    private fun idea(vararg parts: MealIdeas.Part) =
        MealIdeas.Idea(MealIdeas.nameOf(parts.toList()), MealIdeas.Kind.USUAL, parts.toList(), parts.toList(), false, "your usual")

    private val dalRoti = idea(MealIdeas.Part(dal, 200f), MealIdeas.Part(roti, 2f))
    private val rajmaRice = idea(MealIdeas.Part(rajma, 180f), MealIdeas.Part(rice, 160f))
    private val eggs = idea(MealIdeas.Part(egg, 2f))
    private val all = listOf(dalRoti, rajmaRice, eggs)

    @Test fun noEditsKeepsTheLogOrder() {
        val l = Favourites.apply(Meal.DINNER, all, emptyMap())
        assertEquals(all.map { it.name }, l.shown.map { it.name })
        assertTrue(l.hidden.isEmpty())
    }

    @Test fun pinnedGoFirstAndHiddenLeaveTheList() {
        val edits = mapOf(
            Favourites.keyOf(Meal.DINNER, eggs) to Favourites.Edit(pinned = true),
            Favourites.keyOf(Meal.DINNER, dalRoti) to Favourites.Edit(hidden = true),
        )
        val l = Favourites.apply(Meal.DINNER, all, edits)
        assertEquals(listOf(eggs.name, rajmaRice.name), l.shown.map { it.name })
        assertEquals(listOf(dalRoti.name), l.hidden.map { it.name })
        assertEquals(setOf(Favourites.keyOf(Meal.DINNER, eggs)), l.pinned)
    }

    @Test fun nameAndSizeChangeOnlyTheFavourite() {
        val edit = Favourites.editFor(dalRoti, "Dal roti, my way", listOf(200f, 3f), pinned = false)
        assertEquals(mapOf(Favourites.partKey(roti) to 3f), edit.amounts) // dal unchanged, so not stored
        val l = Favourites.apply(Meal.DINNER, all, mapOf(Favourites.keyOf(Meal.DINNER, dalRoti) to edit))
        val shown = l.shown.first()
        assertEquals("Dal roti, my way", shown.name)
        assertEquals(listOf(200f, 3f), shown.usual.map { it.amount })
        assertEquals(listOf(200f, 2f), l.original.getValue(Favourites.keyOf(Meal.DINNER, dalRoti)).usual.map { it.amount })
    }

    @Test fun editsAreKeptPerMeal() {
        val edits = mapOf(Favourites.keyOf(Meal.DINNER, eggs) to Favourites.Edit(hidden = true))
        assertEquals(3, Favourites.apply(Meal.BREAKFAST, all, edits).shown.size)
    }

    @Test fun savedTextRoundTrips() {
        val edits = mapOf(
            "DINNER:dal|homemade" to Favourites.Edit("Mom's\tdal", mapOf("roti|homemade" to 2.5f), pinned = true),
            "LUNCH:egg|" to Favourites.Edit(hidden = true),
            "SNACK:x|" to Favourites.Edit(), // nothing changed: not stored
        )
        val back = Favourites.decode(Favourites.encode(edits))
        assertEquals(2, back.size)
        assertEquals("Mom's dal", back.getValue("DINNER:dal|homemade").name)
        assertEquals(2.5f, back.getValue("DINNER:dal|homemade").amounts.getValue("roti|homemade"))
        assertTrue(back.getValue("LUNCH:egg|").hidden)
    }
}
