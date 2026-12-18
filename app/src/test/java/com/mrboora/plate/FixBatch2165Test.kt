package com.mrboora.plate

import com.mrboora.plate.data.CanadianFoods
import com.mrboora.plate.data.FoodEntry
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Meal
import com.mrboora.plate.data.MealIdeas
import com.mrboora.plate.data.Portions
import com.mrboora.plate.data.Sources
import com.mrboora.plate.data.Spelling
import com.mrboora.plate.data.WaterContainers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Boora's 2.16.5 phone test found (testing/findings-2.16.5.md). */
class FixBatch2165Test {
    private val cnf = java.io.File("src/main/assets/cnf_foods.csv").readLines().mapNotNull { CanadianFoods.parseLine(it) }

    @Test fun richSnacksAndMilkPowderAreNotDrinks() {
        // G: a rice puff snack called "Milk Classic", 400 kcal per 100 g.
        assertFalse(Portions.isDrink(FoodItem("Rice puff, Milk Classic", "Chef Kim", 400f, 7f, 80f, 6f, 30f)))
        // D: "Milk, dry whole" is a powder.
        assertFalse(Portions.isDrink(cnf.first { it.name == "Milk, dry whole" }))
        // Still drinks: milk, and a liqueur above 200 kcal.
        assertTrue(Portions.isDrink(cnf.first { it.name == "Milk, fluid, partly skimmed, 2% M.F." }))
        assertTrue(Portions.isDrink(FoodItem("Irish cream liqueur", "", 327f, 2.8f, 20f, 16f, 43f, servingLabel = "1 shot (43 ml)", drink = true)))
    }

    @Test fun beerAndMilkGetNoWaterBottleAndOne250ml() {
        val mine = listOf(WaterContainers.Container("Bottle", 500))
        val beer = Portions.drinkSizes(FoodItem("Beer, regular", "", 43f, 0.5f, 3.5f, 0f, drink = true), mine).map { it.name }
        assertFalse(beer.any { "bottle" in it && it.startsWith("My") })
        val milk = Portions.drinkSizes(cnf.first { it.name == "Milk, fluid, partly skimmed, 2% M.F." }, mine)
        assertEquals(1, milk.count { it.ml == 250f })
    }

    @Test fun dalComesBeforeDealForDaal() {
        val deal = FoodItem("2 Apple Turnovers Deal", "Tim Hortons", 300f, 3f, 40f, 14f, perItem = true)
        val dal = FoodItem("Dal Tadka", "Indian Dishes", 91f, 4.8f, 11.8f, 2.6f, 250f)
        val out = Spelling.exactFirst(listOf(deal, dal), Spelling.twins("daal", listOf(listOf("dal", "daal", "dhal"))))
        assertEquals(listOf(dal, deal), out)
    }

    @Test fun everydayMilkComesFirst() {
        val top = CanadianFoods.rank(cnf, "milk", 5).map { it.name }
        assertTrue(top.toString(), top.none { n -> listOf("sheep", "goat", "human", "dry", "chocolate", "strawberry", "buttermilk").any { it in n.lowercase() } })
        assertTrue(top.toString(), top.first().startsWith("Milk, fluid"))
    }

    @Test fun beersAreKnownWords() {
        val vocab = (listOf("Melon, cantaloupe") + listOf("Molson Canadian", "Molson")).flatMap(Spelling::words).toSet()
        assertNull(Spelling.suggest("molson", vocab))
    }

    private val day = 20_000L
    private fun e(d: Long, meal: Meal, f: FoodItem, amount: Float) =
        FoodEntry(day = d, meal = meal, name = f.name, brand = f.brand, grams = amount, kcal = f.kcalFor(amount),
            protein = f.proteinFor(amount), carbs = f.carbsFor(amount), fat = f.fatFor(amount),
            createdAt = d * 86_400_000L + 19 * 3_600_000L, unit = if (f.perItem) "item" else "g")

    @Test fun ideasSkipBatchesAndRestaurantOrders() {
        val dessert = FoodItem("Dessert", "Homemade", 250f, 4f, 35f, 10f, 150f)
        val timmies = FoodItem("Farmer's Wrap", "Tim Hortons", 500f, 20f, 40f, 25f, perItem = true, origin = Sources.MENU)
        val dal = FoodItem("Dal", "Homemade", 150f, 9f, 20f, 4f, 200f)
        val foods = listOf(dessert, timmies, dal).associateBy { it.name }
        val h = (1..4).flatMap { listOf(e(day - it, Meal.DINNER, dessert, 2000f)) } +
            (5..8).flatMap { listOf(e(day - it, Meal.DINNER, timmies, 1f)) } +
            (9..12).flatMap { listOf(e(day - it, Meal.DINNER, dal, 250f)) }
        val names = MealIdeas.usualPlates(h, Meal.DINNER, cookedOnly = true) { foods[it.name] }.map { it.first.first().food.name }
        assertEquals(listOf("Dal"), names)
        // Favourites keep the restaurant order, still not the 2 kg batch.
        val favs = MealIdeas.usualPlates(h, Meal.DINNER) { foods[it.name] }.map { it.first.first().food.name }
        assertEquals(setOf("Dal", "Farmer's Wrap"), favs.toSet())
    }

    @Test fun aDalLoggedByThePieceIsNotOneGram() {
        val counted = FoodItem("Moong Dal", "Indian Dishes", 187f, 12f, 28f, 2.5f, 200f, perItem = true)
        val weighed = FoodItem("Moong Dal", "Indian Dishes", 74.8f, 4.8f, 11.2f, 1f, 250f)
        val old = e(day - 1, Meal.DINNER, counted, 1f)
        val plate = MealIdeas.usualPlates(listOf(old), Meal.DINNER) { weighed }.single().first.single()
        assertEquals(250f, plate.amount, 0.1f)
        assertEquals(187f, plate.kcal, 1f)
    }

    @Test fun aSecondBowlDoesNotReplaceTheFirst() {
        val katori = WaterContainers.Container("Katori", 125, bowl = true)
        val bowl = WaterContainers.Container("Bowl", 250, bowl = true)
        assertEquals("Katori", WaterContainers.freeBowlName(emptyList()))
        assertEquals("Bowl", WaterContainers.freeBowlName(listOf(katori)))
        assertEquals("Bowl 2", WaterContainers.freeBowlName(listOf(katori, bowl)))
    }

    @Test fun aBananaIsNotDinner() {
        val banana = FoodItem("Banana", "", 89f, 1.1f, 23f, 0.3f, 120f, servingLabel = "1 medium")
        val dal = FoodItem("Dal (lentil curry)", "", 116f, 7f, 15f, 3f, 200f)
        assertFalse(MealIdeas.isDinner(listOf(MealIdeas.Part(banana, 300f))))
        assertTrue(MealIdeas.isDinner(listOf(MealIdeas.Part(dal, 200f))))
    }

    @Test fun outsideCanadaAndTheUsMenusSayWhoseTheyAre() {
        val mac = FoodItem("Big Mac", "McDonald's", 570f, 24f, 46f, 33f, perItem = true, origin = Sources.MENU, countries = setOf("CA"))
        assertEquals("CA version", com.mrboora.plate.data.Country.versionLabel(mac, "IN"))
        assertNull(com.mrboora.plate.data.Country.versionLabel(mac, "CA"))
        // A home dish has no country version.
        assertNull(com.mrboora.plate.data.Country.versionLabel(mac.copy(name = "Moong Dal", brand = "Indian Dishes"), "US"))
        assertTrue(Sources.otherCountryNote(listOf(mac), "IN")!!.startsWith("Plate has no menus for India yet. Showing the Canadian one"))
    }

    @Test fun amountsSayPlurals() {
        assertEquals("cups", MealIdeas.plural("cup", 2f))
        assertEquals("cup", MealIdeas.plural("cup", 1f))
        assertEquals("roti", MealIdeas.plural("roti", 2f))
        assertEquals("glasses", MealIdeas.plural("glass", 2f))
    }
}
