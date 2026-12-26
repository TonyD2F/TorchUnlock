package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.TorchViewModel
import com.example.ui.components.MainTorchScreen
import com.example.ui.components.SetupGuideScreen
import com.example.ui.theme.TorchUnlockTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TorchViewModel by viewModels {
        val app = application as TorchUnlockApp
        TorchViewModel.Factory(
            torchController = app.torchController,
            shizukuManager = app.shizukuManager,
            batteryMonitor = app.batteryMonitor,
            preferencesRepository = app.preferencesRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            TorchUnlockTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                if (!uiState.isPreferencesLoaded) {
                    // Instant obsidian canvas while DataStore resolves initial onboarding flag
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                } else {
                    Crossfade(
                        targetState = uiState.showSetupGuide,
                        animationSpec = tween(durationMillis = 260),
                        label = "onboarding_main_crossfade"
                    ) { showGuide ->
                        if (showGuide) {
                            SetupGuideScreen(
                                uiState = uiState,
                                onOpenShizuku = viewModel::openShizukuApp,
                                onGetShizuku = viewModel::openShizukuDownload,
                                onRefreshStatus = viewModel::refreshShizuku,
                                onRequestPermission = viewModel::requestShizukuPermission,
                                onComplete = viewModel::completeSetupGuide
                            )
                        } else {
                            MainTorchScreen(
                                uiState = uiState,
                                onToggleTorch = viewModel::toggleTorch,
                                onSelectMode = viewModel::selectMode,
                                onUpdateBrightness = viewModel::updateBrightness,
                                onUpdateStrobeHz = viewModel::updateStrobeFrequency,
                                onRefreshShizuku = viewModel::refreshShizuku,
                                onRequestPermission = viewModel::requestShizukuPermission,
                                onOpenGuide = viewModel::openSetupGuide,
                                onDismissError = viewModel::dismissError
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}
