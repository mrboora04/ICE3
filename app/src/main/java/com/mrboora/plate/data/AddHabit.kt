package com.mrboora.plate.data

/**
 * What kind of food someone adds, and what they usually add at this time of day, for the Add food
 * tab's picture (board "A new icon each time", Boora Dec 16). Only counted on the phone.
 */
object AddHabit {
    const val HOME = "home"
    const val OUT = "out"
    const val DRINK = "drink"
    const val POT = "pot"
    const val PACKAGED = "packaged"

    /** Add food icon order on the boards: home cooking, eating out, drinks, big pots, packaged. */
    val ICON = listOf(HOME, OUT, DRINK, POT, PACKAGED)

    /** Enough sittings in a time window before the picture follows the habit; until then it's the plate. */
    const val MIN_SITTINGS = 6
    const val DAYS = 56

    /** The kind a food counts as when it's logged. [fromPot]: a portion of something cooked for many. */
    fun kindOf(food: FoodItem, fromPot: Boolean = false): String = when {
        Portions.isDrink(food) -> DRINK
        food.origin == Sources.MENU -> OUT
        fromPot -> POT
        food.origin == "Open Food Facts" || food.origin == "Label" || food.origin == "US label" -> PACKAGED
        else -> HOME
    }

    /** 0 morning (4–10), 1 midday (11–15), 2 evening (16–21), 3 late night. */
    fun window(hour: Int): Int = when (hour) { in 4..10 -> 0; in 11..15 -> 1; in 16..21 -> 2; else -> 3 }

    private fun hourOf(millis: Long) =
        java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).hour

    /**
     * The Add food icon (index into [ICON]) for [hour], from [entries]: each day's adds in that time
     * window count once, as the kind with the most kcal; the most common kind wins. The plate until
     * there are [MIN_SITTINGS] such days, and when it's a tie.
     */
    fun iconFor(entries: List<FoodEntry>, hour: Int, hourOf: (Long) -> Int = ::hourOf): Int {
        val w = window(hour)
        val sittings = entries.asSequence()
            .filter { it.kind.isNotEmpty() && it.unit != MissedDays.UNIT && window(hourOf(it.createdAt)) == w }
            .groupBy { it.day }
            .values.mapNotNull { rows -> rows.groupBy { it.kind }.maxByOrNull { (_, r) -> r.sumOf { it.kcal.toDouble() } + r.size * 0.001 }?.key }
        if (sittings.size < MIN_SITTINGS) return 0
        val counts = sittings.groupingBy { it }.eachCount()
        val best = counts.maxOf { it.value }
        val leaders = counts.filterValues { it == best }.keys
        if (leaders.size > 1) return 0
        return ICON.indexOf(leaders.first()).coerceAtLeast(0)
    }
}
