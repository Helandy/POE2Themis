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

internal enum class MechanicItemSortMode(val label: String) {
    PRICE_DIV("По цене"),
    VOLUME("По объёму"),
    GOLD_FEE("По пошлине"),
}

@Composable
internal fun LeagueMechanicsScreen(viewModel: LeagueMechanicsViewModel) {
    val state by viewModel.state.collectAsState()
    val preferRussian = state.preferRussian
    val strings = LocalThemisStrings.current
    val analyzer = remember { AnalyzeLeagueMechanicsUseCase() }
    var sortMode by remember { mutableStateOf(MechanicSortMode.VOLUME_DIV) }
    var itemSortMode by remember { mutableStateOf(MechanicItemSortMode.PRICE_DIV) }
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

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val compactMechanics = maxWidth < ThemisBreakpoints.CompactCategories
            if (compactMechanics) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            } else {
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
    }
}
