package com.appdoon.deskday.core

data class ClassificationResult(
    val status: EventStatus,
    val locationId: String? = null,
    val score: Int = 0,
)

/**
 * Matches a signal snapshot against the user's named locations.
 *
 * The Android strategy differs from the macOS one: the strongest signal is
 * *position* — being inside a location's geofence — because Android delivers
 * geofence transitions even when the app is not running, and because router
 * hardware addresses (the macOS fallback) are not readable by apps since
 * Android 10. Wi-Fi name/BSSID corroborate or substitute when the user
 * declines location permission; subnet and public IP are weak extra signals.
 * The highest-scoring profile above a minimum threshold wins.
 */
object Classifier {
    const val GEOFENCE_WEIGHT = 100
    const val SSID_WEIGHT = 90
    const val BSSID_WEIGHT = 85
    const val SUBNET_WEIGHT = 40
    const val PUBLIC_IP_WEIGHT = 30

    /**
     * A profile must reach at least this score to match. A subnet match
     * alone (40) is enough — subnets are only stored when the user
     * explicitly assigns a network.
     */
    const val MATCH_THRESHOLD = 40

    /** Position fixes older than this cannot claim the geofence weight. */
    const val MAX_POSITION_AGE_SECONDS = 20L * 60

    fun classify(
        snapshot: SignalSnapshot,
        profiles: List<LocationProfile>,
    ): ClassificationResult {
        // Unlike a Mac, a phone with no connectivity is still somewhere —
        // a fresh position fix alone can classify. Offline is only reported
        // when there is neither connectivity nor a usable position.
        val positionUsable = snapshot.hasPosition &&
            snapshot.positionAgeSeconds <= MAX_POSITION_AGE_SECONDS
        if (!snapshot.isOnline && !positionUsable) {
            return ClassificationResult(EventStatus.OFFLINE)
        }

        var bestId: String? = null
        var bestScore = 0

        for (profile in profiles) {
            var score = 0
            if (positionUsable && profile.hasGeofence) {
                val distance = Geo.distanceMeters(
                    snapshot.latitude!!, snapshot.longitude!!,
                    profile.latitude!!, profile.longitude!!,
                )
                // Allow for the fix's own uncertainty so a fuzzy fix at the
                // office still counts as at the office.
                val allowance = (snapshot.accuracyMeters ?: 0.0).coerceAtMost(100.0)
                if (distance <= profile.radiusMeters + allowance) {
                    score += GEOFENCE_WEIGHT
                }
            }
            val ssid = snapshot.ssid
            if (ssid != null && profile.ssids.any { it.equals(ssid, ignoreCase = true) }) {
                score += SSID_WEIGHT
            }
            val bssid = snapshot.bssid?.let(NetworkParsing::normalizeMAC)
            if (bssid != null && profile.bssids.map(NetworkParsing::normalizeMAC).contains(bssid)) {
                score += BSSID_WEIGHT
            }
            if (snapshot.subnet != null && profile.subnets.contains(snapshot.subnet)) {
                score += SUBNET_WEIGHT
            }
            if (snapshot.publicIP != null && profile.publicIPs.contains(snapshot.publicIP)) {
                score += PUBLIC_IP_WEIGHT
            }
            if (score > bestScore) {
                bestScore = score
                bestId = profile.id
            }
        }

        return if (bestId != null && bestScore >= MATCH_THRESHOLD) {
            ClassificationResult(EventStatus.LOCATED, bestId, bestScore)
        } else {
            ClassificationResult(EventStatus.UNKNOWN, score = bestScore)
        }
    }
}
