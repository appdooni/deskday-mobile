package com.appdoon.deskday.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.appdoon.deskday.AppGraph
import com.appdoon.deskday.ui.screens.ComplianceScreen
import com.appdoon.deskday.ui.screens.LocationsScreen
import com.appdoon.deskday.ui.screens.OnboardingScreen
import com.appdoon.deskday.ui.screens.ReportsScreen
import com.appdoon.deskday.ui.screens.SettingsScreen
import com.appdoon.deskday.ui.screens.TodayScreen

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6FEB),
    secondary = Color(0xFF3FB950),
    tertiary = Color(0xFF8957E5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF58A6FF),
    secondary = Color(0xFF56D364),
    tertiary = Color(0xFFA371F7),
)

@Composable
fun DeskDayTheme(content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colorScheme, content = content)
}

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Today", Icons.Filled.Today),
    Tab("Reports", Icons.Filled.CalendarMonth),
    Tab("Compliance", Icons.Filled.CheckCircle),
    Tab("Locations", Icons.Filled.Place),
    Tab("Settings", Icons.Filled.Settings),
)

/** The whole DeskDay UI — shared verbatim between Android and iOS. */
@Composable
fun DeskDayApp(graph: AppGraph) {
    val viewModel = remember(graph) { AppViewModel(graph) }
    DeskDayTheme {
        DeskDayContent(viewModel)
    }
}

@Composable
private fun DeskDayContent(viewModel: AppViewModel) {
    val settings by viewModel.settings.collectAsState()

    LaunchedEffect(Unit) { viewModel.refresh() }

    if (!settings.onboardingComplete) {
        OnboardingScreen(viewModel)
        return
    }

    var selected by remember { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (selected) {
            0 -> TodayScreen(viewModel, modifier)
            1 -> ReportsScreen(viewModel, modifier)
            2 -> ComplianceScreen(viewModel, modifier)
            3 -> LocationsScreen(viewModel, modifier)
            else -> SettingsScreen(viewModel, modifier, platformName = viewModel.platformName)
        }
    }
}
