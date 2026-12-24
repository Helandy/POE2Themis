package com.poe2themis.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.ArbitrageEdge
import com.poe2themis.domain.model.CurrencyCategories
import com.poe2themis.domain.model.CurrencyNames
import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuote
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.SpreadOpportunity
import com.poe2themis.domain.model.SyncStatus
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.platform.copyTextToClipboard
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.presentation.analytics.AnalyticsScreen
import com.poe2themis.presentation.analytics.AnalyticsViewModel
import com.poe2themis.presentation.components.*
import com.poe2themis.presentation.history.HistoryScreen
import com.poe2themis.presentation.history.HistoryViewModel
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.leagueMechanics.LeagueMechanicsScreen
import com.poe2themis.presentation.leagueMechanics.LeagueMechanicsViewModel
import com.poe2themis.presentation.recommendations.RecommendationsScreen
import com.poe2themis.presentation.recommendations.RecommendationsViewModel
import com.poe2themis.presentation.settings.SettingsScreen
import com.poe2themis.presentation.settings.SettingsViewModel
import com.poe2themis.presentation.theme.ThemisBreakpoints
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont
import com.poe2themis.presentation.theme.ThemisTheme
import com.poe2themis.presentation.util.Formatters
import com.poe2themis.presentation.utils.*
import com.poe2themis.presentation.viewmodel.ThemisScreen
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import com.poe2themis.scheduler.DashboardState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun TopSummaryBanner(
    state: DashboardState,
    nowEpochSecondsFlow: StateFlow<Long>,
    preferRussian: Boolean,
    onToggleLanguage: () -> Unit,
    onOpenRecommendations: () -> Unit,
) {
    val strings = LocalThemisStrings.current
    val bestCycle = state.recommendations.firstOrNull()
    val isSyncing = state.status is SyncStatus.Syncing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = strings.summaryTitle(state.settings.league),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ThemisColors.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "·",
                    fontSize = 12.sp,
                    color = ThemisColors.TextSecondary.copy(alpha = 0.6f),
                )
                val statusText = when (val s = state.status) {
                    SyncStatus.Idle -> strings.statusIdle
                    is SyncStatus.Syncing -> s.message
                    is SyncStatus.Success ->
                        strings.statusSuccess(
                            utcHour = Formatters.formatUtcHour(s.timestamp),
                            filtered = s.filteredMarkets,
                            total = s.totalMarkets,
                            modeLabel = strings.rateModeLabel(state.settings.rateMode),
                        )
                    is SyncStatus.Error -> strings.statusError(s.message)
                }
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.width(10.dp).height(10.dp),
                        strokeWidth = 1.6.dp,
                        color = ThemisColors.Gold,
                    )
                }
                Text(
                    text = statusText,
                    fontSize = 11.sp,
                    color = if (state.status is SyncStatus.Error) ThemisColors.Danger else ThemisColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompactPillToggle(
                        text = "RU",
                        selected = preferRussian,
                        onClick = { if (!preferRussian) onToggleLanguage() },
                    )
                    CompactPillToggle(
                        text = "EN",
                        selected = !preferRussian,
                        onClick = { if (preferRussian) onToggleLanguage() },
                    )
                }
                state.nextPollEpochSeconds?.let { nextPoll ->
                    CountdownText(
                        nextPollEpochSeconds = nextPoll,
                        nowEpochSecondsFlow = nowEpochSecondsFlow,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < ThemisBreakpoints.CompactBanner) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryMetricCard(
                title = strings.summaryBest,
                value = bestCycle?.let { Formatters.formatPercent(it.profitPercent, withSign = true) } ?: "—",
                subtitle = bestCycle?.let { formatCycleChain(it, state.itemMatcher, state.catalog, preferRussian) } ?: strings.summaryNoCycles,
                accent = if (bestCycle != null) ThemisColors.Profit else ThemisColors.TextSecondary,
                modifier = Modifier
                    .clickable(enabled = bestCycle != null, onClick = onOpenRecommendations),
            )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryMetricCard(
                title = strings.summaryCycles,
                value = state.recommendations.size.toString(),
                accent = if (state.recommendations.isNotEmpty()) ThemisColors.Profit else ThemisColors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
                        SummaryMetricCard(
                title = strings.summarySpread,
                value = state.spreadOpportunities.size.toString(),
                subtitle = "≥ ${Formatters.formatPercent(state.settings.minSpreadPercent)}",
                accent = ThemisColors.Warning,
                modifier = Modifier.weight(1f),
            )
                        SummaryMetricCard(
                title = strings.summaryAnomalies,
                value = state.priceAnomalies.size.toString(),
                subtitle = "≥ ${Formatters.formatPercent(state.settings.minAnomalyDeviationPercent)}",
                accent = ThemisColors.Gold,
                modifier = Modifier.weight(1f),
            )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SummaryMetricCard(
                title = strings.summaryCycles,
                value = state.recommendations.size.toString(),
                accent = if (state.recommendations.isNotEmpty()) ThemisColors.Profit else ThemisColors.TextSecondary,
                modifier = Modifier.weight(0.75f),
            )
                    SummaryMetricCard(
                title = strings.summaryBest,
                value = bestCycle?.let { Formatters.formatPercent(it.profitPercent, withSign = true) } ?: "—",
                subtitle = bestCycle?.let { formatCycleChain(it, state.itemMatcher, state.catalog, preferRussian) } ?: strings.summaryNoCycles,
                accent = if (bestCycle != null) ThemisColors.Profit else ThemisColors.TextSecondary,
                modifier = Modifier
                    .weight(2.35f)
                    .clickable(enabled = bestCycle != null, onClick = onOpenRecommendations),
            )
                    SummaryMetricCard(
                title = strings.summarySpread,
                value = state.spreadOpportunities.size.toString(),
                subtitle = "≥ ${Formatters.formatPercent(state.settings.minSpreadPercent)}",
                accent = ThemisColors.Warning,
                modifier = Modifier.weight(0.9f),
            )
                    SummaryMetricCard(
                title = strings.summaryAnomalies,
                value = state.priceAnomalies.size.toString(),
                subtitle = "≥ ${Formatters.formatPercent(state.settings.minAnomalyDeviationPercent)}",
                accent = ThemisColors.Gold,
                modifier = Modifier.weight(0.95f),
            )
                }
            }
        }
    }
}
