package com.appdoon.deskday.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class ComplianceEngineTest {

    // Mon Jun 29 – Sun Jul 5, 2026.
    private val monday = LocalDate(2026, 6, 29)
    private val workingDays = setOf(1, 2, 3, 4, 5) // Mon–Fri
    private val policy: PolicyRule = PolicyRule.DaysPerWeek(2)

    private fun officeDay(date: LocalDate) =
        DaySummary(day = date, attendance = Attendance.OFFICE_DAY)

    private fun remoteDay(date: LocalDate) =
        DaySummary(day = date, attendance = Attendance.REMOTE_DAY)

    @Test
    fun requiredDaysClampsToWorkingDays() {
        assertEquals(2, ComplianceEngine.requiredDays(PolicyRule.DaysPerWeek(2), 5))
        assertEquals(3, ComplianceEngine.requiredDays(PolicyRule.DaysPerWeek(7), 3))
        assertEquals(0, ComplianceEngine.requiredDays(PolicyRule.DaysPerWeek(-1), 5))
    }

    @Test
    fun percentPolicyRoundsUp() {
        assertEquals(2, ComplianceEngine.requiredDays(PolicyRule.PercentOfWorkingDays(40), 5))
        assertEquals(3, ComplianceEngine.requiredDays(PolicyRule.PercentOfWorkingDays(41), 5))
        assertEquals(5, ComplianceEngine.requiredDays(PolicyRule.PercentOfWorkingDays(150), 5))
    }

    @Test
    fun metWhenRequirementSatisfied() {
        val summaries = listOf(officeDay(monday), officeDay(monday.plusDays(1)))
        val week = ComplianceEngine.week(
            containing = monday.plusDays(2), summaries = summaries,
            policy = policy, workingDays = workingDays, today = monday.plusDays(2),
        )
        assertEquals(ComplianceStatus.MET, week.status)
        assertEquals(2, week.officeDays)
        assertEquals(0, week.remainingRequired)
    }

    @Test
    fun onTrackEarlyInTheWeek() {
        val week = ComplianceEngine.week(
            containing = monday, summaries = listOf(remoteDay(monday)),
            policy = policy, workingDays = workingDays, today = monday,
        )
        assertEquals(ComplianceStatus.ON_TRACK, week.status)
        assertEquals(5, week.workingDaysRemaining) // Mon (not yet office) + Tue–Fri
    }

    @Test
    fun atRiskWhenRemainingDaysExactlyMatchRequirement() {
        // Thursday, nothing yet: only Thu + Fri remain for 2 required days.
        val thursday = monday.plusDays(3)
        val week = ComplianceEngine.week(
            containing = thursday, summaries = emptyList(),
            policy = policy, workingDays = workingDays, today = thursday,
        )
        assertEquals(ComplianceStatus.AT_RISK, week.status)
    }

    @Test
    fun missedWhenNoLongerAchievable() {
        // Friday, nothing yet: one remaining day, two required.
        val friday = monday.plusDays(4)
        val week = ComplianceEngine.week(
            containing = friday, summaries = emptyList(),
            policy = policy, workingDays = workingDays, today = friday,
        )
        assertEquals(ComplianceStatus.MISSED, week.status)
    }

    @Test
    fun pastWeekWithoutEnoughOfficeDaysIsMissed() {
        val week = ComplianceEngine.week(
            containing = monday, summaries = listOf(officeDay(monday)),
            policy = policy, workingDays = workingDays, today = monday.plusDays(14),
        )
        assertEquals(ComplianceStatus.MISSED, week.status)
    }

    @Test
    fun rangeStatsCountOfficeAndWorkingDays() {
        val summaries = listOf(officeDay(monday), officeDay(monday.plusDays(1)), remoteDay(monday.plusDays(2)))
        val (office, working) = ComplianceEngine.rangeStats(
            summaries, start = monday, endExclusive = monday.plusDays(7), workingDays = workingDays,
        )
        assertEquals(2, office)
        assertEquals(5, working)
    }
}
