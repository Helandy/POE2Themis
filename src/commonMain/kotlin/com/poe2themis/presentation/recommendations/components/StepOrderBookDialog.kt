package com.poe2themis.presentation.recommendations.components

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
import androidx.compose.foundation.layout.widthIn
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
internal fun StepOrderBookDialog(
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
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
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
