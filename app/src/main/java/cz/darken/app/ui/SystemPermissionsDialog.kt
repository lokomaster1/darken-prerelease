package cz.darken.app.ui

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.darken.app.R

@Composable
fun SystemPermissionsDialog(
    overlayGranted: Boolean,
    notificationsEnabled: Boolean,
    batteryUnrestricted: Boolean,
    systemBarsEnabled: Boolean,
    onAccessibilityClick: () -> Unit,
    onAccessibilityGuide: () -> Unit,
    onOverlayClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onBatteryClick: () -> Unit,
    onAppDetailsClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkenPalette.NavyCard,
        titleContentColor = DarkenPalette.TextPrimary,
        textContentColor = DarkenPalette.TextMuted,
        title = { Text(stringResource(R.string.permissions_dialog_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                PermissionRow(
                    label = stringResource(R.string.permission_overlay_title),
                    granted = overlayGranted,
                    description = R.string.permission_overlay_fallback,
                    onClick = onOverlayClick,
                )
                PermissionDivider()
                PermissionRow(
                    label = stringResource(R.string.system_bars_permission),
                    granted = systemBarsEnabled,
                    missingStatus = R.string.permission_status_optional,
                    description = R.string.system_bars_permission_hint,
                    onClick = onAccessibilityClick,
                )
                PermissionDivider()
                PermissionRow(
                    label = stringResource(R.string.permission_notification_title),
                    granted = notificationsEnabled,
                    missingStatus = R.string.permission_status_optional,
                    description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        R.string.permission_notification_hint
                    } else {
                        null
                    },
                    onClick = onNotificationsClick,
                )
                PermissionDivider()
                PermissionRow(
                    label = stringResource(R.string.permission_battery_title),
                    granted = batteryUnrestricted,
                    onClick = onBatteryClick,
                )
                PermissionDivider()
                PermissionRow(
                    label = stringResource(R.string.permission_app_details),
                    granted = null,
                    onClick = onAppDetailsClick,
                )
                if (!systemBarsEnabled) AccessibilityGuideLink(onClick = onAccessibilityGuide)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.permissions_dialog_close), color = DarkenPalette.Gold)
            }
        },
    )
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean?,
    @StringRes missingStatus: Int = R.string.permission_status_needed,
    @StringRes description: Int? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 5.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = DarkenPalette.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (granted != null) {
                Text(
                    text = stringResource(if (granted) R.string.permission_status_ok else missingStatus),
                    color = if (granted) DarkenPalette.Gold else DarkenPalette.TextMuted,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (description != null) {
            Text(
                text = stringResource(description),
                style = MaterialTheme.typography.bodySmall,
                color = DarkenPalette.TextMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
fun SystemBarsUpdateNotice(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkenPalette.NavyCard,
        titleContentColor = DarkenPalette.TextPrimary,
        textContentColor = DarkenPalette.TextMuted,
        title = { Text(stringResource(R.string.system_bars_update_title)) },
        text = {
            Text(
                text = stringResource(R.string.system_bars_update_body),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.privacy_accept), color = DarkenPalette.Gold)
            }
        },
    )
}

@Composable
private fun AccessibilityGuideLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(0.dp)) {
        Text(stringResource(R.string.accessibility_guide_button), color = DarkenPalette.Gold)
    }
}

@Composable
private fun PermissionDivider() {
    HorizontalDivider(
        color = DarkenPalette.TextMuted.copy(alpha = 0.18f),
        thickness = 1.dp,
    )
}
