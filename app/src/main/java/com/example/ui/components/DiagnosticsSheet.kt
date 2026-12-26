package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShizukuStatus
import com.example.data.TorchEngine
import com.example.data.TorchUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsSheet(
    uiState: TorchUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenGuide: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.diag_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            val engineLabel = when (uiState.engineInUse) {
                TorchEngine.SHIZUKU_DIRECT -> stringResource(R.string.engine_shizuku_direct)
                TorchEngine.STANDARD_CAMERA -> stringResource(R.string.engine_standard_camera)
                TorchEngine.UNAVAILABLE -> stringResource(R.string.engine_unavailable)
            }
            val shizukuLabel = when (uiState.shizukuStatus) {
                ShizukuStatus.READY -> stringResource(R.string.status_shizuku_ready)
                ShizukuStatus.PERMISSION_REQUIRED -> stringResource(R.string.status_shizuku_permission)
                ShizukuStatus.NOT_RUNNING -> stringResource(R.string.status_shizuku_stopped)
                ShizukuStatus.NOT_INSTALLED -> stringResource(R.string.status_shizuku_missing)
            }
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
                        valueColor = if (uiState.engineInUse == TorchEngine.SHIZUKU_DIRECT)
                            MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outline
                    )
                    DiagnosticRow(
                        title = stringResource(R.string.diag_shizuku_row),
                        value = shizukuLabel,
                        valueColor = shizukuColor
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outline
                    )
                    DiagnosticRow(
                        title = stringResource(R.string.diag_battery_row),
                        value = if (uiState.batteryInfo.isCharging) {
                            "${uiState.batteryInfo.levelPercent}% · ${stringResource(R.string.battery_charging_tag)}"
                        } else {
                            "${uiState.batteryInfo.levelPercent}%"
                        },
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outline
                    )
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

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (uiState.shizukuStatus == ShizukuStatus.READY) {
                    stringResource(R.string.diag_bypass_active_note)
                } else {
                    stringResource(R.string.diag_last_fallback_note)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            uiState.lastDiagnosticDetail?.let { detail ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.diag_error_note, detail),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (uiState.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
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
                Spacer(modifier = Modifier.height(10.dp))
            }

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
