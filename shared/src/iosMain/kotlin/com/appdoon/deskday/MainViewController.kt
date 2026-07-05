package com.appdoon.deskday

import androidx.compose.ui.window.ComposeUIViewController
import com.appdoon.deskday.ui.DeskDayApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

/** Process-wide composition root for iOS. */
object IosApp {
    val graph: AppGraph by lazy { AppGraph(IosDeps()) }
}

/** Entry point called from Swift. */
@Suppress("unused", "FunctionName")
fun MainViewController(): UIViewController {
    val graph = IosApp.graph
    if (graph.settingsStore.current.onboardingComplete) {
        graph.syncGeofences()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            graph.trackingController.sampleNow(trigger = "launch")
        }
    }
    return ComposeUIViewController { DeskDayApp(graph) }
}
