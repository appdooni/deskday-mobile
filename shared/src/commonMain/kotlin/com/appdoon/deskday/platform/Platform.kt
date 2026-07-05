package com.appdoon.deskday.platform

import com.appdoon.deskday.core.LocationProfile
import com.appdoon.deskday.core.SignalSnapshot

/**
 * Everything the shared app needs from the host platform. Android wires
 * these up in the Application class; iOS in `MainViewController()`.
 */
interface PlatformDeps {
    /** "Android" or "iOS" — shown on the About card. */
    val platformName: String

    /** Absolute path of the app's private data directory. */
    val dataDirPath: String

    val files: FileStore
    val signals: SignalSource
    val geofences: GeofenceRegistrar
    val share: ShareService
    val permissions: LocationPermissions
}

/** Minimal text-file persistence; paths are absolute. */
interface FileStore {
    fun readText(path: String): String?
    fun writeText(path: String, content: String)
    fun delete(path: String)
}

/** Captures a [SignalSnapshot] from whatever the granted permissions allow. */
interface SignalSource {
    suspend fun collect(includePublicIP: Boolean): SignalSnapshot
}

/**
 * Keeps OS-level geofences in sync with the user's named locations, so
 * arriving at or leaving a place wakes the app for a sample even when it
 * isn't running (Play services geofencing / CoreLocation region monitoring).
 */
interface GeofenceRegistrar {
    fun sync(profiles: List<LocationProfile>)
}

/** Presents the platform share sheet for an exported CSV report. */
interface ShareService {
    fun shareCsv(fileName: String, content: String)
}

/** Requests (background) location permission during onboarding. */
interface LocationPermissions {
    fun requestLocationPermissions(onComplete: () -> Unit)
}
