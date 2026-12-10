package com.mrboora.plate.data

/**
 * A small offline list of everyday foods so the app is useful without a connection.
 * Values are approximate, per 100 g, rounded from typical published nutrition data.
 */
object FoodCatalog {
    private fun f(name: String, kcal: Int, p: Float, c: Float, fat: Float, serving: Float, label: String) =
        FoodItem(name, "", kcal.toFloat(), p, c, fat, serving, label, origin = Sources.PLATE)

    /**
     * An everyday food with a Health Canada twin (nutrition thread's list, Dec 10): the Canadian
     * Nutrient File's numbers per 100 g, with Plate's everyday serving where CNF's is odd (a spear
     * of broccoli, a whole 14" pizza). Named in the comment beside each.
     */
    private fun hc(name: String, kcal: Float, p: Float, c: Float, fat: Float, serving: Float, label: String) =
        FoodItem(name, "", kcal, p, c, fat, serving, label, origin = Sources.HEALTH_CANADA, countries = setOf(Country.CA))

    val foods: List<FoodItem> = listOf(
        hc("Apple", 52f, 0.3f, 13.8f, 0.2f, 180f, "1 medium"), // Apple, raw, with skin
        hc("Banana", 89f, 1.1f, 22.8f, 0.3f, 120f, "1 medium"), // Banana, raw
        hc("Orange", 47f, 0.9f, 11.8f, 0.1f, 130f, "1 medium"), // Orange, all commercial varieties, raw
        hc("Grapes", 69f, 0.7f, 18.1f, 0.2f, 100f, "1 cup"), // Grape, red or green (European type, such as Thompson seedless), adherent skin, raw
        hc("Strawberries", 33f, 0.7f, 7.7f, 0.3f, 150f, "1 cup"), // Strawberry, raw
        hc("Mango", 60f, 0.8f, 15f, 0.4f, 165f, "1 cup sliced"), // Mango, raw
        hc("Avocado", 160f, 2f, 8.5f, 14.7f, 150f, "1 fruit"), // Avocado, raw, all commercial varieties
        hc("Egg, boiled", 141f, 11.8f, 1.9f, 10f, 50f, "1 large"), // Egg, chicken, whole, cooked, boiled in shell, hard-cooked
        hc("Egg, fried", 193f, 12.9f, 1.1f, 14.8f, 46f, "1 large"), // Egg, chicken, whole, cooked, fried
        hc("Chicken breast, cooked", 165f, 31f, 0f, 3.6f, 120f, "1 piece"), // Chicken, broiler, breast, meat, roasted
        f("Chicken curry", 150, 13f, 5f, 9f, 250f, "1 bowl"),
        hc("Salmon, cooked", 206f, 22.1f, 0f, 12.3f, 125f, "1 fillet"), // Fish, salmon, atlantic, farmed, baked or broiled
        hc("Tuna, canned in water", 116f, 25.5f, 0f, 0.8f, 85f, "1 can drained"), // Fish, tuna, light, canned in water, drained, unsalted
        hc("Beef, lean ground, cooked", 250f, 25.9f, 0f, 15.4f, 100f, "1 portion"), // Beef, ground, lean, broiled
        hc("Tofu, firm", 78f, 9f, 2.9f, 4.2f, 100f, "1/4 block"), // Tofu, regular, firm or extra firm (prepared with magnesium chloride and calcium sulphate or calcium chloride)
        f("Paneer", 296, 18f, 6f, 22f, 50f, "5 cubes"),
        f("Dal (lentil curry)", 116, 7f, 15f, 3f, 200f, "1 bowl"),
        f("Chana masala", 140, 6f, 18f, 5f, 200f, "1 bowl"),
        f("Rajma (kidney bean curry)", 125, 6f, 16f, 4f, 200f, "1 bowl"),
        hc("Roti / chapati", 303f, 9.9f, 48f, 7.9f, 40f, "1 roti"), // Indian, bread, chapati or roti, whole wheat
        hc("Naan", 289f, 8.9f, 50f, 5.9f, 90f, "1 piece"), // Indian, bread, naan
        hc("Basmati rice, cooked", 130f, 2.7f, 28.2f, 0.3f, 160f, "1 cup"), // Grains, rice, white, long-grain, regular, cooked
        hc("Brown rice, cooked", 123f, 2.7f, 25.6f, 1f, 160f, "1 cup"), // Grains, rice, brown, long-grain, cooked
        f("Jeera rice", 160, 3f, 27f, 4.5f, 160f, "1 cup"),
        f("Biryani, chicken", 180, 9f, 22f, 6f, 300f, "1 plate"),
        f("Idli", 132, 4f, 28f, 0.4f, 40f, "1 piece"),
        f("Dosa, plain", 168, 3.9f, 29f, 3.7f, 80f, "1 dosa"),
        hc("Samosa", 301f, 5.3f, 30.4f, 17.9f, 60f, "1 piece"), // Indian, samosa, vegetarian
        f("Poha", 130, 2.5f, 23f, 3f, 200f, "1 bowl"),
        hc("Pasta, cooked", 158f, 5.8f, 30.9f, 0.9f, 140f, "1 cup"), // Pasta (macaroni, spaghetti), enriched, cooked
        hc("Bread, whole wheat", 257f, 10.7f, 45.6f, 3f, 32f, "1 slice"), // Bread, whole wheat, commercial
        hc("Bread, white", 261f, 9.1f, 49.2f, 2.7f, 28f, "1 slice"), // Bread, white, commercial
        hc("Oats, dry", 388f, 13.3f, 66.7f, 7.2f, 40f, "1/2 cup"), // Cereal, hot, oats (oatmeal), quick, dry, Quaker
        hc("Potato, boiled", 86f, 2f, 19.9f, 0.1f, 150f, "1 medium"), // Potato, boiled, flesh and skin
        hc("Sweet potato, baked", 90f, 2f, 20.7f, 0.1f, 130f, "1 medium"), // Sweet potato, baked, skin removed after baking
        hc("Broccoli", 34f, 2.8f, 6.6f, 0.4f, 90f, "1 cup"), // Broccoli, raw
        hc("Spinach", 23f, 2.9f, 3.6f, 0.4f, 30f, "1 cup raw"), // Spinach, raw
        f("Mixed salad", 20, 1.3f, 3.5f, 0.2f, 100f, "1 bowl"),
        hc("Milk, 2%", 47f, 3.3f, 4.4f, 1.8f, 257.8f, "1 cup (250 ml)"), // Milk, fluid, partly skimmed, 2% M.F.
        hc("Greek yogurt, plain 2%", 69f, 9.7f, 4f, 2f, 170f, "1 tub"), // Yogourt (yogurt), Greek style, 2% M.F., plain
        hc("Curd / dahi", 50f, 4.6f, 3.4f, 2f, 150f, "1 bowl"), // Yogourt (yogurt), 2-3.9% M.F., plain
        hc("Cheddar cheese", 412f, 23.3f, 6.5f, 32.6f, 28f, "1 slice"), // Cheese, cheddar, medium
        hc("Butter", 717f, 0.8f, 0.1f, 81.1f, 10f, "1 tbsp"), // Butter, regular
        hc("Ghee", 900f, 0f, 0f, 100f, 5f, "1 tsp"), // Butter, Clarified butter (ghee)
        hc("Olive oil", 885f, 0f, 0f, 100f, 14f, "1 tbsp"), // Vegetable oil, olive
        hc("Peanut butter", 589f, 22.2f, 22.3f, 51.4f, 32f, "2 tbsp"), // Peanut butter, smooth type, fat and sugar added
        hc("Almonds", 579f, 21.1f, 21.6f, 49.9f, 28f, "1 handful"), // Nuts, almonds, dried, unblanched, unroasted
        hc("Dark chocolate 70%", 599f, 7.8f, 45.9f, 42.6f, 20f, "2 squares"), // Candies, chocolate, dark, 70-85% cocoa solids
        hc("Pizza, cheese", 266f, 11.4f, 33.3f, 9.7f, 107f, "1 slice"), // Fast foods, pizza, cheese, regular crust
        hc("Burger, beef", 263f, 13.3f, 29.6f, 10.2f, 220f, "1 burger"), // Fast foods, sandwiches and burgers, hamburger, regular, single patty, with condiments
        hc("French fries", 312f, 3.4f, 41.4f, 14.7f, 117f, "1 medium"), // Fast foods, side dish, potato, french-fried in vegetable oil
        hc("Coffee, black", 1f, 0.1f, 0f, 0f, 250.2f, "1 cup (250 ml)"), // Coffee, brewed, prepared with tap water
        f("Chai with milk & sugar", 60, 1.6f, 9f, 1.8f, 150f, "1 small cup (150 ml)"),
        hc("Orange juice", 49f, 0.7f, 11.5f, 0.1f, 263.1f, "1 glass (250 ml)"), // Orange juice, chilled, includes from concentrate
        hc("Cola", 42f, 0f, 10.4f, 0.2f, 355f, "1 can (355 ml)"), // Carbonated drinks, cola
        hc("Beer", 43f, 0.5f, 3.5f, 0f, 355f, "1 can (355 ml)"), // Alcohol, beer, regular, (5% alcohol by volume)
        hc("Protein shake (whey + water)", 359f, 58.1f, 29.1f, 1.2f, 28.7f, "1 scoop of powder"), // Beverage, whey protein isolate, powder
    )

    fun search(q: String): List<FoodItem> {
        val terms = q.trim().lowercase().split(" ").filter { it.isNotBlank() }
        if (terms.isEmpty()) return emptyList()
        return foods.map { it to Spelling.matched(it.name.lowercase(), terms) }
            .filter { (_, score) -> Spelling.enough(score, terms.size) }
            .sortedByDescending { it.second }.map { it.first }
    }
}
