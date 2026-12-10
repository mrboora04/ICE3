package com.mrboora.plate.data

import kotlin.math.abs
import kotlin.math.max

/**
 * Sanity checks for nutrition that comes from open, crowd-filled databases (Open Food Facts),
 * where one product can be listed ten times and some listings are typed in wrong: a cola at
 * 140 kcal with 3 g of carbs, another at 3 kcal with 23 g of carbs, one with 20 g of fat.
 *
 * Three checks, all per 100 g or 100 ml:
 *  1. **Possible numbers**: no macro above 100 g, macros together not above the weight.
 *  2. **Calories match the macros** (the Atwater factors every label uses: 4 kcal per g of
 *     protein and carbs, 9 per g of fat, 7 per g of alcohol). A listing whose calories are far
 *     from what its own macros give has a typo in one of them.
 *  3. **Agrees with the same product's other listings**: among several listings of one product
 *     ("Coca-Cola"), one at 4× the others' calories is wrong. Diet and zero versions are a
 *     product of their own, so they are never compared with the regular one.
 *
 * Every listing gets a score out of 100 ([FoodItem.quality]); listings that fail 1 or 2 badly,
 * or 3, are left out of search results.
 */
object NutritionCheck {

    /** [FoodItem.quality] of a listing that failed the checks: left out of search results. */
    const val REJECTED = -2

    /** Calories the macros give. Alcohol is only known for some listings, so it's optional. */
    fun atwaterKcal(protein: Float, carbs: Float, fat: Float, alcohol: Float = 0f): Float =
        4f * protein + 4f * carbs + 9f * fat + 7f * alcohol

    enum class Fit { OK, OFF, WRONG }

    /**
     * How well [kcal] matches the macros. The slack (20 kcal or a quarter) covers fibre, sugar
     * alcohols, rounding and labels that count carbs with or without fibre. [Fit.WRONG] is a
     * typo: at least 2× off and 40 kcal apart.
     */
    fun fit(kcal: Float, protein: Float, carbs: Float, fat: Float, alcohol: Float = 0f): Fit {
        val est = atwaterKcal(protein, carbs, fat, alcohol)
        val diff = abs(kcal - est)
        if (diff <= max(20f, 0.25f * max(kcal, est))) return Fit.OK
        val ratio = if (kcal <= 0f || est <= 0f) Float.MAX_VALUE else max(kcal, est) / minOf(kcal, est)
        return if (diff >= 40f && ratio >= 2f) Fit.WRONG else Fit.OFF
    }

    /** Numbers no food can have. */
    fun impossible(item: FoodItem): Boolean {
        val m = listOf(item.protein100, item.carbs100, item.fat100)
        if (item.kcal100 < 0f || item.kcal100 > 950f || m.any { it < 0f || it > 100f }) return true
        return m.sum() > 105f
    }

    /**
     * Score out of 100 for one listing. [alcohol] is grams per 100 when the source gives it.
     * Returns null when the listing should not be shown at all.
     */
    fun score(item: FoodItem, alcohol: Float = 0f): Int? {
        if (impossible(item)) return null
        var s = 100
        if (item.unknown.isEmpty()) {
            when (fit(item.kcal100, item.protein100, item.carbs100, item.fat100, alcohol)) {
                Fit.OK -> {}
                Fit.OFF -> s -= 35
                Fit.WRONG -> return null
            }
        } else {
            // Can't fully check calories against macros that aren't there, but the ones given
            // can't add up to far more than the calories ("Coca Cola": 140 kcal... or 3 g carbs?).
            val known = atwaterKcal(item.protein100, item.carbs100, item.fat100, alcohol)
            if (known > item.kcal100 && fit(item.kcal100, item.protein100, item.carbs100, item.fat100, alcohol) == Fit.WRONG) return null
            s -= 15 * item.unknown.length
        }
        if (item.brand.isBlank()) s -= 10
        if (item.servingLabel.isBlank()) s -= 5
        return s.coerceIn(0, 100)
    }

    private val DIET = Regex(
        """\b(zero|diet|light|lite|sugar[ -]?free|no sugar|sans sucres?|sin azucar|senza zucchero|ohne zucker|unsweetened|max)\b""",
    )

    /** "Coke Zero", "Diet Pepsi", "coca-cola-sans-sucres": a product of its own, never compared with the regular one. */
    fun isDiet(item: FoodItem): Boolean = DIET.containsMatchIn("${item.name} ${item.brand}".lowercase().replace('-', ' '))

    private val SIZE = Regex(
        """\b\d+(?:[.,]\d+)?\s*(?:fl\.?\s?oz|oz|ml|cl|dl|l|lt|litros?|litres?|liters?|g|kg)\b|\b\d+\s*(?:-\s*)?(?:pack|pk|ct|count)\b""",
    )
    private val CONTAINER = Regex("""\b(?:bottles?|cans?|glass|btl|tin|cartons?|pet|plastic|glass bottle|mini|single)\b""")

    /**
     * The product a listing is, without its size or container: "Coca-Cola Bottle, 12 fl oz",
     * "Coca Cola 350ml" and "COCA COLA 50CL" are all "cocacola" (2.15.25 test: the same cola in
     * eight rows, one per bottle size). Values are per 100 g or ml, so sizes don't change them.
     */
    fun baseName(name: String): String {
        val n = name.lowercase().replace(Regex("""\([^)]*\)"""), " ")
        return norm(CONTAINER.replace(SIZE.replace(n, " "), " ")).ifEmpty { norm(name) }
    }

    private fun productKey(item: FoodItem) = baseName(item.name) + if (isDiet(item)) "|diet" else ""

    /**
     * Listings whose calories are far from the other listings of the same product: more than
     * 1.5× the middle value (plus 10 kcal, so 0.3 vs 1 kcal waters aren't "3× off"), or less than
     * its 1/1.5 (minus 5). Needs at least 3 listings of the product to know what's normal.
     * 2.15.25 test: a regular cola at 0, 18 and 78 kcal per 100 ml next to the usual 42.
     */
    fun outliers(items: List<FoodItem>): Set<FoodItem> {
        val out = HashSet<FoodItem>()
        items.groupBy(::productKey).values.filter { it.size >= 3 }.forEach { group ->
            val sorted = group.map { it.kcal100 }.sorted()
            val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2] else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2f
            group.filterTo(out) { it.kcal100 > median * 1.5f + 10f || it.kcal100 < median / 1.5f - 5f }
        }
        return out
    }

    /**
     * Cleans one search's results: drops impossible and inconsistent listings and outliers,
     * keeps one row per product (the best scored), and puts trustworthy rows first while
     * otherwise keeping each source's own ranking. If every row would be dropped, the rows that
     * are only outliers are kept, so a search never comes back empty just because of a check.
     */
    fun clean(items: List<FoodItem>): List<FoodItem> {
        val scored = items.mapNotNull { item ->
            when (item.quality) {
                REJECTED -> null
                in 0..100 -> item
                else -> score(item)?.let { item.copy(quality = it) }
            }
        }
        val odd = outliers(scored)
        val kept = scored.filter { it !in odd }.ifEmpty { scored }
        return dedupe(kept).withIndex().sortedWith(compareBy({ tier(it.value.quality) }, { it.index })).map { it.value }
    }

    private fun tier(q: Int) = when {
        q >= 80 -> 0
        q >= 50 -> 1
        else -> 2
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    /**
     * A brand without "The" and "Company", "Inc." and the like: "The Coca-Cola Company" and
     * "Coca-Cola" are one maker (2.15.26 test: the 1.25 L and 1.75 L bottles stayed two rows).
     */
    internal fun brandKey(brand: String) =
        norm(brand.lowercase().replace(Regex("""\b(?:the|company|co|inc|ltd|llc|corp|corporation)\b"""), " "))

    /**
     * One row per product (name without its size, see [baseName]), brand and calories (to 5 kcal
     * per 100): the best scored, at the place of the first one (which the service ranked highest).
     * A regular and a zero cola with the same name and brand both stay; their calories differ.
     */
    fun dedupe(items: List<FoodItem>): List<FoodItem> {
        val groups = LinkedHashMap<Any, MutableList<FoodItem>>()
        items.forEach { groups.getOrPut(Triple(baseName(it.name), brandKey(it.brand), Math.round(it.kcal100 / 5f))) { mutableListOf() }.add(it) }
        return groups.values.map { g -> g.maxBy { it.quality } }
    }
}
