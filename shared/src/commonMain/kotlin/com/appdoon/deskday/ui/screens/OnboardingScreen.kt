package com.appdoon.deskday.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.appdoon.deskday.core.LocationKind
import com.appdoon.deskday.ui.AppViewModel

/**
 * Three steps, mirroring the macOS onboarding: what it is → grant
 * permissions → "I'm at Home / I'm at the Office". Skipping everything
 * still yields a working app; the user can set up locations later.
 */
@Composable
fun OnboardingScreen(viewModel: AppViewModel) {
    var step by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (step) {
            0 -> {
                Text(
                    "DeskDay",
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Automatic office / home attendance tracking. DeskDay quietly " +
                        "notices whether you're working from the Office, from Home, or " +
                        "somewhere else — and turns that into timesheets and compliance " +
                        "reports.\n\nEverything stays on this phone. No account, no cloud.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth()) {
                    Text("Get started")
                }
            }
            1 -> {
                Text(
                    "How DeskDay sees places",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "DeskDay recognizes your Office and Home by a small circle around " +
                        "them (a geofence) and by their Wi-Fi network. That needs the " +
                        "location permission — including \"Allow all the time\", so " +
                        "arriving at the office is noticed while the app is closed.\n\n" +
                        "Your position is only compared against your named places; " +
                        "no movement history is ever stored.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { viewModel.requestLocationPermissions { step = 2 } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Grant location access") }
                TextButton(onClick = { step = 2 }) { Text("Skip — Wi-Fi only") }
            }
            else -> {
                Text(
                    "One last thing",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Where are you right now? DeskDay will remember this place.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { viewModel.completeOnboarding(LocationKind.OFFICE) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("I'm at the Office") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.completeOnboarding(LocationKind.HOME) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("I'm at Home") }
                TextButton(onClick = { viewModel.skipOnboarding() }) {
                    Text("Somewhere else — set up later")
                }
            }
        }
    }
}
