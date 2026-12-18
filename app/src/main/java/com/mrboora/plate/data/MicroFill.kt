package com.mrboora.plate.data

/**
 * Vitamins and minerals for diary rows logged without them (2.16.8 test: a month of logging showed
 * "Counted from 0 of 6 foods"). Rows from before micros were saved, everyday foods and old saved
 * foods had none. The food is looked up again and its values are scaled to the row's own calories,
 * so the amount and unit it was logged in don't matter. Rows still with nothing stay "no info".
 */
object MicroFill {
    fun fill(e: FoodEntry, food: (FoodEntry) -> FoodItem?): FoodEntry {
        if (e.micros.isNotBlank() || e.unit == MissedDays.UNIT || e.grams <= 0f) return e
        val f = food(e)?.takeIf { it.micros.isNotEmpty() } ?: return e
        val m = if (f.kcal100 > 1f && e.kcal > 0f) f.micros.mapValues { it.value * e.kcal / f.kcal100 }
        else Micro.forAmount(f, if (e.unit == "item" && !f.perItem) e.grams * (if (e.portion > 0f) e.portion else f.servingG) else e.grams)
        return if (m.isEmpty()) e else e.copy(micros = Micro.encode(m))
    }

    fun key(e: FoodEntry) = "${e.name.trim().lowercase()}|${e.brand.trim().lowercase()}"
}
