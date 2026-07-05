package com.appdoon.deskday

import android.app.Application
import com.appdoon.deskday.platform.AndroidDeps
import com.appdoon.deskday.tracking.SampleWorker

/** Builds the shared object graph with the Android platform wiring. */
class DeskDayApplication : Application() {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(AndroidDeps(this))
        if (graph.settingsStore.current.onboardingComplete) {
            SampleWorker.schedule(this)
            graph.syncGeofences()
        }
    }
}
