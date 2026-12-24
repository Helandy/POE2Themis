package com.poe2themis.domain.model


/** Часовой снимок рынка лиги: все пары валют на один timestamp. */

data class MarketSnapshot(
    val timestamp: Long,
    val nextChangeId: Long,
    val league: String,
    val markets: List<MarketEntry>,
)
