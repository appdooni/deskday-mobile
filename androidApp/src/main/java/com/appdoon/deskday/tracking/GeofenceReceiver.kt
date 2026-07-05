package com.appdoon.deskday.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.appdoon.deskday.DeskDayApplication
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives geofence enter/exit transitions from Play services. The
 * transition itself is only a wake-up call — the controller re-samples all
 * signals and classifies from scratch, so a stray transition can't corrupt
 * the timeline.
 */
class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent)
        if (event == null || event.hasError()) return

        val app = context.applicationContext as DeskDayApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.graph.trackingController.sampleNow(trigger = "geofence")
            } finally {
                pending.finish()
            }
        }
    }
}
