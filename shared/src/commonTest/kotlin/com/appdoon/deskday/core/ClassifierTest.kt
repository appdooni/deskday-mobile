package com.appdoon.deskday.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ClassifierTest {

    private val office = LocationProfile(
        id = "office",
        name = "Office",
        kind = LocationKind.OFFICE,
        latitude = 52.5200,
        longitude = 13.4050,
        radiusMeters = 150.0,
        ssids = listOf("Acme-Corp"),
        bssids = listOf("aa:bb:cc:dd:ee:ff"),
        subnets = listOf("10.20.0.0/16"),
    )

    private val home = LocationProfile(
        id = "home",
        name = "Home",
        kind = LocationKind.HOME,
        latitude = 52.4500,
        longitude = 13.3000,
        radiusMeters = 100.0,
        ssids = listOf("MyHomeWifi"),
    )

    private val profiles = listOf(office, home)

    @Test
    fun noConnectivityAndNoPositionIsOffline() {
        val result = Classifier.classify(SignalSnapshot(isOnline = false), profiles)
        assertEquals(EventStatus.OFFLINE, result.status)
    }

    @Test
    fun freshPositionInsideGeofenceClassifiesEvenWithoutConnectivity() {
        val snapshot = SignalSnapshot(
            latitude = 52.5201, longitude = 13.4051, accuracyMeters = 20.0,
            isOnline = false,
        )
        val result = Classifier.classify(snapshot, profiles)
        assertEquals(EventStatus.LOCATED, result.status)
        assertEquals("office", result.locationId)
        assertEquals(Classifier.GEOFENCE_WEIGHT, result.score)
    }

    @Test
    fun stalePositionWithoutConnectivityIsOffline() {
        val snapshot = SignalSnapshot(
            latitude = 52.5201, longitude = 13.4051,
            positionAgeSeconds = Classifier.MAX_POSITION_AGE_SECONDS + 1,
            isOnline = false,
        )
        assertEquals(EventStatus.OFFLINE, Classifier.classify(snapshot, profiles).status)
    }

    @Test
    fun ssidMatchIsCaseinsensitive() {
        val snapshot = SignalSnapshot(ssid = "acme-corp", isOnline = true)
        val result = Classifier.classify(snapshot, profiles)
        assertEquals(EventStatus.LOCATED, result.status)
        assertEquals("office", result.locationId)
        assertEquals(Classifier.SSID_WEIGHT, result.score)
    }

    @Test
    fun bssidMatchNormalizesFormatting() {
        val snapshot = SignalSnapshot(bssid = "AA:BB:CC:DD:EE:FF", isOnline = true)
        val result = Classifier.classify(snapshot, profiles)
        assertEquals(EventStatus.LOCATED, result.status)
        assertEquals("office", result.locationId)
    }

    @Test
    fun signalsAccumulateAndHighestScoreWins() {
        val snapshot = SignalSnapshot(
            ssid = "Acme-Corp",
            subnet = "10.20.0.0/16",
            latitude = 52.5200, longitude = 13.4050, accuracyMeters = 10.0,
            isOnline = true,
        )
        val result = Classifier.classify(snapshot, profiles)
        assertEquals(EventStatus.LOCATED, result.status)
        assertEquals("office", result.locationId)
        assertEquals(
            Classifier.GEOFENCE_WEIGHT + Classifier.SSID_WEIGHT + Classifier.SUBNET_WEIGHT,
            result.score,
        )
    }

    @Test
    fun positionAtHomeBeatsNoSignalsAtOffice() {
        val snapshot = SignalSnapshot(
            latitude = 52.4500, longitude = 13.3001, accuracyMeters = 30.0,
            isOnline = true,
        )
        val result = Classifier.classify(snapshot, profiles)
        assertEquals("home", result.locationId)
    }

    @Test
    fun unrecognizedNetworkWithDistantPositionIsUnknown() {
        val snapshot = SignalSnapshot(
            ssid = "CafeWifi",
            latitude = 48.8566, longitude = 2.3522, accuracyMeters = 20.0,
            isOnline = true,
        )
        assertEquals(EventStatus.UNKNOWN, Classifier.classify(snapshot, profiles).status)
    }

    @Test
    fun publicIpAloneIsBelowThreshold() {
        val withIP = office.copy(publicIPs = listOf("203.0.113.7"))
        val snapshot = SignalSnapshot(publicIP = "203.0.113.7", isOnline = true)
        val result = Classifier.classify(snapshot, listOf(withIP))
        assertEquals(EventStatus.UNKNOWN, result.status)
        assertEquals(Classifier.PUBLIC_IP_WEIGHT, result.score)
    }

    @Test
    fun accuracyAllowanceIsCappedAt100Meters() {
        // ~350 m from the office center; a wildly inaccurate fix must not match.
        val snapshot = SignalSnapshot(
            latitude = 52.5231, longitude = 13.4055, accuracyMeters = 5000.0,
            isOnline = true,
        )
        assertEquals(EventStatus.UNKNOWN, Classifier.classify(snapshot, profiles).status)
    }
}
