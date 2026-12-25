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
internal fun PairBuySellCard(
    quote: PairQuote,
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
                text = strings.buyLabel,
                fontSize = 10.sp,
                color = ThemisColors.TextSecondary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = Formatters.formatRate(quote.buyPrice),
                    fontSize = 12.sp,
                    fontFamily = ThemisMonospaceFont,
                    fontWeight = FontWeight.Medium,
                    color = ThemisColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CoilItemIcon(
                    rawId = quote.quoteCurrency,
                    matcher = matcher,
                    catalog = catalog,
                    preferRussian = preferRussian,
                    sizeDp = 16,
                )
            }
            ReciprocalPriceRow(
                price = quote.buyPrice,
                itemCurrency = quote.itemCurrency,
                quoteCurrency = quote.quoteCurrency,
                matcher = matcher,
                catalog = catalog,
                preferRussian = preferRussian,
            )
        }

        // Sell price (trimmed)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.sellLabel,
                fontSize = 10.sp,
                color = ThemisColors.TextSecondary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = Formatters.formatRate(quote.sellPrice),
                    fontSize = 12.sp,
                    fontFamily = ThemisMonospaceFont,
                    fontWeight = FontWeight.Medium,
                    color = ThemisColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CoilItemIcon(
                    rawId = quote.quoteCurrency,
                    matcher = matcher,
                    catalog = catalog,
                    preferRussian = preferRussian,
                    sizeDp = 16,
                )
            }
            ReciprocalPriceRow(
                price = quote.sellPrice,
                itemCurrency = quote.itemCurrency,
                quoteCurrency = quote.quoteCurrency,
                matcher = matcher,
                catalog = catalog,
                preferRussian = preferRussian,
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

/** Обратная котировка: сколько товара можно купить на 1 сферу квоты (`1 [квота] = X [товар]`). */
@Composable
private fun ReciprocalPriceRow(
    price: Double,
    itemCurrency: String,
    quoteCurrency: String,
    matcher: ItemNameMatcher,
    catalog: PoeNinjaCatalog,
    preferRussian: Boolean,
) {
    if (!price.isFinite() || price <= 0.0) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "1",
            fontSize = 11.sp,
            fontFamily = ThemisMonospaceFont,
            color = ThemisColors.TextSecondary,
        )
        CoilItemIcon(
            rawId = quoteCurrency,
            matcher = matcher,
            catalog = catalog,
            preferRussian = preferRussian,
            sizeDp = 14,
        )
        Text(
            text = "=",
            fontSize = 11.sp,
            color = ThemisColors.TextSecondary,
        )
        Text(
            text = Formatters.formatRate(1.0 / price),
            fontSize = 11.sp,
            fontFamily = ThemisMonospaceFont,
            color = ThemisColors.TextSecondary,
        )
        CoilItemIcon(
            rawId = itemCurrency,
            matcher = matcher,
            catalog = catalog,
            preferRussian = preferRussian,
            sizeDp = 14,
        )
    }
}
