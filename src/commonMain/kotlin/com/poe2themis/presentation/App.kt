package com.poe2themis.presentation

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
import androidx.compose.material3.NavigationRailItemColors
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel as lifecycleViewModel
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
import com.poe2themis.presentation.i18n.EnStrings
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.i18n.RuStrings
import com.poe2themis.presentation.theme.ThemisBreakpoints
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont
import com.poe2themis.presentation.theme.ThemisTheme
import com.poe2themis.presentation.util.Formatters
import com.poe2themis.presentation.viewmodel.ThemisContract
import com.poe2themis.presentation.viewmodel.ThemisScreen
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import com.poe2themis.scheduler.DashboardState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.poe2themis.presentation.components.*
import com.poe2themis.presentation.utils.*
import com.poe2themis.presentation.analytics.AnalyticsScreen
import com.poe2themis.presentation.analytics.AnalyticsViewModel
import com.poe2themis.presentation.history.HistoryScreen
import com.poe2themis.presentation.history.HistoryViewModel
import com.poe2themis.presentation.leagueMechanics.LeagueMechanicsScreen
import com.poe2themis.presentation.leagueMechanics.LeagueMechanicsViewModel
import com.poe2themis.presentation.recommendations.RecommendationsScreen
import com.poe2themis.presentation.recommendations.RecommendationsViewModel
import com.poe2themis.presentation.settings.SettingsScreen
import com.poe2themis.presentation.settings.SettingsViewModel

internal class IconAccessor(
    val icons: StateFlow<Map<String, ImageBitmap>>,
    val request: (String) -> Unit,
)

internal val LocalIconAccessor = staticCompositionLocalOf<IconAccessor?> { null }

@Composable
fun Poe2ThemisApp(viewModel: ThemisViewModel) {
    val uiState by viewModel.state.collectAsState()
    val state = uiState.dashboard
    val currentScreen = uiState.currentScreen
    val preferRussian = uiState.preferRussian
    val iconAccessor = remember(viewModel) {
        IconAccessor(
            icons = viewModel.icons,
            request = { viewModel.setEvent(ThemisContract.Event.RequestIcon(it)) },
        )
    }

    val strings = if (preferRussian) RuStrings else EnStrings
    CompositionLocalProvider(
        LocalIconAccessor provides iconAccessor,
        LocalThemisStrings provides strings,
    ) {
    ThemisTheme {
        @Composable
        fun Content(
            modifier: Modifier = Modifier,
            scrollBannerWithContent: Boolean = false,
        ) {
            val summaryBanner: @Composable () -> Unit = {
                TopSummaryBanner(
                    state = state,
                    nowEpochSecondsFlow = viewModel.nowEpochSeconds,
                    preferRussian = preferRussian,
                    onOpenRecommendations = { viewModel.setEvent(ThemisContract.Event.SelectScreen(ThemisScreen.RECOMMENDATIONS)) },
                )
            }
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .widthIn(max = 1680.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (!scrollBannerWithContent) {
                    summaryBanner()
                    Spacer(Modifier.height(10.dp))
                }

                val topBanner = if (scrollBannerWithContent) summaryBanner else null
                val recommendationsViewModel: RecommendationsViewModel =
                    lifecycleViewModel(factory = RecommendationsViewModel.factory(viewModel))
                val leagueMechanicsViewModel: LeagueMechanicsViewModel =
                    lifecycleViewModel(factory = LeagueMechanicsViewModel.factory(viewModel))
                val analyticsViewModel: AnalyticsViewModel =
                    lifecycleViewModel(factory = AnalyticsViewModel.factory(viewModel))
                val historyViewModel: HistoryViewModel =
                    lifecycleViewModel(factory = HistoryViewModel.factory(viewModel))
                val settingsViewModel: SettingsViewModel =
                    lifecycleViewModel(factory = SettingsViewModel.factory(viewModel))
                when (currentScreen) {
                    ThemisScreen.RECOMMENDATIONS -> RecommendationsScreen(recommendationsViewModel, topBanner = topBanner)
                    ThemisScreen.LEAGUE_MECHANICS -> LeagueMechanicsScreen(leagueMechanicsViewModel, topBanner = topBanner)
                    ThemisScreen.ANALYTICS -> AnalyticsScreen(analyticsViewModel, topBanner = topBanner)
                    ThemisScreen.HISTORY -> HistoryScreen(historyViewModel, topBanner = topBanner)
                    ThemisScreen.SETTINGS -> SettingsScreen(settingsViewModel, topBanner = topBanner)
                }
            }

        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ThemisColors.Background,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                if (maxWidth >= ThemisBreakpoints.CompactNav) {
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
                        onClick = { viewModel.setEvent(ThemisContract.Event.SelectScreen(screen)) },
                        modifier = Modifier.testTag("nav_${screen.name.lowercase()}"),
                            colors = NavigationRailItemColors(
                                selectedIconColor = ThemisColors.Gold,
                                selectedTextColor = ThemisColors.Gold,
                                selectedIndicatorColor = ThemisColors.Gold.copy(alpha = 0.18f),
                                unselectedIconColor = ThemisColors.TextSecondary,
                                unselectedTextColor = ThemisColors.TextSecondary,
                                disabledIconColor = ThemisColors.TextSecondary,
                                disabledTextColor = ThemisColors.TextSecondary,
                            ),
                        icon = {
                            ScreenIcon(
                                screen = screen,
                                color = if (currentScreen == screen) ThemisColors.Gold else ThemisColors.TextSecondary,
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
                Spacer(Modifier.weight(1f))
                HorizontalDivider(color = ThemisColors.Border)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = strings.languageToggleLabel,
                    fontSize = 10.sp,
                    color = ThemisColors.TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                CompactPillToggle(
                    text = "RU",
                    selected = preferRussian,
                    onClick = { viewModel.setEvent(ThemisContract.Event.SetLanguage(preferRussian = true)) },
                )
                Spacer(Modifier.height(4.dp))
                CompactPillToggle(
                    text = "EN",
                    selected = !preferRussian,
                    onClick = { viewModel.setEvent(ThemisContract.Event.SetLanguage(preferRussian = false)) },
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        Content()
            }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Верхний ряд: логотип и язык — не сжимают навигацию.
                        Row(
                            modifier = Modifier.fillMaxWidth().background(ThemisColors.Surface).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppLogo(sizeDp = 30)
                            Text(text = "THEMIS", color = ThemisColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.5.sp)
                            Spacer(Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                CompactPillToggle(
                                    text = "RU",
                                    selected = preferRussian,
                                    onClick = { viewModel.setEvent(ThemisContract.Event.SetLanguage(preferRussian = true)) },
                                )
                                CompactPillToggle(
                                    text = "EN",
                                    selected = !preferRussian,
                                    onClick = { viewModel.setEvent(ThemisContract.Event.SetLanguage(preferRussian = false)) },
                                )
                            }
                        }
                        // Второй ряд: навигация на всю ширину и прокручивается
                        // горизонтально свайпом, подписи не обрезаются.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ThemisColors.Surface)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ThemisScreen.entries.forEach { screen ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (currentScreen == screen) ThemisColors.Gold.copy(alpha = 0.18f) else ThemisColors.SurfaceVariant)
                                        .border(1.dp, if (currentScreen == screen) ThemisColors.GoldMuted else ThemisColors.Border, RoundedCornerShape(6.dp))
                                        .testTag("nav_${screen.name.lowercase()}")
                                        .clickable { viewModel.setEvent(ThemisContract.Event.SelectScreen(screen)) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ScreenIcon(
                                        screen = screen,
                                        color = if (currentScreen == screen) ThemisColors.Gold else ThemisColors.TextSecondary,
                                        sizeDp = 18,
                                    )
                                    Text(
                                        text = strings.screenTitle(screen),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (currentScreen == screen) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (currentScreen == screen) ThemisColors.Gold else ThemisColors.TextPrimary,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = ThemisColors.Border)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                            Content(scrollBannerWithContent = true)
                        }
                    }
                }
                        }
            if (!uiState.languageChosen) {
                LanguagePickerDialog(
                    initialPreferRussian = preferRussian,
                    onSelect = { viewModel.setEvent(ThemisContract.Event.SetLanguage(it)) },
                )
            }
        }
    }
    }
}
