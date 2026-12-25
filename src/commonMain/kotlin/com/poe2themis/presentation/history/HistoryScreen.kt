package com.poe2themis.presentation.history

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
import com.poe2themis.presentation.components.*
import com.poe2themis.presentation.history.components.*
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.theme.ThemisBreakpoints
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont
import com.poe2themis.presentation.theme.ThemisTheme
import com.poe2themis.presentation.util.Formatters
import com.poe2themis.presentation.utils.*
import com.poe2themis.presentation.viewmodel.ThemisScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun HistoryScreen(
    viewModel: HistoryViewModel,
    topBanner: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val preferRussian = state.preferRussian
    val strings = LocalThemisStrings.current
    var search by remember { mutableStateOf("") }
    val matchingMarkets = remember(state.allLeagueMarkets, search, state.itemMatcher, state.catalog, preferRussian) {
        val query = search.trim().lowercase()
        state.allLeagueMarkets
            .filter { entry ->
                query.isEmpty() ||
                    entry.marketId.lowercase().contains(query) ||
                    resolveItemName(entry.currencyA, state.itemMatcher, state.catalog, preferRussian).lowercase().contains(query) ||
                    resolveItemName(entry.currencyB, state.itemMatcher, state.catalog, preferRussian).lowercase().contains(query) ||
                    resolveItemName(entry.currencyA, state.itemMatcher, state.catalog, !preferRussian).lowercase().contains(query) ||
                    resolveItemName(entry.currencyB, state.itemMatcher, state.catalog, !preferRussian).lowercase().contains(query)
            }
            .sortedByDescending { it.minVolume }
            .take(100)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth < ThemisBreakpoints.CompactCategories) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (topBanner != null) {
                    topBanner()
                }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(strings.searchPairLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(matchingMarkets, key = { it.marketId }) { entry ->
                    val selected = entry.marketId == state.selectedHistoryMarketId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) ThemisColors.SurfaceVariant else Color.Transparent)
                            .clickable { viewModel.setEvent(HistoryContract.Event.SelectMarket(entry.marketId)) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${resolveItemName(entry.currencyA, state.itemMatcher, state.catalog, preferRussian)} / ${resolveItemName(entry.currencyB, state.itemMatcher, state.catalog, preferRussian)}",
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) ThemisColors.Gold else ThemisColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = strings.historyRowMeta(
                                mid = Formatters.formatRate(entry.midRateAtoB),
                                vol = Formatters.formatVolume(entry.minVolume),
                            ),
                            fontSize = 11.sp,
                            color = ThemisColors.TextSecondary,
                            fontFamily = ThemisMonospaceFont,
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                .padding(16.dp),
        ) {
            val entries = state.selectedHistoryEntries
            val latest = entries.lastOrNull()
            if (latest == null) {
                EmptyStateCard(
                    title = strings.historyEmptyTitle,
                    body = strings.historyEmptyBody,
                )
            } else {
                Text(
                    text = "${resolveItemName(latest.currencyA, state.itemMatcher, state.catalog, preferRussian)} → ${resolveItemName(latest.currencyB, state.itemMatcher, state.catalog, preferRussian)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ThemisColors.TextPrimary,
                )
                Text(
                    text = strings.historySummary(
                        points = entries.size,
                        mid = Formatters.formatRate(latest.midRateAtoB),
                        volA = Formatters.formatVolume(latest.volumeA),
                        volB = Formatters.formatVolume(latest.volumeB),
                    ),
                    fontSize = 12.sp,
                    color = ThemisColors.TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                RateLineChart(
                    entries = entries,
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = strings.recentHoursHeader,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    entries.asReversed().forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = Formatters.formatUtcHour(entry.timestamp),
                                fontSize = 12.sp,
                                color = ThemisColors.TextSecondary,
                                fontFamily = ThemisMonospaceFont,
                            )
                            Text(
                                text = strings.historyHourRow(
                                    mid = Formatters.formatRate(entry.midRateAtoB),
                                    low = Formatters.formatRate(entry.lowestRateAtoB),
                                    high = Formatters.formatRate(entry.highestRateAtoB),
                                    vol = Formatters.formatVolume(entry.minVolume),
                                ),
                                fontSize = 12.sp,
                                color = ThemisColors.TextPrimary,
                                fontFamily = ThemisMonospaceFont,
                            )
                        }
                    }
                }
            }
        }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(strings.searchPairLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(matchingMarkets, key = { it.marketId }) { entry ->
                    val selected = entry.marketId == state.selectedHistoryMarketId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) ThemisColors.SurfaceVariant else Color.Transparent)
                            .clickable { viewModel.setEvent(HistoryContract.Event.SelectMarket(entry.marketId)) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${resolveItemName(entry.currencyA, state.itemMatcher, state.catalog, preferRussian)} / ${resolveItemName(entry.currencyB, state.itemMatcher, state.catalog, preferRussian)}",
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) ThemisColors.Gold else ThemisColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = strings.historyRowMeta(
                                mid = Formatters.formatRate(entry.midRateAtoB),
                                vol = Formatters.formatVolume(entry.minVolume),
                            ),
                            fontSize = 11.sp,
                            color = ThemisColors.TextSecondary,
                            fontFamily = ThemisMonospaceFont,
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                .padding(16.dp),
        ) {
            val entries = state.selectedHistoryEntries
            val latest = entries.lastOrNull()
            if (latest == null) {
                EmptyStateCard(
                    title = strings.historyEmptyTitle,
                    body = strings.historyEmptyBody,
                )
            } else {
                Text(
                    text = "${resolveItemName(latest.currencyA, state.itemMatcher, state.catalog, preferRussian)} → ${resolveItemName(latest.currencyB, state.itemMatcher, state.catalog, preferRussian)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ThemisColors.TextPrimary,
                )
                Text(
                    text = strings.historySummary(
                        points = entries.size,
                        mid = Formatters.formatRate(latest.midRateAtoB),
                        volA = Formatters.formatVolume(latest.volumeA),
                        volB = Formatters.formatVolume(latest.volumeB),
                    ),
                    fontSize = 12.sp,
                    color = ThemisColors.TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                RateLineChart(
                    entries = entries,
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = strings.recentHoursHeader,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(entries.asReversed(), key = { it.timestamp }) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = Formatters.formatUtcHour(entry.timestamp),
                                fontSize = 12.sp,
                                color = ThemisColors.TextSecondary,
                                fontFamily = ThemisMonospaceFont,
                            )
                            Text(
                                text = strings.historyHourRow(
                                    mid = Formatters.formatRate(entry.midRateAtoB),
                                    low = Formatters.formatRate(entry.lowestRateAtoB),
                                    high = Formatters.formatRate(entry.highestRateAtoB),
                                    vol = Formatters.formatVolume(entry.minVolume),
                                ),
                                fontSize = 12.sp,
                                color = ThemisColors.TextPrimary,
                                fontFamily = ThemisMonospaceFont,
                            )
                        }
                    }
                }
            }
        }
            }
        }
    }
}
