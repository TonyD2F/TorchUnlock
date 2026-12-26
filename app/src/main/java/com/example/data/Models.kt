package com.example.data

enum class TorchMode {
    STEADY,
    STROBE,
    SOS
}

enum class TorchEngine {
    SHIZUKU_DIRECT,
    STANDARD_CAMERA,
    UNAVAILABLE
}

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

data class BatteryInfo(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false
)

data class UserPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val lastBrightnessLevel: Int = 1,
    val lastStrobeHz: Int = 6,
    val lastMode: TorchMode = TorchMode.STEADY
)

data class TorchUiState(
    val isTorchOn: Boolean = false,
    val mode: TorchMode = TorchMode.STEADY,
    val brightnessLevel: Int = 1,
    val maxBrightnessLevel: Int = 1,
    val supportsBrightnessControl: Boolean = false,
    val strobeFrequencyHz: Int = 6,
    val sosActiveSymbolIndex: Int = -1,
    val engineInUse: TorchEngine = TorchEngine.STANDARD_CAMERA,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val shizukuPermissionDenied: Boolean = false,
    val batteryInfo: BatteryInfo = BatteryInfo(),
    val hardwareAvailable: Boolean = true,
    val errorMessageRes: Int? = null,
    val lastDiagnosticDetail: String? = null,
    val showSetupGuide: Boolean = false,
    val isPreferencesLoaded: Boolean = false
)

/**
 * International Morse Code SOS timing units:
 * DOT = 1 unit, DASH = 3 units, intra-symbol gap = 1 unit,
 * inter-letter gap = 3 units, word gap = 7 units.
 */
object SosPattern {
    const val UNIT_MS = 180L

    data class Pulse(val symbolIndex: Int, val isOn: Boolean, val durationUnits: Int)

    val sequence: List<Pulse> = buildList {
        // S: · · ·
        add(Pulse(0, true, 1)); add(Pulse(0, false, 1))
        add(Pulse(1, true, 1)); add(Pulse(1, false, 1))
        add(Pulse(2, true, 1)); add(Pulse(2, false, 3))
        // O: — — —
        add(Pulse(3, true, 3)); add(Pulse(3, false, 1))
        add(Pulse(4, true, 3)); add(Pulse(4, false, 1))
        add(Pulse(5, true, 3)); add(Pulse(5, false, 3))
        // S: · · ·
        add(Pulse(6, true, 1)); add(Pulse(6, false, 1))
        add(Pulse(7, true, 1)); add(Pulse(7, false, 1))
        add(Pulse(8, true, 1)); add(Pulse(-1, false, 7))
    }

    // true = dash, false = dot
    val symbolIsDash: List<Boolean> = listOf(
        false, false, false,
        true, true, true,
        false, false, false
    )
}
