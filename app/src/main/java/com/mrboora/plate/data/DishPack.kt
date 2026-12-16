package com.mrboora.plate.data

import android.content.Context

/**
 * Home dishes from Boora's reel collection (nutrition thread, pack 1, Dec 15). Premium.
 * Logged by portion of the pot, never per 100 g: the recipe weight leaves out water and cooking
 * loss. Servings are a guess in every recipe, so numbers carry ≈ ("Plate's estimate").
 * The ingredient lines are kept (not just totals) for "Reverse Chef" later.
 */
class DishPack(private val context: Context) {
    @Volatile private var dishes: List<Dish>? = null

    fun all(): List<Dish> = dishes ?: synchronized(this) {
        dishes ?: run {
            fun read(f: String) = context.assets.open("dishes/$f").bufferedReader().readLines().drop(1)
            parse(read(DISHES), read(LINES))
        }.also { dishes = it }
    }

    data class Line(val ingredient: String, val amount: Float, val unit: String, val grams: Float, val plateFood: String, val kcal: Float)

    data class Dish(
        val id: Int,
        val name: String,
        val region: String,
        val servings: Int,
        val servingsGuess: Boolean,
        val potKcal: Float,
        val potProtein: Float,
        val potCarbs: Float,
        val potFat: Float,
        val rawGrams: Float,
        val lines: List<Line>,
    ) {
        /** One portion of a pot made for [forPeople] (default: the recipe's own count). */
        fun portion(forPeople: Int = servings): FoodItem {
            val n = forPeople.coerceAtLeast(1)
            return FoodItem(
                name = name,
                brand = region,
                kcal100 = potKcal / n, protein100 = potProtein / n, carbs100 = potCarbs / n, fat100 = potFat / n,
                servingG = (rawGrams / n).coerceAtLeast(1f),
                servingLabel = "1 of $n portions",
                source = FoodItem.Source.BUILT_IN,
                perItem = true,
                estimated = "kpcf",
                origin = Sources.PLATE,
            )
        }
    }

    companion object {
        const val DISHES = "dishes_pack1.csv"
        const val LINES = "dish_lines_pack1.csv"

        fun parse(dishRows: List<String>, lineRows: List<String>): List<Dish> {
            val lines = lineRows.mapNotNull { l ->
                val c = splitCsv(l)
                if (c.size < 7) return@mapNotNull null
                val id = c[0].toIntOrNull() ?: return@mapNotNull null
                id to Line(c[1], c[2].toFloatOrNull() ?: 0f, c[3], c[4].toFloatOrNull() ?: 0f, c[5], c[6].toFloatOrNull() ?: 0f)
            }.groupBy({ it.first }, { it.second })
            return dishRows.mapNotNull { l ->
                val c = splitCsv(l)
                if (c.size < 10) return@mapNotNull null
                val id = c[0].toIntOrNull() ?: return@mapNotNull null
                Dish(
                    id, c[1].trim(), c[2].trim(), c[3].toIntOrNull() ?: 4, c[4].trim().equals("yes", true),
                    c[5].toFloatOrNull() ?: return@mapNotNull null, c[6].toFloatOrNull() ?: 0f, c[7].toFloatOrNull() ?: 0f,
                    c[8].toFloatOrNull() ?: 0f, c[9].toFloatOrNull() ?: 0f, lines[id].orEmpty(),
                )
            }
        }
    }
}
