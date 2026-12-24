package com.poe2themis.domain.model


/** Нормализованная котировка пары валют (покупка/продажа) для экрана «Рынок». */

data class PairQuoteView(
    val entry: MarketEntry,
    val itemCurrency: String,
    val quoteCurrency: String,
    val buyPrice: Double,
    val sellPrice: Double,
    val profitPercent: Double,
    val absoluteDiff: Double,
    val itemVolume: Long,
    val quoteVolume: Long,
)
