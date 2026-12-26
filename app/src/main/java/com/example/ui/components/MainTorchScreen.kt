package com.example.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScreenLightColor
import com.example.data.ShizukuStatus
import com.example.data.TorchEngine
import com.example.data.TorchMode
import com.example.data.TorchUiState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainTorchScreen(
    uiState: TorchUiState,
    onToggleTorch: () -> Unit,
    onTurnOn: () -> Unit,
    onTurnOff: () -> Unit,
    onSelectMode: (TorchMode) -> Unit,
    onUpdateBrightness: (Int) -> Unit,
    onUpdateStrobeHz: (Int) -> Unit,
    onUpdateMorseText: (String) -> Unit,
    onSetMorseLoop: (Boolean) -> Unit,
    onSetAutoOffMinutes: (Int) -> Unit,
    onSetHoldToLight: (Boolean) -> Unit,
    onSetLaunchWithTorch: (Boolean) -> Unit,
    onSetVolumeKeyToggle: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetAutoDim: (Boolean) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetPocketLocked: (Boolean) -> Unit,
    onOpenScreenLight: () -> Unit,
    onCloseScreenLight: () -> Unit,
    onScreenLightColorChange: (ScreenLightColor) -> Unit,
    onScreenLightBrightnessChange: (Float) -> Unit,
    onRefreshShizuku: () -> Unit,
    onRequestPermission: () -> Unit,
    onRunSelfTest: () -> Unit,
    onBuildReport: () -> String,
    onOpenGuide: () -> Unit,
    onDismissError: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val activity = context as? Activity

    var showDiagnostics by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var isUiDimmed by remember { mutableStateOf(false) }

    fun performHaptic(type: HapticFeedbackType) {
        if (uiState.hapticsEnabled) {
            haptic.performHapticFeedback(type)
        }
    }

    // Keep screen awake during pulsing beacons (Strobe, SOS, Morse) when enabled
    val shouldKeepAwake = uiState.keepScreenOnForBeacons &&
        uiState.isTorchOn &&
        uiState.mode != TorchMode.STEADY

    LaunchedEffect(shouldKeepAwake) {
        val window = activity?.window ?: return@LaunchedEffect
        if (shouldKeepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else if (!uiState.isScreenLightOpen) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Auto-dim UI to save battery when torch stays active
    LaunchedEffect(uiState.autoDimUiEnabled, uiState.isTorchOn, uiState.isPocketLocked, uiState.isScreenLightOpen, showDiagnostics, showSettings) {
        if (uiState.autoDimUiEnabled && uiState.isTorchOn && !uiState.isPocketLocked && !uiState.isScreenLightOpen && !showDiagnostics && !showSettings) {
            delay(8_000L)
            isUiDimmed = true
        } else {
            isUiDimmed = false
        }
    }

    LaunchedEffect(isUiDimmed, uiState.isScreenLightOpen) {
        if (uiState.isScreenLightOpen) return@LaunchedEffect
        val window = activity?.window ?: return@LaunchedEffect
        val attrs = window.attributes
        attrs.screenBrightness = if (isUiDimmed) 0.02f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = attrs
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val glowProgress by animateFloatAsState(
        targetValue = if (uiState.isTorchOn) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "torch_glow"
    )

    val primaryAmber = MaterialTheme.colorScheme.primary
    val bgObsidian = MaterialTheme.colorScheme.background

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = bgObsidian,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                primaryAmber.copy(alpha = 0.16f * glowProgress),
                                primaryAmber.copy(alpha = 0.04f * glowProgress),
                                bgObsidian
                            ),
                            radius = 1100f
                        )
                    ),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(10.dp))

                    TopTelemetryBar(
                        uiState = uiState,
                        onOpenScreenLight = {
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            onOpenScreenLight()
                        },
                        onLockClick = {
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            onSetPocketLocked(true)
                        },
                        onSettingsClick = {
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            showSettings = true
                        },
                        onStatusClick = {
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            onRefreshShizuku()
                            showDiagnostics = true
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Hardware error notice (never a low-battery warning)
                    AnimatedVisibility(visible = uiState.errorMessageRes != null) {
                        uiState.errorMessageRes?.let { msgRes ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(msgRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onDismissError,
                                        modifier = Modifier.testTag("dismiss_error_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.diag_close),
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = true))

                    // Central Tactical Power Dial
                    TacticalPowerDial(
                        isOn = uiState.isTorchOn,
                        enabled = uiState.hardwareAvailable,
                        holdToLight = uiState.holdToLightEnabled,
                        mode = uiState.mode,
                        strobeHz = uiState.strobeFrequencyHz,
                        remainingSeconds = uiState.autoOffRemainingSeconds,
                        glowProgress = glowProgress,
                        onTapToggle = {
                            performHaptic(HapticFeedbackType.LongPress)
                            onToggleTorch()
                        },
                        onHoldStart = {
                            performHaptic(HapticFeedbackType.LongPress)
                            onTurnOn()
                        },
                        onHoldEnd = {
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            onTurnOff()
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Auto-Off Timer chip strip
                    AutoOffTimerStrip(
                        selectedMinutes = uiState.autoOffMinutes,
                        remainingSeconds = uiState.autoOffRemainingSeconds,
                        onSelectMinutes = { mins ->
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            onSetAutoOffMinutes(mins)
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 4-tab Mode Selector (Steady | Strobe | SOS | Morse)
                    ModeSelectorStrip(
                        selectedMode = uiState.mode,
                        onSelectMode = { mode ->
                            performHaptic(HapticFeedbackType.TextHandleMove)
                            onSelectMode(mode)
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Contextual Control Deck
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isTorchOn) MaterialTheme.colorScheme.outlineVariant
                            else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedContent(
                            targetState = uiState.mode,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(180)) togetherWith
                                    fadeOut(animationSpec = tween(140))
                            },
                            label = "control_deck_transition"
                        ) { mode ->
                            when (mode) {
                                TorchMode.STEADY -> BrightnessControlDeck(
                                    level = uiState.brightnessLevel,
                                    maxLevel = uiState.maxBrightnessLevel,
                                    supported = uiState.supportsBrightnessControl,
                                    isTorchOn = uiState.isTorchOn,
                                    onLevelChange = { newLevel ->
                                        performHaptic(HapticFeedbackType.TextHandleMove)
                                        onUpdateBrightness(newLevel)
                                    }
                                )
                                TorchMode.STROBE -> StrobeControlDeck(
                                    frequencyHz = uiState.strobeFrequencyHz,
                                    isActive = uiState.isTorchOn,
                                    onFrequencyChange = { hz ->
                                        performHaptic(HapticFeedbackType.TextHandleMove)
                                        onUpdateStrobeHz(hz)
                                    }
                                )
                                TorchMode.SOS -> SosBeaconDeck(
                                    activeSymbolIndex = uiState.sosActiveSymbolIndex,
                                    isActive = uiState.isTorchOn
                                )
                                TorchMode.MORSE -> MorseControlDeck(
                                    text = uiState.customMorseText,
                                    loopEnabled = uiState.morseLoopEnabled,
                                    activeCharIndex = uiState.morseActiveCharIndex,
                                    activeSymbol = uiState.morseActiveSymbol,
                                    isActive = uiState.isTorchOn,
                                    onTextChange = onUpdateMorseText,
                                    onLoopChange = { loop ->
                                        performHaptic(HapticFeedbackType.TextHandleMove)
                                        onSetMorseLoop(loop)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    EngineFooterBadge(
                        engine = uiState.engineInUse,
                        onClick = { showDiagnostics = true }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }

        // OLED Battery-Saver Auto-Dim Overlay
        AnimatedVisibility(
            visible = isUiDimmed,
            enter = fadeIn(tween(400)),
            exit = fadeOut(tween(150))
        ) {
            val wakeCd = stringResource(R.string.cd_wake_ui)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = wakeCd
                    ) { isUiDimmed = false }
                    .testTag("auto_dim_wake_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.auto_dim_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            }
        }

        // Accidental-Tap Pocket Lock Overlay
        AnimatedVisibility(
            visible = uiState.isPocketLocked,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            PocketLockOverlay(
                onUnlock = {
                    performHaptic(HapticFeedbackType.LongPress)
                    onSetPocketLocked(false)
                }
            )
        }

        // Full-Screen White / Amber / Red Screen-Light Backup
        AnimatedVisibility(
            visible = uiState.isScreenLightOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            ScreenLightOverlay(
                color = uiState.screenLightColor,
                brightness = uiState.screenLightBrightness,
                onColorChange = {
                    performHaptic(HapticFeedbackType.TextHandleMove)
                    onScreenLightColorChange(it)
                },
                onBrightnessChange = onScreenLightBrightnessChange,
                onClose = onCloseScreenLight
            )
        }
    }

    if (showDiagnostics) {
        DiagnosticsSheet(
            uiState = uiState,
            onDismiss = { showDiagnostics = false },
            onRefresh = onRefreshShizuku,
            onRequestPermission = onRequestPermission,
            onRunSelfTest = onRunSelfTest,
            onBuildReport = onBuildReport,
            onOpenGuide = onOpenGuide
        )
    }

    if (showSettings) {
        SettingsSheet(
            uiState = uiState,
            onDismiss = { showSettings = false },
            onHoldToLightChange = onSetHoldToLight,
            onLaunchWithTorchChange = onSetLaunchWithTorch,
            onVolumeKeyToggleChange = onSetVolumeKeyToggle,
            onKeepScreenOnChange = onSetKeepScreenOn,
            onAutoDimChange = onSetAutoDim,
            onHapticsChange = onSetHaptics,
            onAutoOffMinutesChange = onSetAutoOffMinutes
        )
    }
}

@Composable
private fun TopTelemetryBar(
    uiState: TorchUiState,
    onOpenScreenLight: () -> Unit,
    onLockClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onStatusClick: () -> Unit
) {
    val batteryCd = stringResource(R.string.cd_battery_status, uiState.batteryInfo.levelPercent)
    val guideCd = stringResource(R.string.cd_setup_guide)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Brand wordmark + battery telemetry
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics { contentDescription = batteryCd }
                    ) {
                        Icon(
                            imageVector = if (uiState.batteryInfo.isCharging) Icons.Rounded.BatteryChargingFull
                            else Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (uiState.batteryInfo.isCharging) {
                                "${uiState.batteryInfo.levelPercent}% ${stringResource(R.string.battery_charging_tag)}"
                            } else {
                                "${uiState.batteryInfo.levelPercent}%"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Action icons: Screen Light Backup | Pocket Lock | Settings
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenScreenLight,
                    modifier = Modifier.testTag("open_screen_light_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbTwilight,
                        contentDescription = stringResource(R.string.cd_screen_light),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onLockClick,
                    modifier = Modifier.testTag("pocket_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = stringResource(R.string.cd_pocket_lock),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Full-width compact Shizuku status pill row
        val dotColor = when (uiState.shizukuStatus) {
            ShizukuStatus.READY -> MaterialTheme.colorScheme.secondary
            ShizukuStatus.PERMISSION_REQUIRED -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        val statusLabel = when (uiState.shizukuStatus) {
            ShizukuStatus.READY -> stringResource(R.string.status_shizuku_ready)
            ShizukuStatus.PERMISSION_REQUIRED -> stringResource(R.string.status_shizuku_permission)
            ShizukuStatus.NOT_RUNNING -> stringResource(R.string.status_shizuku_stopped)
            ShizukuStatus.NOT_INSTALLED -> stringResource(R.string.status_shizuku_missing)
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (uiState.shizukuStatus == ShizukuStatus.READY)
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = guideCd,
                    onClick = onStatusClick
                )
                .testTag("shizuku_status_pill")
        ) {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (uiState.holdToLightEnabled) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "• ${stringResource(R.string.power_hold_hint)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TacticalPowerDial(
    isOn: Boolean,
    enabled: Boolean,
    holdToLight: Boolean,
    mode: TorchMode,
    strobeHz: Int,
    remainingSeconds: Int,
    glowProgress: Float,
    onTapToggle: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit
) {
    val primaryAmber = MaterialTheme.colorScheme.primary
    val amberBright = MaterialTheme.colorScheme.onPrimaryContainer
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    val surfaceHigh = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onAmber = MaterialTheme.colorScheme.onPrimary

    val buttonScale by animateFloatAsState(
        targetValue = if (isOn) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "power_button_scale"
    )

    val cdText = if (isOn) stringResource(R.string.cd_power_button_on)
    else stringResource(R.string.cd_power_button_off)

    val formattedTimer = remember(remainingSeconds) {
        if (remainingSeconds > 0) {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            String.format(Locale.US, "%02d:%02d", mins, secs)
        } else null
    }

    Box(
        modifier = Modifier
            .size(258.dp)
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension * 0.46f
            val innerRingRadius = size.minDimension * 0.38f

            if (glowProgress > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAmber.copy(alpha = 0.28f * glowProgress),
                            primaryAmber.copy(alpha = 0.06f * glowProgress),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f,
                    center = center
                )
            }

            drawCircle(
                color = if (isOn) primaryAmber.copy(alpha = 0.32f) else outline,
                radius = innerRingRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            val tickCount = 48
            for (i in 0 until tickCount) {
                val angleRad = (i * (360f / tickCount) - 90f) * (PI / 180.0)
                val isMajor = i % 6 == 0
                val innerR = outerRadius - (if (isMajor) 12.dp.toPx() else 6.dp.toPx())
                val start = Offset(
                    x = center.x + (innerR * cos(angleRad)).toFloat(),
                    y = center.y + (innerR * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (outerRadius * cos(angleRad)).toFloat(),
                    y = center.y + (outerRadius * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = when {
                        isOn && isMajor -> amberBright.copy(alpha = 0.9f)
                        isOn -> primaryAmber.copy(alpha = 0.45f)
                        isMajor -> outline.copy(alpha = 1f)
                        else -> outline.copy(alpha = 0.55f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        val interactionModifier = if (holdToLight && enabled) {
            Modifier.pointerInput(holdToLight, enabled) {
                detectTapGestures(
                    onPress = {
                        onHoldStart()
                        try {
                            tryAwaitRelease()
                        } finally {
                            onHoldEnd()
                        }
                    }
                )
            }
        } else {
            Modifier.clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = if (isOn) onAmber else primaryAmber),
                onClickLabel = cdText,
                onClick = onTapToggle
            )
        }

        Surface(
            shape = CircleShape,
            color = if (isOn) primaryAmber else surface,
            border = BorderStroke(
                width = if (isOn) 3.dp else 1.5.dp,
                color = if (isOn) amberBright else outline
            ),
            shadowElevation = if (isOn) 18.dp else 4.dp,
            modifier = Modifier
                .size(154.dp)
                .scale(buttonScale)
                .clip(CircleShape)
                .then(interactionModifier)
                .semantics { contentDescription = cdText }
                .testTag("power_toggle_button")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isOn) {
                            Brush.radialGradient(colors = listOf(amberBright, primaryAmber))
                        } else {
                            Brush.radialGradient(colors = listOf(surfaceHigh, surface))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (isOn) onAmber else onSurface,
                        modifier = Modifier.size(50.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            !isOn && holdToLight -> stringResource(R.string.power_hold_hint)
                            !isOn -> stringResource(R.string.power_off_label)
                            mode == TorchMode.STROBE -> "$strobeHz HZ"
                            mode == TorchMode.SOS -> stringResource(R.string.mode_sos)
                            mode == TorchMode.MORSE -> stringResource(R.string.mode_morse)
                            else -> stringResource(R.string.power_on_label)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isOn) onAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (formattedTimer != null && isOn) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formattedTimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = onAmber.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineFooterBadge(
    engine: TorchEngine,
    onClick: () -> Unit
) {
    val label = when (engine) {
        TorchEngine.SHIZUKU_DIRECT -> stringResource(R.string.engine_shizuku_direct)
        TorchEngine.SHIZUKU_USER_SERVICE -> stringResource(R.string.engine_shizuku_service)
        TorchEngine.STANDARD_CAMERA -> stringResource(R.string.engine_standard_camera)
        TorchEngine.UNAVAILABLE -> stringResource(R.string.engine_unavailable)
    }
    val tint = when (engine) {
        TorchEngine.SHIZUKU_DIRECT,
        TorchEngine.SHIZUKU_USER_SERVICE -> MaterialTheme.colorScheme.secondary
        TorchEngine.STANDARD_CAMERA -> MaterialTheme.colorScheme.onSurfaceVariant
        TorchEngine.UNAVAILABLE -> MaterialTheme.colorScheme.error
    }

    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("engine_footer_badge")
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint
            )
        }
    }
}
