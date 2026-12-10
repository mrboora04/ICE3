package com.mrboora.plate.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Notifications are asked for only in the moment they're useful, with Plate's own one-line
 * reason first; Android's prompt shows only after "Yes". "Not now" is remembered per spot
 * (a request, the selfie reminder, updates), and that spot never asks again.
 */
object NotifyAsk {
    private const val PREFS = "plate_notify_ask"

    /** Notifications aren't allowed yet (Android 13 and newer ask; older phones allow them). */
    fun needed(c: Context): Boolean = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun declined(c: Context, spot: String): Boolean = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(spot, false)

    fun decline(c: Context, spot: String) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(spot, true).apply()
}
