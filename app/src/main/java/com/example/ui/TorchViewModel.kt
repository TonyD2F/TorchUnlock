package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.BatteryMonitor
import com.example.core.ShizukuManager
import com.example.core.TorchController
import com.example.data.PreferencesRepository
import com.example.data.TorchMode
import com.example.data.TorchUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TorchViewModel(
    private val torchController: TorchController,
    private val shizukuManager: ShizukuManager,
    private val batteryMonitor: BatteryMonitor,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val manualShowGuide = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<TorchUiState> = combine(
        torchController.state,
        shizukuManager.status,
        shizukuManager.permissionDenied,
        batteryMonitor.batteryInfo,
        combine(preferencesRepository.preferencesFlow, manualShowGuide) { prefs, override ->
            prefs to override
        }
    ) { torch, shizukuStatus, permDenied, battery, (prefs, guideOverride) ->
        val showGuide = guideOverride ?: !prefs.hasCompletedOnboarding
        TorchUiState(
            isTorchOn = torch.isTorchOn,
            mode = torch.mode,
            brightnessLevel = torch.brightnessLevel,
            maxBrightnessLevel = torch.maxBrightnessLevel,
            supportsBrightnessControl = torch.supportsBrightnessControl,
            strobeFrequencyHz = torch.strobeFrequencyHz,
            sosActiveSymbolIndex = torch.sosActiveSymbolIndex,
            engineInUse = torch.engineInUse,
            shizukuStatus = shizukuStatus,
            shizukuPermissionDenied = permDenied,
            batteryInfo = battery,
            hardwareAvailable = torch.hardwareAvailable,
            errorMessageRes = torch.errorMessageRes,
            lastDiagnosticDetail = torch.lastDiagnosticDetail,
            showSetupGuide = showGuide,
            isPreferencesLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TorchUiState(
            isTorchOn = torchController.state.value.isTorchOn,
            mode = torchController.state.value.mode,
            brightnessLevel = torchController.state.value.brightnessLevel,
            maxBrightnessLevel = torchController.state.value.maxBrightnessLevel,
            supportsBrightnessControl = torchController.state.value.supportsBrightnessControl,
            strobeFrequencyHz = torchController.state.value.strobeFrequencyHz,
            engineInUse = torchController.state.value.engineInUse,
            shizukuStatus = shizukuManager.status.value,
            batteryInfo = batteryMonitor.batteryInfo.value,
            hardwareAvailable = torchController.state.value.hardwareAvailable,
            isPreferencesLoaded = false
        )
    )

    fun onAppResumed() {
        shizukuManager.refreshStatus()
        torchController.syncEngineBadge()
    }

    fun toggleTorch() {
        shizukuManager.refreshStatus()
        torchController.toggleTorch()
    }

    fun selectMode(mode: TorchMode) {
        torchController.setMode(mode)
        viewModelScope.launch {
            preferencesRepository.setLastMode(mode)
        }
    }

    fun updateBrightness(level: Int) {
        torchController.setBrightnessLevel(level)
        viewModelScope.launch {
            preferencesRepository.setLastBrightnessLevel(level)
        }
    }

    fun updateStrobeFrequency(hz: Int) {
        torchController.setStrobeFrequencyHz(hz)
        viewModelScope.launch {
            preferencesRepository.setLastStrobeHz(hz)
        }
    }

    fun refreshShizuku() {
        shizukuManager.refreshStatus()
        torchController.syncEngineBadge()
    }

    fun requestShizukuPermission() {
        shizukuManager.requestPermission()
    }

    fun openShizukuApp() {
        shizukuManager.openShizukuApp()
    }

    fun openShizukuDownload() {
        shizukuManager.openShizukuDownloadPage()
    }

    fun isShizukuInstalled(): Boolean = shizukuManager.isShizukuInstalled()

    fun isShizukuRunning(): Boolean = shizukuManager.isShizukuBinderAlive()

    fun openSetupGuide() {
        shizukuManager.refreshStatus()
        manualShowGuide.value = true
    }

    fun completeSetupGuide() {
        manualShowGuide.value = false
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun dismissError() {
        torchController.clearError()
    }

    class Factory(
        private val torchController: TorchController,
        private val shizukuManager: ShizukuManager,
        private val batteryMonitor: BatteryMonitor,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TorchViewModel(
                torchController = torchController,
                shizukuManager = shizukuManager,
                batteryMonitor = batteryMonitor,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
