package com.poe2themis.presentation.analytics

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
import com.poe2themis.presentation.analytics.components.*
import com.poe2themis.presentation.components.*
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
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
internal fun AnalyticsScreen(
    viewModel: AnalyticsViewModel,
    topBanner: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val preferRussian = state.preferRussian
    val strings = LocalThemisStrings.current
    var showSpreads by remember { mutableStateOf(true) }

    @Composable
    fun TabsAndThreshold() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = showSpreads,
                    onClick = { showSpreads = true },
                    label = { Text(strings.wideSpreadTab(state.spreadOpportunities.size)) },
                )
                FilterChip(
                    selected = !showSpreads,
                    onClick = { showSpreads = false },
                    label = { Text(strings.anomaliesTab(state.priceAnomalies.size)) },
                )
            }

            // Порог активного раздела: пост-фильтр поверх кэша, пересчёт графа не нужен.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (showSpreads) strings.analyticsMinSpread else strings.analyticsMinAnomaly,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextSecondary,
                )
                if (showSpreads) {
                    PercentThresholdSlider(
                        value = state.settings.minSpreadPercent,
                        testTag = "analytics_spread_slider",
                        onCommit = { newValue ->
                            if (newValue != state.settings.minSpreadPercent) {
                                viewModel.setEvent(
                                    AnalyticsContract.Event.ChangeSettings(
                                        state.settings.copy(minSpreadPercent = newValue),
                                    ),
                                )
                            }
                        },
                    )
                } else {
                    PercentThresholdSlider(
                        value = state.settings.minAnomalyDeviationPercent,
                        testTag = "analytics_anomaly_slider",
                        onCommit = { newValue ->
                            if (newValue != state.settings.minAnomalyDeviationPercent) {
                                viewModel.setEvent(
                                    AnalyticsContract.Event.ChangeSettings(
                                        state.settings.copy(minAnomalyDeviationPercent = newValue),
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (topBanner != null) {
        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "top_banner") { topBanner() }
            item(key = "analytics_controls") { TabsAndThreshold() }
            if (showSpreads) {
                if (state.spreadOpportunities.isEmpty()) {
                    item(key = "empty_spreads") {
                        EmptyStateCard(
                            title = strings.noSpreadsTitle,
                            body = strings.noSpreadsBody(Formatters.formatPercent(state.settings.minSpreadPercent)),
                        )
                    }
                } else {
                    items(state.spreadOpportunities, key = { it.entry.marketId }) { item ->
                        SpreadRowCard(item, state.itemMatcher, state.catalog, preferRussian)
                    }
                }
            } else {
                if (state.priceAnomalies.isEmpty()) {
                    item(key = "empty_anomalies") {
                        EmptyStateCard(
                            title = strings.noAnomaliesTitle,
                            body = strings.noAnomaliesBody(Formatters.formatPercent(state.settings.minAnomalyDeviationPercent)),
                        )
                    }
                } else {
                    items(state.priceAnomalies, key = { it.entry.marketId }) { item ->
                        AnomalyRowCard(item, state.itemMatcher, state.catalog, preferRussian)
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            TabsAndThreshold()
            Spacer(Modifier.height(12.dp))

            if (showSpreads) {
                if (state.spreadOpportunities.isEmpty()) {
                    EmptyStateCard(
                        title = strings.noSpreadsTitle,
                        body = strings.noSpreadsBody(Formatters.formatPercent(state.settings.minSpreadPercent)),
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.spreadOpportunities, key = { it.entry.marketId }) { item ->
                            SpreadRowCard(item, state.itemMatcher, state.catalog, preferRussian)
                        }
                    }
                }
            } else {
                if (state.priceAnomalies.isEmpty()) {
                    EmptyStateCard(
                        title = strings.noAnomaliesTitle,
                        body = strings.noAnomaliesBody(Formatters.formatPercent(state.settings.minAnomalyDeviationPercent)),
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.priceAnomalies, key = { it.entry.marketId }) { item ->
                            AnomalyRowCard(item, state.itemMatcher, state.catalog, preferRussian)
                        }
                    }
                }
            }
        }
    }
}
