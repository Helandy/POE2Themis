package com.poe2themis.presentation.recommendations.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import com.poe2themis.presentation.components.*
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.recommendations.components.*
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
internal fun CycleCard(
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

                val stepInteraction = remember(step) { MutableInteractionSource() }
                val stepHovered by stepInteraction.collectIsHoveredAsState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (stepHovered) ThemisColors.Hover else ThemisColors.Background)
                        .border(1.dp, if (stepHovered) ThemisColors.GoldMuted else ThemisColors.Border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .clickable(interactionSource = stepInteraction, indication = null) { onStepClick(step) }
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

                        // Ratio (fluid share of the row, single line)
                        Row(
                            modifier = Modifier.weight(1.2f),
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
                            modifier = Modifier.weight(1f),
                        )

                        // Spread (single line!)
                        Text(
                            text = Formatters.formatPercent(step.spreadPercent),
                            fontSize = 12.sp,
                            color = ThemisColors.Warning,
                            fontFamily = ThemisMonospaceFont,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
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
                            modifier = Modifier.weight(1.3f),
                        )

                        Text(
                            text = strings.rangeButton,
                            fontSize = 11.sp,
                            color = ThemisColors.GoldMuted,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(0.8f),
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
