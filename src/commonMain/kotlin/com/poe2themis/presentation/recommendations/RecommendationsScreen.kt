package com.poe2themis.presentation.recommendations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.recommendations.components.*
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecommendationsScreen(
    viewModel: RecommendationsViewModel,
    topBanner: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val preferRussian = state.preferRussian
    val strings = LocalThemisStrings.current
    var viewMode by remember { mutableStateOf(MarketViewMode.CYCLES) }
    var selectedStepCount by remember { mutableStateOf<Int?>(null) }
    var selectedCategory by remember { mutableStateOf(MarketCategory.ALL) }
    var quoteCurrencyFilter by remember { mutableStateOf(QuoteCurrencyFilter.ALL) }
    var quoteSortMode by remember { mutableStateOf(QuoteSortMode.BY_PROFIT) }
    var showExcludeDialog by remember { mutableStateOf(false) }
    var inspectedStep by remember { mutableStateOf<ArbitrageEdge?>(null) }

    val goldFilteredCycles = remember(state.recommendations, state.settings.maxGoldFee, quoteCurrencyFilter, state.itemMatcher) {
        val maxGold = state.settings.maxGoldFee
        state.recommendations.filter { cycle ->
            val goldOk = if (maxGold <= 0L) {
                true
            } else {
                val fees = cycle.steps.map { resolveItemGoldFee(it.from, state.itemMatcher) }
                val known = fees.filter { it > 0 }
                if (known.size != cycle.steps.size || known.isEmpty()) true else known.sum().toLong() <= maxGold
            }
            goldOk && cycleMatchesCurrencyFilter(cycle, quoteCurrencyFilter)
        }
    }
    val goldFilteredQuotes = remember(state.pairQuotes, state.settings.maxGoldFee, quoteCurrencyFilter, state.itemMatcher) {
        val maxGold = state.settings.maxGoldFee
        state.pairQuotes.filter { quote ->
            val goldOk = if (maxGold <= 0L) {
                true
            } else {
                val itemFee = resolveItemGoldFee(quote.itemCurrency, state.itemMatcher)
                if (itemFee <= 0) true else itemFee.toLong() <= maxGold
            }
            goldOk && quoteMatchesCurrencyFilter(quote, quoteCurrencyFilter)
        }
    }

    val cyclesByCategory = remember(goldFilteredCycles, selectedCategory, state.itemMatcher, state.catalog) {
        if (selectedCategory == MarketCategory.ALL) {
            goldFilteredCycles
        } else {
            goldFilteredCycles.filter { cycleMatchesCategory(it, selectedCategory, state.itemMatcher, state.catalog) }
        }
    }
    val quotesByCategory = remember(goldFilteredQuotes, selectedCategory, state.itemMatcher, state.catalog) {
        if (selectedCategory == MarketCategory.ALL) {
            goldFilteredQuotes
        } else {
            goldFilteredQuotes.filter { pairQuoteMatchesCategory(it, selectedCategory, state.itemMatcher, state.catalog) }
        }
    }
    val visibleQuotes = remember(quotesByCategory, quoteSortMode) {
        when (quoteSortMode) {
            QuoteSortMode.BY_PROFIT -> quotesByCategory.sortedWith(
                compareByDescending<PairQuote> { it.profitPercent }
                    .thenByDescending { minOf(it.itemVolume, it.quoteVolume) },
            )
            QuoteSortMode.BY_VOLUME -> quotesByCategory.sortedWith(
                compareByDescending<PairQuote> { minOf(it.itemVolume, it.quoteVolume) }
                    .thenByDescending { it.profitPercent },
            )
        }
    }
    val categoryCounts = remember(viewMode, goldFilteredCycles, goldFilteredQuotes, state.itemMatcher, state.catalog) {
        MarketCategory.entries.associateWith { cat ->
            when (viewMode) {
                MarketViewMode.CYCLES -> if (cat == MarketCategory.ALL) {
                    goldFilteredCycles.size
                } else {
                    goldFilteredCycles.count { cycleMatchesCategory(it, cat, state.itemMatcher, state.catalog) }
                }
                MarketViewMode.BUY_SELL -> if (cat == MarketCategory.ALL) {
                    goldFilteredQuotes.size
                } else {
                    goldFilteredQuotes.count { pairQuoteMatchesCategory(it, cat, state.itemMatcher, state.catalog) }
                }
            }
        }
    }
    val countBySteps = remember(cyclesByCategory) {
        cyclesByCategory.groupingBy { it.steps.size }.eachCount()
    }
    val availableLengths = remember(state.settings.maxCycleLength, countBySteps) {
        (2..maxOf(3, state.settings.maxCycleLength)).filter { it <= state.settings.maxCycleLength || (countBySteps[it] ?: 0) > 0 }
    }
    val visibleCycles = remember(cyclesByCategory, selectedStepCount) {
        if (selectedStepCount == null) {
            cyclesByCategory
        } else {
            cyclesByCategory.filter { it.steps.size == selectedStepCount }
        }
    }
    val volumePresets = listOf(
        0L to strings.filterAny,
        50L to "≥ 50",
        100L to "≥ 100",
        500L to "≥ 500",
        1000L to "≥ 1 000",
        5000L to "≥ 5 000",
    )
    val goldFeePresets = listOf(
        0L to strings.filterAnyFee,
        500L to "≤ 500",
        1000L to "≤ 1 000",
        2500L to "≤ 2 500",
        5000L to "≤ 5 000",
    )

    val activeModeHint = strings.rateModeHint(state.settings.rateMode)
    val excludedSet = remember(state.settings.excludedCurrenciesRaw) {
        state.settings.excludedCurrencies
    }
    val excludedList = remember(excludedSet) {
        excludedSet.toList().sorted()
    }
    val availableCurrencies = remember(state.allLeagueMarkets, state.itemMatcher, state.catalog, preferRussian) {
        state.allLeagueMarkets
            .flatMap { listOf(it.currencyA, it.currencyB) }
            .distinct()
            .sortedBy { resolveItemName(it, state.itemMatcher, state.catalog, preferRussian).lowercase() }
    }
    var displayedCount by remember(
        selectedCategory,
        selectedStepCount,
        state.settings.minPairVolume,
        state.settings.maxGoldFee,
        state.settings.rateMode,
        state.settings.timeWindow,
        state.settings.minProfitPercent,
        state.settings.maxCycleLength,
        state.settings.league,
    ) { mutableStateOf(100) }
    val pagedCycles = remember(visibleCycles, displayedCount) {
        if (visibleCycles.size <= displayedCount) visibleCycles else visibleCycles.take(displayedCount)
    }
    val remaining = visibleCycles.size - pagedCycles.size

    @Composable
    fun CategoryChipsRow() {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MarketCategory.entries.forEach { category ->
                val count = categoryCounts[category] ?: 0
                val isSelected = selectedCategory == category
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) ThemisColors.Gold.copy(alpha = 0.18f) else ThemisColors.SurfaceVariant)
                        .border(1.dp, if (isSelected) ThemisColors.GoldMuted else ThemisColors.Border, RoundedCornerShape(6.dp))
                        .testTag("market_category_${category.name.lowercase()}")
                        .clickable { selectedCategory = category }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CategoryBadgeIcon(category = category, sizeDp = 16)
                        Text(
                            text = strings.categoryLabel(category),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) ThemisColors.Gold else ThemisColors.TextPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = count.toString(),
                            fontSize = 11.sp,
                            fontFamily = ThemisMonospaceFont,
                            color = ThemisColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun MarketHeaderSection() {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.marketTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ThemisColors.TextPrimary,
                )
                if (viewMode == MarketViewMode.CYCLES) {
                    Text(
                        text = activeModeHint,
                        fontSize = 11.sp,
                        color = ThemisColors.GoldMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                        textAlign = TextAlign.End,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactPillToggle(
                    text = "${strings.viewModeCycles} (${cyclesByCategory.size})",
                    selected = viewMode == MarketViewMode.CYCLES,
                    onClick = { viewMode = MarketViewMode.CYCLES },
                )
                CompactPillToggle(
                    text = "${strings.viewModeBuySell} (${quotesByCategory.size})",
                    selected = viewMode == MarketViewMode.BUY_SELL,
                    onClick = { viewMode = MarketViewMode.BUY_SELL },
                )
            }
            val windowSubtitle = when (state.settings.timeWindow) {
                TimeWindow.HOUR_1 -> strings.windowSubtitle1h
                TimeWindow.HOURS_24 -> strings.windowSubtitle24h(state.loadedHoursInWindow)
            }
            Text(
                text = windowSubtitle,
                fontSize = 11.sp,
                color = ThemisColors.TextSecondary,
            )
        }
    }

    @Composable
    fun ExcludeCurrenciesButton() {
        val hasExcluded = excludedList.isNotEmpty()
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (hasExcluded) ThemisColors.Gold.copy(alpha = 0.14f) else ThemisColors.SurfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (hasExcluded) ThemisColors.GoldMuted else ThemisColors.Border,
                    shape = RoundedCornerShape(6.dp),
                )
                .clickable { showExcludeDialog = true }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (hasExcluded) strings.excludedCount(excludedList.size) else strings.excludeCurrencies,
                fontSize = 12.sp,
                fontWeight = if (hasExcluded) FontWeight.SemiBold else FontWeight.Normal,
                color = if (hasExcluded) ThemisColors.Gold else ThemisColors.TextPrimary,
            )
            Text(
                text = "▾",
                fontSize = 11.sp,
                color = if (hasExcluded) ThemisColors.Gold else ThemisColors.TextSecondary,
            )
        }
    }

    @Composable
    fun UnifiedFilterBar(compact: Boolean) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompactFilterGroup(label = strings.filterPeriod) {
                    TimeWindow.entries.forEach { window ->
                        CompactPillToggle(
                            text = strings.timeWindowLabel(window),
                            selected = state.settings.timeWindow == window,
                            onClick = {
                                if (state.settings.timeWindow != window) {
                                    viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(timeWindow = window)))
                                }
                            },
                        )
                    }
                }

                CompactFilterGroup(label = strings.filterCurrency) {
                    QuoteCurrencyFilter.entries.forEach { filter ->
                        val label = if (filter == QuoteCurrencyFilter.ALL) strings.filterCurrencyAll else filter.label
                        CompactPillToggle(
                            text = label,
                            selected = quoteCurrencyFilter == filter,
                            onClick = { quoteCurrencyFilter = filter },
                            leadingContent = filter.iconRawId?.let { iconRawId ->
                                {
                                    CoilItemIcon(
                                        rawId = iconRawId,
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                        sizeDp = 16,
                                    )
                                }
                            },
                        )
                    }
                }

                if (viewMode == MarketViewMode.CYCLES) {
                    CompactFilterGroup(label = strings.filterChain) {
                        CompactPillToggle(
                            text = "${strings.filterAll} (${cyclesByCategory.size})",
                            selected = selectedStepCount == null,
                            onClick = { selectedStepCount = null },
                        )
                        availableLengths.forEach { length ->
                            val count = countBySteps[length] ?: 0
                            CompactPillToggle(
                                text = strings.stepCountLabel(length, count),
                                selected = selectedStepCount == length,
                                onClick = { selectedStepCount = length },
                            )
                        }
                    }

                    CompactFilterGroup(label = strings.filterRating) {
                        RateMode.entries.forEach { mode ->
                            val modeCount = state.modeCycleCounts[mode]
                                ?: if (state.settings.rateMode == mode) state.recommendations.size else 0
                            CompactPillToggle(
                                text = "${strings.rateModeShort(mode)} ($modeCount)",
                                selected = state.settings.rateMode == mode,
                                onClick = {
                                    if (state.settings.rateMode != mode) {
                                        viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(rateMode = mode)))
                                    }
                                },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = strings.filterProfit,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ThemisColors.TextSecondary,
                        )
                        PercentThresholdSlider(
                            value = state.settings.minProfitPercent,
                            testTag = "market_profit_slider",
                            onCommit = { newValue ->
                                if (newValue != state.settings.minProfitPercent) {
                                    viewModel.setEvent(
                                        RecommendationsContract.Event.ChangeSettings(
                                            state.settings.copy(minProfitPercent = newValue),
                                        ),
                                    )
                                }
                            },
                        )
                    }
                } else {
                    CompactFilterGroup(label = strings.filterSort) {
                        QuoteSortMode.entries.forEach { sortMode ->
                            val label = when (sortMode) {
                                QuoteSortMode.BY_PROFIT -> strings.sortBySpreadPct
                                QuoteSortMode.BY_VOLUME -> strings.sortByVolume
                            }
                            CompactPillToggle(
                                text = label,
                                selected = quoteSortMode == sortMode,
                                onClick = { quoteSortMode = sortMode },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ThemisColors.Border.copy(alpha = 0.6f))

            if (compact) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactFilterGroup(label = strings.filterMinVolume) {
                        volumePresets.forEach { (presetValue, label) ->
                            CompactPillToggle(
                                text = label,
                                selected = state.settings.minPairVolume == presetValue,
                                modifier = Modifier.testTag("market_volume_$presetValue"),
                                onClick = {
                                    if (state.settings.minPairVolume != presetValue) {
                                        viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(minPairVolume = presetValue)))
                                    }
                                },
                            )
                        }
                        if (volumePresets.none { it.first == state.settings.minPairVolume }) {
                            CompactPillToggle(
                                text = "≥ ${Formatters.formatVolume(state.settings.minPairVolume)}",
                                selected = true,
                                modifier = Modifier.testTag("market_volume_custom"),
                                onClick = {},
                            )
                        }
                    }

                    CompactFilterGroup(label = strings.filterMaxGold) {
                        goldFeePresets.forEach { (presetValue, label) ->
                            CompactPillToggle(
                                text = label,
                                selected = state.settings.maxGoldFee == presetValue,
                                modifier = Modifier.testTag("market_gold_$presetValue"),
                                onClick = {
                                    if (state.settings.maxGoldFee != presetValue) {
                                        viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(maxGoldFee = presetValue)))
                                    }
                                },
                            )
                        }
                        if (goldFeePresets.none { it.first == state.settings.maxGoldFee }) {
                            CompactPillToggle(
                                text = "≤ ${Formatters.formatVolume(state.settings.maxGoldFee)}",
                                selected = true,
                                modifier = Modifier.testTag("market_gold_custom"),
                                onClick = {},
                            )
                        }
                    }

                    ExcludeCurrenciesButton()
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        CompactFilterGroup(label = strings.filterMinVolume) {
                            volumePresets.forEach { (presetValue, label) ->
                                CompactPillToggle(
                                    text = label,
                                    selected = state.settings.minPairVolume == presetValue,
                                    modifier = Modifier.testTag("market_volume_$presetValue"),
                                    onClick = {
                                        if (state.settings.minPairVolume != presetValue) {
                                            viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(minPairVolume = presetValue)))
                                        }
                                    },
                                )
                            }
                            if (volumePresets.none { it.first == state.settings.minPairVolume }) {
                                CompactPillToggle(
                                    text = "≥ ${Formatters.formatVolume(state.settings.minPairVolume)}",
                                    selected = true,
                                    modifier = Modifier.testTag("market_volume_custom"),
                                    onClick = {},
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(ThemisColors.Border),
                        )

                        CompactFilterGroup(label = strings.filterMaxGold) {
                            goldFeePresets.forEach { (presetValue, label) ->
                                CompactPillToggle(
                                    text = label,
                                    selected = state.settings.maxGoldFee == presetValue,
                                    modifier = Modifier.testTag("market_gold_$presetValue"),
                                    onClick = {
                                        if (state.settings.maxGoldFee != presetValue) {
                                            viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(maxGoldFee = presetValue)))
                                        }
                                    },
                                )
                            }
                            if (goldFeePresets.none { it.first == state.settings.maxGoldFee }) {
                                CompactPillToggle(
                                    text = "≤ ${Formatters.formatVolume(state.settings.maxGoldFee)}",
                                    selected = true,
                                    modifier = Modifier.testTag("market_gold_custom"),
                                    onClick = {},
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExcludeCurrenciesButton()
                    }
                }
            }

            if (excludedList.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    excludedList.forEach { rawId ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ThemisColors.SurfaceVariant)
                                .border(1.dp, ThemisColors.Border, RoundedCornerShape(6.dp))
                                .clickable {
                                    val next = excludedList.filterNot { it.equals(rawId, ignoreCase = true) }
                                    viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(excludedCurrenciesRaw = next.joinToString(", "))))
                                }
                                .padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CoilItemIcon(
                                rawId = rawId,
                                matcher = state.itemMatcher,
                                catalog = state.catalog,
                                preferRussian = preferRussian,
                                sizeDp = 15,
                            )
                            Text(
                                text = resolveItemName(rawId, state.itemMatcher, state.catalog, preferRussian),
                                fontSize = 11.sp,
                                color = ThemisColors.TextPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = "×",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ThemisColors.TextSecondary,
                            )
                        }
                    }
                    Text(
                        text = strings.clearAll,
                        fontSize = 11.sp,
                        color = ThemisColors.Gold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(excludedCurrenciesRaw = "")))
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactCategories = maxWidth < ThemisBreakpoints.CompactCategories
        val wideSidebar = maxWidth >= ThemisBreakpoints.Wide
        if (compactCategories) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (topBanner != null) {
                    item(key = "top_banner") {
                        topBanner()
                    }
                }
                item(key = "category_chips") {
                    CategoryChipsRow()
                }
                item(key = "market_header") {
                    MarketHeaderSection()
                }
                item(key = "filter_bar") {
                    UnifiedFilterBar(compact = true)
                }
                if (viewMode == MarketViewMode.CYCLES) {
                    if (visibleCycles.isEmpty()) {
                        item(key = "empty_cycles") {
                            EmptyStateCard(
                                title = strings.noCyclesTitle,
                                body = if (selectedStepCount != null || selectedCategory != MarketCategory.ALL) {
                                    strings.noCyclesFilteredBody
                                } else {
                                    strings.noCyclesGeneralBody(
                                        minProfit = Formatters.formatPercent(state.settings.minProfitPercent),
                                        minVolume = Formatters.formatVolume(state.settings.minPairVolume),
                                    )
                                },
                                actionLabel = if (quotesByCategory.isNotEmpty()) {
                                    strings.showBuySellAction(quotesByCategory.size)
                                } else {
                                    null
                                },
                                onAction = if (quotesByCategory.isNotEmpty()) {
                                    { viewMode = MarketViewMode.BUY_SELL }
                                } else {
                                    null
                                },
                            )
                        }
                    } else {
                        items(pagedCycles, key = { it.signature }) { cycle ->
                            CycleCard(
                                cycle = cycle,
                                matcher = state.itemMatcher,
                                catalog = state.catalog,
                                preferRussian = preferRussian,
                                onStepClick = { step ->
                                    inspectedStep = step
                                    viewModel.setEvent(RecommendationsContract.Event.InspectStep(step.marketId))
                                },
                            )
                        }
                        if (remaining > 0) {
                            item(key = "load_more_cycles") {
                                OutlinedButton(
                                    onClick = { displayedCount += 100 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("market_cycles_load_more"),
                                ) {
                                    Text(strings.showMoreCycles(minOf(100, remaining), remaining))
                                }
                            }
                        }
                    }
                } else {
                    if (visibleQuotes.isEmpty()) {
                        item(key = "empty_quotes") {
                            EmptyStateCard(
                                title = strings.noBuySellTitle,
                                body = strings.noBuySellBody,
                            )
                        }
                    } else {
                        items(visibleQuotes, key = { "${it.entry.marketId}:${it.itemCurrency}:${it.quoteCurrency}" }) { quote ->
                            PairBuySellCard(
                                quote = quote,
                                timeWindow = state.settings.timeWindow,
                                matcher = state.itemMatcher,
                                catalog = state.catalog,
                                preferRussian = preferRussian,
                            )
                        }
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Left category sidebar inspired by PoE 2 Currency Exchange
                Column(
                    modifier = Modifier
                        .width(if (wideSidebar) 232.dp else 196.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ThemisColors.Surface)
                        .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = strings.categoriesHeader,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemisColors.Gold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    MarketCategory.entries.forEach { category ->
                        val count = categoryCounts[category] ?: 0
                        val isSelected = selectedCategory == category
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) ThemisColors.SurfaceVariant else Color.Transparent)
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) ThemisColors.GoldMuted else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .testTag("market_category_${category.name.lowercase()}")
                                .clickable { selectedCategory = category }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                CategoryBadgeIcon(category = category, sizeDp = 18)
                                Text(
                                    text = strings.categoryLabel(category),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> ThemisColors.Gold
                                        count > 0 -> ThemisColors.TextPrimary
                                        else -> ThemisColors.TextSecondary.copy(alpha = 0.6f)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = count.toString(),
                                fontSize = 11.sp,
                                fontFamily = ThemisMonospaceFont,
                                color = if (count > 0) ThemisColors.TextSecondary else ThemisColors.TextSecondary.copy(alpha = 0.4f),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (topBanner != null) {
                        topBanner()
                        Spacer(Modifier.height(10.dp))
                    }
                    MarketHeaderSection()
                    Spacer(Modifier.height(10.dp))
                    UnifiedFilterBar(compact = false)
                    Spacer(Modifier.height(10.dp))

                    if (viewMode == MarketViewMode.CYCLES) {
                        if (visibleCycles.isEmpty()) {
                            EmptyStateCard(
                                title = strings.noCyclesTitle,
                                body = if (selectedStepCount != null || selectedCategory != MarketCategory.ALL) {
                                    strings.noCyclesFilteredBody
                                } else {
                                    strings.noCyclesGeneralBody(
                                        minProfit = Formatters.formatPercent(state.settings.minProfitPercent),
                                        minVolume = Formatters.formatVolume(state.settings.minPairVolume),
                                    )
                                },
                                actionLabel = if (quotesByCategory.isNotEmpty()) {
                                    strings.showBuySellAction(quotesByCategory.size)
                                } else {
                                    null
                                },
                                onAction = if (quotesByCategory.isNotEmpty()) {
                                    { viewMode = MarketViewMode.BUY_SELL }
                                } else {
                                    null
                                },
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                items(pagedCycles, key = { it.signature }) { cycle ->
                                    CycleCard(
                                        cycle = cycle,
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                        onStepClick = { step ->
                                            inspectedStep = step
                                            viewModel.setEvent(RecommendationsContract.Event.InspectStep(step.marketId))
                                        },
                                    )
                                }
                                if (remaining > 0) {
                                    item(key = "load_more_cycles") {
                                        OutlinedButton(
                                            onClick = { displayedCount += 100 },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("market_cycles_load_more"),
                                        ) {
                                            Text(strings.showMoreCycles(minOf(100, remaining), remaining))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (visibleQuotes.isEmpty()) {
                            EmptyStateCard(
                                title = strings.noBuySellTitle,
                                body = strings.noBuySellBody,
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                items(visibleQuotes, key = { "${it.entry.marketId}:${it.itemCurrency}:${it.quoteCurrency}" }) { quote ->
                                    PairBuySellCard(
                                        quote = quote,
                                        timeWindow = state.settings.timeWindow,
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExcludeDialog) {
        ExcludedCurrenciesDialog(
            availableCurrencies = availableCurrencies,
            excludedCurrencies = excludedSet,
            matcher = state.itemMatcher,
            catalog = state.catalog,
            preferRussian = preferRussian,
            onToggle = { rawId ->
                val next = excludedSet.toMutableSet()
                val existing = next.firstOrNull { it.equals(rawId, ignoreCase = true) }
                if (existing != null) next.remove(existing) else next.add(rawId)
                viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(excludedCurrenciesRaw = next.sorted().joinToString(", "))))
            },
            onClearAll = {
                viewModel.setEvent(RecommendationsContract.Event.ChangeSettings(state.settings.copy(excludedCurrenciesRaw = "")))
            },
            onDismiss = { showExcludeDialog = false },
        )
    }

    inspectedStep?.let { step ->
        StepOrderBookDialog(
            step = step,
            timeWindow = state.settings.timeWindow,
            history = if (state.inspectedStepMarketId == step.marketId) state.inspectedStepHistory else emptyList(),
            matcher = state.itemMatcher,
            catalog = state.catalog,
            preferRussian = preferRussian,
            onDismiss = {
                inspectedStep = null
                viewModel.setEvent(RecommendationsContract.Event.DismissStep)
            },
        )
    }
}
