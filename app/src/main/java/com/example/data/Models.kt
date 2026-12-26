package com.example.data

enum class TorchMode {
    STEADY,
    STROBE,
    SOS,
    MORSE
}

enum class TorchEngine {
    SHIZUKU_DIRECT,
    SHIZUKU_USER_SERVICE,
    STANDARD_CAMERA,
    UNAVAILABLE
}

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

enum class ScreenLightColor {
    WHITE,
    AMBER,
    RED
}

enum class TierProbeStatus {
    PASS,
    FAIL,
    SKIPPED
}

data class TierTestEntry(
    val status: TierProbeStatus,
    val latencyMs: Long,
    val detail: String
)

data class BypassTestResult(
    val directBinder: TierTestEntry,
    val userService: TierTestEntry,
    val standardCamera: TierTestEntry,
    val timestampMs: Long
)

data class BatteryInfo(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false
)

data class UserPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val lastBrightnessLevel: Int = 1,
    val lastStrobeHz: Int = 6,
    val lastMode: TorchMode = TorchMode.STEADY,
    val holdToLightEnabled: Boolean = false,
    val launchWithTorchOn: Boolean = false,
    val volumeKeyToggleEnabled: Boolean = true,
    val keepScreenOnForBeacons: Boolean = true,
    val autoDimUiEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val autoOffMinutes: Int = 0,
    val customMorseText: String = "HELP",
    val morseLoopEnabled: Boolean = true
)

data class TorchUiState(
    val isTorchOn: Boolean = false,
    val mode: TorchMode = TorchMode.STEADY,
    val brightnessLevel: Int = 1,
    val maxBrightnessLevel: Int = 1,
    val supportsBrightnessControl: Boolean = false,
    val strobeFrequencyHz: Int = 6,
    val sosActiveSymbolIndex: Int = -1,
    val morseActiveCharIndex: Int = -1,
    val morseActiveSymbol: String = "",
    val customMorseText: String = "HELP",
    val morseLoopEnabled: Boolean = true,
    val engineInUse: TorchEngine = TorchEngine.STANDARD_CAMERA,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val isUserServiceBound: Boolean = false,
    val shizukuPermissionDenied: Boolean = false,
    val batteryInfo: BatteryInfo = BatteryInfo(),
    val hardwareAvailable: Boolean = true,
    val errorMessageRes: Int? = null,
    val lastDiagnosticDetail: String? = null,
    val showSetupGuide: Boolean = false,
    val isPreferencesLoaded: Boolean = false,
    // Trigger & battery preferences
    val holdToLightEnabled: Boolean = false,
    val launchWithTorchOn: Boolean = false,
    val volumeKeyToggleEnabled: Boolean = true,
    val keepScreenOnForBeacons: Boolean = true,
    val autoDimUiEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val autoOffMinutes: Int = 0,
    val autoOffRemainingSeconds: Int = 0,
    // Interactive overlays & tools
    val isPocketLocked: Boolean = false,
    val isScreenLightOpen: Boolean = false,
    val screenLightColor: ScreenLightColor = ScreenLightColor.WHITE,
    val screenLightBrightness: Float = 1f,
    val isRunningBypassTest: Boolean = false,
    val bypassTestResult: BypassTestResult? = null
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

    val symbolIsDash: List<Boolean> = listOf(
        false, false, false,
        true, true, true,
        false, false, false
    )
}
