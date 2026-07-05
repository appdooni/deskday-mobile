package com.appdoon.deskday.platform

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.appdoon.deskday.core.LocationProfile
import com.appdoon.deskday.tracking.GeofenceReceiver
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/**
 * Keeps the OS-level geofences in sync with the user's named locations.
 * Geofence transitions are delivered to [GeofenceReceiver] even when the
 * app process is dead — this is the backbone of battery-friendly,
 * service-free tracking on Android.
 */
class AndroidGeofences(private val context: Context) : GeofenceRegistrar {

    private val client = LocationServices.getGeofencingClient(context)

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    private fun hasPermissions(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val background = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        return fine && background
    }

    /** Replaces all registered geofences with the given profiles'. */
    @SuppressLint("MissingPermission")
    override fun sync(profiles: List<LocationProfile>) {
        if (!hasPermissions()) return
        client.removeGeofences(pendingIntent)

        val geofences = profiles.filter { it.hasGeofence }.map { profile ->
            Geofence.Builder()
                .setRequestId(profile.id)
                .setCircularRegion(
                    profile.latitude!!,
                    profile.longitude!!,
                    profile.radiusMeters.toFloat().coerceAtLeast(100f),
                )
                .setTransitionTypes(
                    Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT,
                )
                // Debounce brief GPS wobble at the fence edge.
                .setNotificationResponsiveness(2 * 60 * 1000)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .build()
        }
        if (geofences.isEmpty()) return

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofences(geofences)
            .build()
        client.addGeofences(request, pendingIntent)
    }
}
