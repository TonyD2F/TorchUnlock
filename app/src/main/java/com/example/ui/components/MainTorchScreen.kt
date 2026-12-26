package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import com.example.data.ShizukuStatus
import com.example.data.SosPattern
import com.example.data.TorchEngine
import com.example.data.TorchMode
import com.example.data.TorchUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MainTorchScreen(
    uiState: TorchUiState,
    onToggleTorch: () -> Unit,
    onSelectMode: (TorchMode) -> Unit,
    onUpdateBrightness: (Int) -> Unit,
    onUpdateStrobeHz: (Int) -> Unit,
    onRefreshShizuku: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismissError: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showDiagnostics by remember { mutableStateOf(false) }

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

                // Top Telemetry Header: Brand + Battery + Shizuku Status Pill
                TopTelemetryBar(
                    uiState = uiState,
                    onStatusClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshShizuku()
                        showDiagnostics = true
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Hardware error notice (never a low-battery warning!)
                AnimatedVisibility(visible = uiState.errorMessageRes != null) {
                    uiState.errorMessageRes?.let { msgRes ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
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
                    mode = uiState.mode,
                    strobeHz = uiState.strobeFrequencyHz,
                    glowProgress = glowProgress,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleTorch()
                    }
                )

                Spacer(modifier = Modifier.weight(1f, fill = true))

                // Mode Selector Strip (Steady | Strobe | SOS)
                ModeSelectorStrip(
                    selectedMode = uiState.mode,
                    onSelectMode = { mode ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMode(mode)
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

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
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUpdateBrightness(newLevel)
                                }
                            )
                            TorchMode.STROBE -> StrobeControlDeck(
                                frequencyHz = uiState.strobeFrequencyHz,
                                isActive = uiState.isTorchOn,
                                onFrequencyChange = { hz ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUpdateStrobeHz(hz)
                                }
                            )
                            TorchMode.SOS -> SosBeaconDeck(
                                activeSymbolIndex = uiState.sosActiveSymbolIndex,
                                isActive = uiState.isTorchOn
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Subtle bottom engine indicator pill
                EngineFooterBadge(
                    engine = uiState.engineInUse,
                    onClick = { showDiagnostics = true }
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showDiagnostics) {
        DiagnosticsSheet(
            uiState = uiState,
            onDismiss = { showDiagnostics = false },
            onRefresh = onRefreshShizuku,
            onRequestPermission = onRequestPermission,
            onOpenGuide = onOpenGuide
        )
    }
}

@Composable
private fun TopTelemetryBar(
    uiState: TorchUiState,
    onStatusClick: () -> Unit
) {
    val batteryCd = stringResource(R.string.cd_battery_status, uiState.batteryInfo.levelPercent)
    val guideCd = stringResource(R.string.cd_setup_guide)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand wordmark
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

        // Shizuku status pill (opens diagnostics & full guide)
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
                    .padding(horizontal = 14.dp),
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
            }
        }
    }
}

@Composable
private fun TacticalPowerDial(
    isOn: Boolean,
    enabled: Boolean,
    mode: TorchMode,
    strobeHz: Int,
    glowProgress: Float,
    onClick: () -> Unit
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

    val cdText = if (isOn) {
        stringResource(R.string.cd_power_button_on)
    } else {
        stringResource(R.string.cd_power_button_off)
    }

    Box(
        modifier = Modifier
            .size(296.dp)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Precision tactical reticle ticks & ambient amber corona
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

            // Concentric technical ring
            drawCircle(
                color = if (isOn) primaryAmber.copy(alpha = 0.32f) else outline,
                radius = innerRingRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // 48 precision tick marks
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

        // Tactile circular power button
        Surface(
            shape = CircleShape,
            color = if (isOn) primaryAmber else surface,
            border = BorderStroke(
                width = if (isOn) 3.dp else 1.5.dp,
                color = if (isOn) amberBright else outline
            ),
            shadowElevation = if (isOn) 18.dp else 4.dp,
            modifier = Modifier
                .size(168.dp)
                .scale(buttonScale)
                .clip(CircleShape)
                .clickable(
                    enabled = enabled,
                    role = Role.Switch,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = if (isOn) onAmber else primaryAmber),
                    onClickLabel = cdText,
                    onClick = onClick
                )
                .semantics { contentDescription = cdText }
                .testTag("power_toggle_button")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isOn) {
                            Brush.radialGradient(
                                colors = listOf(amberBright, primaryAmber)
                            )
                        } else {
                            Brush.radialGradient(
                                colors = listOf(surfaceHigh, surface)
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (isOn) onAmber else onSurface,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            !isOn -> stringResource(R.string.power_off_label)
                            mode == TorchMode.STROBE -> "$strobeHz HZ"
                            mode == TorchMode.SOS -> stringResource(R.string.mode_sos)
                            else -> stringResource(R.string.power_on_label)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isOn) onAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorStrip(
    selectedMode: TorchMode,
    onSelectMode: (TorchMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val items = listOf(
                Triple(TorchMode.STEADY, R.string.mode_steady, Icons.Rounded.FlashlightOn),
                Triple(TorchMode.STROBE, R.string.mode_strobe, Icons.Rounded.FlashOn),
                Triple(TorchMode.SOS, R.string.mode_sos, Icons.Rounded.Sos)
            )
            items.forEach { (mode, labelRes, icon) ->
                val selected = mode == selectedMode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    else null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("mode_${mode.name.lowercase()}_button")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrightnessControlDeck(
    level: Int,
    maxLevel: Int,
    supported: Boolean,
    isTorchOn: Boolean,
    onLevelChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = if (isTorchOn) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.brightness_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (supported) {
                    stringResource(R.string.brightness_level_format, level, maxLevel)
                } else {
                    stringResource(R.string.brightness_fixed)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (supported) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (supported && maxLevel > 1) {
            Slider(
                value = level.toFloat(),
                onValueChange = { raw ->
                    val next = raw.roundToInt().coerceIn(1, maxLevel)
                    if (next != level) onLevelChange(next)
                },
                valueRange = 1f..maxLevel.toFloat(),
                steps = (maxLevel - 2).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brightness_slider")
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (isTorchOn) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun StrobeControlDeck(
    frequencyHz: Int,
    isActive: Boolean,
    onFrequencyChange: (Int) -> Unit
) {
    val pulseAlpha = if (isActive) {
        val infinite = rememberInfiniteTransition(label = "strobe_dot")
        val periodMs = (1000 / frequencyHz.coerceIn(1, 15)).coerceAtLeast(100)
        val animated by infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = periodMs / 2),
                repeatMode = RepeatMode.Reverse
            ),
            label = "strobe_pulse_alpha"
        )
        animated
    } else {
        0.4f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.strobe_rate_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.strobe_hz_format, frequencyHz),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Slider(
            value = frequencyHz.toFloat(),
            onValueChange = { raw ->
                val hz = raw.roundToInt().coerceIn(1, 15)
                if (hz != frequencyHz) onFrequencyChange(hz)
            },
            valueRange = 1f..15f,
            steps = 13,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("strobe_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(2, 6, 12).forEach { presetHz ->
                val selected = frequencyHz == presetHz
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onFrequencyChange(presetHz) }
                        .testTag("strobe_preset_${presetHz}hz")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.strobe_hz_format, presetHz),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SosBeaconDeck(
    activeSymbolIndex: Int,
    isActive: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sos_pattern_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (isActive) stringResource(R.string.power_on_label)
                else stringResource(R.string.power_off_label),
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SosPattern.symbolIsDash.forEachIndexed { index, isDash ->
                val lit = isActive && activeSymbolIndex == index
                if (index == 3 || index == 6) {
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Box(
                    modifier = Modifier
                        .width(if (isDash) 26.dp else 10.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (lit) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        )
                )
                if (index != 2 && index != 5 && index != 8) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.sos_sequence_caption),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EngineFooterBadge(
    engine: TorchEngine,
    onClick: () -> Unit
) {
    val label = when (engine) {
        TorchEngine.SHIZUKU_DIRECT -> stringResource(R.string.engine_shizuku_direct)
        TorchEngine.STANDARD_CAMERA -> stringResource(R.string.engine_standard_camera)
        TorchEngine.UNAVAILABLE -> stringResource(R.string.engine_unavailable)
    }
    val tint = when (engine) {
        TorchEngine.SHIZUKU_DIRECT -> MaterialTheme.colorScheme.secondary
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
