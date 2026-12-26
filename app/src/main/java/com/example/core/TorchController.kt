package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.example.R
import com.example.data.BypassTestResult
import com.example.data.MorseEncoder
import com.example.data.SosPattern
import com.example.data.TierProbeStatus
import com.example.data.TierTestEntry
import com.example.data.TorchEngine
import com.example.data.TorchMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.ShizukuBinderWrapper
import java.lang.reflect.Method

data class TorchHardwareSnapshot(
    val isTorchOn: Boolean = false,
    val mode: TorchMode = TorchMode.STEADY,
    val brightnessLevel: Int = 1,
    val maxBrightnessLevel: Int = 1,
    val supportsBrightnessControl: Boolean = false,
    val strobeFrequencyHz: Int = 6,
    val sosActiveSymbolIndex: Int = -1,
    val morseActiveCharIndex: Int = -1,
    val morseActiveSymbol: String = "",
    val engineInUse: TorchEngine = TorchEngine.STANDARD_CAMERA,
    val hardwareAvailable: Boolean = true,
    val errorMessageRes: Int? = null,
    val lastDiagnosticDetail: String? = null
)

/**
 * Shared singleton torch controller used by MainActivity, TorchTileService, and app shortcuts.
 *
 * Three-tier execution pipeline for silently bypassing OEM low-battery flashlight restrictions:
 *   1. ShizukuBinderWrapper -> media.camera (ICameraService)
 *   2. Shizuku UserService AIDL running inside Shizuku's privileged shell/root process
 *   3. Standard Android CameraManager fallback
 */
class TorchController(
    context: Context,
    private val shizukuManager: ShizukuManager
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val clientToken: IBinder = Binder()
    private val cameraId: String?
    private val maxStrength: Int
    private val defaultStrength: Int
    private val supportsStrength: Boolean

    private var patternJob: Job? = null

    @Volatile
    private var isPatternRunning: Boolean = false

    @Volatile
    private var desiredMode: TorchMode = TorchMode.STEADY

    @Volatile
    private var desiredBrightness: Int = 1

    @Volatile
    private var desiredStrobeHz: Int = 6

    @Volatile
    private var desiredMorseText: String = "HELP"

    @Volatile
    private var desiredMorseLoop: Boolean = true

    private val _state: MutableStateFlow<TorchHardwareSnapshot>
    val state: StateFlow<TorchHardwareSnapshot>

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(changedCameraId: String, enabled: Boolean) {
            if (changedCameraId != cameraId) return
            if (isPatternRunning) return
            _state.value = _state.value.copy(
                isTorchOn = enabled,
                errorMessageRes = if (enabled) null else _state.value.errorMessageRes
            )
        }

        override fun onTorchModeUnavailable(changedCameraId: String) {
            if (changedCameraId != cameraId) return
            if (!isPatternRunning && _state.value.isTorchOn) {
                _state.value = _state.value.copy(
                    isTorchOn = false,
                    errorMessageRes = R.string.error_camera_busy
                )
            }
        }
    }

    init {
        cameraId = findFlashCameraId()
        var detectedMax = 1
        var detectedDefault = 1
        var hasStrength = false
        val detectedCameraId = cameraId
        if (detectedCameraId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val chars = cameraManager.getCameraCharacteristics(detectedCameraId)
                val maxLvl = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                val defLvl = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1
                if (maxLvl > 1) {
                    detectedMax = maxLvl
                    detectedDefault = defLvl.coerceIn(1, maxLvl)
                    hasStrength = true
                }
            }
        }
        maxStrength = detectedMax
        defaultStrength = detectedDefault
        supportsStrength = hasStrength
        desiredBrightness = defaultStrength

        val available = cameraId != null
        _state = MutableStateFlow(
            TorchHardwareSnapshot(
                brightnessLevel = defaultStrength,
                maxBrightnessLevel = maxStrength,
                supportsBrightnessControl = supportsStrength,
                hardwareAvailable = available,
                engineInUse = when {
                    !available -> TorchEngine.UNAVAILABLE
                    shizukuManager.isReady() -> TorchEngine.SHIZUKU_DIRECT
                    else -> TorchEngine.STANDARD_CAMERA
                },
                errorMessageRes = if (available) null else R.string.error_no_flash
            )
        )
        state = _state.asStateFlow()

        if (available) {
            runCatching { cameraManager.registerTorchCallback(torchCallback, mainHandler) }
        }
    }

    private fun findFlashCameraId(): String? {
        return runCatching {
            val ids = cameraManager.cameraIdList
            ids.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun applyInitialPreferences(
        mode: TorchMode,
        brightness: Int,
        strobeHz: Int,
        morseText: String,
        morseLoop: Boolean
    ) {
        desiredMode = mode
        desiredBrightness = brightness.coerceIn(1, maxStrength)
        desiredStrobeHz = strobeHz.coerceIn(1, 15)
        desiredMorseText = MorseEncoder.sanitize(morseText)
        desiredMorseLoop = morseLoop
        _state.value = _state.value.copy(
            mode = desiredMode,
            brightnessLevel = desiredBrightness,
            strobeFrequencyHz = desiredStrobeHz
        )
    }

    fun updateMorseConfig(text: String, loop: Boolean) {
        desiredMorseText = MorseEncoder.sanitize(text)
        desiredMorseLoop = loop
    }

    fun syncEngineBadge() {
        val engine = when {
            cameraId == null -> TorchEngine.UNAVAILABLE
            shizukuManager.isReady() && _state.value.engineInUse == TorchEngine.SHIZUKU_USER_SERVICE ->
                TorchEngine.SHIZUKU_USER_SERVICE
            shizukuManager.isReady() -> TorchEngine.SHIZUKU_DIRECT
            else -> TorchEngine.STANDARD_CAMERA
        }
        if (_state.value.engineInUse != engine) {
            _state.value = _state.value.copy(engineInUse = engine)
        }
    }

    fun toggleTorch() {
        if (_state.value.isTorchOn) turnOff() else turnOn()
    }

    fun turnOn() {
        if (cameraId == null) {
            _state.value = _state.value.copy(
                isTorchOn = false,
                engineInUse = TorchEngine.UNAVAILABLE,
                errorMessageRes = R.string.error_no_flash
            )
            return
        }

        // Silent bypass: no battery-level warning or dialog
        cancelPatternLoop()

        when (desiredMode) {
            TorchMode.STEADY -> {
                val result = setHardwareTorch(enabled = true, strength = desiredBrightness)
                _state.value = _state.value.copy(
                    isTorchOn = result.success,
                    engineInUse = result.engine,
                    sosActiveSymbolIndex = -1,
                    morseActiveCharIndex = -1,
                    morseActiveSymbol = "",
                    errorMessageRes = result.errorRes,
                    lastDiagnosticDetail = result.diagnostic
                )
            }

            TorchMode.STROBE -> {
                isPatternRunning = true
                _state.value = _state.value.copy(
                    isTorchOn = true,
                    sosActiveSymbolIndex = -1,
                    morseActiveCharIndex = -1,
                    morseActiveSymbol = "",
                    errorMessageRes = null
                )
                patternJob = scope.launch {
                    var ledOn = true
                    while (isActive) {
                        val res = setHardwareTorch(enabled = ledOn, strength = desiredBrightness)
                        _state.value = _state.value.copy(
                            engineInUse = res.engine,
                            lastDiagnosticDetail = res.diagnostic
                        )
                        if (!res.success && ledOn) {
                            isPatternRunning = false
                            _state.value = _state.value.copy(
                                isTorchOn = false,
                                errorMessageRes = res.errorRes
                            )
                            break
                        }
                        val halfPeriodMs = (500L / desiredStrobeHz.coerceIn(1, 15)).coerceAtLeast(33L)
                        delay(halfPeriodMs)
                        ledOn = !ledOn
                    }
                }
            }

            TorchMode.SOS -> {
                isPatternRunning = true
                _state.value = _state.value.copy(
                    isTorchOn = true,
                    morseActiveCharIndex = -1,
                    morseActiveSymbol = "",
                    errorMessageRes = null
                )
                patternJob = scope.launch {
                    while (isActive) {
                        for (pulse in SosPattern.sequence) {
                            if (!isActive) break
                            _state.value = _state.value.copy(sosActiveSymbolIndex = pulse.symbolIndex)
                            val res = setHardwareTorch(enabled = pulse.isOn, strength = desiredBrightness)
                            _state.value = _state.value.copy(
                                engineInUse = res.engine,
                                lastDiagnosticDetail = res.diagnostic
                            )
                            if (!res.success && pulse.isOn) {
                                isPatternRunning = false
                                _state.value = _state.value.copy(
                                    isTorchOn = false,
                                    sosActiveSymbolIndex = -1,
                                    errorMessageRes = res.errorRes
                                )
                                return@launch
                            }
                            delay(pulse.durationUnits * SosPattern.UNIT_MS)
                        }
                    }
                }
            }

            TorchMode.MORSE -> {
                val pulses = MorseEncoder.encode(desiredMorseText)
                if (pulses.isEmpty()) {
                    _state.value = _state.value.copy(
                        isTorchOn = false,
                        morseActiveCharIndex = -1,
                        morseActiveSymbol = ""
                    )
                    return
                }
                isPatternRunning = true
                _state.value = _state.value.copy(
                    isTorchOn = true,
                    sosActiveSymbolIndex = -1,
                    errorMessageRes = null
                )
                patternJob = scope.launch {
                    do {
                        val activePulses = MorseEncoder.encode(desiredMorseText)
                        if (activePulses.isEmpty()) break
                        for (pulse in activePulses) {
                            if (!isActive) break
                            _state.value = _state.value.copy(
                                morseActiveCharIndex = pulse.charIndex,
                                morseActiveSymbol = pulse.displaySymbol
                            )
                            val res = setHardwareTorch(enabled = pulse.isOn, strength = desiredBrightness)
                            _state.value = _state.value.copy(
                                engineInUse = res.engine,
                                lastDiagnosticDetail = res.diagnostic
                            )
                            if (!res.success && pulse.isOn) {
                                isPatternRunning = false
                                _state.value = _state.value.copy(
                                    isTorchOn = false,
                                    morseActiveCharIndex = -1,
                                    morseActiveSymbol = "",
                                    errorMessageRes = res.errorRes
                                )
                                return@launch
                            }
                            delay(pulse.durationUnits * MorseEncoder.UNIT_MS)
                        }
                    } while (isActive && desiredMorseLoop)

                    if (isActive) {
                        setHardwareTorch(enabled = false, strength = desiredBrightness)
                        isPatternRunning = false
                        _state.value = _state.value.copy(
                            isTorchOn = false,
                            morseActiveCharIndex = -1,
                            morseActiveSymbol = ""
                        )
                    }
                }
            }
        }
    }

    fun turnOff() {
        cancelPatternLoop()
        if (cameraId == null) {
            _state.value = _state.value.copy(
                isTorchOn = false,
                sosActiveSymbolIndex = -1,
                morseActiveCharIndex = -1,
                morseActiveSymbol = ""
            )
            return
        }
        val result = setHardwareTorch(enabled = false, strength = desiredBrightness)
        _state.value = _state.value.copy(
            isTorchOn = false,
            sosActiveSymbolIndex = -1,
            morseActiveCharIndex = -1,
            morseActiveSymbol = "",
            engineInUse = result.engine,
            errorMessageRes = if (result.success) null else result.errorRes,
            lastDiagnosticDetail = result.diagnostic
        )
    }

    fun setMode(mode: TorchMode) {
        if (desiredMode == mode) return
        desiredMode = mode
        val wasOn = _state.value.isTorchOn
        _state.value = _state.value.copy(
            mode = mode,
            sosActiveSymbolIndex = if (mode == TorchMode.SOS && wasOn) 0 else -1,
            morseActiveCharIndex = -1,
            morseActiveSymbol = ""
        )
        if (wasOn) turnOn()
    }

    fun setBrightnessLevel(level: Int) {
        val clamped = level.coerceIn(1, maxStrength)
        desiredBrightness = clamped
        _state.value = _state.value.copy(brightnessLevel = clamped)
        if (_state.value.isTorchOn && desiredMode == TorchMode.STEADY && supportsStrength) {
            val result = setHardwareTorch(enabled = true, strength = clamped)
            _state.value = _state.value.copy(
                engineInUse = result.engine,
                errorMessageRes = result.errorRes,
                lastDiagnosticDetail = result.diagnostic
            )
        }
    }

    fun setStrobeFrequencyHz(hz: Int) {
        val clamped = hz.coerceIn(1, 15)
        desiredStrobeHz = clamped
        _state.value = _state.value.copy(strobeFrequencyHz = clamped)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessageRes = null)
    }

    /**
     * Probes all three torch control tiers and restores the previous torch state afterwards.
     */
    suspend fun runBypassSelfTest(): BypassTestResult = withContext(Dispatchers.IO) {
        val id = cameraId
        val shizukuReady = shizukuManager.isReady()
        if (shizukuReady) {
            shizukuManager.bindUserServiceIfPossible()
        }

        // Tier 1 probe: ShizukuBinderWrapper -> ICameraService
        val tier1 = if (!shizukuReady) {
            TierTestEntry(TierProbeStatus.SKIPPED, 0L, "Shizuku not authorized")
        } else if (id == null) {
            TierTestEntry(TierProbeStatus.SKIPPED, 0L, "No flash hardware")
        } else {
            val start = SystemClock.elapsedRealtime()
            val err = probeDirectBinder()
            val elapsed = SystemClock.elapsedRealtime() - start
            if (err == null) {
                TierTestEntry(TierProbeStatus.PASS, elapsed, "ICameraService accessible via wrapper")
            } else {
                TierTestEntry(TierProbeStatus.FAIL, elapsed, err)
            }
        }

        // Tier 2 probe: Shizuku privileged UserService AIDL
        val tier2 = if (!shizukuReady) {
            TierTestEntry(TierProbeStatus.SKIPPED, 0L, "Shizuku not authorized")
        } else {
            val service = shizukuManager.getUserService()
            if (service == null) {
                TierTestEntry(TierProbeStatus.SKIPPED, 0L, "UserService binding still initializing")
            } else {
                val start = SystemClock.elapsedRealtime()
                val err = runCatching { service.probeCameraService() }
                    .getOrElse { it.message ?: it.javaClass.simpleName }
                val elapsed = SystemClock.elapsedRealtime() - start
                if (err == null) {
                    TierTestEntry(TierProbeStatus.PASS, elapsed, "Privileged UserService reached media.camera")
                } else {
                    TierTestEntry(TierProbeStatus.FAIL, elapsed, err)
                }
            }
        }

        // Tier 3 probe: Standard CameraManager hardware presence
        val tier3 = if (id == null) {
            TierTestEntry(TierProbeStatus.FAIL, 0L, "No flash camera ID found")
        } else {
            val start = SystemClock.elapsedRealtime()
            val err = runCatching {
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) null
                else "FLASH_INFO_AVAILABLE is false"
            }.getOrElse { it.message ?: it.javaClass.simpleName }
            val elapsed = SystemClock.elapsedRealtime() - start
            if (err == null) {
                TierTestEntry(
                    TierProbeStatus.PASS,
                    elapsed,
                    if (supportsStrength) "Ready ($maxStrength levels)" else "Ready (single level)"
                )
            } else {
                TierTestEntry(TierProbeStatus.FAIL, elapsed, err)
            }
        }

        BypassTestResult(
            directBinder = tier1,
            userService = tier2,
            standardCamera = tier3,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun cancelPatternLoop() {
        isPatternRunning = false
        patternJob?.cancel()
        patternJob = null
    }

    private data class TorchOpResult(
        val success: Boolean,
        val engine: TorchEngine,
        val errorRes: Int? = null,
        val diagnostic: String? = null
    )

    private fun setHardwareTorch(enabled: Boolean, strength: Int): TorchOpResult {
        val id = cameraId ?: return TorchOpResult(false, TorchEngine.UNAVAILABLE, R.string.error_no_flash)
        val clampedStrength = strength.coerceIn(1, maxStrength)
        val diagnosticParts = mutableListOf<String>()

        if (shizukuManager.isReady()) {
            // Tier 1: Direct ICameraService binder invocation through ShizukuBinderWrapper
            val directErr = invokeShizukuCameraService(id, enabled, clampedStrength)
            if (directErr == null) {
                return TorchOpResult(
                    success = true,
                    engine = TorchEngine.SHIZUKU_DIRECT,
                    diagnostic = "Tier 1 direct binder active"
                )
            }
            diagnosticParts.add("T1: $directErr")

            // Tier 2: Privileged Shizuku UserService AIDL process
            shizukuManager.bindUserServiceIfPossible()
            val service = shizukuManager.getUserService()
            if (service != null) {
                val serviceErr = runCatching {
                    service.setTorch(
                        id,
                        enabled,
                        clampedStrength,
                        supportsStrength && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    )
                }.getOrElse { it.message ?: it.javaClass.simpleName }
                if (serviceErr == null) {
                    return TorchOpResult(
                        success = true,
                        engine = TorchEngine.SHIZUKU_USER_SERVICE,
                        diagnostic = "Tier 2 UserService active"
                    )
                }
                diagnosticParts.add("T2: $serviceErr")
            } else {
                diagnosticParts.add("T2: UserService standby")
            }
        }

        // Tier 3: Standard CameraManager fallback
        return try {
            if (enabled && supportsStrength && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cameraManager.turnOnTorchWithStrengthLevel(id, clampedStrength)
            } else {
                cameraManager.setTorchMode(id, enabled)
            }
            TorchOpResult(
                success = true,
                engine = TorchEngine.STANDARD_CAMERA,
                diagnostic = diagnosticParts.takeIf { it.isNotEmpty() }?.joinToString(" | ")
            )
        } catch (e: CameraAccessException) {
            val errRes = when (e.reason) {
                CameraAccessException.CAMERA_IN_USE,
                CameraAccessException.MAX_CAMERAS_IN_USE -> R.string.error_camera_busy
                else -> R.string.error_torch_failed
            }
            TorchOpResult(
                success = false,
                engine = TorchEngine.STANDARD_CAMERA,
                errorRes = errRes,
                diagnostic = (diagnosticParts + (e.message ?: "CameraAccessException")).joinToString(" | ")
            )
        } catch (e: Throwable) {
            TorchOpResult(
                success = false,
                engine = TorchEngine.STANDARD_CAMERA,
                errorRes = R.string.error_torch_failed,
                diagnostic = (diagnosticParts + (e.message ?: e.javaClass.simpleName)).joinToString(" | ")
            )
        }
    }

    @SuppressLint("PrivateApi")
    private fun probeDirectBinder(): String? {
        return try {
            val serviceManagerClass = Class.forName("android.os.ServiceManager")
            val getService = serviceManagerClass.getMethod("getService", String::class.java)
            val rawBinder = getService.invoke(null, "media.camera") as? IBinder
                ?: return "media.camera binder unavailable"
            val wrappedBinder = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.hardware.ICameraService\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val cameraService = asInterface.invoke(null, wrappedBinder)
                ?: return "ICameraService stub cast failed"
            val hasMethod = findMatchingMethod(
                cameraService.javaClass,
                "setTorchMode",
                listOf(String::class.java, Boolean::class.javaPrimitiveType!!, IBinder::class.java)
            ) != null
            if (hasMethod) null else "setTorchMode missing on ICameraService"
        } catch (t: Throwable) {
            t.cause?.message ?: t.message ?: t.javaClass.simpleName
        }
    }

    @SuppressLint("PrivateApi")
    private fun invokeShizukuCameraService(
        targetCameraId: String,
        enabled: Boolean,
        strengthLevel: Int
    ): String? {
        return try {
            val serviceManagerClass = Class.forName("android.os.ServiceManager")
            val getService = serviceManagerClass.getMethod("getService", String::class.java)
            val rawBinder = getService.invoke(null, "media.camera") as? IBinder
                ?: return "media.camera binder unavailable"

            val wrappedBinder = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.hardware.ICameraService\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val cameraService = asInterface.invoke(null, wrappedBinder)
                ?: return "ICameraService stub cast failed"

            val serviceClass = cameraService.javaClass
            if (enabled && supportsStrength && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val strengthMethod = findMatchingMethod(
                    serviceClass,
                    "turnOnTorchWithStrengthLevel",
                    listOf(String::class.java, Int::class.javaPrimitiveType!!, IBinder::class.java)
                )
                if (strengthMethod != null) {
                    val args = buildArgsForSignature(
                        strengthMethod,
                        arrayOf(targetCameraId, strengthLevel, clientToken)
                    )
                    strengthMethod.invoke(cameraService, *args)
                    return null
                }
            }

            val torchMethod = findMatchingMethod(
                serviceClass,
                "setTorchMode",
                listOf(String::class.java, Boolean::class.javaPrimitiveType!!, IBinder::class.java)
            ) ?: return "setTorchMode method not found on ICameraService"

            val args = buildArgsForSignature(
                torchMethod,
                arrayOf(targetCameraId, enabled, clientToken)
            )
            torchMethod.invoke(cameraService, *args)
            null
        } catch (t: Throwable) {
            t.cause?.message ?: t.message ?: t.javaClass.simpleName
        }
    }

    private fun findMatchingMethod(
        clazz: Class<*>,
        name: String,
        requiredPrefix: List<Class<*>>
    ): Method? {
        val methods = clazz.methods + clazz.declaredMethods
        return methods.firstOrNull { method ->
            if (method.name != name) return@firstOrNull false
            val params = method.parameterTypes
            if (params.size < requiredPrefix.size) return@firstOrNull false
            val prefixMatches = requiredPrefix.indices.all { idx ->
                params[idx].isAssignableFrom(requiredPrefix[idx]) || params[idx] == requiredPrefix[idx]
            }
            if (!prefixMatches) return@firstOrNull false
            (requiredPrefix.size until params.size).all { idx ->
                params[idx] == Int::class.javaPrimitiveType || params[idx] == Boolean::class.javaPrimitiveType
            }
        }?.apply { isAccessible = true }
    }

    private fun buildArgsForSignature(method: Method, prefixArgs: Array<Any>): Array<Any> {
        val params = method.parameterTypes
        return Array(params.size) { idx ->
            when {
                idx < prefixArgs.size -> prefixArgs[idx]
                params[idx] == Int::class.javaPrimitiveType -> 0
                params[idx] == Boolean::class.javaPrimitiveType -> false
                else -> 0
            }
        }
    }
}
