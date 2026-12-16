package com.mrboora.plate.data

/**
 * A smoothed weight line (ProgressCalm board, Dec 15): day-to-day water swings averaged out, so
 * the trend shows rather than every bump. Exponential smoothing over the weigh-ins.
 */
object WeightTrend {
    const val ALPHA = 0.3f

    /** (day, smoothed kg) at each weigh-in, oldest first. */
    fun smooth(weights: List<WeightEntry>): List<Pair<Long, Float>> {
        var s: Float? = null
        return weights.sortedBy { it.day }.map { w -> val v = s?.let { it + ALPHA * (w.kg - it) } ?: w.kg; s = v; w.day to v }
    }

    /** Change of the smoothed line over the last week (from the last point a week or more back). Null when there's no such point. */
    fun weekChange(smooth: List<Pair<Long, Float>>): Float? {
        val last = smooth.lastOrNull() ?: return null
        val before = smooth.lastOrNull { it.first <= last.first - 7 } ?: return null
        return ((last.second - before.second) * 10f).let { kotlin.math.round(it) / 10f }
    }
}
