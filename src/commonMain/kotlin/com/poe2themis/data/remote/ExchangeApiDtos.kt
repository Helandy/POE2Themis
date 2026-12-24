package com.poe2themis.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Манифест предсобранных часовых снимков рынка, публикуемый в `data/manifest.json` на GitHub Pages.
 *
 * @property generatedAt Unix-время (секунды, UTC) формирования манифеста скриптом обновления.
 * @property latestTimestamp Unix-время (секунды, UTC) последнего доступного завершённого часа.
 * @property timestamps Отсортированный список Unix-меток доступных часовых файлов `data/hours/<ts>.json`.
 * @property leagues Список уникальных названий лиг, обнаруженных в снимках.
 */
@Serializable
data class MarketDataManifestDto(
    val generatedAt: Long = 0L,
    val latestTimestamp: Long = 0L,
    val timestamps: List<Long> = emptyList(),
    val leagues: List<String> = emptyList(),
)

/**
 * Компактный транспортный снимок одного завершённого часа для раздачи через GitHub Pages.
 * Названия лиг и идентификаторы валют вынесены в справочники [leagues] и [currencies].
 *
 * @property timestamp Unix-время (секунды, UTC) границы завершённого часа.
 * @property leagues Таблица имён лиг, на которую ссылается поле `l` записей [entries].
 * @property currencies Таблица внутренних идентификаторов валют GGG, на которую ссылаются поля `a` и `b`.
 * @property entries Список сжатых записей рыночных пар за этот час.
 */
@Serializable
data class CompactHourSnapshotDto(
    val timestamp: Long = 0L,
    val leagues: List<String> = emptyList(),
    val currencies: List<String> = emptyList(),
    val entries: List<CompactMarketDto> = emptyList(),
)

/**
 * Компактная транспортная запись одной торговой пары внутри [CompactHourSnapshotDto].
 *
 * @property l Индекс лиги в [CompactHourSnapshotDto.leagues].
 * @property a Индекс первой валюты пары в [CompactHourSnapshotDto.currencies].
 * @property b Индекс второй валюты пары в [CompactHourSnapshotDto.currencies].
 * @property id Явный идентификатор рынка GGG; `null`, если совпадает с `"<currencyA>|<currencyB>"`.
 * @property va Проторгованный объём первой валюты за час.
 * @property vb Проторгованный объём второй валюты за час.
 * @property lsa Нижняя граница остатка заявок первой валюты.
 * @property lsb Нижняя граница остатка заявок второй валюты.
 * @property hsa Верхняя граница остатка заявок первой валюты.
 * @property hsb Верхняя граница остатка заявок второй валюты.
 * @property lra Числовая составляющая первой валюты в `lowest_ratio` GGG.
 * @property lrb Числовая составляющая второй валюты в `lowest_ratio` GGG.
 * @property hra Числовая составляющая первой валюты в `highest_ratio` GGG.
 * @property hrb Числовая составляющая второй валюты в `highest_ratio` GGG.
 */
@Serializable
data class CompactMarketDto(
    val l: Int,
    val a: Int,
    val b: Int,
    val id: String? = null,
    val va: Long = 0L,
    val vb: Long = 0L,
    val lsa: Long = 0L,
    val lsb: Long = 0L,
    val hsa: Long = 0L,
    val hsb: Long = 0L,
    val lra: Double = 0.0,
    val lrb: Double = 0.0,
    val hra: Double = 0.0,
    val hrb: Double = 0.0,
)

/**
 * Сырой ответ GGG Currency Exchange API за один завершённый UTC-час.
 *
 * @property nextChangeId Unix-время следующего доступного часа; равно запрошенному часу при достижении конца истории.
 * @property markets Список сырых записей торговых пар.
 */
@Serializable
data class CurrencyExchangeResponseDto(
    @SerialName("next_change_id") val nextChangeId: Long = 0L,
    val markets: List<MarketEntryDto> = emptyList(),
)

/**
 * Сырая запись одной торговой пары из GGG Currency Exchange API.
 *
 * @property league Название лиги (например, `"Conquerors of Wraeclast"`).
 * @property marketId Уникальный идентификатор рынка.
 * @property marketPair Пара внутренних идентификаторов валют `[currencyA, currencyB]`.
 * @property volumeTraded Карта проторгованных объёмов по идентификаторам валют.
 * @property lowestStock Карта минимальных остатков по идентификаторам валют.
 * @property highestStock Карта максимальных остатков по идентификаторам валют.
 * @property lowestRatio Карта пропорций для нижней границы курса за час.
 * @property highestRatio Карта пропорций для верхней границы курса за час.
 */
@Serializable
data class MarketEntryDto(
    val league: String = "",
    @SerialName("market_id") val marketId: String = "",
    @SerialName("market_pair") val marketPair: List<String> = emptyList(),
    @SerialName("volume_traded") val volumeTraded: Map<String, Long> = emptyMap(),
    @SerialName("lowest_stock") val lowestStock: Map<String, Long> = emptyMap(),
    @SerialName("highest_stock") val highestStock: Map<String, Long> = emptyMap(),
    @SerialName("lowest_ratio") val lowestRatio: Map<String, Double> = emptyMap(),
    @SerialName("highest_ratio") val highestRatio: Map<String, Double> = emptyMap(),
)
