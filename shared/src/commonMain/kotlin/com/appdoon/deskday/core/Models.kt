package com.appdoon.deskday.core

import kotlin.math.roundToLong
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

// MARK: Location kinds

/**
 * Semantic category of a named location. Attendance rules key off this
 * (only [OFFICE] counts toward office-attendance policies).
 */
@Serializable
enum class LocationKind(val displayName: String) {
    OFFICE("Office"),
    HOME("Home"),
    CLIENT("Client Site"),
    COWORKING("Co-working"),
    TRAVEL("Travel"),
    OTHER("Other");
}

// MARK: Location profiles

/**
 * A user-named location ("Home", "Office") described by the signals that
 * identify it. The primary mobile signal is a geofence — a circle around
 * the place — with Wi-Fi fingerprints as corroboration. All signals are
 * optional; any single match is enough to classify.
 */
@Serializable
data class LocationProfile(
    val id: String,
    val name: String,
    val kind: LocationKind,
    /** Geofence center. Null when the location has no geofence. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** Geofence radius in meters. */
    val radiusMeters: Double = 150.0,
    /** Wi-Fi network names. */
    val ssids: List<String> = emptyList(),
    /** Wi-Fi access-point hardware addresses (normalized, lowercase). */
    val bssids: List<String> = emptyList(),
    /** Local IPv4 networks in CIDR form, e.g. "10.20.0.0/16". */
    val subnets: List<String> = emptyList(),
    /** Known egress IPs (optional, off-by-default signal). */
    val publicIPs: List<String> = emptyList(),
) {
    val hasGeofence: Boolean get() = latitude != null && longitude != null

    val fingerprintCount: Int
        get() = (if (hasGeofence) 1 else 0) +
            ssids.size + bssids.size + subnets.size + publicIPs.size
}

// MARK: Network / position signals

/**
 * A point-in-time capture of every signal DeskDay can observe with the
 * permissions the user has granted. Every field is optional; the classifier
 * degrades gracefully.
 */
data class SignalSnapshot(
    val ssid: String? = null,
    val bssid: String? = null,
    /** CIDR of the local network, e.g. "192.168.1.0/24". */
    val subnet: String? = null,
    val publicIP: String? = null,
    /** Last known device position, if location permission is granted. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** Position accuracy radius in meters. */
    val accuracyMeters: Double? = null,
    /** How old the position fix is, in seconds. Stale fixes score lower. */
    val positionAgeSeconds: Long = 0,
    /** "wifi", "cellular", or "other". */
    val interfaceType: String? = null,
    val vpnActive: Boolean = false,
    val isOnline: Boolean = false,
) {
    val hasPosition: Boolean get() = latitude != null && longitude != null
}

// MARK: Events

@Serializable
enum class EventStatus(val raw: String) {
    /** Matched a named location. */
    LOCATED("located"),

    /** Signals available, but no named location matched. */
    UNKNOWN("unknown"),

    /** Outside the tracking window, no signals, or device idle. */
    OFFLINE("offline"),

    /** User paused tracking. */
    PAUSED("paused");

    companion object {
        fun fromRaw(raw: String): EventStatus =
            entries.firstOrNull { it.raw == raw } ?: OFFLINE
    }
}

/**
 * One entry in the timeline: "state changed to X at time T".
 * State is assumed to persist until the next event.
 */
@Serializable
data class LocationEvent(
    val id: Long = 0,
    val timestamp: Instant,
    val status: EventStatus,
    val locationId: String? = null,
    /** Signal snapshot columns kept for audit/debugging. */
    val ssid: String? = null,
    val subnet: String? = null,
    val interfaceType: String? = null,
    /** Which detector produced the event: "geofence", "sample", "manual". */
    val trigger: String? = null,
    val vpnActive: Boolean = false,
)

// MARK: Day summaries

@Serializable
enum class Attendance(val displayName: String) {
    OFFICE_DAY("Office Day"),
    PARTIAL_OFFICE("Partial Office"),
    REMOTE_DAY("Remote Day"),
    OTHER_DAY("Other"),
    NO_DATA("No Data");
}

/** A contiguous stretch of one state within a single day. */
data class DaySegment(
    val start: Instant,
    val end: Instant,
    val status: EventStatus,
    val locationId: String?,
) {
    val durationSeconds: Long get() = (end - start).inWholeSeconds
}

data class DaySummary(
    val day: LocalDate,
    val segments: List<DaySegment> = emptyList(),
    val totalsByLocation: Map<String, Long> = emptyMap(),
    /** Seconds spent on signals that matched no named location. */
    val unknownSeconds: Long = 0,
    val firstSeen: Instant? = null,
    val lastSeen: Instant? = null,
    val firstLocationId: String? = null,
    val lastLocationId: String? = null,
    val attendance: Attendance = Attendance.NO_DATA,
) {
    /** Total seconds spent at locations of the given kind. */
    fun seconds(ofKind: LocationKind, profiles: List<LocationProfile>): Long =
        totalsByLocation.entries.sumOf { (id, seconds) ->
            if (profiles.firstOrNull { it.id == id }?.kind == ofKind) seconds else 0L
        }

    val totalTrackedSeconds: Long
        get() = totalsByLocation.values.sum() + unknownSeconds
}

// MARK: Formatting

object DurationFormat {
    /** "7h 42m", "18m", "0m" */
    fun hm(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    /** Decimal hours with 2 fraction digits, e.g. "7.70" — for spreadsheets. */
    fun decimalHours(seconds: Long): String {
        val hundredths = (seconds / 3600.0 * 100).roundToLong()
        return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
    }
}
