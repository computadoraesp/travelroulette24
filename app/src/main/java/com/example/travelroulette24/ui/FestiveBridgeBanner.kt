package com.example.travelroulette24.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.travelroulette24.PreferenceHelper.BackgroundMonitoringMode
import com.example.travelroulette24.PreferenceHelper.FestiveBridgeCadence
import com.example.travelroulette24.PreferenceHelper.FestiveSearchScope
import com.example.travelroulette24.R
import com.example.travelroulette24.festive.FestiveBridgeWindow
import com.example.travelroulette24.festive.IsolatedHolidayHint
import com.example.travelroulette24.utils.DealNotificationDispatcher

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FestiveBridgeBanner(
    countryLabel: String,
    baseMode: BackgroundMonitoringMode,
    activeBridge: FestiveBridgeWindow?,
    isolatedHint: IsolatedHolidayHint?,
    festiveCadence: FestiveBridgeCadence,
    festiveScope: FestiveSearchScope,
    onSelectCadence: (FestiveBridgeCadence) -> Unit,
    onSelectScope: (FestiveSearchScope) -> Unit,
    onAddSuggestedPersonalDay: (String) -> Unit
) {
    if (activeBridge == null && isolatedHint == null) return

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("festive_bridge_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (activeBridge != null) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeBridge != null) {
                val holidayNames = activeBridge.holidayNames.take(2).joinToString(" + ")
                    .ifBlank { stringResource(R.string.festive_default_personal_break) }
                val dateRange = DealNotificationDispatcher.formatDateRange(activeBridge)
                val labelCountry = countryLabel.ifBlank { activeBridge.countryCode }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🎉", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.festive_banner_bridge_title, labelCountry),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = stringResource(
                                R.string.festive_banner_bridge_summary,
                                holidayNames,
                                dateRange,
                                activeBridge.totalDays
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                if (baseMode == BackgroundMonitoringMode.PASSIVE &&
                    festiveCadence == FestiveBridgeCadence.UNDECIDED
                ) {
                    Text(
                        text = stringResource(R.string.festive_banner_ask_cadence),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSelectCadence(FestiveBridgeCadence.KEEP_6H) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("festive_banner_keep_6h"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                        ) {
                            Text(
                                text = stringResource(R.string.festive_cadence_opt_keep_6h),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { onSelectCadence(FestiveBridgeCadence.ACCELERATE_15M) },
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("festive_banner_accelerate_15m"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.festive_cadence_opt_accelerate),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (festiveScope == FestiveSearchScope.UNDECIDED) {
                    Text(
                        text = stringResource(R.string.festive_banner_ask_scope),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = festiveScope == FestiveSearchScope.WISHLIST_ONLY,
                        onClick = { onSelectScope(FestiveSearchScope.WISHLIST_ONLY) },
                        label = {
                            Text(
                                text = stringResource(R.string.festive_scope_opt_wishlist),
                                fontSize = 11.sp,
                                fontWeight = if (festiveScope == FestiveSearchScope.WISHLIST_ONLY) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("festive_banner_scope_wishlist")
                    )
                    FilterChip(
                        selected = festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET,
                        onClick = { onSelectScope(FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET) },
                        label = {
                            Text(
                                text = stringResource(R.string.festive_scope_opt_km_budget),
                                fontSize = 11.sp,
                                fontWeight = if (festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_IN_BUDGET) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("festive_banner_scope_km_budget")
                    )
                    FilterChip(
                        selected = festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED,
                        onClick = { onSelectScope(FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED) },
                        label = {
                            Text(
                                text = stringResource(R.string.festive_scope_opt_km_unlimited),
                                fontSize = 11.sp,
                                fontWeight = if (festiveScope == FestiveSearchScope.MAX_KM_PER_MONEY_UNLIMITED) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("festive_banner_scope_km_unlimited")
                    )
                }
            } else if (isolatedHint != null) {
                val suggested = isolatedHint.suggestedBridgeDates.firstOrNull()?.toString().orEmpty()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📅", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.festive_banner_isolated_title, countryLabel.ifBlank { "--" }),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(
                        R.string.festive_banner_isolated_body,
                        isolatedHint.name,
                        isolatedHint.date.toString(),
                        suggested
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (suggested.isNotBlank()) {
                    FilledTonalButton(
                        onClick = { onAddSuggestedPersonalDay(suggested) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("festive_banner_add_suggested_day"),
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
    }
}
