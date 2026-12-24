package com.poe2themis.presentation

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.poe2themis.domain.analytics.LeagueMechanicsAnalyzer
import com.poe2themis.domain.analytics.LeagueMechanicSummary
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
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont
import com.poe2themis.presentation.theme.ThemisTheme
import com.poe2themis.presentation.util.Formatters
import com.poe2themis.presentation.viewmodel.ThemisScreen
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import com.poe2themis.scheduler.DashboardState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private class IconAccessor(
    val icons: StateFlow<Map<String, ImageBitmap>>,
    val request: (String) -> Unit,
)

private val LocalIconAccessor = staticCompositionLocalOf<IconAccessor?> { null }

@Composable
fun Poe2ThemisApp(viewModel: ThemisViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.dashboard
    val currentScreen = uiState.currentScreen
    val preferRussian = uiState.preferRussian
    val iconAccessor = remember(viewModel) {
        IconAccessor(
            icons = viewModel.icons,
            request = viewModel::requestIcon,
        )
    }

    val strings = if (preferRussian) RuStrings else EnStrings
    CompositionLocalProvider(
        LocalIconAccessor provides iconAccessor,
        LocalThemisStrings provides strings,
    ) {
    ThemisTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ThemisColors.Background,
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = ThemisColors.Surface,
                    modifier = Modifier.fillMaxHeight().width(104.dp),
                ) {
                    Spacer(Modifier.height(10.dp))
                    AppLogo(sizeDp = 56)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "THEMIS",
                        color = ThemisColors.Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.5.sp,
                    )
                    Text(
                        text = "PoE 2",
                        color = ThemisColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    ThemisScreen.entries.forEach { screen ->
                        NavigationRailItem(
                            selected = currentScreen == screen,
                            onClick = { viewModel.selectScreen(screen) },
                            modifier = Modifier.testTag("nav_${screen.name.lowercase()}"),
                            icon = {
                                Text(
                                    text = screen.badge,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            },
                            label = {
                                Text(
                                    text = strings.screenTitle(screen),
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                )
                            },
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    TopSummaryBanner(
                        state = state,
                        nowEpochSecondsFlow = viewModel.nowEpochSeconds,
                        preferRussian = preferRussian,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onOpenRecommendations = { viewModel.selectScreen(ThemisScreen.RECOMMENDATIONS) },
                    )
                    Spacer(Modifier.height(10.dp))

                    when (currentScreen) {
                        ThemisScreen.RECOMMENDATIONS -> RecommendationsScreen(
                            state = state,
                            preferRussian = preferRussian,
                            onChangeSettings = viewModel::updateSettings,
                            onInspectStep = viewModel::inspectStepMarket,
                            onDismissStep = viewModel::dismissInspectedStep,
                        )
                        ThemisScreen.LEAGUE_MECHANICS -> LeagueMechanicsScreen(
                            state = state,
                            preferRussian = preferRussian,
                        )
                        ThemisScreen.ANALYTICS -> AnalyticsScreen(state, preferRussian)
                        ThemisScreen.HISTORY -> HistoryScreen(
                            state = state,
                            preferRussian = preferRussian,
                            onSelectMarket = viewModel::selectHistoryMarket,
                        )
                        ThemisScreen.SETTINGS -> SettingsScreen(
                            settings = state.settings,
                            knownLeagues = state.knownLeagues,
                            onSave = viewModel::updateSettings,
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun AppLogo(sizeDp: Int = 56) {
    val accessor = LocalIconAccessor.current
    val logoPath = "logo.png"
    LaunchedEffect(accessor) {
        accessor?.request(logoPath)
    }
    val logoFlow = remember(accessor) {
        accessor?.icons?.map { it[logoPath] }?.distinctUntilChanged()
    }
    val bitmap by (logoFlow?.collectAsState(initial = accessor?.icons?.value?.get(logoPath))
        ?: remember { mutableStateOf<ImageBitmap?>(null) })

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = "POE2Themis",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(sizeDp.dp)
                .height(sizeDp.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
    } else {
        Spacer(Modifier.height(sizeDp.dp))
    }
}

@Composable
private fun CountdownText(
    nextPollEpochSeconds: Long,
    nowEpochSecondsFlow: StateFlow<Long>,
) {
    val strings = LocalThemisStrings.current
    val nowEpochSeconds by nowEpochSecondsFlow.collectAsState()
    Text(
        text = strings.countdown(Formatters.formatCountdown(nextPollEpochSeconds - nowEpochSeconds)),
        fontSize = 11.sp,
        color = ThemisColors.TextSecondary,
        fontFamily = ThemisMonospaceFont,
        maxLines = 1,
    )
}

@Composable
private fun TopSummaryBanner(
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

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ThemisColors.SurfaceVariant)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            color = ThemisColors.TextSecondary,
            maxLines = 1,
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            fontFamily = ThemisMonospaceFont,
            maxLines = 1,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = ThemisColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun resolveItemName(
    rawId: String,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
): String {
    matcher.match(rawId)?.let { matched ->
        return matched.displayName(preferRussian)
    }
    val ninjaName = catalog.find(rawId)?.name?.takeIf { it.isNotBlank() }
    val localName = CurrencyNames.displayName(rawId)
    return if (preferRussian && localName.any { it in 'а'..'я' || it in 'А'..'Я' }) {
        localName
    } else {
        ninjaName ?: localName
    }
}

private fun resolveItemGoldFee(
    rawId: String,
    matcher: ItemNameMatcher,
): Int = matcher.match(rawId)?.goldFee ?: 0

private fun formatCycleChain(
    cycle: ArbitrageCycle,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
): String = buildString {
    cycle.steps.forEach { step ->
        append(resolveItemName(step.from, matcher, catalog, preferRussian))
        append(" → ")
    }
    if (cycle.steps.isNotEmpty()) {
        append(resolveItemName(cycle.steps.first().from, matcher, catalog, preferRussian))
    }
}

private fun cycleMatchesCategory(
    cycle: ArbitrageCycle,
    category: MarketCategory,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
): Boolean {
    if (category == MarketCategory.ALL) return true
    return cycle.steps.any { step ->
        matcher.match(step.from)?.marketCategory == category ||
            matcher.match(step.to)?.marketCategory == category ||
            catalog.find(step.from)?.marketCategory == category ||
            catalog.find(step.to)?.marketCategory == category ||
            category in CurrencyCategories.categoriesOf(step.from) ||
            category in CurrencyCategories.categoriesOf(step.to)
    }
}

private enum class MarketViewMode(val label: String) {
    CYCLES("Цепочки"),
    BUY_SELL("Покупка / продажа"),
}

private enum class QuoteSortMode(val label: String) {
    BY_PROFIT("По развилке %"),
    BY_VOLUME("По объёму"),
}

private enum class QuoteCurrencyFilter(val label: String) {
    ALL("Все"),
    DIVINE("Divine"),
    CHAOS("Chaos"),
    EXALTED("Exalted"),
}

private fun rawIdMatchesCurrencyFilter(rawId: String, filter: QuoteCurrencyFilter): Boolean {
    if (filter == QuoteCurrencyFilter.ALL) return true
    val seg = rawId.trim().substringAfterLast('/').lowercase()
    return when (filter) {
        QuoteCurrencyFilter.ALL -> true
        QuoteCurrencyFilter.DIVINE -> seg == "divine" || seg == "currencymodvalues"
        QuoteCurrencyFilter.CHAOS -> seg == "chaos" || seg == "currencyrerollrare"
        QuoteCurrencyFilter.EXALTED -> seg == "exalt" || seg == "exalted" || seg == "currencyaddmodtorare"
    }
}

private fun quoteMatchesCurrencyFilter(quote: PairQuoteView, filter: QuoteCurrencyFilter): Boolean {
    if (filter == QuoteCurrencyFilter.ALL) return true
    return rawIdMatchesCurrencyFilter(quote.itemCurrency, filter) ||
        rawIdMatchesCurrencyFilter(quote.quoteCurrency, filter)
}

private fun cycleMatchesCurrencyFilter(cycle: ArbitrageCycle, filter: QuoteCurrencyFilter): Boolean {
    if (filter == QuoteCurrencyFilter.ALL) return true
    return cycle.steps.any { step ->
        rawIdMatchesCurrencyFilter(step.from, filter) || rawIdMatchesCurrencyFilter(step.to, filter)
    }
}

private fun pairQuoteMatchesCategory(
    quote: PairQuoteView,
    category: MarketCategory,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
): Boolean {
    if (category == MarketCategory.ALL) return true
    return matcher.match(quote.itemCurrency)?.marketCategory == category ||
        matcher.match(quote.quoteCurrency)?.marketCategory == category ||
        catalog.find(quote.itemCurrency)?.marketCategory == category ||
        catalog.find(quote.quoteCurrency)?.marketCategory == category ||
        category in CurrencyCategories.categoriesOf(quote.itemCurrency) ||
        category in CurrencyCategories.categoriesOf(quote.quoteCurrency)
}

private fun copyToClipboard(text: String) {
    copyTextToClipboard(text)
}

@Composable
private fun CopyIconButton(
    textToCopy: String,
    modifier: Modifier = Modifier,
) {
    var copied by remember(textToCopy) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1200L)
            copied = false
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (copied) ThemisColors.ProfitBg else ThemisColors.SurfaceVariant.copy(alpha = 0.7f))
            .clickable {
                copyToClipboard(textToCopy)
                copied = true
            }
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (copied) "✓" else "⧉",
            fontSize = 10.sp,
            color = if (copied) ThemisColors.Profit else ThemisColors.TextSecondary,
            fontWeight = if (copied) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecommendationsScreen(
    state: DashboardState,
    preferRussian: Boolean,
    onChangeSettings: (AppSettings) -> Unit,
    onInspectStep: (String) -> Unit,
    onDismissStep: () -> Unit,
) {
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
                compareByDescending<PairQuoteView> { it.profitPercent }
                    .thenByDescending { minOf(it.itemVolume, it.quoteVolume) },
            )
            QuoteSortMode.BY_VOLUME -> quotesByCategory.sortedWith(
                compareByDescending<PairQuoteView> { minOf(it.itemVolume, it.quoteVolume) }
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
    val profitPresets = listOf(
        0.0 to strings.filterAny,
        3.0 to "≥ 3%",
        5.0 to "≥ 5%",
        10.0 to "≥ 10%",
    )

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left category sidebar inspired by PoE 2 Currency Exchange
        Column(
            modifier = Modifier
                .width(196.dp)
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

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = strings.marketTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ThemisColors.TextPrimary,
                        )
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
                if (viewMode == MarketViewMode.CYCLES) {
                    Text(
                        text = activeModeHint,
                        fontSize = 11.sp,
                        color = ThemisColors.GoldMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            // Compact unified filter bar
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
                                        onChangeSettings(state.settings.copy(timeWindow = window))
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
                                            onChangeSettings(state.settings.copy(rateMode = mode))
                                        }
                                    },
                                )
                            }
                        }

                        CompactFilterGroup(label = strings.filterProfit) {
                            profitPresets.forEach { (presetValue, label) ->
                                CompactPillToggle(
                                    text = label,
                                    selected = state.settings.minProfitPercent == presetValue,
                                    onClick = {
                                        if (state.settings.minProfitPercent != presetValue) {
                                            onChangeSettings(state.settings.copy(minProfitPercent = presetValue))
                                        }
                                    },
                                )
                            }
                            if (profitPresets.none { it.first == state.settings.minProfitPercent }) {
                                CompactPillToggle(
                                    text = "≥ ${Formatters.formatPercent(state.settings.minProfitPercent)}",
                                    selected = true,
                                    onClick = {},
                                )
                            }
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
                                            onChangeSettings(state.settings.copy(minPairVolume = presetValue))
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
                                            onChangeSettings(state.settings.copy(maxGoldFee = presetValue))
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
                                        onChangeSettings(state.settings.copy(excludedCurrenciesRaw = next.joinToString(", ")))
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
                                    onChangeSettings(state.settings.copy(excludedCurrenciesRaw = ""))
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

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
                        onChangeSettings(state.settings.copy(excludedCurrenciesRaw = next.sorted().joinToString(", ")))
                    },
                    onClearAll = {
                        onChangeSettings(state.settings.copy(excludedCurrenciesRaw = ""))
                    },
                    onDismiss = { showExcludeDialog = false },
                )
            }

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

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(pagedCycles, key = { it.signature }) { cycle ->
                            CycleCard(
                                cycle = cycle,
                                matcher = state.itemMatcher,
                                catalog = state.catalog,
                                preferRussian = preferRussian,
                                onStepClick = { step ->
                                    inspectedStep = step
                                    onInspectStep(step.marketId)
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
                        modifier = Modifier.fillMaxSize(),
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
                        onDismissStep()
                    },
                )
            }
        }
    }
}

@Composable
private fun PairBuySellCard(
    quote: PairQuoteView,
    timeWindow: TimeWindow,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
) {
    val strings = LocalThemisStrings.current
    val itemName = resolveItemName(quote.itemCurrency, matcher, catalog, preferRussian)
    val quoteName = resolveItemName(quote.quoteCurrency, matcher, catalog, preferRussian)
    val profitColor = when {
        quote.profitPercent >= 15.0 -> ThemisColors.Profit
        quote.profitPercent >= 5.0 -> ThemisColors.Gold
        else -> ThemisColors.TextSecondary
    }
    val periodLabel = if (timeWindow == TimeWindow.HOURS_24) strings.periodUnit24h else strings.periodUnit1h

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Item & Quote currency
        Row(
            modifier = Modifier.weight(1.3f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoilItemIcon(
                rawId = quote.itemCurrency,
                matcher = matcher,
                catalog = catalog,
                preferRussian = preferRussian,
                sizeDp = 28,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = itemName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ThemisColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CopyIconButton(textToCopy = itemName)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = strings.forQuote(quoteName),
                        fontSize = 11.sp,
                        color = ThemisColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CoilItemIcon(
                        rawId = quote.quoteCurrency,
                        matcher = matcher,
                        catalog = catalog,
                        preferRussian = preferRussian,
                        sizeDp = 14,
                    )
                }
            }
        }

        // Buy price (trimmed)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.buyLabel(timeWindow == TimeWindow.HOURS_24),
                fontSize = 10.sp,
                color = ThemisColors.TextSecondary,
            )
            Text(
                text = "${Formatters.formatRate(quote.buyPrice)} $quoteName",
                fontSize = 12.sp,
                fontFamily = ThemisMonospaceFont,
                fontWeight = FontWeight.Medium,
                color = ThemisColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Sell price (trimmed)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.sellLabel(timeWindow == TimeWindow.HOURS_24),
                fontSize = 10.sp,
                color = ThemisColors.TextSecondary,
            )
            Text(
                text = "${Formatters.formatRate(quote.sellPrice)} $quoteName",
                fontSize = 12.sp,
                fontFamily = ThemisMonospaceFont,
                fontWeight = FontWeight.Medium,
                color = ThemisColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Spread / diff badge & volume
        Column(
            modifier = Modifier.width(208.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "+${Formatters.formatRate(quote.absoluteDiff)}",
                    fontSize = 11.sp,
                    fontFamily = ThemisMonospaceFont,
                    color = ThemisColors.TextSecondary,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(profitColor.copy(alpha = 0.14f))
                        .border(1.dp, profitColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "+${Formatters.formatPercent(quote.profitPercent)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ThemisMonospaceFont,
                        color = profitColor,
                    )
                }
            }
            Text(
                text = strings.volumePeriodLabel(
                    periodLabel = periodLabel,
                    itemVol = Formatters.formatVolume(quote.itemVolume),
                    quoteVol = Formatters.formatVolume(quote.quoteVolume),
                ),
                fontSize = 10.sp,
                fontFamily = ThemisMonospaceFont,
                color = volumeColor(minOf(quote.itemVolume, quote.quoteVolume)),
                maxLines = 1,
            )
        }
    }
}

private fun volumeColor(volume: Long): Color = when {
    volume < 50L -> ThemisColors.Danger
    volume < 150L -> ThemisColors.Warning
    else -> ThemisColors.Profit
}

private data class BadgeStyle(val symbol: String, val bg: Color, val fg: Color)

private fun categoryBadgeStyle(category: MarketCategory): BadgeStyle = when (category) {
    MarketCategory.ALL -> BadgeStyle("◈", Color(0xFF2B313C), ThemisColors.Gold)
    MarketCategory.CURRENCY -> BadgeStyle("◉", Color(0xFF3A2E1A), Color(0xFFEBC36B))
    MarketCategory.ESSENCE -> BadgeStyle("✦", Color(0xFF1F2F45), Color(0xFF72B5FF))
    MarketCategory.DELIRIUM -> BadgeStyle("◎", Color(0xFF33223F), Color(0xFFC58EFF))
    MarketCategory.BREACH -> BadgeStyle("◈", Color(0xFF3A1E38), Color(0xFFE578DC))
    MarketCategory.ABYSS -> BadgeStyle("❖", Color(0xFF1A352A), Color(0xFF5CE0A0))
    MarketCategory.TEMPLE -> BadgeStyle("△", Color(0xFF3D221D), Color(0xFFFF8C69))
    MarketCategory.FRAGMENTS -> BadgeStyle("◇", Color(0xFF2D2B3B), Color(0xFFB3B8F2))
    MarketCategory.RUNES -> BadgeStyle("ᚱ", Color(0xFF1C353B), Color(0xFF6DD8E8))
    MarketCategory.RITUAL -> BadgeStyle("⚶", Color(0xFF3D1E26), Color(0xFFFF7A96))
    MarketCategory.SOUL_CORES -> BadgeStyle("⬢", Color(0xFF1B3630), Color(0xFF5EE8C2))
    MarketCategory.IDOLS -> BadgeStyle("♛", Color(0xFF382C1E), Color(0xFFE5B873))
    MarketCategory.UNCUT_GEMS -> BadgeStyle("◆", Color(0xFF1B2E3D), Color(0xFF6EC6FF))
    MarketCategory.EXPEDITION -> BadgeStyle("⚔", Color(0xFF2F3323), Color(0xFFC8DC74))
    MarketCategory.GEMS -> BadgeStyle("♦", Color(0xFF223326), Color(0xFF7BE88E))
    MarketCategory.CONQUERORS -> BadgeStyle("⛨", Color(0xFF3B241E), Color(0xFFF0966B))
}

@Composable
private fun CategoryBadgeIcon(category: MarketCategory, sizeDp: Int = 20) {
    val style = categoryBadgeStyle(category)
    Box(
        modifier = Modifier
            .width(sizeDp.dp)
            .height(sizeDp.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(style.bg)
            .border(1.dp, style.fg.copy(alpha = 0.45f), RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = style.symbol,
            color = style.fg,
            fontSize = (sizeDp - 7).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CurrencyBadgeIcon(rawId: String, sizeDp: Int = 18) {
    val id = rawId.lowercase()
    val style = when {
        "addmodtorare" in id || "exalt" in id -> BadgeStyle("Ex", Color(0xFF3E3019), Color(0xFFF5CA6C))
        "rerollrare" in id || "chaos" in id -> BadgeStyle("Ch", Color(0xFF35281C), Color(0xFFE0B46E))
        "modvalues" in id || "divine" in id -> BadgeStyle("Dv", Color(0xFF3A3528), Color(0xFFF5E6C4))
        "upgrademagictorare" in id || "regal" in id -> BadgeStyle("Rg", Color(0xFF203247), Color(0xFF7FB8FF))
        "upgradetorare" in id || "alchemy" in id -> BadgeStyle("Al", Color(0xFF332D1B), Color(0xFFD9BE68))
        "removemod" in id || "annul" in id -> BadgeStyle("An", Color(0xFF2C2C38), Color(0xFFBFC4E0))
        "corrupt" in id || "vaal" in id -> BadgeStyle("Va", Color(0xFF421C1C), Color(0xFFFF6E6E))
        "duplicate" in id || "mirror" in id -> BadgeStyle("Mr", Color(0xFF1F3842), Color(0xFF8BE8FF))
        else -> {
            val cat = CurrencyCategories.categoriesOf(rawId).firstOrNull() ?: MarketCategory.CURRENCY
            categoryBadgeStyle(cat)
        }
    }
    Box(
        modifier = Modifier
            .width(sizeDp.dp)
            .height(sizeDp.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(style.bg)
            .border(1.dp, style.fg.copy(alpha = 0.5f), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = style.symbol,
            color = style.fg,
            fontSize = if (style.symbol.length > 1) 8.sp else 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CompactFilterGroup(
    label: String,
    content: @Composable () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = ThemisColors.TextSecondary,
        )
        content()
    }
}

@Composable
private fun CompactPillToggle(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) ThemisColors.Gold.copy(alpha = 0.18f) else ThemisColors.SurfaceVariant)
            .border(
                width = 1.dp,
                color = if (selected) ThemisColors.GoldMuted else ThemisColors.Border,
                shape = RoundedCornerShape(6.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) ThemisColors.Gold else ThemisColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExcludedCurrenciesDialog(
    availableCurrencies: List<String>,
    excludedCurrencies: Set<String>,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
    onToggle: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalThemisStrings.current
    var query by remember { mutableStateOf("") }
    val excludedLower = remember(excludedCurrencies) {
        excludedCurrencies.map { it.lowercase() }.toSet()
    }
    val filtered = remember(availableCurrencies, query, matcher, catalog, preferRussian, excludedLower) {
        val q = query.trim().lowercase()
        val matching = if (q.isEmpty()) {
            availableCurrencies
        } else {
            availableCurrencies.filter { rawId ->
                rawId.lowercase().contains(q) ||
                    resolveItemName(rawId, matcher, catalog, preferRussian).lowercase().contains(q) ||
                    resolveItemName(rawId, matcher, catalog, !preferRussian).lowercase().contains(q)
            }
        }
        matching.sortedByDescending { it.lowercase() in excludedLower }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .height(520.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.Border, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.excludeCurrenciesTitle(excludedCurrencies.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = ThemisColors.TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (excludedCurrencies.isNotEmpty()) {
                        Text(
                            text = strings.clearAll,
                            fontSize = 12.sp,
                            color = ThemisColors.Gold,
                            modifier = Modifier
                                .clickable(onClick = onClearAll)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = strings.done,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemisColors.TextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ThemisColors.SurfaceVariant)
                            .border(1.dp, ThemisColors.Border, RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchByRuEn, fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(filtered, key = { it }) { rawId ->
                    val isExcluded = rawId.lowercase() in excludedLower
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isExcluded) ThemisColors.Gold.copy(alpha = 0.14f) else ThemisColors.SurfaceVariant.copy(alpha = 0.5f))
                            .border(
                                width = 1.dp,
                                color = if (isExcluded) ThemisColors.GoldMuted else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onToggle(rawId) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            CoilItemIcon(
                                rawId = rawId,
                                matcher = matcher,
                                catalog = catalog,
                                preferRussian = preferRussian,
                                sizeDp = 22,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = resolveItemName(rawId, matcher, catalog, preferRussian),
                                    fontSize = 13.sp,
                                    color = if (isExcluded) ThemisColors.Gold else ThemisColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = resolveItemName(rawId, matcher, catalog, !preferRussian),
                                    fontSize = 11.sp,
                                    color = ThemisColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = if (isExcluded) strings.excludedBadge else strings.excludeAction,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isExcluded) ThemisColors.Gold else ThemisColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StrategyHintItem(
    label: String,
    description: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "$label:",
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            color = if (active) ThemisColors.Gold else ThemisColors.TextSecondary,
        )
        Text(
            text = description,
            fontSize = 11.sp,
            color = if (active) ThemisColors.TextPrimary else ThemisColors.TextSecondary.copy(alpha = 0.75f),
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun CoilItemIcon(
    rawId: String,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
    sizeDp: Int = 22,
) {
    val accessor = LocalIconAccessor.current
    val matched = matcher.match(rawId)
    val catalogEntry = catalog.find(rawId)
    val iconFile = remember(rawId, matched?.localIcon, catalogEntry?.imageUrl) {
        matcher.resolveIconFile(rawId)
            ?: catalogEntry?.imageUrl?.takeIf { it.startsWith("icons/") }?.removePrefix("icons/")
    }
    val iconPath = remember(iconFile, catalogEntry?.imageUrl) {
        when {
            !iconFile.isNullOrBlank() -> "icons/$iconFile"
            catalogEntry?.imageUrl?.startsWith("icons/") == true -> catalogEntry.imageUrl
            else -> null
        }
    }

    val iconFlow = remember(iconPath, accessor) {
        if (iconPath != null && accessor != null) {
            accessor.request(iconPath)
            accessor.icons.map { it[iconPath] }.distinctUntilChanged()
        } else {
            null
        }
    }
    val bitmap by (iconFlow?.collectAsState(initial = accessor?.icons?.value?.get(iconPath))
        ?: remember { mutableStateOf<ImageBitmap?>(null) })

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = resolveItemName(rawId, matcher, catalog, preferRussian),
            modifier = Modifier
                .width(sizeDp.dp)
                .height(sizeDp.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    } else {
        CurrencyBadgeIcon(rawId = rawId, sizeDp = sizeDp)
    }
}

@Composable
private fun CycleCard(
    cycle: ArbitrageCycle,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
    onStepClick: (ArbitrageEdge) -> Unit = {},
) {
    val strings = LocalThemisStrings.current
    val stepFees = cycle.steps.map { resolveItemGoldFee(it.from, matcher) }
    val knownStepFees = stepFees.filter { it > 0 }
    val totalBaseGoldFee = if (knownStepFees.size == cycle.steps.size && knownStepFees.isNotEmpty()) {
        knownStepFees.sum().toLong()
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: clean title + single profit pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatCycleChain(cycle, matcher, catalog, preferRussian),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = ThemisColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ThemisColors.ProfitBg)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = Formatters.formatPercent(cycle.profitPercent, withSign = true),
                    color = ThemisColors.Profit,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ThemisMonospaceFont,
                    fontSize = 14.sp,
                    maxLines = 1,
                )
            }
        }

        // Single compact summary strip (no duplicated spread badge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CycleMetaChip(
                label = strings.chipVolume,
                value = Formatters.formatVolume(cycle.minStepVolume),
                valueColor = volumeColor(cycle.minStepVolume),
            )
            CycleMetaChip(
                label = strings.chipSpread,
                value = Formatters.formatPercent(cycle.maxStepSpreadPercent),
                valueColor = ThemisColors.Warning,
            )
            CycleMetaChip(
                label = strings.chipMultiplier,
                value = "×${Formatters.formatRate(cycle.grossMultiplier)}",
                valueColor = ThemisColors.TextPrimary,
            )
            if (totalBaseGoldFee != null) {
                CycleMetaChip(
                    label = strings.chipGoldPerUnit,
                    value = "${Formatters.formatVolume(totalBaseGoldFee)} ${strings.goldUnitSuffix}",
                    valueColor = ThemisColors.Gold,
                )
            }
        }

        // Clean inner card per step
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            cycle.steps.forEachIndexed { idx, step ->
                val fromName = resolveItemName(step.from, matcher, catalog, preferRussian)
                val toName = resolveItemName(step.to, matcher, catalog, preferRussian)
                val (fromAmount, toAmount) = Formatters.formatRatioPair(step.rate)
                val (lowFrom, lowTo) = Formatters.formatRatioPair(step.lowestRate)
                val (highFrom, highTo) = Formatters.formatRatioPair(step.highestRate)
                val stepGoldFee = resolveItemGoldFee(step.from, matcher)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ThemisColors.Background)
                        .border(1.dp, ThemisColors.Border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .clickable { onStepClick(step) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Step items + quick copy buttons
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                fontSize = 11.sp,
                                color = ThemisColors.TextSecondary,
                                fontFamily = ThemisMonospaceFont,
                                modifier = Modifier.width(16.dp),
                            )
                            CoilItemIcon(rawId = step.from, matcher = matcher, catalog = catalog, preferRussian = preferRussian, sizeDp = 20)
                            Text(
                                text = fromName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ThemisColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            CopyIconButton(textToCopy = fromName)
                            Text(
                                text = "→",
                                fontSize = 12.sp,
                                color = ThemisColors.TextSecondary,
                            )
                            CoilItemIcon(rawId = step.to, matcher = matcher, catalog = catalog, preferRussian = preferRussian, sizeDp = 20)
                            Text(
                                text = toName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ThemisColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            CopyIconButton(textToCopy = toName)
                        }

                        // Ratio (fixed width, single line)
                        Row(
                            modifier = Modifier.width(142.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CoilItemIcon(rawId = step.from, matcher = matcher, catalog = catalog, preferRussian = preferRussian, sizeDp = 15)
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = fromAmount,
                                fontSize = 12.sp,
                                color = ThemisColors.TextPrimary,
                                fontFamily = ThemisMonospaceFont,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            Text(
                                text = " : ",
                                fontSize = 12.sp,
                                color = ThemisColors.TextSecondary,
                                fontFamily = ThemisMonospaceFont,
                            )
                            CoilItemIcon(rawId = step.to, matcher = matcher, catalog = catalog, preferRussian = preferRussian, sizeDp = 15)
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = toAmount,
                                fontSize = 12.sp,
                                color = ThemisColors.TextPrimary,
                                fontFamily = ThemisMonospaceFont,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }

                        // Volume
                        Text(
                            text = Formatters.formatVolume(step.bottleneckVolume),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = volumeColor(step.bottleneckVolume),
                            fontFamily = ThemisMonospaceFont,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(74.dp),
                        )

                        // Spread (single line!)
                        Text(
                            text = Formatters.formatPercent(step.spreadPercent),
                            fontSize = 12.sp,
                            color = ThemisColors.Warning,
                            fontFamily = ThemisMonospaceFont,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(72.dp),
                        )

                        // Gold fee
                        Text(
                            text = if (stepGoldFee > 0) "${Formatters.formatVolume(stepGoldFee.toLong())} ${strings.goldUnitSuffix}" else "—",
                            fontSize = 12.sp,
                            color = if (stepGoldFee > 0) ThemisColors.Gold else ThemisColors.TextSecondary,
                            fontFamily = ThemisMonospaceFont,
                            fontWeight = if (stepGoldFee > 0) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(96.dp),
                        )

                        Text(
                            text = strings.rangeButton,
                            fontSize = 11.sp,
                            color = ThemisColors.GoldMuted,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(56.dp),
                        )
                    }

                    // Quiet secondary line: buy/sell range + stock
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 21.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.buySellLine(lowFrom, lowTo, highFrom, highTo),
                            fontSize = 10.sp,
                            fontFamily = ThemisMonospaceFont,
                            color = ThemisColors.TextSecondary,
                            maxLines = 1,
                        )
                        if (step.highestStockFrom > 0L || step.highestStockTo > 0L) {
                            Text(
                                text = strings.stockLine(
                                    lowFrom = Formatters.formatVolume(step.lowestStockFrom),
                                    highFrom = Formatters.formatVolume(step.highestStockFrom),
                                    lowTo = Formatters.formatVolume(step.lowestStockTo),
                                    highTo = Formatters.formatVolume(step.highestStockTo),
                                ),
                                fontSize = 10.sp,
                                fontFamily = ThemisMonospaceFont,
                                color = ThemisColors.TextSecondary.copy(alpha = 0.8f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleMetaChip(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ThemisColors.SurfaceVariant.copy(alpha = 0.65f))
            .border(1.dp, ThemisColors.Border.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 11.sp, color = ThemisColors.TextSecondary, maxLines = 1)
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ThemisMonospaceFont,
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun StepOrderBookDialog(
    step: ArbitrageEdge,
    timeWindow: TimeWindow,
    history: List<MarketEntry>,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
    onDismiss: () -> Unit,
) {
    val strings = LocalThemisStrings.current
    val fromName = resolveItemName(step.from, matcher, catalog, preferRussian)
    val toName = resolveItemName(step.to, matcher, catalog, preferRussian)
    val directMid = if (step.lowestRate > 0.0 && step.highestRate > 0.0) {
        kotlin.math.sqrt(step.lowestRate * step.highestRate)
    } else {
        step.rate
    }
    val reverseMid = if (step.reverseLowestRate > 0.0 && step.reverseHighestRate > 0.0) {
        kotlin.math.sqrt(step.reverseLowestRate * step.reverseHighestRate)
    } else {
        if (directMid > 0.0) 1.0 / directMid else 0.0
    }
    val periodLabel = if (timeWindow == TimeWindow.HOURS_24) strings.periodUnit24h else strings.periodUnit1h

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.GoldMuted, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header styled like PoE 2 Currency Exchange ("Хочу" / "Имею")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ThemisColors.ProfitBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(strings.wantLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ThemisColors.Profit)
                    }
                    CoilItemIcon(step.to, matcher, catalog, preferRussian, sizeDp = 24)
                    Text(
                        text = toName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemisColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CopyIconButton(textToCopy = toName)
                }

                Text("⇄", fontSize = 16.sp, color = ThemisColors.Gold, modifier = Modifier.padding(horizontal = 8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier.weight(1f),
                ) {
                    CopyIconButton(textToCopy = fromName)
                    Text(
                        text = fromName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemisColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CoilItemIcon(step.from, matcher, catalog, preferRussian, sizeDp = 24)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(ThemisColors.Gold.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(strings.haveLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ThemisColors.Gold)
                    }
                }
            }

            OrderBookSection(
                title = strings.directDealsTitle(periodLabel),
                subtitle = "$fromName → $toName",
                accentColor = ThemisColors.Profit,
                rows = listOf(
                    OrderBookRow(
                        label = strings.minBuyLevel,
                        ratio = Formatters.formatRatioPair(step.lowestRate),
                        quantity = Formatters.formatVolume(step.lowestStockTo.takeIf { it > 0L } ?: step.volumeTo),
                    ),
                    OrderBookRow(
                        label = strings.avgGeomLevel,
                        ratio = Formatters.formatRatioPair(directMid),
                        quantity = Formatters.formatVolume(step.volumeTo),
                    ),
                    OrderBookRow(
                        label = strings.maxSellLevel,
                        ratio = Formatters.formatRatioPair(step.highestRate),
                        quantity = Formatters.formatVolume(step.highestStockTo.takeIf { it > 0L } ?: step.volumeTo),
                    ),
                ),
            )

            OrderBookSection(
                title = strings.reverseOffersTitle(periodLabel),
                subtitle = "$toName → $fromName",
                accentColor = ThemisColors.Gold,
                rows = listOf(
                    OrderBookRow(
                        label = strings.minLevel,
                        ratio = Formatters.formatRatioPair(step.reverseLowestRate),
                        quantity = Formatters.formatVolume(step.lowestStockFrom.takeIf { it > 0L } ?: step.volumeFrom),
                    ),
                    OrderBookRow(
                        label = strings.avgGeomLevel,
                        ratio = Formatters.formatRatioPair(reverseMid),
                        quantity = Formatters.formatVolume(step.volumeFrom),
                    ),
                    OrderBookRow(
                        label = strings.maxLevel,
                        ratio = Formatters.formatRatioPair(step.reverseHighestRate),
                        quantity = Formatters.formatVolume(step.highestStockFrom.takeIf { it > 0L } ?: step.volumeFrom),
                    ),
                ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ThemisColors.Background)
                    .border(1.dp, ThemisColors.Border, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = strings.hourlySlicesTitle(history.size),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
                if (history.isEmpty()) {
                    Text(
                        text = strings.hourlySlicesEmpty,
                        fontSize = 11.sp,
                        color = ThemisColors.TextSecondary,
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(strings.colTime, fontSize = 10.sp, color = ThemisColors.TextSecondary, modifier = Modifier.weight(1.2f))
                        Text(strings.colMin, fontSize = 10.sp, color = ThemisColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text(strings.colMax, fontSize = 10.sp, color = ThemisColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text(strings.colVolume, fontSize = 10.sp, color = ThemisColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = ThemisColors.Border.copy(alpha = 0.6f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        history.forEach { h ->
                            val isDirectAtoB = h.currencyA.equals(step.from, ignoreCase = true)
                            val lowRate = if (isDirectAtoB) h.lowestRateAtoB else h.lowestRateBtoA
                            val highRate = if (isDirectAtoB) h.highestRateAtoB else h.highestRateBtoA
                            val (lA, lB) = Formatters.formatRatioPair(lowRate)
                            val (hA, hB) = Formatters.formatRatioPair(highRate)
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = Formatters.formatLocalTime(h.timestamp),
                                    fontSize = 11.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = ThemisColors.TextSecondary,
                                    modifier = Modifier.weight(1.2f),
                                )
                                Text(
                                    text = "$lA : $lB",
                                    fontSize = 11.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = ThemisColors.TextPrimary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$hA : $hB",
                                    fontSize = 11.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = ThemisColors.TextPrimary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = Formatters.formatVolume(h.minVolume),
                                    fontSize = 11.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = volumeColor(h.minVolume),
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.orderBookFootnote,
                    fontSize = 10.sp,
                    color = ThemisColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = onDismiss) {
                    Text(strings.close, color = ThemisColors.Gold)
                }
            }
        }
    }
}

private data class OrderBookRow(
    val label: String,
    val ratio: Pair<String, String>,
    val quantity: String,
)

@Composable
private fun OrderBookSection(
    title: String,
    subtitle: String,
    accentColor: Color,
    rows: List<OrderBookRow>,
) {
    val strings = LocalThemisStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ThemisColors.Background)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
            Text(text = subtitle, fontSize = 10.sp, color = ThemisColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(strings.colLevel, fontSize = 10.sp, color = ThemisColors.TextSecondary, modifier = Modifier.weight(1.3f))
            Text(strings.colRate, fontSize = 10.sp, color = ThemisColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text(strings.colQtyVolume, fontSize = 10.sp, color = ThemisColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        HorizontalDivider(color = ThemisColors.Border.copy(alpha = 0.6f))
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = row.label, fontSize = 11.sp, color = ThemisColors.TextSecondary, modifier = Modifier.weight(1.3f))
                Text(
                    text = "${row.ratio.first} : ${row.ratio.second}",
                    fontSize = 12.sp,
                    fontFamily = ThemisMonospaceFont,
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = row.quantity,
                    fontSize = 12.sp,
                    fontFamily = ThemisMonospaceFont,
                    color = ThemisColors.TextPrimary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private enum class MechanicSortMode(val label: String) {
    VOLUME_DIV("Оборот (Div)"),
    MAX_PRICE("Макс. цена"),
    AVG_PRICE("Средн. цена"),
}

private enum class MechanicItemSortMode(val label: String) {
    PRICE_DIV("По цене"),
    VOLUME("По объёму"),
    GOLD_FEE("По пошлине"),
}

@Composable
private fun LeagueMechanicsScreen(
    state: DashboardState,
    preferRussian: Boolean,
) {
    val strings = LocalThemisStrings.current
    val analyzer = remember { LeagueMechanicsAnalyzer() }
    var sortMode by remember { mutableStateOf(MechanicSortMode.VOLUME_DIV) }
    var itemSortMode by remember { mutableStateOf(MechanicItemSortMode.PRICE_DIV) }
    var search by remember { mutableStateOf("") }
    val periodUnit = if (state.settings.timeWindow == TimeWindow.HOURS_24) strings.periodUnit24h else strings.periodUnitHourShort

    val summaries = remember(state.allLeagueMarkets, state.itemMatcher, sortMode) {
        val raw = analyzer.analyze(state.allLeagueMarkets, state.itemMatcher)
        when (sortMode) {
            MechanicSortMode.VOLUME_DIV -> raw.sortedByDescending { it.totalVolumeDivine }
            MechanicSortMode.MAX_PRICE -> raw.sortedByDescending { it.maxPriceDivine }
            MechanicSortMode.AVG_PRICE -> raw.sortedByDescending { it.avgPriceChaos }
        }
    }

    var selectedCategory by remember(summaries) {
        mutableStateOf<MarketCategory?>(summaries.firstOrNull()?.category)
    }
    val activeSummary: LeagueMechanicSummary? = summaries.firstOrNull { it.category == selectedCategory }
        ?: summaries.firstOrNull()

    val filteredItems = remember(activeSummary, search, itemSortMode, state.itemMatcher, state.catalog, preferRussian) {
        val items = activeSummary?.items.orEmpty()
        val q = search.trim().lowercase()
        val matched = if (q.isEmpty()) {
            items
        } else {
            items.filter { v ->
                resolveItemName(v.rawId, state.itemMatcher, state.catalog, preferRussian).lowercase().contains(q) ||
                    resolveItemName(v.rawId, state.itemMatcher, state.catalog, !preferRussian).lowercase().contains(q) ||
                    v.rawId.lowercase().contains(q)
            }
        }
        when (itemSortMode) {
            MechanicItemSortMode.PRICE_DIV -> matched.sortedByDescending { it.priceInDivine ?: -1.0 }
            MechanicItemSortMode.VOLUME -> matched.sortedByDescending { it.hourlyVolume }
            MechanicItemSortMode.GOLD_FEE -> matched.sortedByDescending { it.goldFee }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = strings.mechanicsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ThemisColors.TextPrimary,
                )
                Text(
                    text = strings.mechanicsSubtitle(periodUnit),
                    fontSize = 11.sp,
                    color = ThemisColors.TextSecondary,
                )
            }
            CompactFilterGroup(label = strings.mechanicsSortLabel) {
                MechanicSortMode.entries.forEach { mode ->
                    val label = when (mode) {
                        MechanicSortMode.VOLUME_DIV -> strings.mechSortVolumeDiv
                        MechanicSortMode.MAX_PRICE -> strings.mechSortMaxPrice
                        MechanicSortMode.AVG_PRICE -> strings.mechSortAvgPrice
                    }
                    CompactPillToggle(
                        text = label,
                        selected = sortMode == mode,
                        onClick = { sortMode = mode },
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (summaries.isEmpty()) {
            EmptyStateCard(
                title = strings.mechanicsEmptyTitle,
                body = strings.mechanicsEmptyBody,
            )
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left: ranked list of league mechanics
            LazyColumn(
                modifier = Modifier.width(328.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(summaries, key = { it.category.name }) { summary ->
                    val rank = summaries.indexOf(summary) + 1
                    val isSelected = activeSummary?.category == summary.category
                    val isTop = rank == 1
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) ThemisColors.SurfaceVariant else ThemisColors.Surface)
                            .border(
                                width = 1.dp,
                                color = when {
                                    isSelected -> ThemisColors.Gold
                                    isTop -> ThemisColors.GoldMuted
                                    else -> ThemisColors.Border
                                },
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { selectedCategory = summary.category }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isTop) ThemisColors.Gold.copy(alpha = 0.22f) else ThemisColors.Background)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "#$rank",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = ThemisMonospaceFont,
                                        color = if (isTop) ThemisColors.Gold else ThemisColors.TextSecondary,
                                    )
                                }
                                CategoryBadgeIcon(category = summary.category, sizeDp = 18)
                                Text(
                                    text = strings.categoryLabel(summary.category),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTop || isSelected) ThemisColors.Gold else ThemisColors.TextPrimary,
                                )
                            }
                            Text(
                                text = strings.itemsCountSuffix(summary.itemCount),
                                fontSize = 11.sp,
                                fontFamily = ThemisMonospaceFont,
                                color = ThemisColors.TextSecondary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.turnoverLabel(Formatters.formatCompactCurrency(summary.totalVolumeDivine)),
                                fontSize = 11.sp,
                                fontFamily = ThemisMonospaceFont,
                                color = ThemisColors.Profit,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = strings.maxPriceLabel(Formatters.formatCompactCurrency(summary.maxPriceDivine)),
                                fontSize = 11.sp,
                                fontFamily = ThemisMonospaceFont,
                                color = ThemisColors.TextPrimary,
                            )
                        }
                        Text(
                            text = strings.avgPriceLabel(
                                chaosStr = Formatters.formatCompactCurrency(summary.avgPriceChaos),
                                divStr = Formatters.formatRate(summary.avgPriceDivine),
                            ),
                            fontSize = 11.sp,
                            fontFamily = ThemisMonospaceFont,
                            color = ThemisColors.TextSecondary,
                        )
                    }
                }
            }

            // Right: currency prices table for selected mechanic
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ThemisColors.Surface)
                    .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                    .padding(14.dp),
            ) {
                if (activeSummary != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryBadgeIcon(category = activeSummary.category, sizeDp = 22)
                                Text(
                                    text = strings.categoryLabel(activeSummary.category),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ThemisColors.TextPrimary,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CycleMetaChip(
                                    label = strings.chipTurnover(periodUnit),
                                    value = "${Formatters.formatCompactCurrency(activeSummary.totalVolumeDivine)} div",
                                    valueColor = ThemisColors.Profit,
                                )
                                CycleMetaChip(
                                    label = strings.chipMax,
                                    value = "${Formatters.formatCompactCurrency(activeSummary.maxPriceDivine)} div",
                                    valueColor = ThemisColors.Gold,
                                )
                                CycleMetaChip(
                                    label = strings.chipAvg,
                                    value = "${Formatters.formatCompactCurrency(activeSummary.avgPriceChaos)} c",
                                    valueColor = ThemisColors.TextPrimary,
                                )
                                CycleMetaChip(
                                    label = strings.chipShown,
                                    value = "${filteredItems.size}/${activeSummary.itemCount}",
                                    valueColor = ThemisColors.TextSecondary,
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                placeholder = { Text(strings.searchItemPlaceholder, fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.width(240.dp),
                            )
                            CompactFilterGroup(label = strings.tableSortLabel) {
                                MechanicItemSortMode.entries.forEach { mode ->
                                    val label = when (mode) {
                                        MechanicItemSortMode.PRICE_DIV -> strings.mechItemSortPrice
                                        MechanicItemSortMode.VOLUME -> strings.mechItemSortVolume
                                        MechanicItemSortMode.GOLD_FEE -> strings.mechItemSortGoldFee
                                    }
                                    CompactPillToggle(
                                        text = label,
                                        selected = itemSortMode == mode,
                                        onClick = { itemSortMode = mode },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    // Table header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(ThemisColors.Background)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.colItem,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ThemisColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = strings.colPriceDivine,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ThemisColors.TextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(116.dp),
                        )
                        Text(
                            text = strings.colPriceChaos,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ThemisColors.TextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(116.dp),
                        )
                        Text(
                            text = strings.colVolumePer(periodUnit),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ThemisColors.TextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(100.dp),
                        )
                        Text(
                            text = strings.colFee,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ThemisColors.TextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(90.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        items(filteredItems.size, key = { filteredItems[it].rawId }) { idx ->
                            val item = filteredItems[idx]
                            val itemName = resolveItemName(item.rawId, state.itemMatcher, state.catalog, preferRussian)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (idx % 2 == 0) Color.Transparent else ThemisColors.SurfaceVariant.copy(alpha = 0.28f),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CoilItemIcon(
                                        rawId = item.rawId,
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                        sizeDp = 22,
                                    )
                                    Text(
                                        text = itemName,
                                        fontSize = 13.sp,
                                        color = ThemisColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    CopyIconButton(textToCopy = itemName)
                                }
                                Text(
                                    text = item.priceInDivine?.let { "${Formatters.formatRate(it)} div" } ?: "—",
                                    fontSize = 12.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.priceInDivine != null && item.priceInDivine >= 1.0) ThemisColors.Gold else ThemisColors.TextPrimary,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.width(116.dp),
                                )
                                Text(
                                    text = item.priceInChaos?.let { "${Formatters.formatRate(it)} c" } ?: "—",
                                    fontSize = 12.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = ThemisColors.TextPrimary,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.width(116.dp),
                                )
                                Text(
                                    text = Formatters.formatVolume(item.hourlyVolume),
                                    fontSize = 12.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = volumeColor(item.hourlyVolume),
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.width(100.dp),
                                )
                                Text(
                                    text = if (item.goldFee > 0) "${Formatters.formatVolume(item.goldFee.toLong())} ${strings.goldUnitSuffix}" else "—",
                                    fontSize = 12.sp,
                                    fontFamily = ThemisMonospaceFont,
                                    color = if (item.goldFee > 0) ThemisColors.GoldMuted else ThemisColors.TextSecondary,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.width(90.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsScreen(state: DashboardState, preferRussian: Boolean) {
    val strings = LocalThemisStrings.current
    var showSpreads by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize()) {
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
        Spacer(Modifier.height(12.dp))

        if (showSpreads) {
            if (state.spreadOpportunities.isEmpty()) {
                EmptyStateCard(
                    title = strings.noSpreadsTitle,
                    body = strings.noSpreadsBody(Formatters.formatPercent(state.settings.minSpreadPercent)),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.spreadOpportunities, key = { it.entry.marketId }) { item ->
                        SpreadRowCard(item, state.itemMatcher, state.catalog, preferRussian)
                    }
                }
            }
        } else {
            if (state.priceAnomalies.isEmpty()) {
                EmptyStateCard(
                    title = strings.noAnomaliesTitle,
                    body = strings.noAnomaliesBody,
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.priceAnomalies, key = { it.entry.marketId }) { item ->
                        AnomalyRowCard(item, state.itemMatcher, state.catalog, preferRussian)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpreadRowCard(
    item: SpreadOpportunity,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
) {
    val strings = LocalThemisStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CoilItemIcon(item.entry.currencyA, matcher, catalog, preferRussian, sizeDp = 20)
                Text(
                    text = resolveItemName(item.entry.currencyA, matcher, catalog, preferRussian),
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
                Text("/", color = ThemisColors.TextSecondary)
                CoilItemIcon(item.entry.currencyB, matcher, catalog, preferRussian, sizeDp = 20)
                Text(
                    text = resolveItemName(item.entry.currencyB, matcher, catalog, preferRussian),
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
            }
            Text(
                text = strings.spreadRowDetails(
                    mid = Formatters.formatRate(item.midRateAtoB),
                    low = Formatters.formatRate(item.entry.lowestRateAtoB),
                    high = Formatters.formatRate(item.entry.highestRateAtoB),
                    volA = Formatters.formatVolume(item.entry.volumeA),
                    volB = Formatters.formatVolume(item.entry.volumeB),
                ),
                fontSize = 12.sp,
                color = ThemisColors.TextSecondary,
                fontFamily = ThemisMonospaceFont,
            )
        }
        Text(
            text = Formatters.formatPercent(item.spreadPercent),
            color = ThemisColors.Warning,
            fontWeight = FontWeight.Bold,
            fontFamily = ThemisMonospaceFont,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun AnomalyRowCard(
    item: PriceAnomaly,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
) {
    val strings = LocalThemisStrings.current
    val isSpikeUp = item.deviationPercent > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CoilItemIcon(item.entry.currencyA, matcher, catalog, preferRussian, sizeDp = 20)
                Text(
                    text = resolveItemName(item.entry.currencyA, matcher, catalog, preferRussian),
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
                Text("/", color = ThemisColors.TextSecondary)
                CoilItemIcon(item.entry.currencyB, matcher, catalog, preferRussian, sizeDp = 20)
                Text(
                    text = resolveItemName(item.entry.currencyB, matcher, catalog, preferRussian),
                    fontWeight = FontWeight.SemiBold,
                    color = ThemisColors.TextPrimary,
                )
            }
            Text(
                text = strings.anomalyRowDetails(
                    current = Formatters.formatRate(item.currentRateAtoB),
                    sampleCount = item.sampleCount,
                    baseline = Formatters.formatRate(item.baselineRateAtoB),
                    minVol = Formatters.formatVolume(item.entry.minVolume),
                ),
                fontSize = 12.sp,
                color = ThemisColors.TextSecondary,
                fontFamily = ThemisMonospaceFont,
            )
        }
        Text(
            text = Formatters.formatPercent(item.deviationPercent, withSign = true),
            color = if (isSpikeUp) ThemisColors.Profit else ThemisColors.Danger,
            fontWeight = FontWeight.Bold,
            fontFamily = ThemisMonospaceFont,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun HistoryScreen(
    state: DashboardState,
    preferRussian: Boolean,
    onSelectMarket: (String) -> Unit,
) {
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(matchingMarkets, key = { it.marketId }) { entry ->
                    val selected = entry.marketId == state.selectedHistoryMarketId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) ThemisColors.SurfaceVariant else Color.Transparent)
                            .clickable { onSelectMarket(entry.marketId) }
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
                .fillMaxHeight()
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
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

@Composable
private fun RateLineChart(entries: List<MarketEntry>, modifier: Modifier = Modifier) {
    val rates = entries.map { it.midRateAtoB }.filter { it.isFinite() && it > 0.0 }
    if (rates.size < 2) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ThemisColors.SurfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = LocalThemisStrings.current.chartNeedsTwoSnapshots,
                color = ThemisColors.TextSecondary,
                fontSize = 12.sp,
            )
        }
        return
    }

    val minRate = rates.min()
    val maxRate = rates.max()
    val span = (maxRate - minRate).takeIf { it > 0.0 } ?: (maxRate * 0.1).coerceAtLeast(1e-6)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ThemisColors.SurfaceVariant)
            .padding(12.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepX = size.width / (rates.size - 1).coerceAtLeast(1)
            val path = Path()
            rates.forEachIndexed { index, rate ->
                val x = index * stepX
                val normalized = ((rate - minRate) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height - (normalized * (size.height - 16f) + 8f)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(color = ThemisColors.Gold, radius = 3.5f, center = Offset(x, y))
            }
            drawPath(path = path, color = ThemisColors.Gold, style = Stroke(width = 2.5f))
        }
    }
}

@Composable
private fun SettingsScreen(
    settings: AppSettings,
    knownLeagues: List<String>,
    onSave: (AppSettings) -> Unit,
) {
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
                    onSave(updated)
                    savedNotice = true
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

@Composable
private fun EmptyStateCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ThemisColors.Surface)
            .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, fontWeight = FontWeight.Bold, color = ThemisColors.TextPrimary, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(text = body, color = ThemisColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onAction) {
                Text(actionLabel, color = ThemisColors.Gold)
            }
        }
    }
}
