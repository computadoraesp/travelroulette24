package com.example.travelroulette24.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FestiveBridgeCadence
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.PreferenceHelper.FurtiveSearchFocus
import com.example.travelroulette24.R
import com.example.travelroulette24.festive.FestiveBridgeWindow
import com.example.travelroulette24.festive.IsolatedHolidayHint
import com.example.travelroulette24.utils.DealNotificationDispatcher

/**
 * Reusable interactive selector for Background Monitoring Modes:
 * - [BackgroundMonitoringMode.PASSIVE]: Checks ❤️ desired destinations every 6 hours (battery-saving default).
 * - [BackgroundMonitoringMode.FURTIVE]: Intensive 15-minute checks for urgent travel (km/money inside or outside budget, or wishlist-only) with 12h reminder.
 * - Combinable Festive Layer (`festiveEnabled`): Official holidays for the device's country + personal days off to hunt 3+ day bridges.
 */
@Composable
fun BackgroundMonitoringModeSelector(
    selectedMode: BackgroundMonitoringMode,
    onSelectMode: (BackgroundMonitoringMode) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    furtiveStartedAtMs: Long = 0L,
    furtiveFocus: FurtiveSearchFocus = FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
    onSelectFurtiveFocus: (FurtiveSearchFocus) -> Unit = {},
    festiveEnabled: Boolean = false,
    onToggleFestive: (Boolean) -> Unit = {},
    festiveCadence: FestiveBridgeCadence = FestiveBridgeCadence.UNDECIDED,
    onSelectFestiveCadence: (FestiveBridgeCadence) -> Unit = {},
    festiveScope: FestiveSearchScope = FestiveSearchScope.UNDECIDED,
    onSelectFestiveScope: (FestiveSearchScope) -> Unit = {},
    festiveCountryLabel: String = "",
    activeBridge: FestiveBridgeWindow? = null,
    isolatedHint: IsolatedHolidayHint? = null,
    personalDaysOff: Set<String> = emptySet(),
    onAddPersonalDayOff: (String) -> Unit = {},
    onRemovePersonalDayOff: (String) -> Unit = {},
    onRefreshFestiveCountry: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
    ) {
        Text(
            text = stringResource(R.string.bg_mode_rule_caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 17.sp
        )

        MonitoringModeCard(
            icon = "🛡️",
            title = stringResource(R.string.bg_mode_passive_title),
            badge = stringResource(R.string.bg_mode_passive_badge),
            description = stringResource(R.string.bg_mode_passive_desc),
            selected = selectedMode == BackgroundMonitoringMode.PASSIVE,
            enabled = true,
            compact = compact,
            testTag = "bg_mode_card_passive",
            onClick = { onSelectMode(BackgroundMonitoringMode.PASSIVE) }
        )

        MonitoringModeCard(
            icon = "⚡",
            title = stringResource(R.string.bg_mode_furtive_title),
            badge = stringResource(R.string.bg_mode_furtive_badge),
            description = stringResource(R.string.bg_mode_furtive_desc),
            selected = selectedMode == BackgroundMonitoringMode.FURTIVE,
            enabled = true,
            compact = compact,
            testTag = "bg_mode_card_furtive",
            onClick = { onSelectMode(BackgroundMonitoringMode.FURTIVE) }
        )

        AnimatedVisibility(visible = selectedMode == BackgroundMonitoringMode.FURTIVE) {
            FurtiveFocusSelectorPanel(
                selectedFocus = furtiveFocus,
                onSelectFocus = onSelectFurtiveFocus,
                compact = compact
            )
        }

        if (selectedMode == BackgroundMonitoringMode.FURTIVE && furtiveStartedAtMs > 0L) {
            val elapsedHours = ((System.currentTimeMillis() - furtiveStartedAtMs).coerceAtLeast(0L) / 3_600_000L).toInt()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
            ) {
                Text(
                    text = stringResource(R.string.bg_mode_furtive_active_timer, elapsedHours),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        FestiveCombinatorCard(
            baseMode = selectedMode,
            festiveEnabled = festiveEnabled,
            onToggleFestive = onToggleFestive,
            festiveCadence = festiveCadence,
            onSelectFestiveCadence = onSelectFestiveCadence,
            festiveScope = festiveScope,
            onSelectFestiveScope = onSelectFestiveScope,
            festiveCountryLabel = festiveCountryLabel,
            activeBridge = activeBridge,
            isolatedHint = isolatedHint,
            personalDaysOff = personalDaysOff,
            onAddPersonalDayOff = onAddPersonalDayOff,
            onRemovePersonalDayOff = onRemovePersonalDayOff,
            onRefreshCountry = onRefreshFestiveCountry,
            compact = compact
        )
    }
}

@Composable
private fun FurtiveFocusSelectorPanel(
    selectedFocus: FurtiveSearchFocus,
    onSelectFocus: (FurtiveSearchFocus) -> Unit,
    compact: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("furtive_focus_panel"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Text(
                text = stringResource(R.string.furtive_focus_section_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            FurtiveFocusOptionRow(
                icon = "📏",
                title = stringResource(R.string.furtive_focus_in_budget),
                description = stringResource(R.string.furtive_focus_in_budget_desc),
                selected = selectedFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
                compact = compact,
                testTag = "furtive_focus_in_budget",
                onClick = { onSelectFocus(FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET) }
            )

            FurtiveFocusOptionRow(
                icon = "🚀",
                title = stringResource(R.string.furtive_focus_unlimited),
                description = stringResource(R.string.furtive_focus_unlimited_desc),
                selected = selectedFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED,
                compact = compact,
                testTag = "furtive_focus_unlimited",
                onClick = { onSelectFocus(FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED) }
            )

            FurtiveFocusOptionRow(
                icon = "❤️",
                title = stringResource(R.string.furtive_focus_wishlist_only),
                description = stringResource(R.string.furtive_focus_wishlist_desc),
                selected = selectedFocus == FurtiveSearchFocus.WISHLIST_ONLY,
                compact = compact,
                testTag = "furtive_focus_wishlist_only",
                onClick = { onSelectFocus(FurtiveSearchFocus.WISHLIST_ONLY) }
            )
        }
    }
}

@Composable
private fun FurtiveFocusOptionRow(
    icon: String,
    title: String,
    description: String,
    selected: Boolean,
    compact: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
        ),
        color = if (selected) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = if (compact) 16.sp else 18.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun MonitoringModeCard(
    icon: String,
    title: String,
    badge: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    compact: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (enabled) Modifier.clickable(onClick = onClick) else Modifier.alpha(0.75f)
            )
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 36.dp else 40.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(icon, fontSize = if (compact) 18.sp else 20.sp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            !enabled -> MaterialTheme.colorScheme.surfaceVariant
                            selected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = if (selected) "✓ $badge" else badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                selected -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompactBackgroundModeRow(
    selectedMode: BackgroundMonitoringMode,
    onSelectMode: (BackgroundMonitoringMode) -> Unit,
    furtiveFocus: FurtiveSearchFocus = FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
    onSelectFurtiveFocus: (FurtiveSearchFocus) -> Unit = {},
    festiveEnabled: Boolean = false,
    onToggleFestive: (Boolean) -> Unit = {},
    festiveCountryLabel: String = "",
    activeBridge: FestiveBridgeWindow? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.bg_mode_section_title),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedMode == BackgroundMonitoringMode.PASSIVE,
                onClick = { onSelectMode(BackgroundMonitoringMode.PASSIVE) },
                label = {
                    Text(
                        text = "🛡️ ${stringResource(R.string.bg_mode_passive_short)}",
                        fontSize = 12.sp,
                        fontWeight = if (selectedMode == BackgroundMonitoringMode.PASSIVE) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("compact_bg_mode_passive")
            )
            FilterChip(
                selected = selectedMode == BackgroundMonitoringMode.FURTIVE,
                onClick = { onSelectMode(BackgroundMonitoringMode.FURTIVE) },
                label = {
                    Text(
                        text = "⚡ ${stringResource(R.string.bg_mode_furtive_short)}",
                        fontSize = 12.sp,
                        fontWeight = if (selectedMode == BackgroundMonitoringMode.FURTIVE) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                ),
                modifier = Modifier.testTag("compact_bg_mode_furtive")
            )
            FilterChip(
                selected = festiveEnabled,
                onClick = { onToggleFestive(!festiveEnabled) },
                label = {
                    Text(
                        text = "🎉 ${stringResource(R.string.bg_mode_festive_short)}",
                        fontSize = 12.sp,
                        fontWeight = if (festiveEnabled) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.testTag("compact_bg_mode_festive")
            )
        }

        AnimatedVisibility(visible = festiveEnabled) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ) {
                val bridgeText = when {
                    activeBridge != null -> {
                        val holidayNames = activeBridge.holidayNames.take(2).joinToString(" + ")
                            .ifBlank { stringResource(R.string.festive_default_personal_break) }
                        stringResource(
                            R.string.festive_bridge_detected_label,
                            holidayNames,
                            DealNotificationDispatcher.formatDateRange(activeBridge),
                            activeBridge.totalDays
                        )
                    }
                    festiveCountryLabel.isNotBlank() ->
                        "${stringResource(R.string.festive_country_status, festiveCountryLabel)} · ${stringResource(R.string.festive_no_bridge_yet)}"
                    else -> stringResource(R.string.festive_country_pending)
                }
                Text(
                    text = "🎉 $bridgeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        AnimatedVisibility(visible = selectedMode == BackgroundMonitoringMode.FURTIVE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.furtive_focus_section_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = furtiveFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET,
                        onClick = { onSelectFurtiveFocus(FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET) },
                        label = {
                            Text(
                                text = "📏 ${stringResource(R.string.furtive_focus_in_budget)}",
                                fontSize = 11.sp,
                                fontWeight = if (furtiveFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_IN_BUDGET) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("compact_furtive_focus_in_budget")
                    )
                    FilterChip(
                        selected = furtiveFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED,
                        onClick = { onSelectFurtiveFocus(FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED) },
                        label = {
                            Text(
                                text = "🚀 ${stringResource(R.string.furtive_focus_unlimited)}",
                                fontSize = 11.sp,
                                fontWeight = if (furtiveFocus == FurtiveSearchFocus.MAX_KM_PER_MONEY_UNLIMITED) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("compact_furtive_focus_unlimited")
                    )
                    FilterChip(
                        selected = furtiveFocus == FurtiveSearchFocus.WISHLIST_ONLY,
                        onClick = { onSelectFurtiveFocus(FurtiveSearchFocus.WISHLIST_ONLY) },
                        label = {
                            Text(
                                text = "❤️ ${stringResource(R.string.furtive_focus_wishlist_only)}",
                                fontSize = 11.sp,
                                fontWeight = if (furtiveFocus == FurtiveSearchFocus.WISHLIST_ONLY) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("compact_furtive_focus_wishlist_only")
                    )
                }
            }
        }
    }
}
