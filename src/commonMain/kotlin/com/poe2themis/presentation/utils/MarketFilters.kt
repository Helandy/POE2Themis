package com.poe2themis.presentation.utils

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
import com.poe2themis.presentation.LocalIconAccessor
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont
import com.poe2themis.presentation.theme.ThemisTheme
import com.poe2themis.presentation.util.Formatters
import com.poe2themis.presentation.viewmodel.ThemisScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal fun cycleMatchesCategory(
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

internal enum class MarketViewMode(val label: String) {
    CYCLES("Цепочки"),
    BUY_SELL("Покупка / продажа"),
}

internal enum class QuoteSortMode(val label: String) {
    BY_PROFIT("По развилке %"),
    BY_VOLUME("По объёму"),
}

// iconRawId — короткий id валюты из каталога (alias у ItemNameMatcher),
// по нему CoilItemIcon находит localIcon/imageUrl. У ALL иконки нет.
internal enum class QuoteCurrencyFilter(val label: String, val iconRawId: String? = null) {
    ALL("Все"),
    DIVINE("Divine", iconRawId = "divine"),
    CHAOS("Chaos", iconRawId = "chaos"),
    EXALTED("Exalted", iconRawId = "exalted"),
}

internal fun rawIdMatchesCurrencyFilter(rawId: String, filter: QuoteCurrencyFilter): Boolean {
    if (filter == QuoteCurrencyFilter.ALL) return true
    val seg = rawId.trim().substringAfterLast('/').lowercase()
    return when (filter) {
        QuoteCurrencyFilter.ALL -> true
        QuoteCurrencyFilter.DIVINE -> seg == "divine" || seg == "currencymodvalues"
        QuoteCurrencyFilter.CHAOS -> seg == "chaos" || seg == "currencyrerollrare"
        QuoteCurrencyFilter.EXALTED -> seg == "exalt" || seg == "exalted" || seg == "currencyaddmodtorare"
    }
}

internal fun quoteMatchesCurrencyFilter(quote: PairQuote, filter: QuoteCurrencyFilter): Boolean {
    if (filter == QuoteCurrencyFilter.ALL) return true
    return rawIdMatchesCurrencyFilter(quote.itemCurrency, filter) ||
        rawIdMatchesCurrencyFilter(quote.quoteCurrency, filter)
}

internal fun cycleMatchesCurrencyFilter(cycle: ArbitrageCycle, filter: QuoteCurrencyFilter): Boolean {
    if (filter == QuoteCurrencyFilter.ALL) return true
    return cycle.steps.any { step ->
        rawIdMatchesCurrencyFilter(step.from, filter) || rawIdMatchesCurrencyFilter(step.to, filter)
    }
}

internal fun pairQuoteMatchesCategory(
    quote: PairQuote,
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
