package com.mrboora.plate.data

/**
 * Where each number comes from (Boora, Dec 9, board 4): one quiet line per row in plain words,
 * and a tag only when something is different from normal.
 */
object Sources {
    const val HEALTH_CANADA = "Health Canada"
    const val MENU = "menu"
    const val PLATE = "Plate"

    /** Who measured it: "Health Canada", "Tim Hortons menu", "Open Food Facts", "USDA". Null when unknown. */
    fun measuredBy(food: FoodItem): String? = when {
        food.source == FoodItem.Source.CUSTOM -> "You"
        food.origin == MENU && food.isEstimate -> "Estimated from the dish"
        food.origin == MENU -> "${food.brand} menu"
        food.origin == PLATE -> "Plate's everyday list"
        food.origin.isNotBlank() -> food.origin
        else -> null
    }

    /** One plain line on the amount screen: "Numbers are Plate's usual values for milk, 2%." */
    fun numbersLine(food: FoodItem): String? {
        val whose = when {
            food.source == FoodItem.Source.CUSTOM -> "your own values"
            food.origin == MENU && food.isEstimate -> "estimated from the dish"
            food.origin == MENU -> "${food.brand}'s menu values"
            food.origin == PLATE -> "Plate's usual values"
            food.origin.isNotBlank() -> "${food.origin}'s values"
            else -> return null
        }
        return "Numbers are $whose for ${food.name.lowercase()}."
    }

    /** The grey line under a search row. */
    fun line(food: FoodItem): String? = when {
        food.source == FoodItem.Source.CUSTOM -> "Made by you"
        food.origin == "Open Food Facts" -> "From the label · Open Food Facts"
        else -> measuredBy(food)
    }

    /** The row line names the chain itself, so the brand isn't repeated beside the serving. */
    fun namesBrand(food: FoodItem): Boolean = food.origin == MENU && !food.isEstimate

    enum class Check { ADDS_UP, LOOKS_OFF, NOT_CHECKED }

    /** Do its calories match its protein, carbs and fat? Only listings from the internet are judged. */
    fun check(food: FoodItem): Check = when {
        food.unknown.isNotEmpty() -> Check.NOT_CHECKED
        NutritionCheck.fit(food.kcal100, food.protein100, food.carbs100, food.fat100) == NutritionCheck.Fit.OK -> Check.ADDS_UP
        // Beer, wine and Plate's own numbers have reasons not to add up (alcohol, fibre); only
        // online listings, typed in by anyone, are called out.
        food.source == FoodItem.Source.ONLINE -> Check.LOOKS_OFF
        else -> Check.NOT_CHECKED
    }

    fun looksOff(food: FoodItem) = check(food) == Check.LOOKS_OFF

    /** Rows whose numbers look off go to the bottom; the rest keep their order. */
    fun offLast(items: List<FoodItem>): List<FoodItem> = items.sortedBy { if (looksOff(it)) 1 else 0 }

    /**
     * One line above the list when the person's country has no menu for what was found:
     * "No Canadian menu for this. Showing the US version, which can differ in size and recipe."
     */
    fun otherCountryNote(rows: List<FoodItem>, user: String): String? {
        if (user !in Country.WITH_MENUS) return null
        val menus = rows.filter { it.origin == MENU || (it.origin == "USDA" && it.source == FoodItem.Source.BUILT_IN) }
        val foreign = menus.filter { Country.versionLabel(it, user) != null }
        if (foreign.isEmpty()) return null
        // Only when none of the same chains has a row from here.
        val brands = foreign.map { it.brand }.toSet()
        if (menus.any { it.brand in brands && user in it.countries }) return null
        val other = foreign.first().countries.sorted().first()
        return "No ${adjective(user)} menu for this. Showing the $other version, which can differ in size and recipe."
    }

    private fun adjective(code: String) = when (code) { Country.CA -> "Canadian"; Country.US -> "US"; else -> code }
}
