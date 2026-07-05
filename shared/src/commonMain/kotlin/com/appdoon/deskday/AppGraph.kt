package com.appdoon.deskday

import com.appdoon.deskday.platform.PlatformDeps
import com.appdoon.deskday.storage.EventStore
import com.appdoon.deskday.storage.SettingsStore
import com.appdoon.deskday.tracking.TrackingController

/**
 * Composition root. DeskDay has no dependency-injection framework — the
 * object graph is a handful of classes built from the platform's [deps].
 */
class AppGraph(val deps: PlatformDeps) {

    val settingsStore = SettingsStore(deps.files, deps.dataDirPath)
    val eventStore = EventStore(deps.files, deps.dataDirPath)
    val trackingController = TrackingController(
        settingsStore = settingsStore,
        eventStore = eventStore,
        collector = deps.signals,
    )

    /** Registers geofences for the current profiles (call after changes). */
    fun syncGeofences() {
        deps.geofences.sync(settingsStore.current.profiles)
    }
}
