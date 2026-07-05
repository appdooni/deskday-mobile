package com.appdoon.deskday.core

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.todayIn

enum class ComplianceStatus(val displayName: String) {
    /** Requirement already satisfied this week. */
    MET("Met"),

    /** Enough working days remain, with slack. */
    ON_TRACK("On Track"),

    /** Achievable only if every remaining working day is an office day. */
    AT_RISK("At Risk"),

    /** No longer achievable this week. */
    MISSED("Missed");
}

data class WeekCompliance(
    val weekStart: LocalDate,
    val requiredDays: Int,
    val officeDays: Int,
    val workingDaysTotal: Int,
    /**
     * Working days that could still become office days (includes today
     * unless today already counts).
     */
    val workingDaysRemaining: Int,
    val status: ComplianceStatus,
) {
    val remainingRequired: Int get() = max(0, requiredDays - officeDays)
}

object ComplianceEngine {

    fun requiredDays(policy: PolicyRule, workingDaysInWeek: Int): Int = when (policy) {
        is PolicyRule.DaysPerWeek -> max(0, min(policy.days, workingDaysInWeek))
        is PolicyRule.PercentOfWorkingDays -> {
            val clamped = max(0, min(100, policy.percent))
            ceil(clamped / 100.0 * workingDaysInWeek).toInt()
        }
    }

    /**
     * Compliance for the ISO week (Monday-start) containing [date].
     * [summaries] must cover the days of that week that have data
     * (missing days count as no-data).
     */
    fun week(
        containing: LocalDate,
        summaries: List<DaySummary>,
        policy: PolicyRule,
        workingDays: Set<Int>,
        today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    ): WeekCompliance {
        val weekStart = Dates.previousOrSameMonday(containing)
        val weekEnd = weekStart.plusDays(7)

        val byDay = summaries.associateBy { it.day }

        var workingDaysTotal = 0
        var workingDaysRemaining = 0
        var officeDays = 0

        var day = weekStart
        while (day < weekEnd) {
            val isOfficeDay = byDay[day]?.attendance == Attendance.OFFICE_DAY
            if (isOfficeDay) officeDays += 1
            if (workingDays.contains(day.dayOfWeek.isoDayNumber)) {
                workingDaysTotal += 1
                // A day can still become an office day if it is today (and
                // hasn't qualified yet) or lies in the future.
                if (day > today || (day == today && !isOfficeDay)) {
                    workingDaysRemaining += 1
                }
            }
            day = day.plusDays(1)
        }

        val required = requiredDays(policy, workingDaysTotal)
        val status = when {
            officeDays >= required -> ComplianceStatus.MET
            weekEnd <= today -> ComplianceStatus.MISSED
            officeDays + workingDaysRemaining > required -> ComplianceStatus.ON_TRACK
            officeDays + workingDaysRemaining == required -> ComplianceStatus.AT_RISK
            else -> ComplianceStatus.MISSED
        }

        return WeekCompliance(
            weekStart = weekStart,
            requiredDays = required,
            officeDays = officeDays,
            workingDaysTotal = workingDaysTotal,
            workingDaysRemaining = workingDaysRemaining,
            status = status,
        )
    }

    /**
     * Office-day count vs. working-day count over [start, endExclusive) —
     * used in report footers ("9 office days of 21 working days, 43%").
     */
    fun rangeStats(
        summaries: List<DaySummary>,
        start: LocalDate,
        endExclusive: LocalDate,
        workingDays: Set<Int>,
    ): Pair<Int, Int> {
        val officeDays = summaries.count { it.attendance == Attendance.OFFICE_DAY }
        var workingDayCount = 0
        var day = start
        while (day < endExclusive) {
            if (workingDays.contains(day.dayOfWeek.isoDayNumber)) workingDayCount += 1
            day = day.plusDays(1)
        }
        return officeDays to workingDayCount
    }
}
