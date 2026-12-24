package com.poe2themis.presentation.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.presentation.viewmodel.ThemisScreen

/**
 * Набор локализованных строк интерфейса (RU / EN).
 */
interface ThemisStrings {
    val isRussian: Boolean
    val languageToggleLabel: String
    val languagePickerTitle: String
    val languagePickerBody: String

    // Navigation
    fun screenTitle(screen: ThemisScreen): String

    // Categories
    val categoriesHeader: String
    fun categoryLabel(category: MarketCategory): String

    // Top summary banner
    fun summaryTitle(league: String): String
    val statusIdle: String
    fun statusSuccess(utcHour: String, filtered: Int, total: Int, modeLabel: String): String
    fun statusError(message: String): String
    fun countdown(formatted: String): String
    val summaryCycles: String
    val summaryBest: String
    val summaryNoCycles: String
    val summarySpread: String
    val summaryAnomalies: String

    // Market screen header & view modes
    val marketTitle: String
    val viewModeCycles: String
    val viewModeBuySell: String
    val windowSubtitle1h: String
    fun windowSubtitle24h(loadedHours: Int): String
    fun rateModeLabel(mode: RateMode): String
    fun rateModeShort(mode: RateMode): String
    fun rateModeHint(mode: RateMode): String
    fun timeWindowLabel(window: TimeWindow): String
    val periodUnit1h: String
    val periodUnit24h: String
    val periodUnitHourShort: String

    // Filter labels
    val filterPeriod: String
    val filterCurrency: String
    val filterCurrencyAll: String
    val filterChain: String
    val filterAll: String
    val filterAny: String
    val filterAnyFee: String
    fun stepCountLabel(steps: Int, count: Int): String
    val filterRating: String
    val filterProfit: String
    val filterSort: String
    val sortBySpreadPct: String
    val sortByVolume: String
    val filterMinVolume: String
    val filterMaxGold: String
    val excludeCurrencies: String
    fun excludedCount(count: Int): String
    val clearAll: String
    val done: String
    val searchByRuEn: String
    val excludedBadge: String
    val excludeAction: String
    val excludeCurrenciesTitle: (Int) -> String

    // Empty states & pagination
    val noCyclesTitle: String
    val noCyclesFilteredBody: String
    fun noCyclesGeneralBody(minProfit: String, minVolume: String): String
    fun showBuySellAction(count: Int): String
    fun showMoreCycles(nextCount: Int, remaining: Int): String
    val noBuySellTitle: String
    val noBuySellBody: String

    // Buy/Sell card
    fun forQuote(quoteName: String): String
    fun buyLabel(is24h: Boolean): String
    fun sellLabel(is24h: Boolean): String
    fun volumePeriodLabel(periodLabel: String, itemVol: String, quoteVol: String): String

    // Cycle card
    val chipVolume: String
    val chipSpread: String
    val chipMultiplier: String
    val chipGoldPerUnit: String
    val goldUnitSuffix: String
    val rangeButton: String
    fun buySellLine(lowFrom: String, lowTo: String, highFrom: String, highTo: String): String
    fun stockLine(lowFrom: String, highFrom: String, lowTo: String, highTo: String): String

    // Step order book dialog
    val wantLabel: String
    val haveLabel: String
    fun directDealsTitle(periodLabel: String): String
    val minBuyLevel: String
    val avgGeomLevel: String
    val maxSellLevel: String
    fun reverseOffersTitle(periodLabel: String): String
    val minLevel: String
    val maxLevel: String
    fun hourlySlicesTitle(count: Int): String
    val hourlySlicesEmpty: String
    val colTime: String
    val colMin: String
    val colMax: String
    val colVolume: String
    val colLevel: String
    val colRate: String
    val colQtyVolume: String
    val orderBookFootnote: String
    val close: String

    // League mechanics screen
    val mechanicsTitle: String
    fun mechanicsSubtitle(periodUnit: String): String
    val mechanicsSortLabel: String
    val mechSortVolumeDiv: String
    val mechSortMaxPrice: String
    val mechSortAvgPrice: String
    val mechItemSortPrice: String
    val mechItemSortVolume: String
    val mechItemSortGoldFee: String
    val mechanicsEmptyTitle: String
    val mechanicsEmptyBody: String
    fun itemsCountSuffix(count: Int): String
    fun turnoverLabel(valStr: String): String
    fun maxPriceLabel(valStr: String): String
    fun avgPriceLabel(chaosStr: String, divStr: String): String
    fun chipTurnover(periodUnit: String): String
    val chipMax: String
    val chipAvg: String
    val chipShown: String
    val searchItemPlaceholder: String
    val tableSortLabel: String
    val colItem: String
    val colPriceDivine: String
    val colPriceChaos: String
    fun colVolumePer(periodUnit: String): String
    val colFee: String

    // Analytics screen
    fun wideSpreadTab(count: Int): String
    fun anomaliesTab(count: Int): String
    val noSpreadsTitle: String
    fun noSpreadsBody(threshold: String): String
    val noAnomaliesTitle: String
    val noAnomaliesBody: String
    fun spreadRowDetails(mid: String, low: String, high: String, volA: String, volB: String): String
    fun anomalyRowDetails(current: String, sampleCount: Int, baseline: String, minVol: String): String

    // History screen
    val searchPairLabel: String
    fun historyRowMeta(mid: String, vol: String): String
    val historyEmptyTitle: String
    val historyEmptyBody: String
    fun historySummary(points: Int, mid: String, volA: String, volB: String): String
    val recentHoursHeader: String
    fun historyHourRow(mid: String, low: String, high: String, vol: String): String
    val chartNeedsTwoSnapshots: String

    // Settings screen
    val settingsTitle: String
    val settingsLeagueLabel: String
    val settingsSelectLeague: String
    val settingsMinVolume: String
    val settingsMinProfit: String
    val settingsMaxCycleLength: String
    val settingsMinSpread: String
    val settingsMinAnomaly: String
    val settingsPollInterval: String
    fun settingsAutoRefresh(minutes: Int): String
    val settingsSaveButton: String
    val settingsSavedNotice: String
}

object RuStrings : ThemisStrings {
    override val isRussian = true
    override val languageToggleLabel = "RU"
    override val languagePickerTitle = "Выберите язык"
    override val languagePickerBody = "Интерфейс и названия предметов. Выбор сохранится в этом браузере."

    override fun screenTitle(screen: ThemisScreen) = when (screen) {
        ThemisScreen.RECOMMENDATIONS -> "Рынок"
        ThemisScreen.LEAGUE_MECHANICS -> "Лиг механики"
        ThemisScreen.ANALYTICS -> "Аномалии и спред"
        ThemisScreen.HISTORY -> "История"
        ThemisScreen.SETTINGS -> "Настройки"
    }

    override val categoriesHeader = "Категории"
    override fun categoryLabel(category: MarketCategory) = category.label

    override fun summaryTitle(league: String) = "Сводка · $league"
    override val statusIdle = "Ожидание первой синхронизации"
    override fun statusSuccess(utcHour: String, filtered: Int, total: Int, modeLabel: String) =
        "Час: $utcHour · пар: $filtered/$total · режим: $modeLabel"
    override fun statusError(message: String) = "Ошибка: $message"
    override fun countdown(formatted: String) = "Автообновление через $formatted"
    override val summaryCycles = "Связок"
    override val summaryBest = "Лучшая"
    override val summaryNoCycles = "Нет циклов"
    override val summarySpread = "Спред"
    override val summaryAnomalies = "Аномалии"

    override val marketTitle = "Рынок"
    override val viewModeCycles = "Цепочки"
    override val viewModeBuySell = "Покупка / продажа"
    override val windowSubtitle1h = "Оценка по последнему завершённому часу · диапазон урезан на 10% с каждой стороны · без комиссии в золоте и живого стакана"
    override fun windowSubtitle24h(loadedHours: Int) =
        "Срезано 10% выбросов (P10/P90) и суммарный объём за 24ч · загружено $loadedHours/24 ч"
    override fun rateModeLabel(mode: RateMode) = mode.label
    override fun rateModeShort(mode: RateMode) = when (mode) {
        RateMode.CONSERVATIVE -> "Худш."
        RateMode.MID -> "Средн."
        RateMode.AGGRESSIVE -> "Лучш."
    }
    override fun rateModeHint(mode: RateMode) = when (mode) {
        RateMode.CONSERVATIVE -> "Худший курс часа — минимум риска (только треугольные связки)"
        RateMode.MID -> "Среднее min/max — баланс (для пары A→B→A всегда 0%)"
        RateMode.AGGRESSIVE -> "Лучший курс со срезом 10% сверху от выбросов — флип спреда A→B→A"
    }
    override fun timeWindowLabel(window: TimeWindow) = window.label
    override val periodUnit1h = "1ч"
    override val periodUnit24h = "24ч"
    override val periodUnitHourShort = "ч"

    override val filterPeriod = "Период"
    override val filterCurrency = "Валюта"
    override val filterCurrencyAll = "Все"
    override val filterChain = "Цепочка"
    override val filterAll = "Все"
    override val filterAny = "Любой"
    override val filterAnyFee = "Любое"
    override fun stepCountLabel(steps: Int, count: Int) = "$steps шага ($count)"
    override val filterRating = "Оценка"
    override val filterProfit = "Профит"
    override val filterSort = "Сортировка"
    override val sortBySpreadPct = "По развилке %"
    override val sortByVolume = "По объёму"
    override val filterMinVolume = "Мин. объём"
    override val filterMaxGold = "Макс. золото"
    override val excludeCurrencies = "Исключить валюты"
    override fun excludedCount(count: Int) = "Исключено: $count"
    override val clearAll = "Сбросить всё"
    override val done = "Готово"
    override val searchByRuEn = "Поиск по RU/EN названию..."
    override val excludedBadge = "Исключено ×"
    override val excludeAction = "Исключить"
    override val excludeCurrenciesTitle: (Int) -> String = { "Исключить валюты ($it)" }

    override val noCyclesTitle = "Прибыльных цепочек не найдено"
    override val noCyclesFilteredBody =
        "По выбранным фильтрам нет связок. Попробуйте другую категорию, режим курса, период или мин. объём."
    override fun noCyclesGeneralBody(minProfit: String, minVolume: String) =
        "Попробуйте снизить минимальный порог прибыли ($minProfit), уменьшить фильтр объёма ($minVolume), включить период 24 часа или переключить режим курса."
    override fun showBuySellAction(count: Int) = "Показать пары покупка / продажа ($count)"
    override fun showMoreCycles(nextCount: Int, remaining: Int) = "Показать ещё ($nextCount из $remaining)"
    override val noBuySellTitle = "Пар покупка / продажа не найдено"
    override val noBuySellBody =
        "По выбранной категории и фильтрам нет ликвидных пар. Попробуйте уменьшить мин. объём, выбрать период 24 часа или сбросить фильтр валюты расчёта."

    override fun forQuote(quoteName: String) = "за $quoteName"
    override fun buyLabel(is24h: Boolean) = if (is24h) "Покупка (P10)" else "Покупка (+10%)"
    override fun sellLabel(is24h: Boolean) = if (is24h) "Продажа (P90)" else "Продажа (−10%)"
    override fun volumePeriodLabel(periodLabel: String, itemVol: String, quoteVol: String) =
        "Объём $periodLabel: $itemVol / $quoteVol"

    override val chipVolume = "Объём"
    override val chipSpread = "Спред"
    override val chipMultiplier = "Множитель"
    override val chipGoldPerUnit = "Золото (1 ед.)"
    override val goldUnitSuffix = "зол."
    override val rangeButton = "Вилка ▾"
    override fun buySellLine(lowFrom: String, lowTo: String, highFrom: String, highTo: String) =
        "Покупка: $lowFrom : $lowTo  ·  Продажа: $highFrom : $highTo"
    override fun stockLine(lowFrom: String, highFrom: String, lowTo: String, highTo: String) =
        "Сток: $lowFrom–$highFrom / $lowTo–$highTo"

    override val wantLabel = "Хочу"
    override val haveLabel = "Имею"
    override fun directDealsTitle(periodLabel: String) = "Доступные сделки (прямой курс · $periodLabel)"
    override val minBuyLevel = "Мин. (покупка)"
    override val avgGeomLevel = "Средн. (геом.)"
    override val maxSellLevel = "Макс. (продажа)"
    override fun reverseOffersTitle(periodLabel: String) = "Конкурентные предложения (обратный курс · $periodLabel)"
    override val minLevel = "Мин."
    override val maxLevel = "Макс."
    override fun hourlySlicesTitle(count: Int) = "Почасовые срезы из истории (последние $count ч)"
    override val hourlySlicesEmpty = "Для этой пары пока нет сохранённых почасовых срезов в локальной базе."
    override val colTime = "Время"
    override val colMin = "Мин."
    override val colMax = "Макс."
    override val colVolume = "Объём"
    override val colLevel = "Уровень"
    override val colRate = "Курс"
    override val colQtyVolume = "Кол-во / Объём"
    override val orderBookFootnote = "GGG API не отдаёт живой стакан заявок — показаны почасовые агрегаты и история."
    override val close = "Закрыть"

    override val mechanicsTitle = "Самые выгодные лиг механики"
    override fun mechanicsSubtitle(periodUnit: String) =
        "Оценка по курсу Divine / Chaos за $periodUnit · рейтинг по обороту, макс. или средней цене"
    override val mechanicsSortLabel = "Рейтинг"
    override val mechSortVolumeDiv = "Оборот (Div)"
    override val mechSortMaxPrice = "Макс. цена"
    override val mechSortAvgPrice = "Средн. цена"
    override val mechItemSortPrice = "По цене"
    override val mechItemSortVolume = "По объёму"
    override val mechItemSortGoldFee = "По пошлине"
    override val mechanicsEmptyTitle = "Нет данных по лиг механикам"
    override val mechanicsEmptyBody =
        "Дождитесь загрузки снимка рынка с парой Divine / Chaos, чтобы рассчитать стоимость валют."
    override fun itemsCountSuffix(count: Int) = "$count шт."
    override fun turnoverLabel(valStr: String) = "Оборот: $valStr div"
    override fun maxPriceLabel(valStr: String) = "Макс: $valStr div"
    override fun avgPriceLabel(chaosStr: String, divStr: String) = "Средн.: $chaosStr c ($divStr div)"
    override fun chipTurnover(periodUnit: String) = "Оборот ($periodUnit)"
    override val chipMax = "Макс."
    override val chipAvg = "Средн."
    override val chipShown = "Показано"
    override val searchItemPlaceholder = "Поиск предмета..."
    override val tableSortLabel = "Таблица"
    override val colItem = "Предмет"
    override val colPriceDivine = "Цена (Divine)"
    override val colPriceChaos = "Цена (Chaos)"
    override fun colVolumePer(periodUnit: String) = "Объём / $periodUnit"
    override val colFee = "Пошлина"

    override fun wideSpreadTab(count: Int) = "Широкий спред ($count)"
    override fun anomaliesTab(count: Int) = "Ценовые аномалии ($count)"
    override val noSpreadsTitle = "Пар с широким спредом нет"
    override fun noSpreadsBody(threshold: String) = "Нет ликвидных пар со спредом выше $threshold."
    override val noAnomaliesTitle = "Ценовых аномалий пока не обнаружено"
    override val noAnomaliesBody =
        "Для сравнения с медианой нужно минимум 2 завершённых часа в локальной истории."
    override fun spreadRowDetails(mid: String, low: String, high: String, volA: String, volB: String) =
        "Средн.: $mid · Мин/Макс: $low — $high · Объём: $volA / $volB"
    override fun anomalyRowDetails(current: String, sampleCount: Int, baseline: String, minVol: String) =
        "Текущий: $current · Медиана (${sampleCount}ч): $baseline · Объём: $minVol"

    override val searchPairLabel = "Поиск пары"
    override fun historyRowMeta(mid: String, vol: String) = "Средн.: $mid · Объём: $vol"
    override val historyEmptyTitle = "История пары пуста"
    override val historyEmptyBody = "Выберите пару слева или выполните синхронизацию."
    override fun historySummary(points: Int, mid: String, volA: String, volB: String) =
        "Точек: $points · Посл. средн.: $mid · Объём: $volA / $volB"
    override val recentHoursHeader = "Последние часы"
    override fun historyHourRow(mid: String, low: String, high: String, vol: String) =
        "Средн.: $mid ($low–$high) · Объём: $vol"
    override val chartNeedsTwoSnapshots = "Нужно минимум 2 часовых снимка для графика"

    override val settingsTitle = "Настройки мониторинга"
    override val settingsLeagueLabel = "Лига (из API)"
    override val settingsSelectLeague = "Выберите лигу"
    override val settingsMinVolume = "Мин. объём пары"
    override val settingsMinProfit = "Мин. прибыль %"
    override val settingsMaxCycleLength = "Макс. длина цикла"
    override val settingsMinSpread = "Порог спреда %"
    override val settingsMinAnomaly = "Порог аномалии %"
    override val settingsPollInterval = "Интервал опроса (мин)"
    override fun settingsAutoRefresh(minutes: Int) =
        "Автоопрос каждые $minutes мин (только пока приложение запущено)"
    override val settingsSaveButton = "Сохранить и пересчитать"
    override val settingsSavedNotice = "Сохранено"
}

object EnStrings : ThemisStrings {
    override val isRussian = false
    override val languageToggleLabel = "EN"
    override val languagePickerTitle = "Choose language"
    override val languagePickerBody = "Interface and item names. Your choice will be remembered in this browser."

    override fun screenTitle(screen: ThemisScreen) = when (screen) {
        ThemisScreen.RECOMMENDATIONS -> "Market"
        ThemisScreen.LEAGUE_MECHANICS -> "Mechanics"
        ThemisScreen.ANALYTICS -> "Spreads & Anomalies"
        ThemisScreen.HISTORY -> "History"
        ThemisScreen.SETTINGS -> "Settings"
    }

    override val categoriesHeader = "Categories"
    override fun categoryLabel(category: MarketCategory) = when (category) {
        MarketCategory.ALL -> "All"
        MarketCategory.CURRENCY -> "Currency"
        MarketCategory.ESSENCE -> "Essences"
        MarketCategory.DELIRIUM -> "Delirium"
        MarketCategory.BREACH -> "Breach"
        MarketCategory.ABYSS -> "Abyss"
        MarketCategory.TEMPLE -> "Temple of Atziri"
        MarketCategory.FRAGMENTS -> "Fragments"
        MarketCategory.RUNES -> "Runes"
        MarketCategory.RITUAL -> "Ritual"
        MarketCategory.SOUL_CORES -> "Soul Cores"
        MarketCategory.IDOLS -> "Idols"
        MarketCategory.UNCUT_GEMS -> "Uncut Gems"
        MarketCategory.EXPEDITION -> "Expedition"
        MarketCategory.GEMS -> "Gems"
        MarketCategory.CONQUERORS -> "Conquerors"
    }

    override fun summaryTitle(league: String) = "Summary · $league"
    override val statusIdle = "Waiting for initial sync"
    override fun statusSuccess(utcHour: String, filtered: Int, total: Int, modeLabel: String) =
        "Hour: $utcHour · pairs: $filtered/$total · mode: $modeLabel"
    override fun statusError(message: String) = "Error: $message"
    override fun countdown(formatted: String) = "Auto-refresh in $formatted"
    override val summaryCycles = "Cycles"
    override val summaryBest = "Best"
    override val summaryNoCycles = "No cycles"
    override val summarySpread = "Spread"
    override val summaryAnomalies = "Anomalies"

    override val marketTitle = "Market"
    override val viewModeCycles = "Cycles"
    override val viewModeBuySell = "Buy / Sell"
    override val windowSubtitle1h = "Based on the last completed hour · range trimmed by 10% on each side · excludes gold fee and live order book"
    override fun windowSubtitle24h(loadedHours: Int) =
        "10% outliers trimmed (P10/P90) and 24h volume · loaded $loadedHours/24 h"
    override fun rateModeLabel(mode: RateMode) = when (mode) {
        RateMode.CONSERVATIVE -> "Conservative"
        RateMode.MID -> "Mid"
        RateMode.AGGRESSIVE -> "Aggressive"
    }
    override fun rateModeShort(mode: RateMode) = when (mode) {
        RateMode.CONSERVATIVE -> "Low"
        RateMode.MID -> "Mid"
        RateMode.AGGRESSIVE -> "High"
    }
    override fun rateModeHint(mode: RateMode) = when (mode) {
        RateMode.CONSERVATIVE -> "Worst hourly rate — lowest risk (triangular cycles only)"
        RateMode.MID -> "Geometric mean of min/max — balanced (A→B→A is always 0%)"
        RateMode.AGGRESSIVE -> "Best rate with top 10% outlier trim — A→B→A spread flips"
    }
    override fun timeWindowLabel(window: TimeWindow) = when (window) {
        TimeWindow.HOUR_1 -> "1 hour"
        TimeWindow.HOURS_24 -> "24 hours"
    }
    override val periodUnit1h = "1h"
    override val periodUnit24h = "24h"
    override val periodUnitHourShort = "h"

    override val filterPeriod = "Period"
    override val filterCurrency = "Currency"
    override val filterCurrencyAll = "All"
    override val filterChain = "Chain"
    override val filterAll = "All"
    override val filterAny = "Any"
    override val filterAnyFee = "Any"
    override fun stepCountLabel(steps: Int, count: Int) = "$steps steps ($count)"
    override val filterRating = "Mode"
    override val filterProfit = "Profit"
    override val filterSort = "Sort"
    override val sortBySpreadPct = "By spread %"
    override val sortByVolume = "By volume"
    override val filterMinVolume = "Min volume"
    override val filterMaxGold = "Max gold"
    override val excludeCurrencies = "Exclude currencies"
    override fun excludedCount(count: Int) = "Excluded: $count"
    override val clearAll = "Clear all"
    override val done = "Done"
    override val searchByRuEn = "Search by RU/EN name..."
    override val excludedBadge = "Excluded ×"
    override val excludeAction = "Exclude"
    override val excludeCurrenciesTitle: (Int) -> String = { "Exclude currencies ($it)" }

    override val noCyclesTitle = "No profitable cycles found"
    override val noCyclesFilteredBody =
        "No cycles match the selected filters. Try another category, rate mode, period, or min volume."
    override fun noCyclesGeneralBody(minProfit: String, minVolume: String) =
        "Try lowering minimum profit ($minProfit), reducing min volume ($minVolume), switching to 24 hours, or changing the rate mode."
    override fun showBuySellAction(count: Int) = "Show Buy / Sell pairs ($count)"
    override fun showMoreCycles(nextCount: Int, remaining: Int) = "Show more ($nextCount of $remaining)"
    override val noBuySellTitle = "No Buy / Sell pairs found"
    override val noBuySellBody =
        "No liquid pairs match the selected category and filters. Try lowering min volume, selecting 24 hours, or resetting the quote currency filter."

    override fun forQuote(quoteName: String) = "for $quoteName"
    override fun buyLabel(is24h: Boolean) = if (is24h) "Buy (P10)" else "Buy (+10%)"
    override fun sellLabel(is24h: Boolean) = if (is24h) "Sell (P90)" else "Sell (−10%)"
    override fun volumePeriodLabel(periodLabel: String, itemVol: String, quoteVol: String) =
        "Volume $periodLabel: $itemVol / $quoteVol"

    override val chipVolume = "Volume"
    override val chipSpread = "Spread"
    override val chipMultiplier = "Multiplier"
    override val chipGoldPerUnit = "Gold (1 unit)"
    override val goldUnitSuffix = "g"
    override val rangeButton = "Range ▾"
    override fun buySellLine(lowFrom: String, lowTo: String, highFrom: String, highTo: String) =
        "Buy: $lowFrom : $lowTo  ·  Sell: $highFrom : $highTo"
    override fun stockLine(lowFrom: String, highFrom: String, lowTo: String, highTo: String) =
        "Stock: $lowFrom–$highFrom / $lowTo–$highTo"

    override val wantLabel = "Want"
    override val haveLabel = "Have"
    override fun directDealsTitle(periodLabel: String) = "Available trades (direct rate · $periodLabel)"
    override val minBuyLevel = "Min (buy)"
    override val avgGeomLevel = "Avg (geom.)"
    override val maxSellLevel = "Max (sell)"
    override fun reverseOffersTitle(periodLabel: String) = "Competing offers (reverse rate · $periodLabel)"
    override val minLevel = "Min"
    override val maxLevel = "Max"
    override fun hourlySlicesTitle(count: Int) = "Hourly history snapshots (last $count h)"
    override val hourlySlicesEmpty = "No hourly snapshots saved locally for this pair yet."
    override val colTime = "Time"
    override val colMin = "Min"
    override val colMax = "Max"
    override val colVolume = "Volume"
    override val colLevel = "Level"
    override val colRate = "Rate"
    override val colQtyVolume = "Qty / Volume"
    override val orderBookFootnote = "GGG API does not provide a live order book — hourly aggregates and history are shown."
    override val close = "Close"

    override val mechanicsTitle = "Most profitable league mechanics"
    override fun mechanicsSubtitle(periodUnit: String) =
        "Valued via Divine / Chaos rate over $periodUnit · ranked by turnover, max, or average price"
    override val mechanicsSortLabel = "Rank by"
    override val mechSortVolumeDiv = "Turnover (Div)"
    override val mechSortMaxPrice = "Max price"
    override val mechSortAvgPrice = "Avg price"
    override val mechItemSortPrice = "By price"
    override val mechItemSortVolume = "By volume"
    override val mechItemSortGoldFee = "By fee"
    override val mechanicsEmptyTitle = "No league mechanics data"
    override val mechanicsEmptyBody =
        "Wait for a market snapshot containing Divine / Chaos to calculate item values."
    override fun itemsCountSuffix(count: Int) = "$count items"
    override fun turnoverLabel(valStr: String) = "Turnover: $valStr div"
    override fun maxPriceLabel(valStr: String) = "Max: $valStr div"
    override fun avgPriceLabel(chaosStr: String, divStr: String) = "Avg: $chaosStr c ($divStr div)"
    override fun chipTurnover(periodUnit: String) = "Turnover ($periodUnit)"
    override val chipMax = "Max"
    override val chipAvg = "Avg"
    override val chipShown = "Shown"
    override val searchItemPlaceholder = "Search item..."
    override val tableSortLabel = "Sort"
    override val colItem = "Item"
    override val colPriceDivine = "Price (Divine)"
    override val colPriceChaos = "Price (Chaos)"
    override fun colVolumePer(periodUnit: String) = "Volume / $periodUnit"
    override val colFee = "Fee"

    override fun wideSpreadTab(count: Int) = "Wide spread ($count)"
    override fun anomaliesTab(count: Int) = "Price anomalies ($count)"
    override val noSpreadsTitle = "No wide-spread pairs"
    override fun noSpreadsBody(threshold: String) = "No liquid pairs with spread above $threshold."
    override val noAnomaliesTitle = "No price anomalies detected yet"
    override val noAnomaliesBody =
        "At least 2 completed hours in local history are needed to compute the median baseline."
    override fun spreadRowDetails(mid: String, low: String, high: String, volA: String, volB: String) =
        "Mid: $mid · Min/Max: $low — $high · Vol: $volA / $volB"
    override fun anomalyRowDetails(current: String, sampleCount: Int, baseline: String, minVol: String) =
        "Current: $current · Median (${sampleCount}h): $baseline · Vol: $minVol"

    override val searchPairLabel = "Search pair"
    override fun historyRowMeta(mid: String, vol: String) = "Mid: $mid · Vol: $vol"
    override val historyEmptyTitle = "Pair history is empty"
    override val historyEmptyBody = "Select a pair on the left or run a sync."
    override fun historySummary(points: Int, mid: String, volA: String, volB: String) =
        "Points: $points · Last mid: $mid · Vol: $volA / $volB"
    override val recentHoursHeader = "Recent hours"
    override fun historyHourRow(mid: String, low: String, high: String, vol: String) =
        "Mid: $mid ($low–$high) · Vol: $vol"
    override val chartNeedsTwoSnapshots = "At least 2 hourly snapshots are required for the chart"

    override val settingsTitle = "Monitoring settings"
    override val settingsLeagueLabel = "League (from API)"
    override val settingsSelectLeague = "Select league"
    override val settingsMinVolume = "Min pair volume"
    override val settingsMinProfit = "Min profit %"
    override val settingsMaxCycleLength = "Max cycle length"
    override val settingsMinSpread = "Spread threshold %"
    override val settingsMinAnomaly = "Anomaly threshold %"
    override val settingsPollInterval = "Poll interval (min)"
    override fun settingsAutoRefresh(minutes: Int) =
        "Auto-refresh every $minutes min (only while app is open)"
    override val settingsSaveButton = "Save and recalculate"
    override val settingsSavedNotice = "Saved"
}

val LocalThemisStrings = staticCompositionLocalOf<ThemisStrings> { RuStrings }
