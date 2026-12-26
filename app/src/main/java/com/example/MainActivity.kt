package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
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
import com.example.data.TorchMode
import com.example.ui.TorchViewModel
import com.example.ui.components.MainTorchScreen
import com.example.ui.components.SetupGuideScreen
import com.example.ui.theme.TorchUnlockTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_LAUNCH_MODE = "com.example.ACTION_LAUNCH_MODE"
        const val EXTRA_LAUNCH_MODE = "extra_launch_mode"
        const val EXTRA_AUTO_IGNITE = "extra_auto_ignite"
    }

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

        handleShortcutIntent(intent)

        setContent {
            TorchUnlockTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                if (!uiState.isPreferencesLoaded) {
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
                                onTurnOn = viewModel::turnTorchOn,
                                onTurnOff = viewModel::turnTorchOff,
                                onSelectMode = viewModel::selectMode,
                                onUpdateBrightness = viewModel::updateBrightness,
                                onUpdateStrobeHz = viewModel::updateStrobeFrequency,
                                onUpdateMorseText = viewModel::updateCustomMorseText,
                                onSetMorseLoop = viewModel::setMorseLoopEnabled,
                                onSetAutoOffMinutes = viewModel::setAutoOffMinutes,
                                onSetHoldToLight = viewModel::setHoldToLightEnabled,
                                onSetLaunchWithTorch = viewModel::setLaunchWithTorchOn,
                                onSetVolumeKeyToggle = viewModel::setVolumeKeyToggleEnabled,
                                onSetKeepScreenOn = viewModel::setKeepScreenOnForBeacons,
                                onSetAutoDim = viewModel::setAutoDimUiEnabled,
                                onSetHaptics = viewModel::setHapticsEnabled,
                                onSetPocketLocked = viewModel::setPocketLocked,
                                onOpenScreenLight = viewModel::openScreenLight,
                                onCloseScreenLight = viewModel::closeScreenLight,
                                onScreenLightColorChange = viewModel::setScreenLightColor,
                                onScreenLightBrightnessChange = viewModel::setScreenLightBrightness,
                                onRefreshShizuku = viewModel::refreshShizuku,
                                onRequestPermission = viewModel::requestShizukuPermission,
                                onRunSelfTest = viewModel::runBypassSelfTest,
                                onBuildReport = viewModel::buildDiagnosticReport,
                                onOpenGuide = viewModel::openSetupGuide,
                                onDismissError = viewModel::dismissError
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val state = viewModel.uiState.value
        val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (isVolumeKey &&
            state.volumeKeyToggleEnabled &&
            !state.isPocketLocked &&
            !state.showSetupGuide &&
            !state.isScreenLightOpen
        ) {
            if (event?.repeatCount == 0) {
                viewModel.toggleTorch()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action != ACTION_LAUNCH_MODE) return
        val modeName = intent.getStringExtra(EXTRA_LAUNCH_MODE) ?: return
        val mode = TorchMode.entries.firstOrNull { it.name == modeName } ?: return
        val autoIgnite = intent.getBooleanExtra(EXTRA_AUTO_IGNITE, true)
        viewModel.handleShortcutIntent(mode, autoIgnite)
    }
}
