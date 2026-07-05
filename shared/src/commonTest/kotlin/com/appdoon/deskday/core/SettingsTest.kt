package com.appdoon.deskday.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class SettingsTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun settingsRoundTripThroughJson() {
        val settings = AppSettings(
            profiles = listOf(
                LocationProfile(
                    id = "office", name = "HQ", kind = LocationKind.OFFICE,
                    latitude = 52.52, longitude = 13.405, radiusMeters = 200.0,
                    ssids = listOf("Acme"),
                ),
            ),
            policy = PolicyRule.PercentOfWorkingDays(60),
            workingDays = setOf(1, 2, 3),
            trackingWindow = TrackingWindow(enabled = true, startMinute = 480, endMinute = 1080),
            retentionDays = 365,
        )
        val decoded = json.decodeFromString<AppSettings>(json.encodeToString(AppSettings.serializer(), settings))
        assertEquals(settings, decoded)
    }

    @Test
    fun emptyJsonDecodesWithDefaults() {
        val decoded = json.decodeFromString<AppSettings>("{}")
        assertEquals(AppSettings(), decoded)
        assertEquals(PolicyRule.DaysPerWeek(2), decoded.policy)
        assertEquals(setOf(1, 2, 3, 4, 5), decoded.workingDays)
        assertEquals(240, decoded.rules.officeDayMinimumMinutes)
    }

    @Test
    fun unknownKeysAreIgnoredForForwardCompatibility() {
        val decoded = json.decodeFromString<AppSettings>("""{"futureField": 42, "paused": true}""")
        assertTrue(decoded.paused)
    }

    @Test
    fun trackingWindowContainsMinutes() {
        val window = TrackingWindow(enabled = true, startMinute = 360, endMinute = 1260)
        assertTrue(window.contains(360))
        assertTrue(window.contains(720))
        assertTrue(!window.contains(1260))
        assertTrue(!window.contains(0))
        assertTrue(TrackingWindow(enabled = false).contains(0))
    }

    @Test
    fun macNormalizationExamples() {
        assertEquals("0a:0b:1c:0d:5e:0f", NetworkParsing.normalizeMAC("A:B:1C:D:5E:F"))
        assertEquals("aa:bb:cc:dd:ee:ff", NetworkParsing.normalizeMAC("AA-BB-CC-DD-EE-FF"))
    }

    @Test
    fun subnetCidrDerivation() {
        assertEquals("192.168.1.0/24", NetworkParsing.subnetCIDR("192.168.1.57", 24))
        assertEquals("10.20.0.0/16", NetworkParsing.subnetCIDR("10.20.33.7", 16))
        assertEquals(null, NetworkParsing.subnetCIDR("not-an-ip", 24))
        assertEquals(null, NetworkParsing.subnetCIDR("192.168.1.57", 40))
    }
}
