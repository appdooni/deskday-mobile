package com.appdoon.deskday.core

import kotlin.math.roundToInt
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

// MARK: Report model

/** Renderer-independent report: built once, rendered as CSV (or others later). */
data class Report(
    val title: String,
    val periodLabel: String,
    val generatedAt: Instant,
    /** Column order for per-location breakdowns. */
    val locations: List<LocationProfile>,
    val rows: List<Row>,
    val totalsByLocation: Map<String, Long>,
    val totalUnknown: Long,
    val officeDayCount: Int,
    val workingDayCount: Int,
    val complianceLine: String?,
) {
    data class Row(
        val date: LocalDate,
        val weekdayName: String,
        val firstSeen: Instant?,
        val lastSeen: Instant?,
        val byLocation: Map<String, Long>,
        val unknownSeconds: Long,
        val attendance: Attendance,
    ) {
        fun seconds(ofKind: LocationKind, profiles: List<LocationProfile>): Long =
            byLocation.entries.sumOf { (id, seconds) ->
                if (profiles.firstOrNull { it.id == id }?.kind == ofKind) seconds else 0L
            }
    }
}

// MARK: Builder

object ReportBuilder {

    fun build(
        summaries: List<DaySummary>,
        profiles: List<LocationProfile>,
        start: LocalDate,
        endExclusive: LocalDate,
        workingDays: Set<Int>,
        policyEnabled: Boolean,
        policy: PolicyRule,
        generatedAt: Instant = Clock.System.now(),
    ): Report {
        // Only include locations that actually appear, in settings order,
        // so reports stay compact.
        val usedIds = summaries.flatMap { it.totalsByLocation.keys }.toSet()
        val locations = profiles.filter { usedIds.contains(it.id) }

        val totals = mutableMapOf<String, Long>()
        var totalUnknown = 0L
        val rows = summaries.map { summary ->
            for ((id, seconds) in summary.totalsByLocation) {
                totals[id] = (totals[id] ?: 0) + seconds
            }
            totalUnknown += summary.unknownSeconds
            Report.Row(
                date = summary.day,
                weekdayName = Dates.weekdayShort(summary.day.dayOfWeek),
                firstSeen = summary.firstSeen,
                lastSeen = summary.lastSeen,
                byLocation = summary.totalsByLocation,
                unknownSeconds = summary.unknownSeconds,
                attendance = summary.attendance,
            )
        }

        val (officeDays, workingDayCount) =
            ComplianceEngine.rangeStats(summaries, start, endExclusive, workingDays)
        val complianceLine = if (policyEnabled && workingDayCount > 0) {
            val percent = (officeDays.toDouble() / workingDayCount * 100).roundToInt()
            "Office attendance: $officeDays of $workingDayCount " +
                "working days ($percent%) — policy: ${policy.displayText}"
        } else null

        val periodEnd = endExclusive.minusDays(1)
        val periodLabel = Dates.monthDayYear(start) + " – " +
            Dates.monthDayYear(if (periodEnd < start) start else periodEnd)

        return Report(
            title = "Attendance Report",
            periodLabel = periodLabel,
            generatedAt = generatedAt,
            locations = locations,
            rows = rows,
            totalsByLocation = totals,
            totalUnknown = totalUnknown,
            officeDayCount = officeDays,
            workingDayCount = workingDayCount,
            complianceLine = complianceLine,
        )
    }
}

// MARK: CSV

object CsvExporter {

    /**
     * Durations are decimal hours so spreadsheets can sum them directly.
     * [excelFriendly] adds a UTF-8 BOM and CRLF line endings so the file
     * opens correctly in Microsoft Excel.
     */
    fun csv(
        report: Report,
        zone: TimeZone = TimeZone.currentSystemDefault(),
        excelFriendly: Boolean = false,
    ): String {
        val newline = if (excelFriendly) "\r\n" else "\n"

        val header = buildList {
            addAll(listOf("Date", "Weekday", "First Seen", "Last Seen"))
            addAll(report.locations.map { "${it.name} (hours)" })
            addAll(listOf("Other (hours)", "Attendance"))
        }

        val lines = mutableListOf(header.joinToString(",") { escape(it) })

        for (row in report.rows) {
            val fields = buildList {
                add(row.date.toString())
                add(row.weekdayName)
                add(row.firstSeen?.let { Dates.hhmm(it, zone) } ?: "")
                add(row.lastSeen?.let { Dates.hhmm(it, zone) } ?: "")
                addAll(report.locations.map {
                    DurationFormat.decimalHours(row.byLocation[it.id] ?: 0)
                })
                add(DurationFormat.decimalHours(row.unknownSeconds))
                add(row.attendance.displayName)
            }
            lines.add(fields.joinToString(",") { escape(it) })
        }

        // Totals row.
        val totals = buildList {
            addAll(listOf("Total", "", "", ""))
            addAll(report.locations.map {
                DurationFormat.decimalHours(report.totalsByLocation[it.id] ?: 0)
            })
            add(DurationFormat.decimalHours(report.totalUnknown))
            add("${report.officeDayCount} office day${if (report.officeDayCount == 1) "" else "s"}")
        }
        lines.add(totals.joinToString(",") { escape(it) })

        report.complianceLine?.let {
            lines.add("")
            lines.add(escape(it))
        }

        val body = lines.joinToString(newline) + newline
        return if (excelFriendly) "\uFEFF$body" else body
    }

    internal fun escape(field: String): String =
        if (field.contains(',') || field.contains('"') || field.contains('\n')) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }
}
