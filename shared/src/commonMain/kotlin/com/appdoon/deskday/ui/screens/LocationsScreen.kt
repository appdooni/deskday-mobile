package com.appdoon.deskday.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appdoon.deskday.core.EventStatus
import com.appdoon.deskday.core.LocationKind
import com.appdoon.deskday.core.LocationProfile
import com.appdoon.deskday.core.SignalSnapshot
import com.appdoon.deskday.ui.AppViewModel

@Composable
fun LocationsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val settings by viewModel.settings.collectAsState()
    val snapshot = viewModel.currentSnapshot
    val classification = viewModel.currentClassification
    var editing by remember { mutableStateOf<LocationProfile?>(null) }
    var adding by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Where you are now", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            classification?.status == EventStatus.LOCATED ->
                                "Recognized as ${viewModel.profileName(classification.locationId)}"
                            snapshot?.ssid != null -> "On Wi-Fi \"${snapshot.ssid}\" — not assigned yet"
                            snapshot?.hasPosition == true -> "Position known — not assigned yet"
                            else -> "No usable signals"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (classification?.status != EventStatus.LOCATED && settings.profiles.isNotEmpty()) {
                        Text("Assign this place to:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            settings.profiles.take(3).forEach { profile ->
                                OutlinedButton(onClick = { viewModel.assignCurrentSignals(profile.id) }) {
                                    Text(profile.name)
                                }
                            }
                        }
                    }
                }
            }
        }

        items(settings.profiles) { profile ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            buildString {
                                append(profile.kind.displayName)
                                append(" · ")
                                append(
                                    listOfNotNull(
                                        "geofence".takeIf { profile.hasGeofence },
                                        "${profile.ssids.size} Wi-Fi".takeIf { profile.ssids.isNotEmpty() },
                                        "${profile.subnets.size} subnet".takeIf { profile.subnets.isNotEmpty() },
                                    ).ifEmpty { listOf("no fingerprints") }.joinToString(", "),
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { editing = profile }) { Text("Edit") }
                    IconButton(onClick = { viewModel.deleteProfile(profile.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete")
                    }
                }
            }
        }

        item {
            Button(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("Add location")
            }
        }
    }

    if (adding) {
        ProfileDialog(
            title = "New location",
            initial = LocationProfile(
                id = viewModel.newProfileId(),
                name = "",
                kind = LocationKind.OFFICE,
            ),
            snapshotAvailable = snapshot,
            onSave = { profile, useSignals ->
                viewModel.addOrUpdateProfile(profile)
                if (useSignals) viewModel.assignCurrentSignals(profile.id)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }

    editing?.let { profile ->
        ProfileDialog(
            title = "Edit location",
            initial = profile,
            snapshotAvailable = snapshot,
            onSave = { updated, useSignals ->
                viewModel.addOrUpdateProfile(updated)
                if (useSignals) viewModel.assignCurrentSignals(updated.id)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun ProfileDialog(
    title: String,
    initial: LocationProfile,
    snapshotAvailable: SignalSnapshot?,
    onSave: (LocationProfile, useCurrentSignals: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var kind by remember { mutableStateOf(initial.kind) }
    var radiusText by remember { mutableStateOf(initial.radiusMeters.toInt().toString()) }
    var useSignals by remember { mutableStateOf(initial.fingerprintCount == 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                Text("Kind", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(LocationKind.OFFICE, LocationKind.HOME, LocationKind.CLIENT).forEach {
                        FilterChip(
                            selected = kind == it,
                            onClick = { kind = it },
                            label = { Text(it.displayName) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(LocationKind.COWORKING, LocationKind.TRAVEL, LocationKind.OTHER).forEach {
                        FilterChip(
                            selected = kind == it,
                            onClick = { kind = it },
                            label = { Text(it.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = radiusText,
                    onValueChange = { radiusText = it },
                    label = { Text("Geofence radius (m)") },
                    singleLine = true,
                )
                if (snapshotAvailable != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = useSignals, onCheckedChange = { useSignals = it })
                        Text(
                            "Use my current position and network",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            kind = kind,
                            radiusMeters = radiusText.toDoubleOrNull() ?: initial.radiusMeters,
                        ),
                        useSignals,
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
