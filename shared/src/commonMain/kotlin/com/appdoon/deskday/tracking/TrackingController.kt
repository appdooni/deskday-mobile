package com.appdoon.deskday.tracking

import com.appdoon.deskday.core.Classifier
import com.appdoon.deskday.core.EventStatus
import com.appdoon.deskday.core.LocationEvent
import com.appdoon.deskday.core.SignalSnapshot
import com.appdoon.deskday.platform.SignalSource
import com.appdoon.deskday.storage.EventStore
import com.appdoon.deskday.storage.SettingsStore
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The product loop: detect → classify → record. Called from geofence
 * transitions, the periodic sampler, and app-open refreshes; the store
 * dedupes repeated states so the trigger cadence doesn't matter.
 */
class TrackingController(
    private val settingsStore: SettingsStore,
    private val eventStore: EventStore,
    private val collector: SignalSource,
) {

    /** Captures a snapshot, classifies it, and records the resulting state. */
    suspend fun sampleNow(trigger: String, now: Instant = Clock.System.now()): LocationEvent? {
        val settings = settingsStore.current

        if (settings.paused) {
            return record(
                LocationEvent(timestamp = now, status = EventStatus.PAUSED, trigger = trigger),
            )
        }

        // Outside the tracking window the phone is with the user but the
        // workday is over — recorded as offline, like sleep on macOS.
        val time = now.toLocalDateTime(TimeZone.currentSystemDefault()).time
        val minuteOfDay = time.hour * 60 + time.minute
        if (!settings.trackingWindow.contains(minuteOfDay)) {
            return record(
                LocationEvent(timestamp = now, status = EventStatus.OFFLINE, trigger = trigger),
            )
        }

        val snapshot = collector.collect(includePublicIP = settings.publicIPEnabled)
        val result = Classifier.classify(snapshot, settings.profiles)
        val event = LocationEvent(
            timestamp = now,
            status = result.status,
            locationId = result.locationId,
            ssid = snapshot.ssid,
            subnet = snapshot.subnet,
            interfaceType = snapshot.interfaceType,
            trigger = trigger,
            vpnActive = snapshot.vpnActive,
        )
        eventStore.prune(settings.retentionDays, now)
        return record(event)
    }

    /** Captures the current snapshot without recording — for the UI. */
    suspend fun currentSnapshot(): SignalSnapshot =
        collector.collect(includePublicIP = settingsStore.current.publicIPEnabled)

    private fun record(event: LocationEvent): LocationEvent? =
        if (eventStore.append(event)) event else null
}
