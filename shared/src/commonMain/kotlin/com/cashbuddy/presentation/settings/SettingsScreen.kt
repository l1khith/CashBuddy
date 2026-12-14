package com.cashbuddy.presentation.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.cd_back
import cashbuddy.shared.generated.resources.ic_arrow_back
import cashbuddy.shared.generated.resources.ic_delete_forever
import cashbuddy.shared.generated.resources.settings_advanced_subtitle
import cashbuddy.shared.generated.resources.settings_advanced_title
import cashbuddy.shared.generated.resources.settings_clear_all_data_btn
import cashbuddy.shared.generated.resources.settings_danger_zone_title
import cashbuddy.shared.generated.resources.settings_group_data_about
import cashbuddy.shared.generated.resources.settings_group_essentials
import cashbuddy.shared.generated.resources.settings_group_personalisation
import cashbuddy.shared.generated.resources.settings_reset_dataset_btn
import com.cashbuddy.presentation.settings.dialogs.SettingsDialogState
import com.cashbuddy.presentation.components.GenericListSkeleton
import com.cashbuddy.presentation.settings.dialogs.SettingsDialogsHost
import com.cashbuddy.presentation.settings.sections.AboutSection
import com.cashbuddy.presentation.settings.sections.AppCustomizationSection
import com.cashbuddy.presentation.settings.sections.AutomationSection
import com.cashbuddy.presentation.settings.sections.DataManagementSection
import com.cashbuddy.presentation.settings.sections.DeveloperSection
import com.cashbuddy.presentation.settings.sections.DiagnosticsSection
import com.cashbuddy.presentation.settings.sections.LearningSection
import com.cashbuddy.presentation.settings.sections.SecuritySection
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.ExpenseCrimson
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusMedium
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onNavigateToPersonalization: () -> Unit = {},
    onNavigateToManageCategories: () -> Unit = {},
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToDebugLog: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Rule 2: Dialog visibility state is isolated in a stable state holder.
    // SettingsScreen never reads these boolean flags, so opening a dialog never re-evaluates LazyColumn!
    val dialogState = remember { SettingsDialogState() }

    // Rule 3: Define stable callbacks outside the LazyColumn to avoid allocating new closures on every emission.
    val onOpenIgnoreList = remember { { dialogState.showIgnoreDialog = true } }
    val onOpenClearTraining = remember { { dialogState.showClearTrainingDialog = true } }
    val onOpenImportCsv = remember { { dialogState.showImportDialog = true } }
    val onOpenClearAllData = remember { { dialogState.showClearDialog = true } }
    val onExportCsv = remember(viewModel) { { viewModel.exportCsvData {} } }
    val onScanDuplicates = remember(viewModel) {
        {
            viewModel.scanDuplicates { dialogState.showDuplicateDialog = true }
        }
    }
    val onMergeDuplicates = remember(viewModel, state.duplicateGroups) {
        {
            viewModel.mergeDuplicates(state.duplicateGroups) {
                dialogState.showDuplicateDialog = false
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messageEffect.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (state.isLoading) {
            GenericListSkeleton(rows = 5, modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onNavigateBack != null) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_arrow_back),
                                    contentDescription = stringResource(Res.string.cd_back),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        Text(
                            text = "Settings",
                            style = CashBuddyTypography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // T38 & T39: Group 1 — Essentials (Security -> Automation)
                item(key = "group_essentials") {
                    Text(
                        text = stringResource(Res.string.settings_group_essentials).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item(key = "security") {
                    SecuritySection(
                        biometricLockEnabled = state.biometricLockEnabled,
                        onBiometricLockChange = viewModel::setBiometricLockEnabled
                    )
                }

                item(key = "automation") {
                    AutomationSection(
                        notificationEnabled = state.notificationEnabled,
                        smartNotificationsEnabled = state.smartNotificationsEnabled,
                        ignoredPackagesCount = state.ignoredPackages.size,
                        isOcrAvailable = state.isOcrAvailable,
                        autoConfirmThreshold = state.autoConfirmThreshold,
                        onNotificationEnabledChange = viewModel::setNotificationEnabled,
                        onSmartNotificationsEnabledChange = viewModel::setSmartNotificationsEnabled,
                        onAutoConfirmThresholdChange = viewModel::setAutoConfirmThreshold,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenIgnoreList = onOpenIgnoreList
                    )
                }

                // T38 & T39: Group 2 — Personalisation (App Customisation -> Learning)
                item(key = "group_personalisation") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.settings_group_personalisation).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item(key = "app_customization") {
                    AppCustomizationSection(
                        customAppName = state.customAppName,
                        customAppSubtitle = state.customAppSubtitle,
                        showAppLogo = state.showAppLogo,
                        navOrderList = state.navOrderList,
                        onAppNameChange = viewModel::setCustomAppName,
                        onAppSubtitleChange = viewModel::setCustomAppSubtitle,
                        onShowLogoChange = viewModel::setShowAppLogo,
                        onNavOrderChange = viewModel::commitNavOrder,
                        onResetCustomization = viewModel::resetAppCustomization,
                        onNavigateToManageCategories = onNavigateToManageCategories,
                        onNavigateToAccounts = onNavigateToAccounts,
                        totalAccountsCount = state.totalAccountsCount
                    )
                }

                item(key = "learning") {
                    LearningSection(
                        rawTrainingSamplesCount = state.rawTrainingSamplesCount,
                        userCorrectionsCount = state.userCorrectionsCount,
                        onNavigateToPersonalization = onNavigateToPersonalization,
                        onExportTrainingDataset = viewModel::exportTrainingDataset
                    )
                }

                // T38 & T39: Group 3 — Data & About (Data -> Advanced -> About -> Danger Zone)
                item(key = "group_data_about") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.settings_group_data_about).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item(key = "data_management") {
                    DataManagementSection(
                        isScanningDuplicates = state.isScanningDuplicates,
                        hasRecentMerges = state.hasRecentMerges,
                        onExportCsv = onExportCsv,
                        onImportCsvClick = onOpenImportCsv,
                        onScanDuplicatesClick = onScanDuplicates,
                        onUndoMergeClick = viewModel::undoLastMerge
                    )
                }

                item(key = "advanced_section") {
                    var isAdvancedExpanded by remember { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isAdvancedExpanded = !isAdvancedExpanded },
                            shape = RadiusLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(Res.string.settings_advanced_title),
                                        style = CashBuddyTypography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(Res.string.settings_advanced_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isAdvancedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = isAdvancedExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                DiagnosticsSection(
                                    showHealthInTopBar = state.showHealthInTopBar,
                                    isNotificationAccessGranted = state.isNotificationAccessGranted,
                                    lastSyncTimestamp = state.lastSyncTimestamp,
                                    dailyWrapUpHour = state.dailyWrapUpHour,
                                    dailyWrapUpMinute = state.dailyWrapUpMinute,
                                    onShowHealthInTopBarChange = viewModel::setShowHealthInTopBar,
                                    onOpenNotificationSettings = viewModel::openNotificationListenerSettings,
                                    onRefreshDiagnostics = viewModel::refreshDiagnostics,
                                    onDailyWrapUpTimeSelected = viewModel::setDailyWrapUpTime,
                                    onRefreshRecurrencePatterns = viewModel::forceRefreshRecurrencePatterns
                                )
                                DeveloperSection(
                                    isDebugLogEnabled = state.isDebugLogEnabled,
                                    onDebugLogEnabledChange = viewModel::setDebugLogEnabled,
                                    onNavigateToDebugLog = onNavigateToDebugLog
                                )
                            }
                        }
                    }
                }

                item(key = "about") {
                    AboutSection(
                        isDebugLogEnabled = state.isDebugLogEnabled,
                        onVersionClicked = viewModel::onVersionClicked,
                        onRateApp = viewModel::openRateApp,
                        onReplayTour = onReplayOnboarding
                    )
                }

                item(key = "danger_zone") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(Res.string.settings_danger_zone_title),
                            style = CashBuddyTypography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RadiusLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenClearTraining)
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(DangerRed.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(Res.drawable.ic_delete_forever),
                                                contentDescription = null,
                                                tint = DangerRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = stringResource(Res.string.settings_reset_dataset_btn),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = DangerRed
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenClearAllData)
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(ExpenseCrimson.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(Res.drawable.ic_delete_forever),
                                                contentDescription = null,
                                                tint = ExpenseCrimson,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = stringResource(Res.string.settings_clear_all_data_btn),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ExpenseCrimson
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // Rule 2: Dialogs host rendered as a sibling composable.
    // It alone observes dialogState properties.
    SettingsDialogsHost(
        dialogState = dialogState,
        duplicateGroups = state.duplicateGroups,
        preferredCurrency = state.preferredCurrency,
        isMerging = state.isMerging,
        ignoredPackages = state.ignoredPackages,
        isImportingCsv = state.isImportingCsv,
        onClearAllData = viewModel::clearAllData,
        onClearTrainingData = viewModel::clearTrainingData,
        onMergeDuplicates = onMergeDuplicates,
        onPreviewCsv = onExportCsv,
        onAddIgnoredPackage = viewModel::addIgnoredPackage,
        onRemoveIgnoredPackage = viewModel::removeIgnoredPackage,
        onImportCsv = viewModel::importCsvData
    )
}
