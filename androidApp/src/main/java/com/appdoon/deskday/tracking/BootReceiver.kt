package com.appdoon.deskday.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.appdoon.deskday.DeskDayApplication

/**
 * Geofences do not survive a reboot; re-register them and make sure the
 * periodic sampler is scheduled.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as DeskDayApplication
        app.graph.syncGeofences()
        SampleWorker.schedule(context)
    }
}
