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
import com.poe2themis.domain.analytics.LeagueMechanicsAnalyzer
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

internal fun volumeColor(volume: Long): Color = when {
    volume < 50L -> ThemisColors.Danger
    volume < 150L -> ThemisColors.Warning
    else -> ThemisColors.Profit
}

internal data class BadgeStyle(val symbol: String, val bg: Color, val fg: Color)

internal fun categoryBadgeStyle(category: MarketCategory): BadgeStyle = when (category) {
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
