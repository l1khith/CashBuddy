package com.cashbuddy.presentation.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_cancel
import cashbuddy.shared.generated.resources.export_logs_continue_btn
import cashbuddy.shared.generated.resources.export_logs_debug_subtitle
import cashbuddy.shared.generated.resources.export_logs_debug_title
import cashbuddy.shared.generated.resources.export_logs_empty_hint
import cashbuddy.shared.generated.resources.export_logs_sheet_body
import cashbuddy.shared.generated.resources.export_logs_sheet_title
import cashbuddy.shared.generated.resources.export_logs_ux_subtitle
import cashbuddy.shared.generated.resources.export_logs_ux_title
import cashbuddy.shared.generated.resources.settings_about_website_btn
import cashbuddy.shared.generated.resources.settings_debug_active_badge
import cashbuddy.shared.generated.resources.settings_github_repo_btn
import cashbuddy.shared.generated.resources.settings_legal_desc
import cashbuddy.shared.generated.resources.settings_privacy_policy_btn
import cashbuddy.shared.generated.resources.settings_rate_app_btn
import cashbuddy.shared.generated.resources.settings_replay_tour_btn
import cashbuddy.shared.generated.resources.settings_section_legal
import cashbuddy.shared.generated.resources.settings_support_clear_ux_log
import cashbuddy.shared.generated.resources.settings_support_debug_logs_subtitle
import cashbuddy.shared.generated.resources.settings_support_debug_logs_title
import cashbuddy.shared.generated.resources.settings_support_email_subtitle
import cashbuddy.shared.generated.resources.settings_support_email_title
import cashbuddy.shared.generated.resources.settings_support_export_ux_log
import cashbuddy.shared.generated.resources.settings_support_github_subtitle
import cashbuddy.shared.generated.resources.settings_support_github_title
import cashbuddy.shared.generated.resources.settings_support_include_ux_log_subtitle
import cashbuddy.shared.generated.resources.settings_support_include_ux_log_title
import cashbuddy.shared.generated.resources.settings_support_section_label
import cashbuddy.shared.generated.resources.settings_terms_btn
import com.cashbuddy.domain.model.DebugLogEntry
import com.cashbuddy.domain.model.DebugLogFilter
import com.cashbuddy.domain.repository.DebugLogPager
import com.cashbuddy.domain.repository.DebugLogRepository
import com.cashbuddy.platform.LocalUxFrictionRecorder
import com.cashbuddy.platform.TrackUxOverlay
import com.cashbuddy.platform.formatCompactFileSize
import com.cashbuddy.platform.getAppVersionDisplay
import com.cashbuddy.platform.getUxLogFileSizeBytes
import com.cashbuddy.platform.ioDispatcher
import com.cashbuddy.platform.openEmailSupport
import com.cashbuddy.platform.openGitHubIssue
import com.cashbuddy.platform.shareDiagnosticLogsViaEmail
import com.cashbuddy.presentation.components.CashBuddyOrb
import com.cashbuddy.presentation.components.OrbBehavior
import com.cashbuddy.presentation.components.OrbCompletionEvent
import com.cashbuddy.presentation.components.OrbStatusStore
import com.cashbuddy.presentation.debug.DebugLogViewModel
import com.cashbuddy.presentation.theme.DividerDark
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.TextPrimaryDark
import com.cashbuddy.presentation.theme.TextSecondaryDark
import com.cashbuddy.presentation.theme.TextTertiaryDark
import com.cashbuddy.presentation.theme.cashBuddySwitchColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val SupportRowSurface = Color(0xFF111214)
private val SheetSecondaryButtonBg = Color(0xFF191B1F)
private val SheetPrimaryButtonFg = Color(0xFF08090A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSection(
    isDebugLogEnabled: Boolean,
    onVersionClicked: () -> Unit,
    onRateApp: () -> Unit = {},
    onReplayTour: (() -> Unit)? = null,
    onReportIssue: ((includeUxLog: Boolean) -> Unit)? = null,
    onEmailSupport: ((includeUxLog: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val debugLogRepository: DebugLogRepository = koinInject()
    val uxRecorder = LocalUxFrictionRecorder.current
    val includeUxLog by uxRecorder.isEnabled.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showExportSheet by remember { mutableStateOf(false) }
    var preselectDebug by remember { mutableStateOf(true) }
    var preselectUx by remember { mutableStateOf(true) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(Res.string.settings_section_legal),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RadiusLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(Res.string.settings_legal_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { uriHandler.openUri("https://l1khith.github.io/CashBuddy/privacy.html") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(Res.string.settings_privacy_policy_btn))
                }

                OutlinedButton(
                    onClick = { uriHandler.openUri("https://l1khith.github.io/CashBuddy/terms.html") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(Res.string.settings_terms_btn))
                }

                OutlinedButton(
                    onClick = { uriHandler.openUri("https://l1khith.github.io/CashBuddy/") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(Res.string.settings_about_website_btn))
                }

                OutlinedButton(
                    onClick = onRateApp,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(Res.string.settings_rate_app_btn))
                }

                if (onReplayTour != null) {
                    OutlinedButton(
                        onClick = onReplayTour,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(stringResource(Res.string.settings_replay_tour_btn))
                    }
                }

                OutlinedButton(
                    onClick = { uriHandler.openUri("https://github.com/l1khith/CashBuddy") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(Res.string.settings_github_repo_btn))
                }

                Spacer(modifier = Modifier.height(2.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = DividerDark
                )
                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = stringResource(Res.string.settings_support_section_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = TextTertiaryDark
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SupportRowSurface)
                ) {
                    SupportActionRow(
                        icon = Icons.Outlined.BugReport,
                        title = stringResource(Res.string.settings_support_github_title),
                        subtitle = stringResource(Res.string.settings_support_github_subtitle),
                        onClick = {
                            if (onReportIssue != null) {
                                onReportIssue(includeUxLog)
                            } else {
                                openGitHubIssue(includeUxLog)
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = DividerDark
                    )
                    SupportActionRow(
                        icon = Icons.Outlined.Description,
                        title = stringResource(Res.string.settings_support_debug_logs_title),
                        subtitle = stringResource(Res.string.settings_support_debug_logs_subtitle),
                        onClick = {
                            preselectDebug = true
                            preselectUx = includeUxLog
                            showExportSheet = true
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = DividerDark
                    )
                    SupportActionRow(
                        icon = Icons.Outlined.Email,
                        title = stringResource(Res.string.settings_support_email_title),
                        subtitle = stringResource(Res.string.settings_support_email_subtitle),
                        onClick = {
                            if (onEmailSupport != null) {
                                onEmailSupport(includeUxLog)
                            } else {
                                openEmailSupport(includeUxLog)
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = DividerDark
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable { uxRecorder.setEnabled(!includeUxLog) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.settings_support_include_ux_log_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimaryDark
                            )
                            Text(
                                text = stringResource(Res.string.settings_support_include_ux_log_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark
                            )
                        }
                        Switch(
                            checked = includeUxLog,
                            onCheckedChange = { uxRecorder.setEnabled(it) },
                            colors = cashBuddySwitchColors()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.settings_support_export_ux_log),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimaryDark,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    preselectDebug = false
                                    preselectUx = true
                                    showExportSheet = true
                                }.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                        Text(
                            text = stringResource(Res.string.settings_support_clear_ux_log),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondaryDark,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { uxRecorder.clear() }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Version Footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CashBuddyOrb(
                size = 44.dp,
                behavior = OrbBehavior.IDLE_WATCH,
                enableTapEasterEgg = true,
                contentDescription = "CashBuddy Logo"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = getAppVersionDisplay(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onVersionClicked() }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
            if (isDebugLogEnabled) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.settings_debug_active_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = PrimaryIndigo,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showExportSheet) {
        ExportLogsConfirmationSheet(
            debugLogRepository = debugLogRepository,
            preselectDebug = preselectDebug,
            preselectUx = preselectUx,
            onDismiss = { showExportSheet = false },
            onConfirm = { attachDebug, attachUx, debugCsv ->
                showExportSheet = false
                scope.launch(ioDispatcher) {
                    shareDiagnosticLogsViaEmail(
                        debugCsvContent = if (attachDebug) debugCsv else null,
                        includeUxLogFile = attachUx
                    )
                    OrbStatusStore.emitCompletion(OrbCompletionEvent.LOGS_EXPORTED)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportLogsConfirmationSheet(
    debugLogRepository: DebugLogRepository,
    preselectDebug: Boolean,
    preselectUx: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (attachDebug: Boolean, attachUx: Boolean, debugCsv: String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var debugCsv by remember { mutableStateOf<String?>(null) }
    var debugSizeBytes by remember { mutableLongStateOf(0L) }
    var uxSizeBytes by remember { mutableLongStateOf(0L) }
    var checkDebug by remember { mutableStateOf(false) }
    var checkUx by remember { mutableStateOf(false) }
    var isLoadingSizes by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val loaded = withContext(ioDispatcher) {
            val pager = DebugLogPager(debugLogRepository, pageSize = 200L)
            val allEntries = ArrayList<DebugLogEntry>()
            val filter = DebugLogFilter()
            while (!pager.isEndReached) {
                val page = pager.loadNextPage(filter = filter, limit = 200L)
                if (page.isEmpty()) break
                allEntries.addAll(page)
            }
            val csv = if (allEntries.isNotEmpty()) DebugLogViewModel.generateCsv(allEntries) else null
            val csvBytes = csv?.encodeToByteArray()?.size?.toLong() ?: 0L
            val uxBytes = getUxLogFileSizeBytes()
            Triple(csv, csvBytes, uxBytes)
        }
        debugCsv = loaded.first
        debugSizeBytes = loaded.second
        uxSizeBytes = loaded.third
        checkDebug = preselectDebug && debugSizeBytes > 0L
        checkUx = preselectUx && uxSizeBytes > 0L
        isLoadingSizes = false
    }

    val hasSelection = checkDebug || checkUx

    TrackUxOverlay("ExportLogsSheet")
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SupportRowSurface,
        contentColor = TextPrimaryDark,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CashBuddyOrb(
                    size = 18.dp,
                    orbColor = TextPrimaryDark,
                    eyeColor = SupportRowSurface
                )
                Text(
                    text = stringResource(Res.string.export_logs_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryDark
                )
            }
            Text(
                text = stringResource(Res.string.export_logs_sheet_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryDark
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SheetSecondaryButtonBg)
            ) {
                ExportOptionRow(
                    title = stringResource(Res.string.export_logs_debug_title),
                    subtitle = stringResource(Res.string.export_logs_debug_subtitle),
                    sizeBytes = debugSizeBytes,
                    isLoading = isLoadingSizes,
                    checked = checkDebug,
                    onCheckedChange = { checkDebug = it }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    thickness = 0.5.dp,
                    color = DividerDark
                )
                ExportOptionRow(
                    title = stringResource(Res.string.export_logs_ux_title),
                    subtitle = stringResource(Res.string.export_logs_ux_subtitle),
                    sizeBytes = uxSizeBytes,
                    isLoading = isLoadingSizes,
                    checked = checkUx,
                    onCheckedChange = { checkUx = it }
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SheetSecondaryButtonBg,
                        contentColor = TextPrimaryDark
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.action_cancel),
                        fontWeight = FontWeight.Medium
                    )
                }
                Button(
                    onClick = { onConfirm(checkDebug, checkUx, debugCsv) },
                    enabled = hasSelection,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = SheetPrimaryButtonFg,
                        disabledContainerColor = DividerDark,
                        disabledContentColor = TextTertiaryDark
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.export_logs_continue_btn),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportOptionRow(
    title: String,
    subtitle: String,
    sizeBytes: Long,
    isLoading: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val enabled = !isLoading && sizeBytes > 0L
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            colors = CheckboxDefaults.colors(
                checkedColor = Color.White,
                checkmarkColor = SheetPrimaryButtonFg,
                uncheckedColor = TextSecondaryDark,
                disabledCheckedColor = DividerDark,
                disabledUncheckedColor = DividerDark
            )
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled || isLoading) TextPrimaryDark else TextTertiaryDark
                )
                if (!isLoading && sizeBytes > 0L) {
                    Text(
                        text = formatCompactFileSize(sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiaryDark
                    )
                }
            }
            Text(
                text = if (!isLoading && sizeBytes <= 0L) {
                    stringResource(Res.string.export_logs_empty_hint)
                } else {
                    subtitle
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled || isLoading) TextSecondaryDark else TextTertiaryDark
            )
        }
    }
}

@Composable
private fun SupportActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextSecondaryDark,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = TextPrimaryDark
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryDark
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondaryDark,
            modifier = Modifier.size(18.dp)
        )
    }
}
