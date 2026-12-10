package com.mrboora.plate

import com.mrboora.plate.data.CanadianFoods
import com.mrboora.plate.data.FoodCatalog
import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Portions
import com.mrboora.plate.data.Sources
import com.mrboora.plate.data.WaterContainers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drink amount screen (approved Dec 10) and the serving chip ("11 cup" in 2.16.0). */
class DrinkAmountTest {
    private val cnf = java.io.File("src/main/assets/cnf_foods.csv").readLines().mapNotNull { CanadianFoods.parseLine(it) }
    private fun food(name: String) = cnf.first { it.name == name }
    private val mine = listOf(WaterContainers.Container("Glass", 250), WaterContainers.Container("Bottle", 500), WaterContainers.Container("Mug", 350))

    @Test fun milkGetsCupsAndAMugButNoWaterBottle() {
        val milk = cnf.first { it.name.startsWith("Milk, ") && "2%" in it.name }
        assertTrue(Portions.isDrink(milk))
        val names = Portions.drinkSizes(milk, mine).map { it.name }
        assertEquals(listOf("½ cup", "1 cup", "My glass", "My mug"), names)
        assertEquals("milk", Portions.drinkName(milk))
    }

    @Test fun waterAndPopCanUseTheBottle() {
        val sizes = Portions.drinkSizes(FoodItem(name = "Sparkling water", kcal100 = 0f, protein100 = 0f, carbs100 = 0f, fat100 = 0f), mine)
        assertTrue(sizes.any { it.name == "My bottle" && it.mine })
        // Only one glass: the person's own glass takes the place of Plate's.
        assertEquals(listOf("My glass"), sizes.filter { it.name.endsWith("glass") }.map { it.name })
    }

    @Test fun aCanOnlyForDrinksThatComeInOne() {
        val coke = FoodItem(name = "Coca-Cola", kcal100 = 42f, protein100 = 0f, carbs100 = 10.6f, fat100 = 0f, servingG = 355f, servingLabel = "1 can (355 ml)")
        assertEquals("1 can", Portions.drinkSizes(coke).first().name)
        val milk = cnf.first { it.name.startsWith("Milk, ") && "2%" in it.name }
        assertFalse(Portions.drinkSizes(milk).any { "can" in it.name })
        val beer = Portions.drinkSizes(FoodItem(name = "Beer 6%", kcal100 = 50f, protein100 = 0.5f, carbs100 = 4f, fat100 = 0f)).map { it.name to it.ml }
        assertTrue(("1 tall can" to 473f) in beer)
    }

    @Test fun amountsAndButtonWords() {
        assertEquals("1 cup", Portions.drinkAmount("1 cup", 1))
        assertEquals("2 cups", Portions.drinkAmount("1 cup", 2))
        assertEquals("3 × ½ cup", Portions.drinkAmount("½ cup", 3))
        assertEquals("2 tall cans", Portions.drinkAmount("1 tall can", 2))
    }

    @Test fun oneLineSaysWhereTheNumbersComeFrom() {
        val f = FoodItem(name = "Milk, 2%", kcal100 = 50f, protein100 = 3.3f, carbs100 = 4.8f, fat100 = 2f, origin = Sources.PLATE)
        assertEquals("Plate's estimate", Sources.numbersLine(f))
        assertEquals("Health Canada values for 2% milk", Sources.numbersLine(f.copy(origin = Sources.HEALTH_CANADA)))
        assertEquals("From the restaurant's menu", Sources.numbersLine(f.copy(origin = Sources.MENU, brand = "Tim Hortons")))
        assertEquals("From the label (Open Food Facts)", Sources.numbersLine(f.copy(origin = "Open Food Facts")))
    }

    // Every built-in food's serving chip reads right (board "Better words for amounts").
    @Test fun servingChipsSayItOutLoud() {
        val all = (cnf + FoodCatalog.foods).filter { !it.perItem }
        val bad = all.map { it to Portions.servingChip(it) }.filter { (f, t) ->
            Regex("""^\d+\s+\d""").containsMatchIn(t) || "1/2" in t || "1/4" in t || "(" in t ||
                (!Portions.isDrink(f) && t.substringBefore(" · ").contains(Regex("""\d\s*ml\b""")))
        }
        assertTrue(bad.take(10).joinToString { "${it.first.name}: ${it.second}" }, bad.isEmpty())
        fun chip(name: String, label: String, g: Float) = Portions.servingChip(FoodItem(name = name, kcal100 = 100f, protein100 = 1f, carbs100 = 1f, fat100 = 1f, servingG = g, servingLabel = label))
        assertEquals("1 cup, crumbled · 143 g", chip("Cheese, blue", "250 ml crumbled", 143f))
        assertEquals("about ½ cup, shredded · 48 g", chip("Cheese, caraway", "100 ml shredded", 48f))
        assertEquals("½ chicken · 398 g", chip("Chicken, stewing, meat and skin, raw", "1/2 bird", 398f))
        assertEquals("1 medium banana · 118 g", chip("Banana, raw", "1 medium (18cm to 20cm long)", 118f))
        assertEquals("10 strips · 65 g", chip("Potato, french fried, frozen", "10 strips", 65f))
        assertEquals("1 order · 604 g", chip("Chinese dish, chow mein, chicken", "1 order", 604f))
        assertEquals("1 serving · 75 g", chip("Beef, ground", "1 food guide serving = 75g", 75f))
        assertEquals("20 g", chip("Grains, barley, malt extract, dried", "1 serving", 20f))
    }

    // 2.16.0 data sweep (nutrition thread).
    private fun plate(name: String) = FoodCatalog.foods.first { it.name == name }

    @Test fun everydayDrinksSayTheirMl() {
        for (n in listOf("Milk, 2%", "Coffee, black", "Orange juice", "Cola", "Beer")) {
            val f = plate(n)
            assertTrue(n, Portions.isDrink(f))
            assertTrue(n, Regex("""\(\d+ ml\)""").containsMatchIn(f.servingLabel))
            assertEquals(n, Regex("""\((\d+) ml\)""").find(f.servingLabel)!!.groupValues[1].toFloat(), Portions.servingAmount(f))
        }
        assertEquals("Health Canada", Sources.measuredBy(plate("Milk, 2%")))
        assertEquals("Health Canada values for 2% milk", Sources.numbersLine(plate("Milk, 2%")))
    }

    @Test fun powdersAndTunaAreFood() {
        for (n in listOf("Tuna, canned in water", "Protein shake (whey + water)")) assertFalse(n, Portions.isDrink(plate(n)))
        for (n in listOf("Drink, fruit punch flavour, powder", "Beverage, whey protein isolate, powder", "Sports drink, orange flavour, powder"))
            cnf.firstOrNull { it.name == n }?.let { assertFalse(n, Portions.isDrink(it)) }
        cnf.filter { it.name.startsWith("Cake mix, coffee") }.forEach { assertFalse(it.name, Portions.isDrink(it)) }
        // "Dry" wine is still wine.
        cnf.filter { it.name.lowercase().startsWith("alcohol, wine") || it.name.lowercase().startsWith("wine") }.take(3).forEach { assertTrue(it.name, Portions.isDrink(it)) }
    }

    @Test fun milkshakesChaiAndLiquidWhitenerArePoured() {
        cnf.filter { it.name.startsWith("Milkshake") && !it.name.contains("dry mix") }.also { assertTrue(it.isNotEmpty()) }
            .forEach { assertTrue(it.name, Portions.isDrink(it)) }
        assertTrue(Portions.isDrink(plate("Chai with milk & sugar")))
        cnf.firstOrNull { it.name == "Coffee whitener (non dairy), liquid" }?.let { assertTrue(it.name, Portions.isDrink(it)) }
    }

    @Test fun genericServingsOpenInGrams() {
        cnf.filter { it.servingLabel.trim().lowercase().startsWith("1 serving") }
            .filter { !Portions.spoonFood(it) }
            .forEach { assertEquals(it.name, null, Portions.picks(it)) }
    }
}
