package com.mrboora.plate.data

import android.content.Context
import android.os.Build
import java.io.File

/**
 * If Plate ever closes by itself, this keeps what went wrong (the error and where in the code),
 * so the next time Plate opens it can offer to email it. Nothing is sent unless the user taps Send.
 * It holds no diary, weight, photos or names: only the app version, the phone model, the screen
 * that was open, and the error itself.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    /** The screen that was open ("progress", "add/…"), for the report. */
    @Volatile var screen: String = ""

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Catcher) return
        Thread.setDefaultUncaughtExceptionHandler(Catcher(app, previous))
    }

    private class Catcher(val app: Context, val previous: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            runCatching { File(app.filesDir, FILE).writeText(report(app, t, e)) }
            previous?.uncaughtException(t, e)
        }
    }

    fun report(context: Context, t: Thread, e: Throwable): String {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val version = info?.let { "${it.versionName} (build ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(it)})" } ?: "?"
        return buildString {
            appendLine("Plate $version")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("When: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date())}")
            appendLine("Screen: ${screen.ifBlank { "?" }} · thread: ${t.name}")
            appendLine()
            append(e.stackTraceToString().take(12_000))
        }
    }

    /** The last crash, once; it's removed after being read. */
    fun take(context: Context): String? {
        val f = File(context.filesDir, FILE)
        if (!f.exists()) return null
        return runCatching { f.readText() }.getOrNull().also { f.delete() }
    }
}
