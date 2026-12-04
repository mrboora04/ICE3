package com.mrboora.plate.data

import android.content.Context

/**
 * The weight you started at, kept apart from the weigh-ins. Weigh-ins are one per day, so logging
 * a weight on the day you set Plate up used to replace the start ("±0 kg since you started",
 * "0% to goal" in test 2.15.24). Set once, at setup.
 */
object StartWeight {
    private const val KEY = "start_kg"
    private fun prefs(c: Context) = c.getSharedPreferences("plate_start", Context.MODE_PRIVATE)

    fun get(c: Context): Float? = prefs(c).getFloat(KEY, Float.NaN).takeUnless { it.isNaN() }

    /** Erase all data. */
    fun clear(c: Context) = prefs(c).edit().clear().apply()

    fun setIfMissing(c: Context, kg: Float) {
        if (kg > 0f && get(c) == null) prefs(c).edit().putFloat(KEY, kg).apply()
    }
}
