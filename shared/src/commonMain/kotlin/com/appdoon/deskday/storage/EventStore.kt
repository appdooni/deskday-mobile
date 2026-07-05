package com.appdoon.deskday.storage

import com.appdoon.deskday.core.LocationEvent
import com.appdoon.deskday.platform.FileStore
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The event timeline: append-only state changes, mirroring the macOS
 * storage design. Sessions, day summaries, and reports are all derived at
 * read time — there is no denormalized state to migrate or corrupt.
 *
 * Events are state *changes* (a handful per day), so the whole timeline is
 * held in memory and persisted as one JSON file — no SQL dependency, and
 * the same code runs on Android and iOS.
 */
class EventStore(private val files: FileStore, dataDirPath: String) {

    private val path = "$dataDirPath/events.json"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(LocationEvent.serializer())

    private var events: MutableList<LocationEvent> = load()
    private var nextId: Long = (events.maxOfOrNull { it.id } ?: 0L) + 1

    private fun load(): MutableList<LocationEvent> = try {
        files.readText(path)
            ?.let { json.decodeFromString(serializer, it).sortedBy { e -> e.timestamp } }
            ?.toMutableList()
            ?: mutableListOf()
    } catch (_: Exception) {
        mutableListOf()
    }

    private fun persist() {
        files.writeText(path, json.encodeToString(serializer, events))
    }

    /**
     * Appends an event unless it repeats the current state (same status and
     * location as the latest event), keeping the timeline minimal.
     * Returns true when the event was recorded.
     */
    fun append(event: LocationEvent): Boolean {
        val last = events.lastOrNull()
        if (last != null && last.status == event.status && last.locationId == event.locationId) {
            return false
        }
        events.add(event.copy(id = nextId++))
        events.sortBy { it.timestamp }
        persist()
        return true
    }

    fun lastEvent(): LocationEvent? = events.lastOrNull()

    /** The most recent event strictly before [instant] — the carry-in state. */
    fun lastEventBefore(instant: Instant): LocationEvent? =
        events.lastOrNull { it.timestamp < instant }

    /** Events with `from <= ts < to`, ascending. */
    fun events(from: Instant, to: Instant): List<LocationEvent> =
        events.filter { it.timestamp >= from && it.timestamp < to }

    /** Deletes events older than [days] days. No-op when days <= 0. */
    fun prune(days: Int, now: Instant = Clock.System.now()) {
        if (days <= 0) return
        val cutoff = now - days.days
        if (events.removeAll { it.timestamp < cutoff }) persist()
    }

    fun deleteAll() {
        events.clear()
        persist()
    }
}
