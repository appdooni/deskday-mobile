package com.appdoon.deskday.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.appdoon.deskday.AppGraph
import com.appdoon.deskday.core.AppSettings
import com.appdoon.deskday.core.ClassificationResult
import com.appdoon.deskday.core.Classifier
import com.appdoon.deskday.core.ComplianceEngine
import com.appdoon.deskday.core.CsvExporter
import com.appdoon.deskday.core.Dates
import com.appdoon.deskday.core.DaySummarizer
import com.appdoon.deskday.core.DaySummary
import com.appdoon.deskday.core.LocationKind
import com.appdoon.deskday.core.LocationProfile
import com.appdoon.deskday.core.Report
import com.appdoon.deskday.core.ReportBuilder
import com.appdoon.deskday.core.SignalSnapshot
import com.appdoon.deskday.core.WeekCompliance
import com.appdoon.deskday.core.minusWeeks
import com.appdoon.deskday.core.plusDays
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

@OptIn(ExperimentalUuidApi::class)
class AppViewModel(private val app: AppGraph) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val zone: TimeZone get() = TimeZone.currentSystemDefault()

    val settings: StateFlow<AppSettings> get() = app.settingsStore.settings

    val platformName: String get() = app.deps.platformName

    var todaySummary by mutableStateOf<DaySummary?>(null)
        private set
    var weekCompliance by mutableStateOf<WeekCompliance?>(null)
        private set
    var weeklyTrend by mutableStateOf<List<WeekCompliance>>(emptyList())
        private set
    var currentSnapshot by mutableStateOf<SignalSnapshot?>(null)
        private set
    var currentClassification by mutableStateOf<ClassificationResult?>(null)
        private set

    /** Re-samples signals, records any state change, and recomputes state. */
    fun refresh() {
        scope.launch(Dispatchers.Default) {
            if (app.settingsStore.current.onboardingComplete) {
                app.trackingController.sampleNow(trigger = "app")
            }
            val snapshot = app.trackingController.currentSnapshot()
            val classification = Classifier.classify(snapshot, app.settingsStore.current.profiles)
            val today = Clock.System.todayIn(zone)
            val summary = summariesBetween(today, today.plusDays(1)).firstOrNull()
            val week = computeWeek(today)
            val trend = computeTrend(today, weeks = 8)
            withContext(Dispatchers.Main) {
                currentSnapshot = snapshot
                currentClassification = classification
                todaySummary = summary
                weekCompliance = week
                weeklyTrend = trend
            }
        }
    }

    // MARK: Derived data

    fun summariesBetween(start: LocalDate, endExclusive: LocalDate): List<DaySummary> {
        val startInstant = Dates.startOfDay(start, zone)
        val endInstant = Dates.startOfDay(endExclusive, zone)
        val events = app.eventStore.events(startInstant, endInstant)
        val carry = app.eventStore.lastEventBefore(startInstant)
        return DaySummarizer.summaries(
            start = start,
            endExclusive = endExclusive,
            events = events,
            carryBefore = carry,
            profiles = app.settingsStore.current.profiles,
            rules = app.settingsStore.current.rules,
            zone = zone,
        )
    }

    private fun computeWeek(today: LocalDate): WeekCompliance {
        val weekStart = Dates.previousOrSameMonday(today)
        val summaries = summariesBetween(weekStart, weekStart.plusDays(7))
        val s = app.settingsStore.current
        return ComplianceEngine.week(
            containing = today,
            summaries = summaries,
            policy = s.policy,
            workingDays = s.workingDays,
            today = today,
        )
    }

    private fun computeTrend(today: LocalDate, weeks: Int): List<WeekCompliance> {
        val s = app.settingsStore.current
        return (weeks - 1 downTo 0).map { offset ->
            val anchor = today.minusWeeks(offset)
            val weekStart = Dates.previousOrSameMonday(anchor)
            ComplianceEngine.week(
                containing = anchor,
                summaries = summariesBetween(weekStart, weekStart.plusDays(7)),
                policy = s.policy,
                workingDays = s.workingDays,
                today = today,
            )
        }
    }

    fun buildReport(start: LocalDate, endExclusive: LocalDate): Report {
        val s = app.settingsStore.current
        return ReportBuilder.build(
            summaries = summariesBetween(start, endExclusive),
            profiles = s.profiles,
            start = start,
            endExclusive = endExclusive,
            workingDays = s.workingDays,
            policyEnabled = s.policyEnabled,
            policy = s.policy,
        )
    }

    /** Builds the CSV and hands it to the platform share sheet. */
    fun shareCsv(start: LocalDate, endExclusive: LocalDate, excelFriendly: Boolean) {
        val csv = CsvExporter.csv(buildReport(start, endExclusive), zone, excelFriendly)
        app.deps.share.shareCsv("deskday-report-$start.csv", csv)
    }

    // MARK: Settings mutations

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        app.settingsStore.update(transform)
        app.syncGeofences()
        refresh()
    }

    fun addOrUpdateProfile(profile: LocationProfile) {
        updateSettings { s ->
            val existing = s.profiles.indexOfFirst { it.id == profile.id }
            val profiles = if (existing >= 0) {
                s.profiles.toMutableList().apply { this[existing] = profile }
            } else {
                s.profiles + profile
            }
            s.copy(profiles = profiles)
        }
    }

    fun deleteProfile(id: String) {
        updateSettings { s -> s.copy(profiles = s.profiles.filterNot { it.id == id }) }
    }

    /** Adds the current network/position fingerprints to a profile. */
    fun assignCurrentSignals(profileId: String) {
        val snapshot = currentSnapshot ?: return
        updateSettings { s ->
            s.copy(profiles = s.profiles.map { profile ->
                if (profile.id != profileId) return@map profile
                profile.copy(
                    latitude = snapshot.latitude ?: profile.latitude,
                    longitude = snapshot.longitude ?: profile.longitude,
                    ssids = (profile.ssids + listOfNotNull(snapshot.ssid)).distinct(),
                    bssids = (profile.bssids + listOfNotNull(snapshot.bssid)).distinct(),
                    subnets = (profile.subnets + listOfNotNull(snapshot.subnet)).distinct(),
                )
            })
        }
    }

    fun setPaused(paused: Boolean) {
        updateSettings { it.copy(paused = paused) }
    }

    fun deleteAllHistory() {
        app.eventStore.deleteAll()
        refresh()
    }

    fun requestLocationPermissions(onComplete: () -> Unit) {
        app.deps.permissions.requestLocationPermissions(onComplete)
    }

    fun newProfileId(): String = Uuid.random().toString()

    /** Creates a profile from the current snapshot and finishes onboarding. */
    fun completeOnboarding(kind: LocationKind) {
        scope.launch(Dispatchers.Default) {
            val snapshot = app.trackingController.currentSnapshot()
            val profile = LocationProfile(
                id = newProfileId(),
                name = kind.displayName,
                kind = kind,
                latitude = snapshot.latitude,
                longitude = snapshot.longitude,
                ssids = listOfNotNull(snapshot.ssid),
                bssids = listOfNotNull(snapshot.bssid),
                subnets = listOfNotNull(snapshot.subnet),
            )
            app.settingsStore.update {
                if (it.onboardingComplete) it
                else it.copy(profiles = it.profiles + profile, onboardingComplete = true)
            }
            app.syncGeofences()
            app.trackingController.sampleNow(trigger = "manual")
            withContext(Dispatchers.Main) { refresh() }
        }
    }

    fun skipOnboarding() {
        app.settingsStore.update { it.copy(onboardingComplete = true) }
        refresh()
    }

    fun profileName(id: String?): String =
        settings.value.profiles.firstOrNull { it.id == id }?.name ?: "Unknown"
}
