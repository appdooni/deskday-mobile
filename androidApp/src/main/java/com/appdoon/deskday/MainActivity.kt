package com.appdoon.deskday

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.appdoon.deskday.platform.PermissionBridge
import com.appdoon.deskday.tracking.SampleWorker
import com.appdoon.deskday.ui.DeskDayApp

class MainActivity : ComponentActivity() {

    private var onPermissionsDone: (() -> Unit)? = null

    private val backgroundLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            onPermissionsDone?.invoke()
            onPermissionsDone = null
        }

    private val fineLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            val fineGranted = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true
            if (fineGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Background location must be requested in a separate dialog.
                backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            } else {
                onPermissionsDone?.invoke()
                onPermissionsDone = null
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as DeskDayApplication).graph

        PermissionBridge.requester = { onComplete ->
            onPermissionsDone = {
                // Onboarding finishes right after permissions; make sure the
                // periodic safety-net sampler is scheduled.
                SampleWorker.schedule(this)
                onComplete()
            }
            fineLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }

        setContent {
            DeskDayApp(graph)
        }
    }

    override fun onDestroy() {
        PermissionBridge.requester = null
        super.onDestroy()
    }
}
