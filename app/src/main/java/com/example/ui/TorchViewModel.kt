package com.example.ui

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.BatteryMonitor
import com.example.core.ShizukuManager
import com.example.core.TorchController
import com.example.data.BypassTestResult
import com.example.data.MorseEncoder
import com.example.data.PreferencesRepository
import com.example.data.ScreenLightColor
import com.example.data.TorchMode
import com.example.data.TorchUiState
import com.example.data.UserPreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class TransientUiOverlayState(
    val manualShowGuide: Boolean? = null,
    val isPocketLocked: Boolean = false,
    val isScreenLightOpen: Boolean = false,
    val screenLightColor: ScreenLightColor = ScreenLightColor.WHITE,
    val screenLightBrightness: Float = 1f,
    val autoOffRemainingSeconds: Int = 0,
    val isRunningBypassTest: Boolean = false,
    val bypassTestResult: BypassTestResult? = null
)

class TorchViewModel(
    private val torchController: TorchController,
    private val shizukuManager: ShizukuManager,
    private val batteryMonitor: BatteryMonitor,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val overlay = MutableStateFlow(TransientUiOverlayState())
    private var autoOffJob: Job? = null
    private var hasHandledInitialLaunch = false
    private var currentPrefs = UserPreferences()

    val uiState: StateFlow<TorchUiState> = combine(
        torchController.state,
        combine(
            shizukuManager.status,
            shizukuManager.isUserServiceBound,
            shizukuManager.permissionDenied
        ) { status, bound, denied -> Triple(status, bound, denied) },
        batteryMonitor.batteryInfo,
        preferencesRepository.preferencesFlow,
        overlay
    ) { torch, (shizukuStatus, bound, permDenied), battery, prefs, ov ->
        currentPrefs = prefs
        val showGuide = ov.manualShowGuide ?: !prefs.hasCompletedOnboarding
        TorchUiState(
            isTorchOn = torch.isTorchOn,
            mode = torch.mode,
            brightnessLevel = torch.brightnessLevel,
            maxBrightnessLevel = torch.maxBrightnessLevel,
            supportsBrightnessControl = torch.supportsBrightnessControl,
            strobeFrequencyHz = torch.strobeFrequencyHz,
            sosActiveSymbolIndex = torch.sosActiveSymbolIndex,
            morseActiveCharIndex = torch.morseActiveCharIndex,
            morseActiveSymbol = torch.morseActiveSymbol,
            customMorseText = prefs.customMorseText,
            morseLoopEnabled = prefs.morseLoopEnabled,
            engineInUse = torch.engineInUse,
            shizukuStatus = shizukuStatus,
            isUserServiceBound = bound,
            shizukuPermissionDenied = permDenied,
            batteryInfo = battery,
            hardwareAvailable = torch.hardwareAvailable,
            errorMessageRes = torch.errorMessageRes,
            lastDiagnosticDetail = torch.lastDiagnosticDetail,
            showSetupGuide = showGuide,
            isPreferencesLoaded = true,
            holdToLightEnabled = prefs.holdToLightEnabled,
            launchWithTorchOn = prefs.launchWithTorchOn,
            volumeKeyToggleEnabled = prefs.volumeKeyToggleEnabled,
            keepScreenOnForBeacons = prefs.keepScreenOnForBeacons,
            autoDimUiEnabled = prefs.autoDimUiEnabled,
            hapticsEnabled = prefs.hapticsEnabled,
            autoOffMinutes = prefs.autoOffMinutes,
            autoOffRemainingSeconds = ov.autoOffRemainingSeconds,
            isPocketLocked = ov.isPocketLocked,
            isScreenLightOpen = ov.isScreenLightOpen,
            screenLightColor = ov.screenLightColor,
            screenLightBrightness = ov.screenLightBrightness,
            isRunningBypassTest = ov.isRunningBypassTest,
            bypassTestResult = ov.bypassTestResult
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
            isUserServiceBound = shizukuManager.isUserServiceBound.value,
            batteryInfo = batteryMonitor.batteryInfo.value,
            hardwareAvailable = torchController.state.value.hardwareAvailable,
            isPreferencesLoaded = false
        )
    )

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            currentPrefs = prefs
            torchController.updateMorseConfig(prefs.customMorseText, prefs.morseLoopEnabled)
            if (!hasHandledInitialLaunch) {
                hasHandledInitialLaunch = true
                if (prefs.launchWithTorchOn && prefs.hasCompletedOnboarding) {
                    turnTorchOn()
                }
            }
        }
    }

    fun handleShortcutIntent(mode: TorchMode?, autoIgnite: Boolean) {
        if (mode == null) return
        hasHandledInitialLaunch = true
        torchController.setMode(mode)
        viewModelScope.launch {
            preferencesRepository.setLastMode(mode)
        }
        overlay.value = overlay.value.copy(manualShowGuide = false, isScreenLightOpen = false)
        if (autoIgnite) {
            turnTorchOn()
        }
    }

    fun onAppResumed() {
        shizukuManager.refreshStatus()
        torchController.syncEngineBadge()
    }

    fun toggleTorch() {
        if (overlay.value.isPocketLocked) return
        shizukuManager.refreshStatus()
        if (torchController.state.value.isTorchOn) {
            turnTorchOff()
        } else {
            turnTorchOn()
        }
    }

    fun turnTorchOn() {
        shizukuManager.refreshStatus()
        torchController.turnOn()
        if (torchController.state.value.isTorchOn) {
            startAutoOffTimerIfConfigured(currentPrefs.autoOffMinutes)
        }
    }

    fun turnTorchOff() {
        cancelAutoOffTimer()
        torchController.turnOff()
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

    fun updateCustomMorseText(raw: String) {
        val clean = MorseEncoder.sanitize(raw)
        torchController.updateMorseConfig(clean, currentPrefs.morseLoopEnabled)
        viewModelScope.launch {
            preferencesRepository.setCustomMorseText(clean)
        }
    }

    fun setMorseLoopEnabled(enabled: Boolean) {
        torchController.updateMorseConfig(currentPrefs.customMorseText, enabled)
        viewModelScope.launch {
            preferencesRepository.setMorseLoopEnabled(enabled)
        }
    }

    fun setHoldToLightEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHoldToLightEnabled(enabled) }
    }

    fun setLaunchWithTorchOn(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLaunchWithTorchOn(enabled) }
    }

    fun setVolumeKeyToggleEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVolumeKeyToggleEnabled(enabled) }
    }

    fun setKeepScreenOnForBeacons(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepScreenOnForBeacons(enabled) }
    }

    fun setAutoDimUiEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDimUiEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setAutoOffMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setAutoOffMinutes(minutes)
        }
        if (torchController.state.value.isTorchOn) {
            startAutoOffTimerIfConfigured(minutes)
        } else if (minutes == 0) {
            cancelAutoOffTimer()
        }
    }

    private fun startAutoOffTimerIfConfigured(minutes: Int) {
        cancelAutoOffTimer()
        if (minutes <= 0) return
        val totalSeconds = minutes * 60
        overlay.value = overlay.value.copy(autoOffRemainingSeconds = totalSeconds)
        autoOffJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && torchController.state.value.isTorchOn) {
                delay(1_000L)
                remaining -= 1
                overlay.value = overlay.value.copy(autoOffRemainingSeconds = remaining)
            }
            if (remaining <= 0 && torchController.state.value.isTorchOn) {
                torchController.turnOff()
            }
            overlay.value = overlay.value.copy(autoOffRemainingSeconds = 0)
        }
    }

    private fun cancelAutoOffTimer() {
        autoOffJob?.cancel()
        autoOffJob = null
        if (overlay.value.autoOffRemainingSeconds != 0) {
            overlay.value = overlay.value.copy(autoOffRemainingSeconds = 0)
        }
    }

    fun setPocketLocked(locked: Boolean) {
        overlay.value = overlay.value.copy(isPocketLocked = locked)
    }

    fun openScreenLight() {
        overlay.value = overlay.value.copy(isScreenLightOpen = true)
    }

    fun closeScreenLight() {
        overlay.value = overlay.value.copy(isScreenLightOpen = false)
    }

    fun setScreenLightColor(color: ScreenLightColor) {
        overlay.value = overlay.value.copy(screenLightColor = color)
    }

    fun setScreenLightBrightness(value: Float) {
        overlay.value = overlay.value.copy(screenLightBrightness = value.coerceIn(0.15f, 1f))
    }

    fun runBypassSelfTest() {
        if (overlay.value.isRunningBypassTest) return
        overlay.value = overlay.value.copy(isRunningBypassTest = true)
        viewModelScope.launch {
            val result = torchController.runBypassSelfTest()
            overlay.value = overlay.value.copy(
                isRunningBypassTest = false,
                bypassTestResult = result
            )
        }
    }

    fun buildDiagnosticReport(): String {
        val state = uiState.value
        return buildString {
            appendLine("=== TorchUnlock Diagnostics ===")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Battery: ${state.batteryInfo.levelPercent}% (charging=${state.batteryInfo.isCharging})")
            appendLine("Shizuku Status: ${state.shizukuStatus.name}")
            appendLine("UserService Bound: ${state.isUserServiceBound}")
            appendLine("Active Engine: ${state.engineInUse.name}")
            appendLine("Brightness Levels: ${if (state.supportsBrightnessControl) state.maxBrightnessLevel else 1}")
            state.lastDiagnosticDetail?.let { appendLine("Last Note: $it") }
            state.bypassTestResult?.let { test ->
                appendLine("--- Self-Test ---")
                appendLine("T1 Direct Binder: ${test.directBinder.status} (${test.directBinder.latencyMs}ms) - ${test.directBinder.detail}")
                appendLine("T2 UserService: ${test.userService.status} (${test.userService.latencyMs}ms) - ${test.userService.detail}")
                appendLine("T3 CameraManager: ${test.standardCamera.status} (${test.standardCamera.latencyMs}ms) - ${test.standardCamera.detail}")
            }
        }.trim()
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

    fun openSetupGuide() {
        shizukuManager.refreshStatus()
        overlay.value = overlay.value.copy(manualShowGuide = true)
    }

    fun completeSetupGuide() {
        overlay.value = overlay.value.copy(manualShowGuide = false)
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
