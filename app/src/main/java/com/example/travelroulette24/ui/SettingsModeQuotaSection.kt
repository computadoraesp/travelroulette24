package com.example.travelroulette24.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.R
import com.example.travelroulette24.data.byok.ApiQuotaGovernor

@Composable
internal fun ModeAndQuotaSection(
    isRealMode: Boolean,
    hasActiveKeys: Boolean,
    onToggleRealMode: (Boolean) -> Unit,
    onActivatePublicProviders: () -> Unit,
    onOpenWizard: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenTutorial: () -> Unit = {},
    amadeusIsPaid: Boolean,
    amadeusQuota: ApiQuotaGovernor.QuotaStatus?,
    kiwiIsPaid: Boolean,
    kiwiQuota: ApiQuotaGovernor.QuotaStatus?,
    customUrl: String,
    customIsPaid: Boolean,
    customDailyLimit: Int,
    customQuota: ApiQuotaGovernor.QuotaStatus?,
    hasGovernor: Boolean,
    onResetProviderStats: (String) -> Unit,
    onClearCache: () -> Unit,
    cacheClearedMessage: Boolean,
    quotaResetMessage: Boolean,
    expandAllEpoch: Int,
    expandAllTarget: Boolean
) {
    CollapsibleSettingsSection(
        title = if (isRealMode) stringResource(R.string.mode_real_title) else stringResource(R.string.mode_demo_title),
        summary = if (isRealMode) {
            if (hasActiveKeys) stringResource(R.string.settings_real_byok_title)
            else stringResource(R.string.settings_real_live_title)
        } else stringResource(R.string.mode_demo_desc),
        badgeText = if (isRealMode) "REAL" else "DEMO",
        isBadgeHighlighted = isRealMode,
        expandAllEpoch = expandAllEpoch,
        expandAllTarget = expandAllTarget,
        containerColor = if (isRealMode) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        borderColor = if (isRealMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        testTag = "mode_selector_card"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRealMode) stringResource(R.string.mode_real_title) else stringResource(R.string.mode_demo_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isRealMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isRealMode) stringResource(R.string.mode_real_desc) else stringResource(R.string.mode_demo_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = isRealMode,
                onCheckedChange = onToggleRealMode,
                modifier = Modifier.testTag("real_mode_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        FilledTonalButton(
            onClick = onActivatePublicProviders,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activate_public_providers_button"),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(stringResource(R.string.settings_mode_activate_public), fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isRealMode) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRealMode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isRealMode) "🟢" else "⚪",
                        fontSize = 18.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRealMode) {
                            if (hasActiveKeys) stringResource(R.string.settings_real_byok_title)
                            else stringResource(R.string.settings_real_live_title)
                        } else stringResource(R.string.mode_demo_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isRealMode) stringResource(R.string.settings_real_banner_desc)
                        else stringResource(R.string.settings_demo_banner_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    CollapsibleSettingsSection(
        title = "🧙 ${stringResource(R.string.settings_wizard_card_title)}",
        summary = stringResource(R.string.settings_wizard_card_desc),
        expandAllEpoch = expandAllEpoch,
        expandAllTarget = expandAllTarget,
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        testTag = "open_api_wizard_card"
    ) {
        Text(
            text = stringResource(R.string.settings_wizard_card_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onOpenWizard,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text(stringResource(R.string.btn_open_tutorial), fontWeight = FontWeight.Bold)
        }
    }

    CollapsibleSettingsSection(
        title = "📖 ${stringResource(R.string.manual_dialog_title)}",
        summary = stringResource(R.string.manual_dialog_subtitle),
        expandAllEpoch = expandAllEpoch,
        expandAllTarget = expandAllTarget,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        testTag = "open_manual_card"
    ) {
        Text(
            text = stringResource(R.string.manual_dialog_subtitle),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onOpenTutorial,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_open_tutorial_button")
            ) {
                Text("🎓 " + stringResource(R.string.tutorial_short_btn), fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onOpenManual,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier
                    .weight(1.2f)
                    .height(48.dp)
                    .testTag("settings_open_manual_button")
            ) {
                Text(stringResource(R.string.settings_open_manual_btn), fontWeight = FontWeight.Bold)
            }
        }
    }

    CollapsibleSettingsSection(
        title = "🛡️ ${stringResource(R.string.settings_quota_title)}",
        summary = "Amadeus: ${amadeusQuota?.requestsToday ?: 0} · Kiwi: ${kiwiQuota?.requestsToday ?: 0}",
        badgeText = stringResource(R.string.settings_quota_saving_badge),
        isBadgeHighlighted = true,
        expandAllEpoch = expandAllEpoch,
        expandAllTarget = expandAllTarget,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    ) {
        Text(
            text = stringResource(R.string.settings_quota_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuotaMetricBox(
                providerName = "Amadeus",
                isPaid = amadeusIsPaid,
                requestsToday = amadeusQuota?.requestsToday ?: 0,
                dailyBudget = amadeusQuota?.dailyBudget ?: 60,
                requestsMonth = amadeusQuota?.requestsThisMonth ?: 0,
                monthlyLimit = amadeusQuota?.monthlyLimit ?: 2000,
                isDailyExhausted = amadeusQuota?.isDailyExhausted ?: false,
                isMonthlyExhausted = amadeusQuota?.isMonthlyExhausted ?: false,
                remainingDailyTokens = amadeusQuota?.remainingDailyTokens ?: 60,
                onResetStats = if (hasGovernor) ({ onResetProviderStats("amadeus") }) else null,
                modifier = Modifier.weight(1f)
            )
            QuotaMetricBox(
                providerName = "Kiwi",
                isPaid = kiwiIsPaid,
                requestsToday = kiwiQuota?.requestsToday ?: 0,
                dailyBudget = kiwiQuota?.dailyBudget ?: 60,
                requestsMonth = kiwiQuota?.requestsThisMonth ?: 0,
                monthlyLimit = kiwiQuota?.monthlyLimit ?: 2000,
                isDailyExhausted = kiwiQuota?.isDailyExhausted ?: false,
                isMonthlyExhausted = kiwiQuota?.isMonthlyExhausted ?: false,
                remainingDailyTokens = kiwiQuota?.remainingDailyTokens ?: 60,
                onResetStats = if (hasGovernor) ({ onResetProviderStats("kiwi") }) else null,
                modifier = Modifier.weight(1f)
            )
        }

        if (customUrl.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            QuotaMetricBox(
                providerName = stringResource(R.string.settings_quota_custom_api),
                isPaid = customIsPaid,
                requestsToday = customQuota?.requestsToday ?: 0,
                dailyBudget = customQuota?.dailyBudget ?: customDailyLimit,
                requestsMonth = customQuota?.requestsThisMonth ?: 0,
                monthlyLimit = customQuota?.monthlyLimit ?: 1500,
                isDailyExhausted = customQuota?.isDailyExhausted ?: false,
                isMonthlyExhausted = customQuota?.isMonthlyExhausted ?: false,
                remainingDailyTokens = customQuota?.remainingDailyTokens ?: customDailyLimit,
                onResetStats = if (hasGovernor) ({ onResetProviderStats("custom_flight_flight_primary") }) else null,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onClearCache) {
                Text(stringResource(R.string.settings_clear_cache_btn), fontSize = 12.sp)
            }

            if (cacheClearedMessage || quotaResetMessage) {
                Text(
                    text = if (quotaResetMessage) stringResource(R.string.quota_reset_done)
                    else stringResource(R.string.settings_cache_cleared),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun BackgroundMonitoringSettingsSection(
    selectedMode: BackgroundMonitoringMode,
    furtiveFocus: FurtiveSearchFocus,
    furtiveStartedAtMs: Long,
    onSelectMode: (BackgroundMonitoringMode) -> Unit,
    onSelectFurtiveFocus: (FurtiveSearchFocus) -> Unit,
    expandAllEpoch: Int,
    expandAllTarget: Boolean,
    festiveEnabled: Boolean = false
) {
    val baseBadge = when (selectedMode) {
        BackgroundMonitoringMode.PASSIVE -> stringResource(R.string.bg_mode_passive_badge)
        BackgroundMonitoringMode.FURTIVE -> stringResource(R.string.bg_mode_furtive_badge)
    }
    val badge = if (festiveEnabled) {
        "$baseBadge ${stringResource(R.string.festive_short_active_plus)}"
    } else {
        baseBadge
    }
    val focusSummary = when (furtiveFocus) {
        FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET -> stringResource(R.string.furtive_focus_in_budget)
        FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED -> stringResource(R.string.furtive_focus_unlimited)
        FurtiveSearchFocus.WISHLIST_ONLY -> stringResource(R.string.furtive_focus_wishlist_only)
    }
    val baseSummary = when (selectedMode) {
        BackgroundMonitoringMode.PASSIVE -> stringResource(R.string.bg_mode_passive_short)
        BackgroundMonitoringMode.FURTIVE -> "${stringResource(R.string.bg_mode_furtive_short)} · $focusSummary"
    }
    val summary = if (festiveEnabled) {
        "$baseSummary ${stringResource(R.string.festive_short_active_plus)}"
    } else {
        baseSummary
    }

    CollapsibleSettingsSection(
        title = "🔋 ${stringResource(R.string.bg_mode_section_title)}",
        summary = summary,
        badgeText = badge,
        isBadgeHighlighted = selectedMode == BackgroundMonitoringMode.FURTIVE || festiveEnabled,
        expandAllEpoch = expandAllEpoch,
        expandAllTarget = expandAllTarget,
        containerColor = when {
            selectedMode == BackgroundMonitoringMode.FURTIVE -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
            festiveEnabled -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        borderColor = when {
            selectedMode == BackgroundMonitoringMode.FURTIVE -> MaterialTheme.colorScheme.tertiary
            festiveEnabled -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        testTag = "settings_bg_monitoring_section"
    ) {
        ConnectedBackgroundMonitoringModeSelector(
            selectedMode = selectedMode,
            onSelectMode = onSelectMode,
            compact = false,
            furtiveStartedAtMs = furtiveStartedAtMs,
            furtiveFocus = furtiveFocus,
            onSelectFurtiveFocus = onSelectFurtiveFocus
        )
    }
}
