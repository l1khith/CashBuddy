package com.cashbuddy.presentation.settings.sections

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.ic_cashbuddy_logo
import cashbuddy.shared.generated.resources.settings_about_website_btn
import cashbuddy.shared.generated.resources.settings_debug_active_badge
import cashbuddy.shared.generated.resources.settings_github_repo_btn
import cashbuddy.shared.generated.resources.settings_legal_desc
import cashbuddy.shared.generated.resources.settings_privacy_policy_btn
import cashbuddy.shared.generated.resources.settings_rate_app_btn
import cashbuddy.shared.generated.resources.settings_replay_tour_btn
import cashbuddy.shared.generated.resources.settings_section_legal
import cashbuddy.shared.generated.resources.settings_support_email_subtitle
import cashbuddy.shared.generated.resources.settings_support_email_title
import cashbuddy.shared.generated.resources.settings_support_github_subtitle
import cashbuddy.shared.generated.resources.settings_support_github_title
import cashbuddy.shared.generated.resources.settings_support_section_label
import cashbuddy.shared.generated.resources.settings_terms_btn
import com.cashbuddy.platform.getAppVersionDisplay
import com.cashbuddy.platform.openEmailSupport
import com.cashbuddy.platform.openGitHubIssue
import com.cashbuddy.presentation.theme.DividerDark
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.TextPrimaryDark
import com.cashbuddy.presentation.theme.TextSecondaryDark
import com.cashbuddy.presentation.theme.TextTertiaryDark
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val SupportRowSurface = Color(0xFF111214)

@Composable
fun AboutSection(
    isDebugLogEnabled: Boolean,
    onVersionClicked: () -> Unit,
    onRateApp: () -> Unit = {},
    onReplayTour: (() -> Unit)? = null,
    onReportIssue: () -> Unit = ::openGitHubIssue,
    onEmailSupport: () -> Unit = ::openEmailSupport,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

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
                        onClick = onReportIssue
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
                        onClick = onEmailSupport
                    )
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
            Image(
                painter = painterResource(Res.drawable.ic_cashbuddy_logo),
                contentDescription = "CashBuddy Logo",
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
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
