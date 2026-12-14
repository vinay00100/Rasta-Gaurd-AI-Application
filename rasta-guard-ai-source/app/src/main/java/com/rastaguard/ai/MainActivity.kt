package com.rastaguard.ai

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.rastaguard.ai.ui.navigation.RastaGuardScaffold
import com.rastaguard.ai.ui.theme.RastaGuardTheme

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as RastaGuardApp).container

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        appContainer.hazardMonitor.refreshLocationTracking()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF080D0A.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF101914.toInt())
        )

        if (appContainer.locationTracker.hasLocationPermission()) {
            appContainer.hazardMonitor.refreshLocationTracking()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }

        setContent {
            RastaGuardTheme {
                RastaGuardScaffold(container = appContainer)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appContainer.hazardMonitor.refreshLocationTracking()
    }

    override fun onDestroy() {
        if (isFinishing) {
            appContainer.vibrationDetectionManager.stopMonitoring()
            appContainer.detector.close()
            appContainer.alertController.shutdown()
        }
        super.onDestroy()
    }
}
