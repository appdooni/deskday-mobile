package com.appdoon.deskday.core

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Builds a per-day summary from the event timeline.
 *
 * Events are state changes; the state persists until the next event.
 * [carryIn] is the last event before the day started, establishing the
 * state at midnight (normally OFFLINE, because the tracking window closes
 * the evening before). Open-ended days (today) are clamped to `now`.
 */
object DaySummarizer {

    fun summarize(
        day: LocalDate,
        events: List<LocationEvent>,
        carryIn: LocationEvent?,
        profiles: List<LocationProfile>,
        rules: AttendanceRules,
        now: Instant = Clock.System.now(),
        zone: TimeZone = TimeZone.currentSystemDefault(),
    ): DaySummary {
        val dayStart = Dates.startOfDay(day, zone)
        val dayEnd = Dates.startOfDay(day.plusDays(1), zone)
        val clampEnd = if (now < dayEnd) now else dayEnd
        if (clampEnd <= dayStart) return DaySummary(day)

        // Walk events, emitting a segment for each stretch of constant state.
        val segments = mutableListOf<DaySegment>()
        var cursor = dayStart
        var status = carryIn?.status ?: EventStatus.OFFLINE
        var locationId = carryIn?.locationId

        val dayEvents = events
            .filter { it.timestamp >= dayStart && it.timestamp < dayEnd }
            .sortedBy { it.timestamp }

        for (event in dayEvents) {
            if (event.timestamp >= clampEnd) break
            if (event.timestamp > cursor) {
                segments.add(DaySegment(cursor, event.timestamp, status, locationId))
            }
            status = event.status
            locationId = event.locationId
            if (event.timestamp > cursor) cursor = event.timestamp
        }
        if (cursor < clampEnd) {
            segments.add(DaySegment(cursor, clampEnd, status, locationId))
        }
        val finalSegments = segments.filter { it.durationSeconds > 0 }

        // Totals and first/last presence.
        val totals = mutableMapOf<String, Long>()
        var unknownSeconds = 0L
        var firstSeen: Instant? = null
        var lastSeen: Instant? = null
        var firstLocationId: String? = null
        var lastLocationId: String? = null

        for (segment in finalSegments) {
            when (segment.status) {
                EventStatus.LOCATED -> segment.locationId?.let {
                    totals[it] = (totals[it] ?: 0) + segment.durationSeconds
                }
                EventStatus.UNKNOWN -> unknownSeconds += segment.durationSeconds
                EventStatus.OFFLINE, EventStatus.PAUSED -> continue
            }
            if (firstSeen == null) {
                firstSeen = segment.start
                firstLocationId = segment.locationId
            }
            lastSeen = segment.end
            lastLocationId = segment.locationId
        }

        // Attendance classification.
        val officeSeconds = totals.entries.sumOf { (id, seconds) ->
            if (profiles.firstOrNull { it.id == id }?.kind == LocationKind.OFFICE) seconds else 0L
        }
        val knownSeconds = totals.values.sum()

        val attendance = when {
            officeSeconds >= rules.officeDayMinimumMinutes * 60L -> Attendance.OFFICE_DAY
            officeSeconds > 0 -> Attendance.PARTIAL_OFFICE
            knownSeconds > 0 -> Attendance.REMOTE_DAY
            unknownSeconds > 0 -> Attendance.OTHER_DAY
            else -> Attendance.NO_DATA
        }

        return DaySummary(
            day = day,
            segments = finalSegments,
            totalsByLocation = totals,
            unknownSeconds = unknownSeconds,
            firstSeen = firstSeen,
            lastSeen = lastSeen,
            firstLocationId = firstLocationId,
            lastLocationId = lastLocationId,
            attendance = attendance,
        )
    }

    /**
     * Summarizes every day in [start, endExclusive) — clamped to today —
     * from a flat list of events. [carryBefore] is the last event before
     * the range.
     */
    fun summaries(
        start: LocalDate,
        endExclusive: LocalDate,
        events: List<LocationEvent>,
        carryBefore: LocationEvent?,
        profiles: List<LocationProfile>,
        rules: AttendanceRules,
        now: Instant = Clock.System.now(),
        zone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<DaySummary> {
        val result = mutableListOf<DaySummary>()
        val today = now.toLocalDateTime(zone).date
        var day = start
        var carry = carryBefore
        val sorted = events.sortedBy { it.timestamp }

        while (day < endExclusive && day <= today) {
            val dayStart = Dates.startOfDay(day, zone)
            val dayEnd = Dates.startOfDay(day.plusDays(1), zone)
            val dayEvents = sorted.filter { it.timestamp >= dayStart && it.timestamp < dayEnd }
            result.add(
                summarize(day, dayEvents, carry, profiles, rules, now, zone)
            )
            dayEvents.lastOrNull()?.let { carry = it }
            day = day.plusDays(1)
        }
        return result
    }
}
