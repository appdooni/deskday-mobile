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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appdoon.deskday.core.ComplianceStatus
import com.appdoon.deskday.core.Dates
import com.appdoon.deskday.core.PolicyRule
import com.appdoon.deskday.ui.AppViewModel
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber

@Composable
fun ComplianceScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val settings by viewModel.settings.collectAsState()
    val week = viewModel.weekCompliance
    val trend = viewModel.weeklyTrend

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Attendance policy", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = settings.policyEnabled,
                        onCheckedChange = { on ->
                            viewModel.updateSettings { it.copy(policyEnabled = on) }
                        },
                    )
                }
                if (settings.policyEnabled) {
                    val days = (settings.policy as? PolicyRule.DaysPerWeek)?.days ?: 2
                    Text(settings.policy.displayText, style = MaterialTheme.typography.bodyLarge)
                    Slider(
                        value = days.toFloat(),
                        onValueChange = { value ->
                            viewModel.updateSettings {
                                it.copy(policy = PolicyRule.DaysPerWeek(value.toInt()))
                            }
                        },
                        valueRange = 0f..5f,
                        steps = 4,
                    )
                    Text("Working days", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = settings.workingDays.contains(day.isoDayNumber)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    viewModel.updateSettings {
                                        val updated = if (selected) it.workingDays - day.isoDayNumber
                                        else it.workingDays + day.isoDayNumber
                                        it.copy(workingDays = updated)
                                    }
                                },
                                label = { Text(Dates.weekdayNarrow(day)) },
                            )
                        }
                    }
                }
            }
        }

        week?.let { w ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = {
                                if (w.requiredDays == 0) 1f
                                else (w.officeDays.toFloat() / w.requiredDays).coerceAtMost(1f)
                            },
                            modifier = Modifier.size(72.dp),
                        )
                        Text(
                            "${w.officeDays}/${w.requiredDays}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column {
                        Text("This week", style = MaterialTheme.typography.titleMedium)
                        Text(w.status.displayName, style = MaterialTheme.typography.bodyLarge)
                        if (w.remainingRequired > 0 && w.status != ComplianceStatus.MISSED) {
                            Text(
                                "${w.remainingRequired} more office day${if (w.remainingRequired == 1) "" else "s"} needed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (trend.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("8-week trend", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        val maxDays = trend.maxOf { maxOf(it.officeDays, it.requiredDays, 1) }
                        trend.forEach { w ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height((64 * w.officeDays / maxDays).dp.coerceAtLeast(2.dp))
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            when (w.status) {
                                                ComplianceStatus.MET -> MaterialTheme.colorScheme.secondary
                                                ComplianceStatus.ON_TRACK -> MaterialTheme.colorScheme.primary
                                                ComplianceStatus.AT_RISK -> MaterialTheme.colorScheme.tertiary
                                                ComplianceStatus.MISSED -> MaterialTheme.colorScheme.error
                                            },
                                        ),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "${w.officeDays}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
