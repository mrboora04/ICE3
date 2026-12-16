package com.mrboora.plate.data

import kotlin.math.roundToInt

/**
 * The lighter Nutrients card on Today (board NutriLite, Boora's OK Dec 16; premium). Plain words,
 * no bars: "about 25% of a day's worth", rounded to 5%, from Health Canada daily values. Foods
 * with no info are named and never counted as 0; estimated (≈) and unlogged days don't count.
 */
object NutrientsDay {
    /** Shown as "Keep under", in this order. */
    val LIMITS = listOf(Micro.SODIUM, Micro.SUGARS, Micro.SAT_FAT)
    /** Shown as "Getting enough", in this order. */
    val NEEDS = Micro.entries.filter { !it.limit }

    fun name(m: Micro) = when (m) {
        Micro.SODIUM -> "Salt (sodium)"
        Micro.SUGARS -> "Sugar"
        else -> m.label
    }

    /** Fraction of the daily value, rounded to the nearest 5%. */
    fun pct(m: Micro, amount: Float): Int = ((amount / m.dv * 100f) / 5f).roundToInt() * 5

    fun worth(p: Int) = "about $p% of a day's worth"

    private fun counted(e: FoodEntry) = e.unit != MissedDays.UNIT

    /**
     * Today's totals from the foods that have info, and the foods that don't. [known]: nutrients
     * at least one food today has a number for. The rest are unknown, never 0.
     */
    data class Today(val totals: Map<String, Float>, val withInfo: Int, val foods: Int, val noInfo: List<String>, val known: Set<String> = totals.keys)

    fun today(entries: List<FoodEntry>): Today {
        val rows = entries.filter(::counted)
        val (info, none) = rows.partition { it.micros.isNotBlank() }
        val maps = info.map { it.microsMap }
        return Today(Micro.sum(maps), info.size, rows.size, none.map { it.name }.distinct(), maps.flatMap { it.keys }.toSet())
    }

    /** "about 45% of a day's worth", or "No info" when no food today has a number for it. */
    fun value(m: Micro, t: Today): String = if (m.key in t.known) worth(pct(m, t.totals[m.key] ?: 0f)) else NO_INFO
    const val NO_INFO = "No info"

    /** "Enough on 3 of 6 days" (1 day, not 1 days). */
    fun ofDays(n: Int, days: Int) = "$n of $days ${if (days == 1) "day" else "days"}"

    /** "Counted from 7 of 9 foods. Chicken wrap and 1 more: no info." */
    fun coverage(t: Today): String? {
        if (t.foods == 0) return null
        if (t.noInfo.isEmpty()) return "Counted from all ${t.foods} foods."
        val first = MealIdeas.shortName(t.noInfo.first()).replaceFirstChar { it.uppercase() }
        val rest = t.noInfo.size - 1
        val who = if (rest == 0) first else "$first and $rest more"
        return "Counted from ${t.withInfo} of ${t.foods} foods. $who: no info."
    }

    /** The one to reach with the least so far today; null when no food today has any info. */
    fun least(t: Today): Micro? = if (t.withInfo == 0) null else NEEDS.filter { it.key in t.known }.minByOrNull { (t.totals[it.key] ?: 0f) / it.dv }

    /** Salt, sugar or saturated fat near a day's worth (about 80% or more). */
    fun nearLimits(t: Today): List<Pair<Micro, Int>> =
        LIMITS.mapNotNull { m -> pct(m, t.totals[m.key] ?: 0f).takeIf { it >= 80 }?.let { m to it } }

    /** One line in "See all nutrients" for 7 or 30 days. */
    data class Range(val days: Int, val estimated: Int, val enough: Map<Micro, Int>, val over: Map<Micro, Int>, val known: Map<Micro, Int> = emptyMap()) {
        /** Days that had a number for [m] (a day with no food giving one isn't counted as 0). */
        fun daysFor(m: Micro): Int = known[m] ?: days
    }

    /**
     * Over [days] days ending [today]: a day counts when it has logged food and no estimate.
     * Enough = at least a day's worth; over = more than a day's worth (limits).
     */
    fun range(entries: List<FoodEntry>, today: Long, days: Int): Range {
        val byDay = entries.filter { it.day in (today - days + 1)..today }.groupBy { it.day }
        val estimated = byDay.count { (_, r) -> r.any { !counted(it) } }
        val real = byDay.filterValues { r -> r.isNotEmpty() && r.all(::counted) }
        val totals = real.values.map { r -> Micro.sum(r.map { it.microsMap }) }
        val enough = NEEDS.associateWith { m -> totals.count { (it[m.key] ?: 0f) >= m.dv } }
        val over = LIMITS.associateWith { m -> totals.count { (it[m.key] ?: 0f) > m.dv } }
        val known = (NEEDS + LIMITS).associateWith { m -> totals.count { m.key in it } }
        return Range(real.size, estimated, enough, over, known)
    }

    fun footer(estimated: Int): String = "From Health Canada daily values." + when (estimated) {
        0 -> ""
        1 -> " 1 estimated day (≈) is left out of the counts."
        else -> " $estimated estimated days (≈) are left out of the counts."
    }

    /** A tip: one of the person's own foods at their usual amount. */
    data class Tip(val food: FoodItem, val amount: Float, val label: String, val adds: Int, val nutrient: Micro)

    /**
     * The best of [foods] (the person's own, with their usual amount) for [m]: the one that adds
     * the most, fits [kcalLeft], and keeps salt, sugar and saturated fat under a day's worth.
     * Skips anything in [skip] (logged in the last few hours). Null when none fits.
     */
    fun tip(m: Micro, t: Today, foods: List<Pair<FoodItem, Float>>, kcalLeft: Float, skip: Set<String> = emptySet()): Tip? =
        foods.asSequence()
            .filter { (f, _) -> f.key !in skip && (f.micros[m.key] ?: 0f) > 0f }
            .mapNotNull { (f, amount) ->
                val adds = Micro.forAmount(f, amount)
                val kcal = f.kcalFor(Portions.weight(f, amount))
                if (kcal > kcalLeft) return@mapNotNull null
                val pushes = LIMITS.any { l -> (t.totals[l.key] ?: 0f) + (adds[l.key] ?: 0f) > l.dv }
                if (pushes) return@mapNotNull null
                val p = pct(m, adds[m.key] ?: 0f)
                if (p < 5) null else Tip(f, amount, amountLabel(f, amount), p, m)
            }
            .maxWithOrNull(compareBy<Tip> { it.adds }.thenBy { it.food.name })

    /** "1 cup of your 3.25% milk". */
    fun amountLabel(f: FoodItem, amount: Float): String {
        val said = MealIdeas.amount(MealIdeas.Part(f, amount)).substringBefore(" · ")
        if (f.perItem) return "your $said"
        val unit = if (Portions.isDrink(f)) said.replace(Regex("(\\d) g$"), "$1 ml") else said
        return "$unit of your ${MealIdeas.shortName(f.name)}"
    }
}
