package com.appdoon.deskday

import com.appdoon.deskday.core.LocationProfile
import com.appdoon.deskday.core.SignalSnapshot
import com.appdoon.deskday.platform.FileStore
import com.appdoon.deskday.platform.GeofenceRegistrar
import com.appdoon.deskday.platform.LocationPermissions
import com.appdoon.deskday.platform.PlatformDeps
import com.appdoon.deskday.platform.ShareService
import com.appdoon.deskday.platform.SignalSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import platform.CoreLocation.CLCircularRegion
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.CLRegion
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.darwin.NSObject

/**
 * iOS wiring of the shared app. Detection is position-first: CoreLocation
 * region monitoring wakes the app on arrival/departure (the counterpart of
 * Play services geofencing), and the last known position feeds the
 * classifier. Wi-Fi identifiers are not available to normal iOS apps, so
 * those signals stay null and the geofence carries the classification.
 */
@OptIn(ExperimentalForeignApi::class)
class IosDeps : PlatformDeps {

    override val platformName: String = "iOS"

    override val dataDirPath: String =
        NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
            .first() as String

    override val files: FileStore = IosFileStore()
    override val signals: SignalSource = IosSignalSource()
    override val geofences: GeofenceRegistrar = IosGeofences()
    override val share: ShareService = IosShare()
    override val permissions: LocationPermissions = IosPermissions()
}

@OptIn(ExperimentalForeignApi::class)
private class IosFileStore : FileStore {
    override fun readText(path: String): String? =
        NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)

    override fun writeText(path: String, content: String) {
        @Suppress("CAST_NEVER_SUCCEEDS")
        (content as NSString).writeToFile(path, true, NSUTF8StringEncoding, null)
    }

    override fun delete(path: String) {
        NSFileManager.defaultManager.removeItemAtPath(path, null)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosSignalSource : SignalSource {

    private val manager = CLLocationManager()

    override suspend fun collect(includePublicIP: Boolean): SignalSnapshot {
        val location = manager.location
        val (latitude, longitude) = location?.coordinate?.useContents { latitude to longitude }
            ?: (null to null)
        val ageSeconds = location?.timestamp?.let { ts ->
            (Clock.System.now().toEpochMilliseconds() / 1000.0 - ts.timeIntervalSince1970)
                .toLong().coerceAtLeast(0)
        } ?: 0
        return SignalSnapshot(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = location?.horizontalAccuracy,
            positionAgeSeconds = ageSeconds,
            // Network fingerprints are unavailable to third-party iOS apps;
            // classification rides on the position signal.
            isOnline = true,
        )
    }
}

/**
 * Region-monitoring transitions arrive here even after the app was
 * relaunched in the background; each one triggers a fresh sample, exactly
 * like the Android geofence receiver.
 */
@OptIn(ExperimentalForeignApi::class)
class IosGeofences : GeofenceRegistrar {

    private val manager = CLLocationManager()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        @ObjCSignatureOverride
        override fun locationManager(manager: CLLocationManager, didEnterRegion: CLRegion) {
            sample()
        }

        @ObjCSignatureOverride
        override fun locationManager(manager: CLLocationManager, didExitRegion: CLRegion) {
            sample()
        }
    }

    init {
        manager.delegate = delegate
    }

    private fun sample() {
        scope.launch { IosApp.graph.trackingController.sampleNow(trigger = "geofence") }
    }

    override fun sync(profiles: List<LocationProfile>) {
        manager.monitoredRegions.forEach { region ->
            (region as? CLRegion)?.let { manager.stopMonitoringForRegion(it) }
        }
        profiles.filter { it.hasGeofence }.forEach { profile ->
            val region = CLCircularRegion(
                center = CLLocationCoordinate2DMake(profile.latitude!!, profile.longitude!!),
                radius = profile.radiusMeters.coerceAtLeast(100.0),
                identifier = profile.id,
            )
            region.notifyOnEntry = true
            region.notifyOnExit = true
            manager.startMonitoringForRegion(region)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosShare : ShareService {
    override fun shareCsv(fileName: String, content: String) {
        val path = NSTemporaryDirectory() + fileName
        @Suppress("CAST_NEVER_SUCCEEDS")
        (content as NSString).writeToFile(path, true, NSUTF8StringEncoding, null)
        val url = NSURL.fileURLWithPath(path)
        val controller = UIActivityViewController(
            activityItems = listOf(url),
            applicationActivities = null,
        )
        UIApplication.sharedApplication.keyWindow?.rootViewController
            ?.presentViewController(controller, animated = true, completion = null)
    }
}

private class IosPermissions : LocationPermissions {
    private val manager = CLLocationManager()

    override fun requestLocationPermissions(onComplete: () -> Unit) {
        // "Always" authorization enables region monitoring while the app is
        // closed. iOS shows its dialogs asynchronously; onboarding advances
        // immediately and works with whatever the user grants.
        manager.requestWhenInUseAuthorization()
        manager.requestAlwaysAuthorization()
        onComplete()
    }
}
