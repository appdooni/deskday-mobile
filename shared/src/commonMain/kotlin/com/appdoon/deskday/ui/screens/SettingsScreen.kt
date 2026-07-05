package com.appdoon.deskday.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.appdoon.deskday.BuildInfo
import com.appdoon.deskday.core.Dates
import com.appdoon.deskday.ui.AppViewModel

@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
    platformName: String = "",
) {
    val settings by viewModel.settings.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tracking window", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Presence is only recorded between these hours — your phone is " +
                        "always on, but your workday isn't.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enabled", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = settings.trackingWindow.enabled,
                        onCheckedChange = { on ->
                            viewModel.updateSettings {
                                it.copy(trackingWindow = it.trackingWindow.copy(enabled = on))
                            }
                        },
                    )
                }
                if (settings.trackingWindow.enabled) {
                    val start = settings.trackingWindow.startMinute
                    val end = settings.trackingWindow.endMinute
                    Text(
                        "From ${Dates.two(start / 60)}:${Dates.two(start % 60)} " +
                            "to ${Dates.two(end / 60)}:${Dates.two(end % 60)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("Start", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = start.toFloat(),
                        onValueChange = { value ->
                            val minute = (value.toInt() / 30) * 30
                            viewModel.updateSettings {
                                it.copy(
                                    trackingWindow = it.trackingWindow.copy(
                                        startMinute = minute.coerceAtMost(it.trackingWindow.endMinute - 30),
                                    ),
                                )
                            }
                        },
                        valueRange = 0f..1410f,
                    )
                    Text("End", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = end.toFloat(),
                        onValueChange = { value ->
                            val minute = (value.toInt() / 30) * 30
                            viewModel.updateSettings {
                                it.copy(
                                    trackingWindow = it.trackingWindow.copy(
                                        endMinute = minute.coerceAtLeast(it.trackingWindow.startMinute + 30),
                                    ),
                                )
                            }
                        },
                        valueRange = 30f..1440f,
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Attendance", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Minimum office presence for an Office Day: " +
                        "${settings.rules.officeDayMinimumMinutes / 60}h " +
                        "${settings.rules.officeDayMinimumMinutes % 60}m",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = settings.rules.officeDayMinimumMinutes.toFloat(),
                    onValueChange = { value ->
                        val minutes = (value.toInt() / 30) * 30
                        viewModel.updateSettings {
                            it.copy(rules = it.rules.copy(officeDayMinimumMinutes = minutes.coerceAtLeast(30)))
                        }
                    },
                    valueRange = 30f..480f,
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Privacy", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Public IP lookup", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Makes one web request per check to recognize places by their " +
                                "internet connection. Off by default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.publicIPEnabled,
                        onCheckedChange = { on ->
                            viewModel.updateSettings { it.copy(publicIPEnabled = on) }
                        },
                    )
                }
                Text("Keep history", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(90 to "90 days", 365 to "1 year", 730 to "2 years", 0 to "Forever")
                        .forEach { (days, label) ->
                            FilterChip(
                                selected = settings.retentionDays == days,
                                onClick = {
                                    viewModel.updateSettings { it.copy(retentionDays = days) }
                                },
                                label = { Text(label) },
                            )
                        }
                }
                OutlinedButton(onClick = { confirmDelete = true }) {
                    Text("Delete all history")
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("About", style = MaterialTheme.typography.titleMedium)
                Text(
                    "DeskDay records where you work — Office, Home, or elsewhere — " +
                        "entirely on this device. No account, no cloud, no telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                AboutRow("Version", BuildInfo.VERSION)
                AboutRow("Author", BuildInfo.AUTHOR)
                if (platformName.isNotEmpty()) AboutRow("Platform", platformName)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all history?") },
            text = { Text("This permanently removes every recorded event. Locations and settings are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAllHistory()
                    confirmDelete = false
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
