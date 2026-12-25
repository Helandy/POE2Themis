package com.poe2themis.presentation.leagueMechanics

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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import com.poe2themis.domain.analytics.LeagueCurrencyValuation
import com.poe2themis.domain.usecase.AnalyzeLeagueMechanicsUseCase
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

internal enum class MechanicSortMode(val label: String) {
    VOLUME_DIV("Оборот (Div)"),
    MAX_PRICE("Макс. цена"),
    AVG_PRICE("Средн. цена"),
}

internal enum class MechanicItemSortColumn {
    NAME,
    PRICE_DIVINE,
    PRICE_CHAOS,
    VOLUME,
    GOLD_FEE,
}

@Composable
internal fun LeagueMechanicsScreen(
    viewModel: LeagueMechanicsViewModel,
    topBanner: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val preferRussian = state.preferRussian
    val strings = LocalThemisStrings.current
    val analyzer = remember { AnalyzeLeagueMechanicsUseCase() }
    var sortMode by remember { mutableStateOf(MechanicSortMode.VOLUME_DIV) }
    var itemSortColumn by remember { mutableStateOf(MechanicItemSortColumn.PRICE_DIVINE) }
    var itemSortAscending by remember { mutableStateOf(false) }
    val itemsListState = rememberLazyListState()

    // При смене сортировки список должен вернуться в начало, а не оставаться
    // на том же смещении (после перестановки первый элемент «плывёт» вниз).
    LaunchedEffect(itemSortColumn, itemSortAscending) {
        itemsListState.scrollToItem(0)
    }

    fun toggleSort(column: MechanicItemSortColumn) {
        if (column == itemSortColumn) {
            itemSortAscending = !itemSortAscending
        } else {
            itemSortColumn = column
            itemSortAscending = false
        }
    }
    var search by remember { mutableStateOf("") }
    val periodUnit = if (state.settings.timeWindow == TimeWindow.HOURS_24) strings.periodUnit24h else strings.periodUnitHourShort

    val summaries = remember(state.allLeagueMarkets, state.itemMatcher, sortMode) {
        val raw = analyzer(state.allLeagueMarkets, state.itemMatcher)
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

    val filteredItems = remember(activeSummary, search, itemSortColumn, itemSortAscending, state.itemMatcher, state.catalog, preferRussian) {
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
        val comparator = when (itemSortColumn) {
            MechanicItemSortColumn.NAME -> compareBy<LeagueCurrencyValuation> {
                resolveItemName(it.rawId, state.itemMatcher, state.catalog, preferRussian)
            }
            MechanicItemSortColumn.PRICE_DIVINE -> compareBy { it.priceInDivine ?: Double.NEGATIVE_INFINITY }
            MechanicItemSortColumn.PRICE_CHAOS -> compareBy { it.priceInChaos ?: Double.NEGATIVE_INFINITY }
            MechanicItemSortColumn.VOLUME -> compareBy { it.hourlyVolume }
            MechanicItemSortColumn.GOLD_FEE -> compareBy { it.goldFee }
        }
        if (itemSortAscending) matched.sortedWith(comparator) else matched.sortedWith(comparator.reversed())
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactMechanics = maxWidth < ThemisBreakpoints.CompactCategories
        if (compactMechanics) {
            LazyColumn(
                state = itemsListState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (topBanner != null) {
                    item(key = "top_banner") { topBanner() }
                }
                item(key = "mechanics_header") {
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
                        Spacer(Modifier.height(8.dp))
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
                }
                if (summaries.isEmpty()) {
                    item(key = "mechanics_empty") {
                        EmptyStateCard(
                            title = strings.mechanicsEmptyTitle,
                            body = strings.mechanicsEmptyBody,
                        )
                    }
                } else {
                    item(key = "mechanics_chips") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            summaries.forEachIndexed { idx, summary ->
                                val isSelected = activeSummary?.category == summary.category
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) ThemisColors.Gold.copy(alpha = 0.18f) else ThemisColors.SurfaceVariant)
                                        .border(1.dp, if (isSelected) ThemisColors.GoldMuted else ThemisColors.Border, RoundedCornerShape(6.dp))
                                        .clickable { selectedCategory = summary.category }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(text = "#${idx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = ThemisMonospaceFont, color = if (isSelected) ThemisColors.Gold else ThemisColors.TextSecondary)
                                    CategoryBadgeIcon(category = summary.category, sizeDp = 16)
                                    Text(text = strings.categoryLabel(summary.category), fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, color = if (isSelected) ThemisColors.Gold else ThemisColors.TextPrimary, maxLines = 1)
                                    Text(text = strings.itemsCountSuffix(summary.itemCount), fontSize = 11.sp, fontFamily = ThemisMonospaceFont, color = ThemisColors.TextSecondary)
                                }
                            }
                        }
                    }
                    if (activeSummary != null) {
                        item(key = "mechanics_summary_card") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ThemisColors.Surface)
                                    .border(1.dp, ThemisColors.Border, RoundedCornerShape(10.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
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
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    CycleMetaChip(
                                        label = strings.chipTurnover(periodUnit),
                                        value = Formatters.formatCompactCurrency(activeSummary.totalVolumeDivine),
                                        valueColor = ThemisColors.Profit,
                                        iconRawId = "divine",
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                    )
                                    CycleMetaChip(
                                        label = strings.chipMax,
                                        value = Formatters.formatCompactCurrency(activeSummary.maxPriceDivine),
                                        valueColor = ThemisColors.Gold,
                                        iconRawId = "divine",
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                    )
                                    CycleMetaChip(
                                        label = strings.chipAvg,
                                        value = Formatters.formatCompactCurrency(activeSummary.avgPriceChaos),
                                        valueColor = ThemisColors.TextPrimary,
                                        iconRawId = "chaos",
                                        matcher = state.itemMatcher,
                                        catalog = state.catalog,
                                        preferRussian = preferRussian,
                                    )
                                    CycleMetaChip(
                                        label = strings.chipShown,
                                        value = "${filteredItems.size}/${activeSummary.itemCount}",
                                        valueColor = ThemisColors.TextSecondary,
                                    )
                                }
                                OutlinedTextField(
                                    value = search,
                                    onValueChange = { search = it },
                                    placeholder = { Text(strings.searchItemPlaceholder, fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                // Table header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ThemisColors.Background)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SortableTableHeader(
                                        text = strings.colItem,
                                        column = MechanicItemSortColumn.NAME,
                                        activeColumn = itemSortColumn,
                                        ascending = itemSortAscending,
                                        onSort = { toggleSort(MechanicItemSortColumn.NAME) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    SortableTableHeader(
                                        text = strings.colPriceDivine,
                                        column = MechanicItemSortColumn.PRICE_DIVINE,
                                        activeColumn = itemSortColumn,
                                        ascending = itemSortAscending,
                                        onSort = { toggleSort(MechanicItemSortColumn.PRICE_DIVINE) },
                                        alignEnd = true,
                                        modifier = Modifier.width(84.dp),
                                    )
                                    SortableTableHeader(
                                        text = strings.colPriceChaos,
                                        column = MechanicItemSortColumn.PRICE_CHAOS,
                                        activeColumn = itemSortColumn,
                                        ascending = itemSortAscending,
                                        onSort = { toggleSort(MechanicItemSortColumn.PRICE_CHAOS) },
                                        alignEnd = true,
                                        modifier = Modifier.width(84.dp),
                                    )
                                }
                            }
                        }
                        items(filteredItems.size, key = { filteredItems[it].rawId }) { idx ->
                            val item = filteredItems[idx]
                            val itemName = resolveItemName(item.rawId, state.itemMatcher, state.catalog, preferRussian)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (idx % 2 == 0) ThemisColors.Surface else ThemisColors.SurfaceVariant.copy(alpha = 0.45f),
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
                                if (item.priceInDivine != null) {
                                    Row(
                                        modifier = Modifier.width(84.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = Formatters.formatRate(item.priceInDivine),
                                            fontSize = 12.sp,
                                            fontFamily = ThemisMonospaceFont,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.priceInDivine >= 1.0) ThemisColors.Gold else ThemisColors.TextPrimary,
                                            maxLines = 1,
                                        )
                                        CoilItemIcon(
                                            rawId = "divine",
                                            matcher = state.itemMatcher,
                                            catalog = state.catalog,
                                            preferRussian = preferRussian,
                                            sizeDp = 14,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "—",
                                        fontSize = 12.sp,
                                        fontFamily = ThemisMonospaceFont,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.width(84.dp),
                                    )
                                }
                                if (item.priceInChaos != null) {
                                    Row(
                                        modifier = Modifier.width(84.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = Formatters.formatRate(item.priceInChaos),
                                            fontSize = 12.sp,
                                            fontFamily = ThemisMonospaceFont,
                                            color = ThemisColors.TextPrimary,
                                            maxLines = 1,
                                        )
                                        CoilItemIcon(
                                            rawId = "chaos",
                                            matcher = state.itemMatcher,
                                            catalog = state.catalog,
                                            preferRussian = preferRussian,
                                            sizeDp = 14,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "—",
                                        fontSize = 12.sp,
                                        fontFamily = ThemisMonospaceFont,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.width(84.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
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
                    Spacer(Modifier.height(8.dp))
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
            Column(
                modifier = Modifier
                    .weight(1f)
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
                                    value = Formatters.formatCompactCurrency(activeSummary.totalVolumeDivine),
                                    valueColor = ThemisColors.Profit,
                                    iconRawId = "divine",
                                    matcher = state.itemMatcher,
                                    catalog = state.catalog,
                                    preferRussian = preferRussian,
                                )
                                CycleMetaChip(
                                    label = strings.chipMax,
                                    value = Formatters.formatCompactCurrency(activeSummary.maxPriceDivine),
                                    valueColor = ThemisColors.Gold,
                                    iconRawId = "divine",
                                    matcher = state.itemMatcher,
                                    catalog = state.catalog,
                                    preferRussian = preferRussian,
                                )
                                CycleMetaChip(
                                    label = strings.chipAvg,
                                    value = Formatters.formatCompactCurrency(activeSummary.avgPriceChaos),
                                    valueColor = ThemisColors.TextPrimary,
                                    iconRawId = "chaos",
                                    matcher = state.itemMatcher,
                                    catalog = state.catalog,
                                    preferRussian = preferRussian,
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
SortableTableHeader(
                            text = strings.colItem,
                            column = MechanicItemSortColumn.NAME,
                            activeColumn = itemSortColumn,
                            ascending = itemSortAscending,
                            onSort = { toggleSort(MechanicItemSortColumn.NAME) },
                            modifier = Modifier.weight(1f),
                        )
SortableTableHeader(
                            text = strings.colPriceDivine,
                            column = MechanicItemSortColumn.PRICE_DIVINE,
                            activeColumn = itemSortColumn,
                            ascending = itemSortAscending,
                            onSort = { toggleSort(MechanicItemSortColumn.PRICE_DIVINE) },
                            alignEnd = true,
                            modifier = Modifier.width(116.dp),
                        )
SortableTableHeader(
                            text = strings.colPriceChaos,
                            column = MechanicItemSortColumn.PRICE_CHAOS,
                            activeColumn = itemSortColumn,
                            ascending = itemSortAscending,
                            onSort = { toggleSort(MechanicItemSortColumn.PRICE_CHAOS) },
                            alignEnd = true,
                            modifier = Modifier.width(116.dp),
                        )
SortableTableHeader(
                            text = strings.colVolumePer(periodUnit),
                            column = MechanicItemSortColumn.VOLUME,
                            activeColumn = itemSortColumn,
                            ascending = itemSortAscending,
                            onSort = { toggleSort(MechanicItemSortColumn.VOLUME) },
                            alignEnd = true,
                            modifier = Modifier.width(100.dp),
                        )
SortableTableHeader(
                            text = strings.colFee,
                            column = MechanicItemSortColumn.GOLD_FEE,
                            activeColumn = itemSortColumn,
                            ascending = itemSortAscending,
                            onSort = { toggleSort(MechanicItemSortColumn.GOLD_FEE) },
                            alignEnd = true,
                            modifier = Modifier.width(90.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))

                    LazyColumn(
                        state = itemsListState,
                        modifier = Modifier.weight(1f),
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
                                if (item.priceInDivine != null) {
                                    Row(
                                        modifier = Modifier.width(116.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = Formatters.formatRate(item.priceInDivine),
                                            fontSize = 12.sp,
                                            fontFamily = ThemisMonospaceFont,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.priceInDivine >= 1.0) ThemisColors.Gold else ThemisColors.TextPrimary,
                                            maxLines = 1,
                                        )
                                        CoilItemIcon(
                                            rawId = "divine",
                                            matcher = state.itemMatcher,
                                            catalog = state.catalog,
                                            preferRussian = preferRussian,
                                            sizeDp = 14,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "—",
                                        fontSize = 12.sp,
                                        fontFamily = ThemisMonospaceFont,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.width(116.dp),
                                    )
                                }
                                if (item.priceInChaos != null) {
                                    Row(
                                        modifier = Modifier.width(116.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = Formatters.formatRate(item.priceInChaos),
                                            fontSize = 12.sp,
                                            fontFamily = ThemisMonospaceFont,
                                            color = ThemisColors.TextPrimary,
                                            maxLines = 1,
                                        )
                                        CoilItemIcon(
                                            rawId = "chaos",
                                            matcher = state.itemMatcher,
                                            catalog = state.catalog,
                                            preferRussian = preferRussian,
                                            sizeDp = 14,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "—",
                                        fontSize = 12.sp,
                                        fontFamily = ThemisMonospaceFont,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.width(116.dp),
                                    )
                                }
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
    }
}

/** Кликабельный заголовок столбца таблицы: клик выбирает столбец (по убыванию), повторный — меняет направление. */
@Composable
private fun SortableTableHeader(
    text: String,
    column: MechanicItemSortColumn,
    activeColumn: MechanicItemSortColumn,
    ascending: Boolean,
    onSort: () -> Unit,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val active = column == activeColumn
    Row(
        // Без ripple-подсветки: заголовок не должен «заливаться» при клике.
        modifier = modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onSort,
        ),
        horizontalArrangement = if (alignEnd) Arrangement.spacedBy(3.dp, Alignment.End) else Arrangement.spacedBy(3.dp, Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) ThemisColors.Gold else ThemisColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                active && ascending -> "▲"
                active -> "▼"
                else -> "↕"
            },
            fontSize = 9.sp,
            color = if (active) ThemisColors.Gold else ThemisColors.TextSecondary.copy(alpha = 0.55f),
        )
    }
}
