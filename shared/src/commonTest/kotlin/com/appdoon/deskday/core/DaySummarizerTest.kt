package com.appdoon.deskday.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

class DaySummarizerTest {

    private val zone = TimeZone.of("Europe/Berlin")
    private val day = LocalDate(2026, 7, 1)
    private val office = LocationProfile(id = "office", name = "Office", kind = LocationKind.OFFICE)
    private val home = LocationProfile(id = "home", name = "Home", kind = LocationKind.HOME)
    private val profiles = listOf(office, home)
    private val rules = AttendanceRules(officeDayMinimumMinutes = 240)

    private fun at(hour: Int, minute: Int = 0): Instant =
        day.atTime(LocalTime(hour, minute)).toInstant(zone)

    private fun event(hour: Int, minute: Int, status: EventStatus, locationId: String? = null) =
        LocationEvent(timestamp = at(hour, minute), status = status, locationId = locationId)

    private fun endOfDay(): Instant = Dates.startOfDay(day.plusDays(1), zone)

    @Test
    fun typicalHybridDay() {
        val events = listOf(
            event(8, 15, EventStatus.LOCATED, "home"),
            event(9, 32, EventStatus.LOCATED, "office"),
            event(17, 45, EventStatus.LOCATED, "home"),
            event(19, 0, EventStatus.OFFLINE),
        )
        val summary = DaySummarizer.summarize(
            day, events, carryIn = null, profiles = profiles, rules = rules,
            now = endOfDay(), zone = zone,
        )
        assertEquals(Attendance.OFFICE_DAY, summary.attendance)
        // Office: 09:32 → 17:45 = 8h13m.
        assertEquals((8 * 60 + 13) * 60L, summary.totalsByLocation["office"])
        // Home: 08:15→09:32 + 17:45→19:00 = 1h17m + 1h15m.
        assertEquals((77 + 75) * 60L, summary.totalsByLocation["home"])
        assertEquals(at(8, 15), summary.firstSeen)
        assertEquals(at(19, 0), summary.lastSeen)
        assertEquals("home", summary.firstLocationId)
    }

    @Test
    fun carryInStatePersistsUntilFirstEvent() {
        val carry = LocationEvent(
            timestamp = at(0, 0) - 3600.seconds,
            status = EventStatus.LOCATED,
            locationId = "home",
        )
        val events = listOf(event(6, 0, EventStatus.OFFLINE))
        val summary = DaySummarizer.summarize(
            day, events, carryIn = carry, profiles = profiles, rules = rules,
            now = endOfDay(), zone = zone,
        )
        assertEquals(6 * 3600L, summary.totalsByLocation["home"])
        assertEquals(Attendance.REMOTE_DAY, summary.attendance)
    }

    @Test
    fun openDayClampsToNow() {
        val events = listOf(event(9, 0, EventStatus.LOCATED, "office"))
        val summary = DaySummarizer.summarize(
            day, events, carryIn = null, profiles = profiles, rules = rules,
            now = at(11, 0), zone = zone,
        )
        assertEquals(2 * 3600L, summary.totalsByLocation["office"])
        assertEquals(Attendance.PARTIAL_OFFICE, summary.attendance)
    }

    @Test
    fun shortOfficePresenceIsPartialOffice() {
        val events = listOf(
            event(12, 0, EventStatus.LOCATED, "office"),
            event(13, 0, EventStatus.OFFLINE),
        )
        val summary = DaySummarizer.summarize(
            day, events, carryIn = null, profiles = profiles, rules = rules,
            now = endOfDay(), zone = zone,
        )
        assertEquals(Attendance.PARTIAL_OFFICE, summary.attendance)
    }

    @Test
    fun unknownOnlyDayIsOther() {
        val events = listOf(
            event(9, 0, EventStatus.UNKNOWN),
            event(17, 0, EventStatus.OFFLINE),
        )
        val summary = DaySummarizer.summarize(
            day, events, carryIn = null, profiles = profiles, rules = rules,
            now = endOfDay(), zone = zone,
        )
        assertEquals(Attendance.OTHER_DAY, summary.attendance)
        assertEquals(8 * 3600L, summary.unknownSeconds)
    }

    @Test
    fun emptyDayHasNoData() {
        val summary = DaySummarizer.summarize(
            day, emptyList(), carryIn = null, profiles = profiles, rules = rules,
            now = endOfDay(), zone = zone,
        )
        assertEquals(Attendance.NO_DATA, summary.attendance)
        assertNull(summary.firstSeen)
        assertEquals(0, summary.totalsByLocation.size)
    }

    @Test
    fun pausedTimeIsNotCounted() {
        val events = listOf(
            event(9, 0, EventStatus.LOCATED, "office"),
            event(10, 0, EventStatus.PAUSED),
            event(15, 0, EventStatus.LOCATED, "office"),
            event(16, 0, EventStatus.OFFLINE),
        )
        val summary = DaySummarizer.summarize(
            day, events, carryIn = null, profiles = profiles, rules = rules,
            now = endOfDay(), zone = zone,
        )
        assertEquals(2 * 3600L, summary.totalsByLocation["office"])
    }

    @Test
    fun multiDaySummariesCarryStateAcrossMidnight() {
        val day2 = day.plusDays(1)
        val events = listOf(
            event(22, 0, EventStatus.LOCATED, "home"),
            LocationEvent(
                timestamp = day2.atTime(LocalTime(7, 0)).toInstant(zone),
                status = EventStatus.OFFLINE,
            ),
        )
        val summaries = DaySummarizer.summaries(
            start = day, endExclusive = day.plusDays(2),
            events = events, carryBefore = null, profiles = profiles, rules = rules,
            now = Dates.startOfDay(day.plusDays(2), zone), zone = zone,
        )
        assertEquals(2, summaries.size)
        assertEquals(2 * 3600L, summaries[0].totalsByLocation["home"])
        // Home persisted from 22:00 across midnight until 07:00.
        assertEquals(7 * 3600L, summaries[1].totalsByLocation["home"])
    }

    @Test
    fun futureDaysAreNotSummarized() {
        val summaries = DaySummarizer.summaries(
            start = day, endExclusive = day.plusDays(7),
            events = emptyList(), carryBefore = null, profiles = profiles, rules = rules,
            now = at(12, 0), zone = zone,
        )
        assertEquals(1, summaries.size)
    }
}
