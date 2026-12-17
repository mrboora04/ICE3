package com.mrboora.plate.data

import android.content.Context

/**
 * Canadian beers by name and brand (assets/beer_canada.csv, from the nutrition thread, Dec 15).
 * Values are per 100 ml. Each row knows its own can and bottle sizes, so a tall can is a tap,
 * and its aliases ("keiths", "bush ice") so the way people say it finds it.
 */
class BeerList(private val context: Context) {
    @Volatile private var rows: List<Beer>? = null

    fun all(): List<Beer> = rows ?: synchronized(this) {
        rows ?: context.assets.open(FILE).bufferedReader().useLines { lines -> parse(lines.drop(1)) }.also { r ->
            rows = r
            r.forEach { strength[it.food.key] = it.abv; sizes[it.food.key] = it.sizesMl to it.defaultMl }
        }
    }

    fun search(query: String, limit: Int = 20): List<FoodItem> = find(all(), query).take(limit).map { it.food }

    data class Beer(
        val food: FoodItem,
        val aliases: List<String>,
        val abv: Float,
        val sizesMl: List<Int>,
        val defaultMl: Int,
        val sourceType: String,
    )

    companion object {
        const val FILE = "beer_canada.csv"

        /** Strength by food key, for the "6%" on a search row; filled when the list loads. */
        private val strength = java.util.concurrent.ConcurrentHashMap<String, Float>()
        fun abvOf(food: FoodItem): Float? = strength[food.key]
        private val sizes = java.util.concurrent.ConcurrentHashMap<String, Pair<List<Int>, Int>>()

        /**
         * The two sizes the sheet offers first (Sheet board): the one you had last time (else the
         * row's default) and the next common size; the rest go under "Other size".
         */
        /** The size the sheet starts on: last time's, else the row's own ("1 bottle · 341 ml"). */
        fun startMl(food: FoodItem, lastMl: Int? = null): Int? {
            val (all, default) = sizes[food.key] ?: return null
            return lastMl?.takeIf { it in all } ?: default
        }

        fun choices(food: FoodItem, lastMl: Int? = null): Pair<List<Int>, List<Int>>? {
            val (all, default) = sizes[food.key] ?: return null
            val first = lastMl?.takeIf { it in all } ?: default
            val second = listOf(473, 355, 341, 740, 500, 330).firstOrNull { it in all && it != first } ?: all.firstOrNull { it != first }
            val two = listOfNotNull(first, second).sorted()
            return two to all.filter { it !in two }.sorted()
        }

        /** "6%", "4.7%". */
        fun abvText(abv: Float): String = (if (abv % 1f == 0f) abv.toInt().toString() else "%.1f".format(java.util.Locale.US, abv)) + "%"

        /** Ethanol: 0.789 g per ml, 6.9 kcal per g (metabolisable energy). */
        private const val ETHANOL_KCAL_PER_ML = 0.789f * 6.9f

        /** Leftover carbs per 100 ml when a beer has no row: regular vs light. */
        const val CARBS_REGULAR = 3.5f
        const val CARBS_LIGHT = 1.5f

        fun parse(lines: Sequence<String>): List<Beer> = lines.mapNotNull(::parseLine).toList()

        fun parseLine(line: String): Beer? {
            val c = splitCsv(line)
            if (c.size < 15) return null
            val name = c[0].trim().ifEmpty { return null }
            val kcal = c[4].toFloatOrNull() ?: return null
            val sizes = c[9].split('|').mapNotNull { it.trim().toIntOrNull() }
            val default = c[10].toIntOrNull() ?: sizes.firstOrNull() ?: 355
            val type = c[13].trim().lowercase()
            val worked = c[14].lowercase()
            val estimated = buildString {
                // An estimate, or a weak source still to recheck: shown with ≈.
                if (type == "estimate" || "recheck" in worked) append('k')
                if ("protein" in worked) append('p')
                if ("carbs" in worked) append('c')
            }
            val sugar = c[8].toFloatOrNull()
            val food = FoodItem(
                name = name,
                brand = c[1].trim(),
                kcal100 = kcal,
                protein100 = c[5].toFloatOrNull() ?: 0f,
                carbs100 = c[6].toFloatOrNull() ?: 0f,
                fat100 = c[7].toFloatOrNull() ?: 0f,
                servingG = default.toFloat(),
                servingLabel = "1 ${sizeName(default)} ($default ml)",
                source = FoodItem.Source.BUILT_IN,
                unknown = buildString {
                    if (c[5].isBlank()) append('p'); if (c[6].isBlank()) append('c'); if (c[7].isBlank()) append('f')
                },
                estimated = estimated,
                drink = true,
                // Blank sugars = no data, never 0.
                micros = if (sugar != null) mapOf(Micro.SUGARS.key to sugar) else emptyMap(),
                // Numbers taken from the US label say so (Busch Ice, nutrition thread Dec 15).
                origin = if (worked.startsWith("us label")) "US label" else origin(type),
                countries = c[11].split('|').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            )
            return Beer(food, c[2].split('|').map { it.trim() }.filter { it.isNotEmpty() }, c[3].toFloatOrNull() ?: 0f, sizes, default, type)
        }

        /** The source line's words for each kind of source. */
        fun origin(type: String): String = when (type) {
            "health canada" -> Sources.HEALTH_CANADA
            "brand", "beer" -> "Brewer's label"
            "liquor board" -> "Liquor board"
            "beer store" -> "The Beer Store"
            "estimate" -> Sources.PLATE
            else -> "Nutrition listing"
        }

        /** What people call each size: 341 bottle, 355 can, 473 tall can, 740 big can, 568 pint. */
        fun sizeName(ml: Int): String = when (ml) {
            341, 330 -> "bottle"
            355 -> "can"
            440, 473, 500 -> "tall can"
            568 -> "pint"
            710, 740 -> "big can"
            else -> "glass"
        }

        /** kcal per 100 ml from strength and leftover carbs + protein: a check, the label wins when there is one. */
        fun kcalPer100(abv: Float, carbsAndProtein: Float = CARBS_REGULAR): Float = abv * ETHANOL_KCAL_PER_ML + 4f * carbsAndProtein

        private fun fold(s: String) = s.lowercase().replace("'", "").replace("’", "").replace(Regex("[^a-z0-9% ]"), " ")
            .split(' ').filter { it.isNotEmpty() }

        /** Every query word must be in the name, brand or one alias. Exact alias or name hits first. */
        fun find(beers: List<Beer>, query: String): List<Beer> {
            val q = fold(query)
            if (q.isEmpty()) return emptyList()
            val joined = q.joinToString(" ")
            fun texts(b: Beer) = listOf(b.food.name, b.food.brand) + b.aliases
            return beers.mapNotNull { b ->
                val t = texts(b).map { fold(it) }
                val hit = t.any { words -> q.all { w -> words.any { it.startsWith(w) } } } ||
                    q.all { w -> t.flatten().any { it.startsWith(w) } }
                if (!hit) return@mapNotNull null
                val exact = t.any { it.joinToString(" ") == joined }
                b to (if (exact) 0 else 1)
            }.sortedBy { it.second }.map { it.first }
        }
    }
}
