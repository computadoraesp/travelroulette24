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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FestiveBridgeCadence
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.R
import com.example.travelroulette24.festive.FestiveBridgeWindow
import com.example.travelroulette24.festive.IsolatedHolidayHint
import com.example.travelroulette24.utils.DealNotificationDispatcher
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun FestiveCombinatorCard(
    baseMode: BackgroundMonitoringMode,
    festiveEnabled: Boolean,
    onToggleFestive: (Boolean) -> Unit,
    festiveCadence: FestiveBridgeCadence,
    onSelectFestiveCadence: (FestiveBridgeCadence) -> Unit,
    festiveScope: FestiveSearchScope,
    onSelectFestiveScope: (FestiveSearchScope) -> Unit,
    festiveCountryLabel: String,
    activeBridge: FestiveBridgeWindow?,
    isolatedHint: IsolatedHolidayHint?,
    personalDaysOff: Set<String>,
    onAddPersonalDayOff: (String) -> Unit,
    onRemovePersonalDayOff: (String) -> Unit,
    onRefreshCountry: () -> Unit,
    compact: Boolean
) {
    var showDatePicker by remember { mutableStateOf(false) }

    val containerColor = if (festiveEnabled) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = if (festiveEnabled) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bg_mode_card_festive"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (festiveEnabled) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onToggleFestive(!festiveEnabled) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 36.dp else 40.dp)
                        .clip(CircleShape)
                        .background(
                            if (festiveEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🎉", fontSize = if (compact) 18.sp else 20.sp)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.bg_mode_festive_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (festiveEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (festiveEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.bg_mode_festive_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (festiveEnabled) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.festive_combinable_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = festiveEnabled,
                    onCheckedChange = onToggleFestive,
                    modifier = Modifier.testTag("bg_mode_festive_switch")
                )
            }

            Text(
                text = stringResource(R.string.bg_mode_festive_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )

            AnimatedVisibility(visible = festiveEnabled) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val countryText = if (festiveCountryLabel.isNotBlank()) {
                                stringResource(R.string.festive_country_status, festiveCountryLabel)
                            } else {
                                stringResource(R.string.festive_country_pending)
                            }
                            Text(
                                text = "📍 $countryText",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            val refreshCd = stringResource(R.string.festive_refresh_country_cd)
                            IconButton(
                                onClick = onRefreshCountry,
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = refreshCd }
                                    .testTag("festive_refresh_country_button")
                            ) {
                                Text(
                                    text = "🔄",
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }

                    // Bridge status pill
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeBridge != null) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        }
                    ) {
                        when {
                            activeBridge != null -> {
                                val holidayNames = activeBridge.holidayNames.take(2).joinToString(" + ")
                                    .ifBlank { stringResource(R.string.festive_default_personal_break) }
                                val dateRange = DealNotificationDispatcher.formatDateRange(activeBridge)
                                Text(
                                    text = "🗓️ ${stringResource(R.string.festive_bridge_detected_label, holidayNames, dateRange, activeBridge.totalDays)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            isolatedHint != null -> {
                                val suggested = isolatedHint.suggestedBridgeDates.firstOrNull()?.toString().orEmpty()
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "📅 ${stringResource(R.string.festive_isolated_hint_label, isolatedHint.name, isolatedHint.date.toString(), suggested)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (suggested.isNotBlank()) {
                                        FilledTonalButton(
                                            onClick = { onAddPersonalDayOff(suggested) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("festive_add_suggested_bridge_btn"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.festive_banner_isolated_add_btn, suggested),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    text = stringResource(R.string.festive_no_bridge_yet),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    // Cadence preference when paired with Passive Mode
                    if (baseMode == BackgroundMonitoringMode.PASSIVE) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.festive_cadence_question),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FestiveChoiceChip(
                                    selected = festiveCadence == FestiveBridgeCadence.UNDECIDED,
                                    label = stringResource(R.string.festive_cadence_opt_ask),
                                    testTag = "festive_cadence_ask",
                                    onClick = { onSelectFestiveCadence(FestiveBridgeCadence.UNDECIDED) }
                                )
                                FestiveChoiceChip(
                                    selected = festiveCadence == FestiveBridgeCadence.KEEP_6H,
                                    label = stringResource(R.string.festive_cadence_opt_keep_6h),
                                    testTag = "festive_cadence_keep_6h",
                                    onClick = { onSelectFestiveCadence(FestiveBridgeCadence.KEEP_6H) }
                                )
                                FestiveChoiceChip(
                                    selected = festiveCadence == FestiveBridgeCadence.ACCELERATE_15M,
                                    label = stringResource(R.string.festive_cadence_opt_accelerate),
                                    testTag = "festive_cadence_accelerate",
                                    onClick = { onSelectFestiveCadence(FestiveBridgeCadence.ACCELERATE_15M) }
                                )
                            }
                        }
                    }

                    // Getaway search scope during bridges
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.festive_scope_question),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FestiveChoiceChip(
                                selected = festiveScope == FestiveSearchScope.UNDECIDED,
                                label = stringResource(R.string.festive_scope_opt_ask),
                                testTag = "festive_scope_ask",
                                onClick = { onSelectFestiveScope(FestiveSearchScope.UNDECIDED) }
                            )
                            FestiveChoiceChip(
                                selected = festiveScope == FestiveSearchScope.WISHLIST_ONLY,
                                label = stringResource(R.string.festive_scope_opt_wishlist),
                                testTag = "festive_scope_wishlist",
                                onClick = { onSelectFestiveScope(FestiveSearchScope.WISHLIST_ONLY) }
                            )
                            FestiveChoiceChip(
                                selected = festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET,
                                label = stringResource(R.string.festive_scope_opt_km_budget),
                                testTag = "festive_scope_km_budget",
                                onClick = { onSelectFestiveScope(FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET) }
                            )
                            FestiveChoiceChip(
                                selected = festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED,
                                label = stringResource(R.string.festive_scope_opt_km_unlimited),
                                testTag = "festive_scope_km_unlimited",
                                onClick = { onSelectFestiveScope(FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED) }
                            )
                        }
                    }

                    // Personal Days Off (días libres personales)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.festive_personal_days_title, personalDaysOff.size),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.festive_personal_days_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                        if (personalDaysOff.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                personalDaysOff.forEach { dayIso ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { onRemovePersonalDayOff(dayIso) },
                                        label = {
                                            Text(
                                                text = "📅 $dayIso ✕",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        modifier = Modifier.testTag("festive_remove_day_$dayIso")
                                    )
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("festive_add_personal_day_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.festive_add_personal_day_btn),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val pickedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                            onAddPersonalDayOff(pickedDate)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("festive_picker_confirm_button")
                ) {
                    Text(stringResource(R.string.festive_picker_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = stringResource(R.string.festive_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun FestiveChoiceChip(
    selected: Boolean,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        modifier = Modifier.testTag(testTag)
    )
}
