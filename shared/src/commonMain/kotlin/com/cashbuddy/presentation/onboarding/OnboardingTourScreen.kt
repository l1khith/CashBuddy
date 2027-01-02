// NO-NETWORK
package com.cashbuddy.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.onboarding_back
import cashbuddy.shared.generated.resources.onboarding_demo_done_btn
import cashbuddy.shared.generated.resources.onboarding_demo_sample
import cashbuddy.shared.generated.resources.onboarding_demo_title
import cashbuddy.shared.generated.resources.onboarding_demo_try_btn
import cashbuddy.shared.generated.resources.onboarding_done_subtitle
import cashbuddy.shared.generated.resources.onboarding_done_title
import cashbuddy.shared.generated.resources.onboarding_endowed_ready
import cashbuddy.shared.generated.resources.onboarding_features_title
import cashbuddy.shared.generated.resources.onboarding_finish
import cashbuddy.shared.generated.resources.onboarding_next
import cashbuddy.shared.generated.resources.onboarding_perm_body
import cashbuddy.shared.generated.resources.onboarding_perm_enable
import cashbuddy.shared.generated.resources.onboarding_perm_manual
import cashbuddy.shared.generated.resources.onboarding_perm_title
import cashbuddy.shared.generated.resources.onboarding_personalise_title
import cashbuddy.shared.generated.resources.onboarding_previews_title
import cashbuddy.shared.generated.resources.onboarding_skip_to_home
import cashbuddy.shared.generated.resources.onboarding_step_progress
import cashbuddy.shared.generated.resources.onboarding_welcome_subtitle
import cashbuddy.shared.generated.resources.onboarding_welcome_title
import cashbuddy.shared.generated.resources.onboarding_workspace_label
import com.cashbuddy.platform.LocalFeedbackController
import com.cashbuddy.presentation.components.CashBuddyOrb
import com.cashbuddy.presentation.components.OrbBehavior
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusMedium
import org.jetbrains.compose.resources.stringResource

@Composable
fun OnboardingTourScreen(
    initialWorkspaceName: String,
    onWorkspaceNameSave: (String) -> Unit,
    onEnableNotifications: () -> Unit,
    onFinishToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSteps = 7
    var step by rememberSaveable { mutableIntStateOf(1) }
    var demoCaptured by rememberSaveable { mutableStateOf(false) }
    var workspaceName by rememberSaveable { mutableStateOf(initialWorkspaceName.ifBlank { "CashBuddy" }) }
    val feedback = LocalFeedbackController.current

    Scaffold(
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Step progress + persistent Skip tour -> Home (G2 / O1)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.onboarding_step_progress, step, totalSteps),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onFinishToHome) {
                        Text(stringResource(Res.string.onboarding_skip_to_home))
                    }
                }
                LinearProgressIndicator(
                    progress = { step.toFloat() / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = PrimaryIndigo,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // Step content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (step) {
                    1 -> {
                        // O1 Welcome + O2 Privacy Proof
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CashBuddyOrb(
                                size = 56.dp,
                                behavior = OrbBehavior.WELCOME
                            )
                        }
                        Text(
                            text = stringResource(Res.string.onboarding_welcome_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Card(
                            shape = RadiusLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Text(
                                text = stringResource(Res.string.onboarding_welcome_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }

                    2 -> {
                        // O3 Feature Map Hub
                        Text(
                            text = stringResource(Res.string.onboarding_features_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val features = listOf(
                            "Auto-capture" to "Bank & UPI notifications parsed locally",
                            "Review Inbox" to "1-tap verify low-confidence or large alerts",
                            "Manual Add" to "Fast numpad entry anytime without permissions",
                            "Share Screenshot OCR" to "Share payment screenshots directly to CashBuddy",
                            "Budgets & Stats" to "On-pace tracking & category breakdowns",
                            "Accounts & Categories" to "Multi-bank tracking & custom domains",
                            "Backup & Biometric Lock" to "CSV export/import + AES-256 keystore lock"
                        )
                        features.forEach { (title, desc) ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RadiusMedium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    3 -> {
                        // O4 Auto-capture demo
                        Text(
                            text = stringResource(Res.string.onboarding_demo_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RadiusLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.onboarding_demo_sample),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (demoCaptured) AccentEmerald else MaterialTheme.colorScheme.onSurface
                                )
                                Button(
                                    onClick = {
                                        demoCaptured = true
                                        feedback.confirm()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (demoCaptured) AccentEmerald else PrimaryIndigo
                                    ),
                                    shape = RadiusMedium
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (demoCaptured) {
                                                Res.string.onboarding_demo_done_btn
                                            } else {
                                                Res.string.onboarding_demo_try_btn
                                            }
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    4 -> {
                        // O5 Review Inbox + O6 Manual Add + O7 Budgets & Stats preview
                        Text(
                            text = stringResource(Res.string.onboarding_previews_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        listOf(
                            "Review Inbox" to "Triaged cards with 1-tap Confirm and 5s Undo on Discard.",
                            "Manual Add" to "Tactile numpad with frequent amounts & recent merchants.",
                            "Budgets & Stats" to "Live pace status (\"On pace — 5 days left\") & donut charts."
                        ).forEach { (title, desc) ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RadiusLarge,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    5 -> {
                        // O8 Personalise (co-creation + endowed progress)
                        Text(
                            text = stringResource(Res.string.onboarding_personalise_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = workspaceName,
                            onValueChange = { workspaceName = it.take(15) },
                            label = { Text(stringResource(Res.string.onboarding_workspace_label)) },
                            singleLine = true,
                            shape = RadiusMedium,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RadiusLarge,
                            colors = CardDefaults.cardColors(containerColor = AccentEmerald.copy(alpha = 0.12f))
                        ) {
                            Text(
                                text = stringResource(Res.string.onboarding_endowed_ready),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AccentEmerald,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    6 -> {
                        // O9 Notification permission (contextual loss framing)
                        Text(
                            text = stringResource(Res.string.onboarding_perm_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(Res.string.onboarding_perm_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onEnableNotifications,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RadiusMedium,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                        ) {
                            Text(stringResource(Res.string.onboarding_perm_enable), color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { step = 7 },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RadiusMedium
                        ) {
                            Text(stringResource(Res.string.onboarding_perm_manual))
                        }
                    }

                    else -> {
                        // O10 First win / finish
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CashBuddyOrb(
                                size = 56.dp,
                                ringColor = AccentEmerald.copy(alpha = 0.16f),
                                behavior = OrbBehavior.CELEBRATE
                            )
                        }
                        Text(
                            text = stringResource(Res.string.onboarding_done_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(Res.string.onboarding_done_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Bottom Navigation Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(1f),
                        shape = RadiusMedium
                    ) {
                        Text(stringResource(Res.string.onboarding_back))
                    }
                }
                Button(
                    onClick = {
                        if (step == 5 && workspaceName.isNotBlank()) {
                            onWorkspaceNameSave(workspaceName.trim())
                        }
                        if (step < totalSteps) {
                            step += 1
                        } else {
                            feedback.confirm()
                            onFinishToHome()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RadiusMedium,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Text(
                        text = stringResource(
                            if (step < totalSteps) {
                                Res.string.onboarding_next
                            } else {
                                Res.string.onboarding_finish
                            }
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}
