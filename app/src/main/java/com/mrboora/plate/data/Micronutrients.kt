package com.mrboora.plate.data

import org.json.JSONObject

/**
 * Vitamins, minerals and the "other" label lines (fibre, sugar, saturated fat, sodium), per 100 g
 * or 100 ml, kept in [FoodItem.micros] by [Micro.key].
 *
 * This is the base of micronutrient tracking (the plan is in the nutrition thread's brief): both online sources
 * fill it, and daily totals add it up. Daily values are Health Canada's (the % DV on Canadian
 * labels, 2016 rules), which match the US FDA's for everything here except potassium.
 */
enum class Micro(
    val key: String,
    val label: String,
    val unit: String,
    /** Daily value for adults, in [unit]. */
    val dv: Float,
    /** Open Food Facts nutriment name; its `_100g` value is always in grams. */
    val off: String,
    /** USDA FoodData Central nutrient number. */
    val fdc: String,
    /** True for things to keep under the daily value (sodium, sugars), false for ones to reach. */
    val limit: Boolean = false,
) {
    FIBRE("fibre", "Fibre", "g", 28f, "fiber", "291"),
    SUGARS("sugars", "Sugars", "g", 100f, "sugars", "269", limit = true),
    SAT_FAT("satfat", "Saturated fat", "g", 20f, "saturated-fat", "606", limit = true),
    SODIUM("sodium", "Sodium", "mg", 2300f, "sodium", "307", limit = true),
    POTASSIUM("potassium", "Potassium", "mg", 3400f, "potassium", "306"),
    CALCIUM("calcium", "Calcium", "mg", 1300f, "calcium", "301"),
    IRON("iron", "Iron", "mg", 18f, "iron", "303"),
    MAGNESIUM("magnesium", "Magnesium", "mg", 420f, "magnesium", "304"),
    ZINC("zinc", "Zinc", "mg", 11f, "zinc", "309"),
    VIT_A("vitA", "Vitamin A", "µg", 900f, "vitamin-a", "320"),
    VIT_C("vitC", "Vitamin C", "mg", 90f, "vitamin-c", "401"),
    VIT_D("vitD", "Vitamin D", "µg", 20f, "vitamin-d", "328"),
    VIT_E("vitE", "Vitamin E", "mg", 15f, "vitamin-e", "323"),
    VIT_K("vitK", "Vitamin K", "µg", 120f, "vitamin-k", "430"),
    VIT_B6("vitB6", "Vitamin B6", "mg", 1.7f, "vitamin-b6", "415"),
    VIT_B12("vitB12", "Vitamin B12", "µg", 2.4f, "vitamin-b12", "418"),
    FOLATE("folate", "Folate", "µg", 400f, "vitamin-b9", "435"),
    ;

    /** Grams → this nutrient's unit. */
    internal fun fromGrams(g: Double): Float = when (unit) {
        "mg" -> g * 1_000.0
        "µg" -> g * 1_000_000.0
        else -> g
    }.toFloat()

    companion object {
        fun byKey(key: String) = entries.firstOrNull { it.key == key }
        private val byFdc = entries.associateBy { it.fdc }

        /** Micronutrients from an Open Food Facts `nutriments` object (values in grams per 100). */
        fun fromOpenFoodFacts(n: JSONObject): Map<String, Float> = buildMap {
            for (m in Micro.entries) {
                val names = if (m == FOLATE) listOf("vitamin-b9", "folates") else listOf(m.off)
                val g = names.firstNotNullOfOrNull { k -> n.optDouble("${k}_100g").takeUnless { it.isNaN() } } ?: continue
                if (g < 0) continue
                put(m.key, m.fromGrams(g))
            }
            // Many labels give salt, not sodium: salt is 2.5 × sodium.
            if (SODIUM.key !in this) n.optDouble("salt_100g").takeUnless { it.isNaN() || it < 0 }?.let { put(SODIUM.key, SODIUM.fromGrams(it / 2.5)) }
        }

        /** One FoodData Central nutrient row (number, value and unit name) → (key, value in our unit). */
        fun fromFdc(number: String, value: Double, unitName: String): Pair<String, Float>? {
            val m = byFdc[number] ?: return null
            if (value.isNaN() || value < 0) return null
            val grams = when (unitName.uppercase()) {
                "G" -> value
                "MG" -> value / 1_000.0
                "UG", "µG", "MCG" -> value / 1_000_000.0
                else -> return null // IU and the like: not comparable with the daily value
            }
            return m.key to m.fromGrams(grams)
        }

        /** Totals of [amounts] (food, grams or ml eaten), by nutrient key. */
        fun total(amounts: List<Pair<FoodItem, Float>>): Map<String, Float> {
            val sum = HashMap<String, Float>()
            for ((food, amount) in amounts) {
                val factor = if (food.perItem) amount else Portions.weight(food, amount) / 100f
                food.micros.forEach { (k, v) -> sum[k] = (sum[k] ?: 0f) + v * factor }
            }
            return sum
        }

        /** What [amount] (grams/ml, or items) of [food] gives, by nutrient key. */
        fun forAmount(food: FoodItem, amount: Float): Map<String, Float> {
            if (food.micros.isEmpty()) return emptyMap()
            val factor = if (food.perItem) amount else Portions.weight(food, amount) / 100f
            return food.micros.mapValues { it.value * factor }
        }

        /** Saved as "fibre=2.5;vitC=12.3" in the database and the food list file. Unknown keys are dropped. */
        fun encode(m: Map<String, Float>): String =
            m.filterKeys { byKey(it) != null }.filterValues { it.isFinite() && it >= 0f }.entries
                .sortedBy { it.key }.joinToString(";") { (k, v) -> "$k=${java.math.BigDecimal(v.toDouble()).round(java.math.MathContext(4)).stripTrailingZeros().toPlainString()}" }

        fun decode(s: String): Map<String, Float> = if (s.isBlank()) emptyMap() else s.split(';').mapNotNull { part ->
            val k = part.substringBefore('=').trim()
            val v = part.substringAfter('=', "").trim().toFloatOrNull()
            if (byKey(k) == null || v == null || !v.isFinite() || v < 0f) null else k to v
        }.toMap()

        /** A day's (or any list's) totals from logged entries. */
        fun sum(maps: List<Map<String, Float>>): Map<String, Float> {
            val out = HashMap<String, Float>()
            maps.forEach { m -> m.forEach { (k, v) -> out[k] = (out[k] ?: 0f) + v } }
            return out
        }

        /** Percent of the daily value, for a label like "Vitamin C 35%". */
        fun percentDv(key: String, amount: Float): Int? = byKey(key)?.let { Math.round(amount / it.dv * 100f) }
    }
}
