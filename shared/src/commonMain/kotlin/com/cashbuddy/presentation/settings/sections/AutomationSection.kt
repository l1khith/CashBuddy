package com.cashbuddy.presentation.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.ic_tune
import cashbuddy.shared.generated.resources.ic_warning
import cashbuddy.shared.generated.resources.settings_android_notification_settings_btn
import cashbuddy.shared.generated.resources.settings_auto_confirm_consequence
import cashbuddy.shared.generated.resources.settings_auto_confirm_desc
import cashbuddy.shared.generated.resources.settings_auto_confirm_limit_label
import cashbuddy.shared.generated.resources.settings_auto_confirm_off_status
import cashbuddy.shared.generated.resources.settings_auto_confirm_title
import cashbuddy.shared.generated.resources.settings_ignored_apps_btn
import cashbuddy.shared.generated.resources.settings_notification_listener_desc
import cashbuddy.shared.generated.resources.settings_notification_listener_title
import cashbuddy.shared.generated.resources.settings_ocr_active
import cashbuddy.shared.generated.resources.settings_ocr_desc
import cashbuddy.shared.generated.resources.settings_ocr_title
import cashbuddy.shared.generated.resources.settings_smart_notifications_desc
import cashbuddy.shared.generated.resources.settings_smart_notifications_title
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.cashBuddySwitchColors
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AutomationSection(
    notificationEnabled: Boolean,
    smartNotificationsEnabled: Boolean,
    ignoredPackagesCount: Int,
    isOcrAvailable: Boolean,
    autoConfirmThreshold: Double,
    onNotificationEnabledChange: (Boolean) -> Unit,
    onSmartNotificationsEnabledChange: (Boolean) -> Unit,
    onAutoConfirmThresholdChange: (Double) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenIgnoreList: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Automation & Review Policy",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RadiusLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Notification Intake Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.settings_notification_listener_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(Res.string.settings_notification_listener_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = notificationEnabled,
                        onCheckedChange = onNotificationEnabledChange,
                        colors = cashBuddySwitchColors()
                    )
                }

                // Smart Notifications Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.settings_smart_notifications_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(Res.string.settings_smart_notifications_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = smartNotificationsEnabled,
                        onCheckedChange = onSmartNotificationsEnabledChange,
                        colors = cashBuddySwitchColors()
                    )
                }

                // Auto-Log / Auto-Confirm Toggle
                val isAutoLogEnabled = autoConfirmThreshold > 0.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.settings_auto_confirm_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isAutoLogEnabled) {
                                stringResource(Res.string.settings_auto_confirm_desc)
                            } else {
                                stringResource(Res.string.settings_auto_confirm_off_status)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isAutoLogEnabled,
                        onCheckedChange = { checked ->
                            onAutoConfirmThresholdChange(if (checked) 10000.0 else 0.0)
                        },
                        colors = cashBuddySwitchColors()
                    )
                }

                if (isAutoLogEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.settings_auto_confirm_limit_label, autoConfirmThreshold.toInt().toString()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1000.0, 5000.0, 10000.0, 25000.0).forEach { limit ->
                                val isSelected = autoConfirmThreshold == limit
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onAutoConfirmThresholdChange(limit) },
                                    label = { Text("₹${limit.toInt()}") }
                                )
                            }
                        }
                        Text(
                            text = stringResource(
                                Res.string.settings_auto_confirm_consequence,
                                autoConfirmThreshold.toInt().toString()
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onOpenNotificationSettings,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_tune),
                        contentDescription = stringResource(Res.string.settings_android_notification_settings_btn),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.settings_android_notification_settings_btn))
                }

                Button(
                    onClick = onOpenIgnoreList,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_warning),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.settings_ignored_apps_btn, ignoredPackagesCount))
                }

                if (isOcrAvailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.settings_ocr_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(Res.string.settings_ocr_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = stringResource(Res.string.settings_ocr_active),
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
