package com.appdoon.deskday.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appdoon.deskday.core.Dates
import com.appdoon.deskday.core.DaySegment
import com.appdoon.deskday.core.DurationFormat
import com.appdoon.deskday.core.EventStatus
import com.appdoon.deskday.ui.AppViewModel
import kotlinx.datetime.TimeZone

@Composable
fun TodayScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val settings by viewModel.settings.collectAsState()
    val summary = viewModel.todaySummary
    val compliance = viewModel.weekCompliance
    val classification = viewModel.currentClassification

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Right now", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = when {
                                    settings.paused -> "Paused"
                                    classification == null -> "…"
                                    classification.status == EventStatus.LOCATED ->
                                        viewModel.profileName(classification.locationId)
                                    classification.status == EventStatus.UNKNOWN -> "Unrecognized place"
                                    else -> "Off the clock"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Pause", style = MaterialTheme.typography.labelMedium)
                            Switch(
                                checked = settings.paused,
                                onCheckedChange = { viewModel.setPaused(it) },
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Today", style = MaterialTheme.typography.titleMedium)
                    val totals = summary?.totalsByLocation.orEmpty()
                    if (totals.isEmpty() && (summary?.unknownSeconds ?: 0L) == 0L) {
                        Text(
                            "No presence recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val maxSeconds = (totals.values + listOf(summary?.unknownSeconds ?: 0L))
                        .maxOrNull()?.coerceAtLeast(1L) ?: 1L
                    totals.entries.sortedByDescending { it.value }.forEach { (id, seconds) ->
                        LocationBar(viewModel.profileName(id), seconds, maxSeconds)
                    }
                    (summary?.unknownSeconds ?: 0L).takeIf { it > 0 }?.let {
                        LocationBar("Unrecognized", it, maxSeconds, muted = true)
                    }
                    summary?.let {
                        Text(
                            "Attendance: ${it.attendance.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        compliance?.let { week ->
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("This week", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${week.officeDays} of ${week.requiredDays} office days — ${week.status.displayName}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }

        val segments = summary?.segments.orEmpty().filter { it.status != EventStatus.OFFLINE }
        if (segments.isNotEmpty()) {
            item { Text("Timeline", style = MaterialTheme.typography.titleMedium) }
            items(segments) { segment ->
                TimelineRow(segment, viewModel)
            }
        }
    }
}

@Composable
private fun LocationBar(name: String, seconds: Long, maxSeconds: Long, muted: Boolean = false) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(name, style = MaterialTheme.typography.bodyMedium)
            Text(DurationFormat.hm(seconds), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(seconds.toFloat() / maxSeconds)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (muted) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.primary,
                    ),
            )
        }
    }
}

@Composable
private fun TimelineRow(segment: DaySegment, viewModel: AppViewModel) {
    val zone = TimeZone.currentSystemDefault()
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Dates.hhmm(segment.start, zone),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(56.dp),
        )
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(
                    when (segment.status) {
                        EventStatus.LOCATED -> MaterialTheme.colorScheme.secondary
                        EventStatus.UNKNOWN -> MaterialTheme.colorScheme.tertiary
                        else -> Color.Gray
                    },
                ),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            when (segment.status) {
                EventStatus.LOCATED -> viewModel.profileName(segment.locationId)
                EventStatus.UNKNOWN -> "Unrecognized place"
                EventStatus.PAUSED -> "Paused"
                EventStatus.OFFLINE -> "Off"
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            DurationFormat.hm(segment.durationSeconds),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
