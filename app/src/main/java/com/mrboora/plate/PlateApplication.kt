package com.mrboora.plate

import android.app.Application

/** Starts the crash catcher before anything else runs (screens, widgets, background checks). */
class PlateApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.mrboora.plate.data.CrashLog.install(this)
    }
}
