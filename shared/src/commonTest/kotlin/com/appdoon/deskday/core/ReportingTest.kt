package com.appdoon.deskday.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

class ReportingTest {

    private val zone = TimeZone.of("Europe/Berlin")
    private val monday = LocalDate(2026, 6, 29)
    private val office = LocationProfile(id = "office", name = "Office", kind = LocationKind.OFFICE)
    private val home = LocationProfile(id = "home", name = "Home", kind = LocationKind.HOME)

    private fun buildReport(): Report {
        val summaries = listOf(
            DaySummary(
                day = monday,
                totalsByLocation = mapOf("office" to 7 * 3600L + 42 * 60, "home" to 4680L),
                firstSeen = monday.atTime(LocalTime(8, 15)).toInstant(zone),
                lastSeen = monday.atTime(LocalTime(17, 45)).toInstant(zone),
                attendance = Attendance.OFFICE_DAY,
            ),
            DaySummary(
                day = monday.plusDays(1),
                totalsByLocation = mapOf("home" to 8 * 3600L),
                attendance = Attendance.REMOTE_DAY,
            ),
        )
        return ReportBuilder.build(
            summaries = summaries,
            profiles = listOf(office, home),
            start = monday,
            endExclusive = monday.plusDays(7),
            workingDays = setOf(1, 2, 3, 4, 5),
            policyEnabled = true,
            policy = PolicyRule.DaysPerWeek(2),
            generatedAt = Instant.parse("2026-07-05T12:00:00Z"),
        )
    }

    @Test
    fun reportAggregatesTotalsAndCompliance() {
        val report = buildReport()
        assertEquals(2, report.rows.size)
        assertEquals(2, report.locations.size)
        assertEquals(7 * 3600L + 42 * 60, report.totalsByLocation["office"])
        assertEquals(4680L + 8 * 3600, report.totalsByLocation["home"])
        assertEquals(1, report.officeDayCount)
        assertEquals(5, report.workingDayCount)
        assertTrue(report.complianceLine!!.contains("1 of 5 working days (20%)"))
    }

    @Test
    fun unusedLocationsAreExcludedFromColumns() {
        val report = buildReport()
        val summariesHomeOnly = listOf(
            DaySummary(day = monday, totalsByLocation = mapOf("home" to 3600L), attendance = Attendance.REMOTE_DAY),
        )
        val homeOnly = ReportBuilder.build(
            summaries = summariesHomeOnly,
            profiles = listOf(office, home),
            start = monday, endExclusive = monday.plusDays(1),
            workingDays = setOf(1, 2, 3, 4, 5),
            policyEnabled = false, policy = PolicyRule.DaysPerWeek(2),
        )
        assertEquals(listOf("home"), homeOnly.locations.map { it.id })
        assertEquals(2, report.locations.size)
    }

    @Test
    fun csvHasHeaderRowsTotalsAndComplianceFooter() {
        val csv = CsvExporter.csv(buildReport(), zone = zone)
        val lines = csv.trimEnd().split("\n")
        assertEquals("Date,Weekday,First Seen,Last Seen,Office (hours),Home (hours),Other (hours),Attendance", lines[0])
        assertEquals("2026-06-29,Mon,08:15,17:45,7.70,1.30,0.00,Office Day", lines[1])
        assertEquals("2026-06-30,Tue,,,0.00,8.00,0.00,Remote Day", lines[2])
        assertTrue(lines[3].startsWith("Total,,,,7.70,9.30,0.00,1 office day"))
        assertTrue(lines.last().contains("Office attendance"))
    }

    @Test
    fun excelVariantAddsBomAndCrlf() {
        val csv = CsvExporter.csv(buildReport(), zone = zone, excelFriendly = true)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\r\n"))
    }

    @Test
    fun csvEscapingQuotesCommasAndDoublesQuotes() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
    }
}
