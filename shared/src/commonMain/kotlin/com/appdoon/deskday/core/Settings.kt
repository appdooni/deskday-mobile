package com.appdoon.deskday.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// MARK: Policy

@Serializable
sealed class PolicyRule {
    @Serializable
    @SerialName("daysPerWeek")
    data class DaysPerWeek(val days: Int) : PolicyRule()

    @Serializable
    @SerialName("percentOfWorkingDays")
    data class PercentOfWorkingDays(val percent: Int) : PolicyRule()

    val displayText: String
        get() = when (this) {
            is DaysPerWeek -> "$days office day${if (days == 1) "" else "s"} per week"
            is PercentOfWorkingDays -> "$percent% of working days in office"
        }
}

@Serializable
data class AttendanceRules(
    /**
     * Minimum minutes at an office-kind location for a day to count as an
     * Office Day. Shorter presence is reported as Partial Office.
     */
    val officeDayMinimumMinutes: Int = 240,
)

// MARK: Tracking window

/**
 * A phone — unlike a Mac — never sleeps when the workday ends, so DeskDay
 * only records presence inside a daily window. Outside it, the state is
 * OFFLINE, mirroring how sleep/shutdown closes the day on macOS. Minutes
 * are minutes-of-day in the device's local time zone.
 */
@Serializable
data class TrackingWindow(
    val enabled: Boolean = true,
    /** Default 06:00. */
    val startMinute: Int = 6 * 60,
    /** Default 21:00. */
    val endMinute: Int = 21 * 60,
) {
    fun contains(minuteOfDay: Int): Boolean {
        if (!enabled) return true
        return minuteOfDay in startMinute until endMinute
    }
}

// MARK: App settings

/**
 * All user configuration, persisted as a single JSON file so it can be
 * inspected, backed up, or deleted. Every field has a default so older
 * files keep working across upgrades.
 */
@Serializable
data class AppSettings(
    val profiles: List<LocationProfile> = emptyList(),
    val policy: PolicyRule = PolicyRule.DaysPerWeek(2),
    val policyEnabled: Boolean = true,
    /** ISO day-of-week numbers (1 = Monday … 7 = Sunday). Default Mon–Fri. */
    val workingDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val rules: AttendanceRules = AttendanceRules(),
    val trackingWindow: TrackingWindow = TrackingWindow(),
    /** Off by default: looking up the public IP requires one outbound request. */
    val publicIPEnabled: Boolean = false,
    val onboardingComplete: Boolean = false,
    /** 0 = keep history forever. */
    val retentionDays: Int = 0,
    val paused: Boolean = false,
)
