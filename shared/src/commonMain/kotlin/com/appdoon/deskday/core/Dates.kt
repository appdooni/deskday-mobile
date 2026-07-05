package com.appdoon.deskday.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Small date helpers on top of kotlinx-datetime, replacing the java.time
 * conveniences the Android-only code base used (TemporalAdjusters,
 * DateTimeFormatter, Locale display names). All names are English — the
 * report format is deliberately locale-independent.
 */
object Dates {

    private val monthShort = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    private val weekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    private val weekdayNarrow = listOf("M", "T", "W", "T", "F", "S", "S")

    fun weekdayShort(day: DayOfWeek): String = weekdayShort[day.isoDayNumber - 1]

    fun weekdayNarrow(day: DayOfWeek): String = weekdayNarrow[day.isoDayNumber - 1]

    /** "Jul 5, 2026" */
    fun monthDayYear(date: LocalDate): String =
        "${monthShort[date.monthNumber - 1]} ${date.dayOfMonth}, ${date.year}"

    /** "Sun, Jul 5" */
    fun weekdayMonthDay(date: LocalDate): String =
        "${weekdayShort(date.dayOfWeek)}, ${monthShort[date.monthNumber - 1]} ${date.dayOfMonth}"

    /** "08:15" in the given zone. */
    fun hhmm(instant: Instant, zone: TimeZone): String {
        val time = instant.toLocalDateTime(zone).time
        return "${two(time.hour)}:${two(time.minute)}"
    }

    fun two(n: Int): String = n.toString().padStart(2, '0')

    /** The Monday of the ISO week containing [date]. */
    fun previousOrSameMonday(date: LocalDate): LocalDate =
        date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

    fun startOfDay(date: LocalDate, zone: TimeZone): Instant = date.atStartOfDayIn(zone)

    /** First day of the month containing [date]. */
    fun firstOfMonth(date: LocalDate): LocalDate = LocalDate(date.year, date.month, 1)
}

fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)
fun LocalDate.minusDays(days: Int): LocalDate = minus(days, DateTimeUnit.DAY)
fun LocalDate.plusMonths(months: Int): LocalDate = plus(months, DateTimeUnit.MONTH)
fun LocalDate.minusMonths(months: Int): LocalDate = minus(months, DateTimeUnit.MONTH)
fun LocalDate.minusWeeks(weeks: Int): LocalDate = minus(weeks * 7, DateTimeUnit.DAY)
