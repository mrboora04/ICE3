package com.mrboora.plate

import com.mrboora.plate.data.FoodItem
import com.mrboora.plate.data.Micro
import com.mrboora.plate.data.NutritionCheck
import com.mrboora.plate.data.OnlineFoods
import com.mrboora.plate.data.OpenFoodFacts
import com.mrboora.plate.data.Portions
import com.mrboora.plate.data.UsdaFoods
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Online nutrition: the checks that keep typed-in-wrong listings out, servings, both sources, micronutrients. */
class NutritionDataTest {

    private fun hit(
        name: String, brand: String, kcal: Double?, p: Double?, c: Double?, f: Double?,
        per: String = "100g", srv: Double? = null, srvSize: String = "", qty: String = "", cats: List<String> = emptyList(),
    ): JSONObject {
        val n = JSONObject()
        kcal?.let { n.put("energy-kcal_100g", it) }
        p?.let { n.put("proteins_100g", it) }
        c?.let { n.put("carbohydrates_100g", it) }
        f?.let { n.put("fat_100g", it) }
        val o = JSONObject().put("product_name", name).put("brands", JSONArray(listOfNotNull(brand.ifBlank { null })))
            .put("nutriments", n).put("nutrition_data_per", per).put("serving_size", srvSize).put("quantity", qty)
            .put("categories_tags", JSONArray(cats))
        srv?.let { o.put("serving_quantity", it) }
        return o
    }

    /** Real "coca cola" listings from Open Food Facts' search (4 Dec 2026), as the service returned them. */
    private val cokeSearch = listOf(
        hit("Coca-Cola Zero - Coca Cola - Coca Cola - Coca Cola", "", 0.4, null, null, null, srv = 500.0, srvSize = "500.0g"),
        hit("Coca Cola", "xx:Coke Zero", 43.0, 0.0, 10.8, 20.0, srv = 250.0, srvSize = "1 portion (250 ml)", qty = "330ml"),
        hit("Coca-Cola", "xx:The Coca-Cola Company", 44.0, 0.0, 10.9, 0.0, "100ml", 200.0, "200 ml", "250 ml"),
        hit("Coca-Cola Original Taste", "xx:Coca-Cola", 42.0, 0.0, 10.6, 0.0, srv = 250.0, srvSize = "250 ml", qty = "1 L"),
        hit("Cola - Coca-cola", "xx:granini", 43.0, 0.0, 10.0, 0.0, "100ml", 330.0, "330 ml"),
        hit("Coca-Cola", "xx:coca-cola", 42.0, null, 10.6, null, srv = 250.0, srvSize = "250.0g"),
        hit("Coca Cola", "xx:coca", 140.0, null, 3.0, null, srv = 1.0, srvSize = "1.0g"),
        hit("Coca-Cola", "xx:Coca-Cola", 42.3, 0.0, 10.66, 0.0, "100ml", 591.0, "591 ml", "20 fl oz"),
        hit("Coca Cola", "xx:coca-cola", 200.0, null, 53.0, null, srv = 500.0, srvSize = "500.0g"),
        hit("Coca Cola", "xx:Coca-Cola", 38.9, 0.0, 10.83, 0.0, "100ml", 360.0, "12 fl oz (360 ml)", "2 liter"),
        hit("COCA-COLA", "xx:Coca Cola", 3.0, 7.0, 23.0, 1.0, "100ml", 4.0, "4g", "1 l"),
        hit("Coca-Cola", "xx:coca-cola-sans-sucres", 0.3, null, null, null, srv = 150.0, srvSize = "150.0g"),
    )

    @Test fun badColaListingsAreLeftOut() {
        val parsed = cokeSearch.mapNotNull { OpenFoodFacts.parse(it) }
        val shown = NutritionCheck.clean(parsed)
        val kcal = shown.map { it.kcal100 }
        // 43 kcal with 20 g fat, 3 kcal with 23 g carbs: calories and macros don't match.
        assertTrue(shown.none { it.brand == "Coke Zero" })
        assertTrue(3f !in kcal)
        // 140 and 200 kcal: four times every other listing of the same cola.
        assertTrue(kcal.none { it > 60f })
        // Regular colas all within a normal range; zero colas kept as their own product.
        assertTrue(shown.filterNot(NutritionCheck::isDiet).all { it.kcal100 in 35f..50f })
        assertTrue(shown.any { NutritionCheck.isDiet(it) && it.kcal100 < 1f })
        // One row per product: the four 42-ish "Coca-Cola / Coca-Cola" listings are one row.
        assertEquals(1, shown.count { it.name == "Coca-Cola" && it.brand == "Coca-Cola" })
        // Unique row keys (the list crashes on a repeat).
        assertEquals(shown.size, shown.map { it.key + "|" + it.kcal100 }.toSet().size)
    }

    @Test fun caloriesAreCheckedAgainstMacros() {
        assertEquals(NutritionCheck.Fit.OK, NutritionCheck.fit(42f, 0f, 10.6f, 0f))
        assertEquals(NutritionCheck.Fit.OK, NutritionCheck.fit(228f, 11.6f, 18f, 12f)) // Big Mac
        assertEquals(NutritionCheck.Fit.WRONG, NutritionCheck.fit(3f, 7f, 23f, 1f))
        assertEquals(NutritionCheck.Fit.WRONG, NutritionCheck.fit(43f, 0f, 10.8f, 20f))
        // Beer: the alcohol's 7 kcal per gram makes it add up.
        assertEquals(NutritionCheck.Fit.OFF, NutritionCheck.fit(42f, 0.3f, 3.1f, 0f))
        assertEquals(NutritionCheck.Fit.OK, NutritionCheck.fit(42f, 0.3f, 3.1f, 0f, alcohol = 3.9f))
        // Impossible: more macros than weight.
        assertTrue(NutritionCheck.impossible(FoodItem("X", kcal100 = 500f, protein100 = 60f, carbs100 = 60f, fat100 = 10f)))
    }

    @Test fun aCanIsOneCanNotA250mlGlass() {
        // Test run: a 355 ml can whose label gives nutrition per 250 ml showed as "250 ml".
        val can = OpenFoodFacts.parse(
            hit("Coca-Cola Classic", "Coca-Cola", 42.0, 0.0, 10.6, 0.0, "100ml", 250.0, "250 ml", "355 ml", listOf("en:beverages", "en:sodas")),
        )!!
        assertEquals(355f, can.servingG, 0.01f)
        assertEquals("1 can (355 ml)", can.servingLabel)
        assertEquals("1 can · 355 ml" to 355f, Portions.usual(can))
        // 20 fl oz bottle: a pack in fl oz is read too.
        val bottle = OpenFoodFacts.parse(hit("Coca-Cola", "Coca-Cola", 42.3, 0.0, 10.66, 0.0, "100ml", null, "", "20 fl oz"))!!
        assertEquals(591f, bottle.servingG, 1f)
        // A big bottle keeps a glass.
        val big = OpenFoodFacts.parse(hit("Coca-Cola", "Coca-Cola", 42.0, 0.0, 10.6, 0.0, "100ml", null, "", "1.5 L"))!!
        assertEquals(250f, big.servingG, 0.01f)
        // Oil in a 1 L bottle isn't a drink.
        assertFalse(OpenFoodFacts.parse(hit("Sunflower oil", "X", 900.0, 0.0, 0.0, 100.0, qty = "1 l"))!!.drink)
    }

    @Test fun drinksPourFromTheirPackAndYourOwnCups() {
        val can = OpenFoodFacts.parse(
            hit("Coca-Cola Classic", "Coca-Cola", 42.0, 0.0, 10.6, 0.0, "100ml", 250.0, "250 ml", "355 ml", listOf("en:beverages", "en:sodas")),
        )!!
        val mine = listOf(com.mrboora.plate.data.WaterContainers.Container("Mug", 340), com.mrboora.plate.data.WaterContainers.Container("Glass", 250))
        val pours = Portions.kitchen(can, mine)
        val names = pours.map { it.name to it.grams }
        // The can itself, whole, ¾ and ½; then your mug and glass; then the usual sizes not already there.
        assertEquals(listOf("1 can" to 355f, "¾ can" to 266f, "½ can" to 178f, "My mug" to 340f, "My glass" to 250f), names.take(5))
        assertTrue(names.none { it.first == "1 glass" })
        assertTrue(pours.all { it.unit == "ml" && it.exact })
        // A drink with no pack still gets your cups.
        val milk = FoodItem("Milk, 2%", kcal100 = 50f, protein100 = 3.4f, carbs100 = 4.9f, fat100 = 2f, drink = true)
        assertEquals("My mug", Portions.kitchen(milk, mine).first().name)
        // Foods are untouched.
        assertEquals("1 tsp", Portions.kitchen(FoodItem("Rice", kcal100 = 130f, protein100 = 2.7f, carbs100 = 28f, fat100 = 0.3f), mine).first().name)
    }

    @Test fun missingMacrosShowAsUnknownNotZero() {
        val item = OpenFoodFacts.parse(hit("Coca-Cola", "coca-cola", 42.0, null, 10.6, null))!!
        assertEquals("pf", item.unknown)
    }

    @Test fun usdaListingsParse() {
        val coke = JSONObject(
            """{"description":"COCA-COLA, COLA","dataType":"Branded","brandName":"COCA-COLA","brandOwner":"Coca-Cola USA Operations",
            "servingSize":355,"servingSizeUnit":"MLT","householdServingFullText":"1 CAN","foodCategory":"Soda",
            "foodNutrients":[{"nutrientNumber":"208","value":39,"unitName":"KCAL"},{"nutrientNumber":"205","value":10.6,"unitName":"G"},
            {"nutrientNumber":"203","value":0,"unitName":"G"},{"nutrientNumber":"204","value":0,"unitName":"G"},
            {"nutrientNumber":"307","value":13,"unitName":"MG"}]}""",
        )
        val item = UsdaFoods.parse(coke)!!
        assertEquals("Coca-Cola, Cola", item.name)
        assertEquals("Coca-Cola", item.brand)
        assertTrue(item.drink)
        assertEquals(355f, item.servingG, 0.01f)
        assertEquals("1 can (355 ml)", item.servingLabel)
        assertEquals(13f, item.micros.getValue(Micro.SODIUM.key), 0.01f)
        assertEquals("USDA", item.origin)
        // Whole food with lab-measured vitamins; energy given as Atwater (957) instead of 208.
        val banana = JSONObject(
            """{"description":"Bananas, ripe and slightly ripe, raw","dataType":"Foundation","foodCategory":"Fruits and Fruit Juices",
            "foodNutrients":[{"nutrientNumber":"957","value":97,"unitName":"KCAL"},{"nutrientNumber":"205","value":23,"unitName":"G"},
            {"nutrientNumber":"203","value":0.74,"unitName":"G"},{"nutrientNumber":"204","value":0.29,"unitName":"G"},
            {"nutrientNumber":"306","value":326,"unitName":"MG"},{"nutrientNumber":"401","value":12.3,"unitName":"MG"},
            {"nutrientNumber":"320","value":1,"unitName":"UG"}]}""",
        )
        val b = UsdaFoods.parse(banana)!!
        assertEquals(97f, b.kcal100, 0.01f)
        assertEquals(326f, b.micros.getValue(Micro.POTASSIUM.key), 0.01f)
        assertEquals(12.3f, b.micros.getValue(Micro.VIT_C.key), 0.01f)
        assertTrue(b.quality >= 80)
    }

    @Test fun micronutrientsFromOpenFoodFactsAndTotals() {
        // Open Food Facts gives every nutrient in grams per 100 g; salt instead of sodium is common.
        val n = JSONObject("""{"vitamin-c_100g":0.0532,"calcium_100g":0.12,"salt_100g":1.0,"vitamin-d_100g":0.000001}""")
        val m = Micro.fromOpenFoodFacts(n)
        assertEquals(53.2f, m.getValue("vitC"), 0.01f)
        assertEquals(120f, m.getValue("calcium"), 0.01f)
        assertEquals(400f, m.getValue("sodium"), 0.5f)
        assertEquals(1f, m.getValue("vitD"), 0.001f)
        val orange = FoodItem("Orange", kcal100 = 47f, protein100 = 0.9f, carbs100 = 12f, fat100 = 0.1f, micros = mapOf("vitC" to 53.2f))
        val totals = Micro.total(listOf(orange to 150f))
        assertEquals(79.8f, totals.getValue("vitC"), 0.01f)
        assertEquals(89, Micro.percentDv("vitC", totals.getValue("vitC")))
    }

    @Test fun micronutrientsAreSavedWithTheLog() {
        // Saved as text; unknown keys and bad numbers dropped; read back the same.
        val m = mapOf("vitC" to 53.2f, "calcium" to 120f, "bogus" to 1f, "iron" to Float.NaN)
        val text = Micro.encode(m)
        assertEquals("calcium=120;vitC=53.2", text)
        assertEquals(mapOf("calcium" to 120f, "vitC" to 53.2f), Micro.decode(text))
        assertTrue(Micro.decode("").isEmpty())
        // An entry stores what the amount eaten gives: 150 g of orange.
        val orange = FoodItem("Orange", kcal100 = 47f, protein100 = 0.9f, carbs100 = 12f, fat100 = 0.1f, micros = mapOf("vitC" to 53.2f))
        assertEquals(79.8f, Micro.forAmount(orange, 150f).getValue("vitC"), 0.01f)
        // Per-item foods: two items give twice the item's values.
        val bar = FoodItem("Bar", kcal100 = 200f, protein100 = 10f, carbs100 = 20f, fat100 = 8f, perItem = true, micros = mapOf("fibre" to 3f))
        assertEquals(6f, Micro.forAmount(bar, 2f).getValue("fibre"), 0.01f)
        // Changing an entry's amount scales its vitamins with its calories.
        val e = com.mrboora.plate.data.FoodEntry(
            day = 1, meal = com.mrboora.plate.data.Meal.SNACK, name = "Orange", brand = "", grams = 150f,
            kcal = 70.5f, protein = 1.35f, carbs = 18f, fat = 0.15f, micros = Micro.encode(Micro.forAmount(orange, 150f)),
        )
        assertEquals(159.6f, e.withAmount(300f).microsMap.getValue("vitC"), 0.1f)
        assertEquals("", e.copy(micros = "").withAmount(300f).micros)
        // A day's totals add the entries up.
        assertEquals(85.8f, Micro.sum(listOf(e.microsMap, mapOf("vitC" to 6f))).getValue("vitC"), 0.1f)
        // The built-in list reads an optional vitamins column.
        val cnf = com.mrboora.plate.data.CanadianFoods.parseLine("\"Orange, raw\",47,0.9,11.8,0.1,140,1 fruit,9,vitC=53.2;fibre=2.4")!!
        assertEquals(53.2f, cnf.micros.getValue("vitC"), 0.01f)
        assertTrue(com.mrboora.plate.data.CanadianFoods.parseLine("Cheese souffle,204,9.5,5.9,15.7,100.4,250 ml,22")!!.micros.isEmpty())
    }

    @Test fun bothSourcesAlternate() {
        assertEquals(listOf(1, 10, 2, 20, 3), OnlineFoods.interleave(listOf(1, 2, 3), listOf(10, 20)))
    }

    @Test fun scannedProductStillShowsWithAWarning() {
        val wrong = OpenFoodFacts.parse(hit("COCA-COLA", "Coca Cola", 3.0, 7.0, 23.0, 1.0, "100ml"))
        assertNotNull(wrong)
        assertEquals(NutritionCheck.REJECTED, wrong!!.quality)
    }

    private fun usda(name: String, kcal: Double, carbs: Double, ml: Int, household: String, brand: String = "Coca-Cola", cat: String = "Soda", unit: String = "MLT") = JSONObject(
        """{"description":"$name","dataType":"Branded","brandName":"$brand","servingSize":$ml,"servingSizeUnit":"$unit",
        "householdServingFullText":"$household","foodCategory":"$cat",
        "foodNutrients":[{"nutrientNumber":"208","value":$kcal,"unitName":"KCAL"},{"nutrientNumber":"205","value":$carbs,"unitName":"G"},
        {"nutrientNumber":"203","value":0,"unitName":"G"},{"nutrientNumber":"204","value":0,"unitName":"G"}]}""",
    )

    /** 2.15.25 test, step 16: what "Coca-Cola" showed online, and what it should show. */
    @Test fun cocaColaSearchPutsCokeFirstOnce() {
        val usdaRows = listOf(
            usda("Minute Maid Lemonade", 46.0, 11.5, 591, "1 bottle"),
            usda("Powerade, Mountain Berry Blast", 21.0, 5.6, 591, "20 fl oz"),
            usda("Dasani Water", 0.0, 0.0, 591, "1 bottle", cat = "Water"),
            usda("Coca-Cola Bottle, 12 fl oz", 39.0, 10.6, 355, "12 fl oz (360 ml)"),
            usda("Coca-Cola Bottle, 20 fl oz", 39.0, 10.6, 591, "1 bottle"),
            usda("Coca-Cola Bottle, 24 fl oz", 78.0, 21.0, 360, "24 fl oz"),
            usda("Coca-Cola Can", 0.0, 0.0, 355, "1 can"),
            usda("Coca-Cola", 18.0, 4.5, 355, "1 can"),
            usda("Tic Tac Coca-Cola", 390.0, 97.0, 49, "1 pack", brand = "Tic Tac", cat = "Candy", unit = "G"),
        ).mapNotNull { UsdaFoods.parse(it) }
        val offRows = cokeSearch.mapNotNull { OpenFoodFacts.parse(it) }
        val shown = OpenFoodFacts.rank(NutritionCheck.clean(OnlineFoods.interleave(offRows, usdaRows)), "Coca-Cola")
        val names = shown.map { it.name }
        // Coke comes before the company's other drinks.
        val lastCoke = names.indexOfLast { it.lowercase().replace("-", " ").startsWith("coca cola") }
        listOf("Minute Maid Lemonade", "Powerade, Mountain Berry Blast", "Dasani Water").forEach {
            assertTrue("$it should rank after every Coca-Cola", names.indexOf(it) > lastCoke)
        }
        // One regular Coca-Cola row from the bottle sizes, not one per size.
        assertTrue(names.count { it.startsWith("Coca-Cola Bottle") } <= 1)
        // A regular cola at 0, 18 or 78 kcal per 100 ml is a wrong listing.
        assertTrue(shown.filterNot(NutritionCheck::isDiet).filter { it.name.startsWith("Coca") }.all { it.kcal100 in 30f..50f })
        // Mints with cola flavour are food, not a glass of cola.
        assertFalse(usdaRows.first { it.name.startsWith("Tic Tac") }.drink)
    }

    @Test fun servingLabelsAreTidy() {
        assertEquals("", OpenFoodFacts.servingText("150.0g"))
        assertEquals("", OpenFoodFacts.servingText("8.55 oza"))
        assertEquals("1 can (355 ml)", OpenFoodFacts.servingText("1 can (355 ml)"))
        assertEquals("2 tbsp", OpenFoodFacts.servingText("2 tbsp"))
        assertEquals("12 fl oz (355 ml)", OpenFoodFacts.servingText("12 fl oz (360 ml)", 355.0, "ml"))
        val item = UsdaFoods.parse(usda("Coca-Cola Bottle, 12 fl oz", 39.0, 10.6, 355, "12 fl oz (360 ml)"))!!
        assertEquals("12 fl oz (355 ml)", item.servingLabel)
        assertEquals("The Coca-Cola Company", UsdaFoods.brand("The Coca-Cola Company-0049000000016"))
        assertEquals("cocacola", NutritionCheck.baseName("Coca-Cola Bottle, 20 fl oz"))
        assertEquals("cocacola", NutritionCheck.baseName("COCA COLA 50CL"))
        assertEquals("cocacola", NutritionCheck.baseName("Coca-Cola 1 Litro"))
    }

    /** 2.15.26 test (Boora, Dec 8): what was still odd in the "coca cola" online results. */
    @Test fun cokeLeftoversFrom2_15_26() {
        // The same bottle listed under "Coca-Cola" and "The Coca-Cola Company" is one row.
        val bottles = listOf(
            usda("Coca-Cola Bottle, 1.25 Liters", 39.0, 10.6, 355, "12 fl oz (360 ml)"),
            usda("Coca-Cola Bottle, 1.75 Liters", 39.0, 10.6, 360, "12 fl oz (360 ml)", brand = "The Coca-Cola Company"),
        ).mapNotNull { UsdaFoods.parse(it) }
        assertEquals(1, NutritionCheck.dedupe(bottles).size)
        assertEquals(NutritionCheck.brandKey("Coca-Cola"), NutritionCheck.brandKey("The Coca-Cola Company"))
        // Cola-flavoured mints are candy, not a glass of cola.
        val mints = OpenFoodFacts.parse(hit("Coca-Cola Flavored Mints, Coca-Cola", "Tic Tac", 0.0, 0.0, 0.0, 0.0, qty = "29 ml"))!!
        assertFalse(mints.drink)
        assertFalse(mints.servingLabel.contains("glass"))
        // And the add screen must not call them a drink by their name (2.15.28 phone test).
        assertFalse(Portions.isDrink(mints))
        assertFalse(Portions.usual(mints).first.contains("glass"))
        // A size and a code after the name are dropped; real parts stay.
        assertEquals("Coca-Cola Cachere", OpenFoodFacts.cleanName("Coca-Cola Cachere- 1.5L- Klp -22", "Coca-Cola"))
        assertEquals("Coca-Cola - Oreo Zero Sugar", OpenFoodFacts.cleanName("Coca-Cola - Oreo Zero Sugar", "Coca Cola"))
        assertEquals("Chips - Sea salt", OpenFoodFacts.cleanName("Chips - Sea salt", "Lay's"))
    }
}
