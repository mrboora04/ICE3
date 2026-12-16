package com.mrboora.plate.data

import android.content.Context

/**
 * "Multivitamin" on the Nutrients card: add it once and it counts every day from then on, until
 * Remove. What one pill gives comes from assets/multivitamin.csv. It has no kcal and doesn't
 * change coverage ("Known for 82% of today's food" is about food).
 */
object Multivitamin {
    fun parse(lines: Sequence<String>): Map<String, Float> = lines.drop(1).filter { it.isNotBlank() }.mapNotNull { l ->
        val c = splitCsv(l)
        val v = c.getOrNull(1)?.toFloatOrNull() ?: return@mapNotNull null
        if (Micro.byKey(c[0]) == null) null else c[0] to v
    }.toMap()

    private fun prefs(c: Context) = c.getSharedPreferences("plate_nutrients", Context.MODE_PRIVATE)
    /** The first day it counts, or null when not added. */
    fun since(c: Context): Long? = prefs(c).getLong("multiSince", -1L).takeIf { it >= 0 }
    fun add(c: Context, day: Long) = prefs(c).edit().putLong("multiSince", day).apply()
    fun remove(c: Context) = prefs(c).edit().remove("multiSince").apply()

    const val ADD_LINE = "Take one every day? Add it once and it counts daily."
    const val ON_LINE = "Counted every day · added once"
}

/** Free users can hide the Nutrients teaser; Profile brings it back. */
object NutrientsShown {
    private fun prefs(c: Context) = c.getSharedPreferences("plate_nutrients", Context.MODE_PRIVATE)
    val hidden = androidx.compose.runtime.mutableStateOf(false)
    fun load(c: Context) { hidden.value = prefs(c).getBoolean("hidden", false) }
    fun set(c: Context, hide: Boolean) { prefs(c).edit().putBoolean("hidden", hide).apply(); hidden.value = hide }
}
