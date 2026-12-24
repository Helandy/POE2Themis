package com.poe2themis.presentation.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.domain.analytics.LeagueMechanicSummary
import com.poe2themis.domain.analytics.LeagueMechanicsAnalyzer
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.ArbitrageEdge
import com.poe2themis.domain.model.CurrencyCategories
import com.poe2themis.domain.model.CurrencyNames
import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuoteView
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.SpreadOpportunity
import com.poe2themis.domain.model.SyncStatus
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.platform.copyTextToClipboard
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.presentation.components.*
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont
import com.poe2themis.presentation.theme.ThemisTheme
import com.poe2themis.presentation.util.Formatters
import com.poe2themis.presentation.viewmodel.ThemisScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsState()
    val settings = state.settings
    val knownLeagues = state.knownLeagues
    val strings = LocalThemisStrings.current
    var league by remember(settings.league) { mutableStateOf(settings.league) }
    var minVolume by remember(settings.minPairVolume) { mutableStateOf(settings.minPairVolume.toString()) }
    var minProfit by remember(settings.minProfitPercent) { mutableStateOf(settings.minProfitPercent.toString()) }
    var maxCycleLen by remember(settings.maxCycleLength) { mutableStateOf(settings.maxCycleLength.toString()) }
    var minSpread by remember(settings.minSpreadPercent) { mutableStateOf(settings.minSpreadPercent.toString()) }
    var minAnomaly by remember(settings.minAnomalyDeviationPercent) { mutableStateOf(settings.minAnomalyDeviationPercent.toString()) }
    var pollInterval by remember(settings.pollIntervalMinutes) { mutableStateOf(settings.pollIntervalMinutes.toString()) }
    var autoRefresh by remember(settings.autoRefreshEnabled) { mutableStateOf(settings.autoRefreshEnabled) }
    var leagueMenuExpanded by remember { mutableStateOf(false) }
    var savedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SettingsContract.Effect.Saved -> savedNotice = true
            }
        }
    }

    val availableLeagues = remember(knownLeagues, league) {
        (knownLeagues + league).filter { it.isNotBlank() }.distinct()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(10.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ThemisColors.TextPrimary,
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(strings.settingsLeagueLabel, fontSize = 12.sp, color = ThemisColors.TextSecondary)
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(ThemisColors.SurfaceVariant)
                        .border(1.dp, ThemisColors.Border, RoundedCornerShape(6.dp))
                        .clickable(enabled = availableLeagues.isNotEmpty()) { leagueMenuExpanded = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = league.ifBlank { strings.settingsSelectLeague },
                        color = ThemisColors.TextPrimary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "▾",
                        color = ThemisColors.TextSecondary,
                        fontSize = 14.sp,
                    )
                }
                DropdownMenu(
                    expanded = leagueMenuExpanded,
                    onDismissRequest = { leagueMenuExpanded = false },
                ) {
                    availableLeagues.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                league = option
                                leagueMenuExpanded = false
                                savedNotice = false
                            },
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = minVolume,
                onValueChange = { minVolume = it; savedNotice = false },
                label = { Text(strings.settingsMinVolume) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = minProfit,
                onValueChange = { minProfit = it; savedNotice = false },
                label = { Text(strings.settingsMinProfit) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = maxCycleLen,
                onValueChange = { maxCycleLen = it; savedNotice = false },
                label = { Text(strings.settingsMaxCycleLength) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = minSpread,
                onValueChange = { minSpread = it; savedNotice = false },
                label = { Text(strings.settingsMinSpread) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = minAnomaly,
                onValueChange = { minAnomaly = it; savedNotice = false },
                label = { Text(strings.settingsMinAnomaly) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = pollInterval,
                onValueChange = { pollInterval = it; savedNotice = false },
                label = { Text(strings.settingsPollInterval) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(
                checked = autoRefresh,
                onCheckedChange = { autoRefresh = it; savedNotice = false },
            )
            Text(strings.settingsAutoRefresh(settings.pollIntervalMinutes), color = ThemisColors.TextPrimary)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    val updated = settings.copy(
                        league = league.trim().ifBlank { "Conquerors of Wraeclast" },
                        minPairVolume = minVolume.trim().toLongOrNull()?.coerceAtLeast(0L) ?: settings.minPairVolume,
                        minProfitPercent = minProfit.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: settings.minProfitPercent,
                        maxCycleLength = maxCycleLen.trim().toIntOrNull()?.coerceIn(2, 6) ?: settings.maxCycleLength,
                        minSpreadPercent = minSpread.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: settings.minSpreadPercent,
                        minAnomalyDeviationPercent = minAnomaly.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: settings.minAnomalyDeviationPercent,
                        pollIntervalMinutes = pollInterval.trim().toIntOrNull()?.coerceIn(1, 60) ?: settings.pollIntervalMinutes,
                        autoRefreshEnabled = autoRefresh,
                    )
                    viewModel.onEvent(SettingsContract.Event.Save(updated))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ThemisColors.Gold,
                    contentColor = Color(0xFF14110B),
                ),
            ) {
                Text(strings.settingsSaveButton)
            }
            if (savedNotice) {
                Text(strings.settingsSavedNotice, color = ThemisColors.Profit, fontSize = 13.sp)
            }
        }
    }
}
