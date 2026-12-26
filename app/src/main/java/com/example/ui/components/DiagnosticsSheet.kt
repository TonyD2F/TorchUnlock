package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.TilePinHelper
import com.example.data.ShizukuStatus
import com.example.data.TierProbeStatus
import com.example.data.TierTestEntry
import com.example.data.TorchEngine
import com.example.data.TorchUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsSheet(
    uiState: TorchUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onRunSelfTest: () -> Unit,
    onBuildReport: () -> String,
    onOpenGuide: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    val copiedMsg = stringResource(R.string.diag_report_copied)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.diag_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            val engineLabel = when (uiState.engineInUse) {
                TorchEngine.SHIZUKU_DIRECT -> stringResource(R.string.engine_shizuku_direct)
                TorchEngine.SHIZUKU_USER_SERVICE -> stringResource(R.string.engine_shizuku_service)
                TorchEngine.STANDARD_CAMERA -> stringResource(R.string.engine_standard_camera)
                TorchEngine.UNAVAILABLE -> stringResource(R.string.engine_unavailable)
            }
            val shizukuLabel = when (uiState.shizukuStatus) {
                ShizukuStatus.READY -> stringResource(R.string.status_shizuku_ready)
                ShizukuStatus.PERMISSION_REQUIRED -> stringResource(R.string.status_shizuku_permission)
                ShizukuStatus.NOT_RUNNING -> stringResource(R.string.status_shizuku_stopped)
                ShizukuStatus.NOT_INSTALLED -> stringResource(R.string.status_shizuku_missing)
            }
            val isShizukuEngine = uiState.engineInUse == TorchEngine.SHIZUKU_DIRECT ||
                uiState.engineInUse == TorchEngine.SHIZUKU_USER_SERVICE
            val shizukuColor = when (uiState.shizukuStatus) {
                ShizukuStatus.READY -> MaterialTheme.colorScheme.secondary
                ShizukuStatus.PERMISSION_REQUIRED -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    DiagnosticRow(
                        title = stringResource(R.string.diag_engine_row),
                        value = engineLabel,
                        valueColor = if (isShizukuEngine) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
                    DiagnosticRow(
                        title = stringResource(R.string.diag_shizuku_row),
                        value = shizukuLabel,
                        valueColor = shizukuColor
                    )
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
                    DiagnosticRow(
                        title = stringResource(R.string.diag_user_service_row),
                        value = if (uiState.isUserServiceBound) stringResource(R.string.diag_user_service_bound)
                        else stringResource(R.string.diag_user_service_standby),
                        valueColor = if (uiState.isUserServiceBound) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
                    DiagnosticRow(
                        title = stringResource(R.string.diag_battery_row),
                        value = if (uiState.batteryInfo.isCharging) {
                            "${uiState.batteryInfo.levelPercent}% · ${stringResource(R.string.battery_charging_tag)}"
                        } else {
                            "${uiState.batteryInfo.levelPercent}%"
                        },
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline)
                    DiagnosticRow(
                        title = stringResource(R.string.diag_brightness_row),
                        value = if (uiState.supportsBrightnessControl) {
                            stringResource(R.string.diag_brightness_supported, uiState.maxBrightnessLevel)
                        } else {
                            stringResource(R.string.diag_brightness_single)
                        },
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Live 3-tier self-test results
            uiState.bypassTestResult?.let { result ->
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.diag_test_results_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TestResultRow(stringResource(R.string.diag_tier1_name), result.directBinder)
                        Spacer(modifier = Modifier.height(8.dp))
                        TestResultRow(stringResource(R.string.diag_tier2_name), result.userService)
                        Spacer(modifier = Modifier.height(8.dp))
                        TestResultRow(stringResource(R.string.diag_tier3_name), result.standardCamera)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = feedbackMessage ?: if (uiState.shizukuStatus == ShizukuStatus.READY) {
                    stringResource(R.string.diag_bypass_active_note)
                } else {
                    stringResource(R.string.diag_last_fallback_note)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (feedbackMessage != null) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            uiState.lastDiagnosticDetail?.let { detail ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.diag_error_note, detail),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Self-Test & Copy Report row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRunSelfTest,
                    enabled = !uiState.isRunningBypassTest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("diag_run_test_button")
                ) {
                    if (uiState.isRunningBypassTest) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.diag_testing),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.diag_run_test),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(onBuildReport()))
                        feedbackMessage = copiedMsg
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("diag_copy_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.diag_copy_report),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.guide_copy_command),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // One-tap Quick Settings tile pin (API 33+)
            OutlinedButton(
                onClick = {
                    TilePinHelper.requestPinTile(context) { resId ->
                        feedbackMessage = context.getString(resId)
                    }
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("diag_pin_tile_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.qs_pin_button),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (uiState.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("diag_request_permission_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.guide_request_permission),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRefresh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("diag_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.guide_refresh_status),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = {
                        onDismiss()
                        onOpenGuide()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED)
                            MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.primary,
                        contentColor = if (uiState.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("diag_open_guide_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.diag_open_guide),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun TestResultRow(name: String, entry: TierTestEntry) {
    val badgeColor = when (entry.status) {
        TierProbeStatus.PASS -> MaterialTheme.colorScheme.secondary
        TierProbeStatus.FAIL -> MaterialTheme.colorScheme.error
        TierProbeStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeLabel = when (entry.status) {
        TierProbeStatus.PASS -> stringResource(R.string.diag_status_pass)
        TierProbeStatus.FAIL -> stringResource(R.string.diag_status_fail)
        TierProbeStatus.SKIPPED -> stringResource(R.string.diag_status_skip)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (entry.latencyMs > 0) "$badgeLabel · ${entry.latencyMs}ms" else badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = entry.detail,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DiagnosticRow(
    title: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor
        )
    }
}
