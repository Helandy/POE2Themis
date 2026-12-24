package com.poe2themis.domain.model


/** Статус синхронизации данных рынка: idle, загрузка, успех или ошибка. */

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Syncing(val message: String) : SyncStatus
    data class Success(
        val timestamp: Long,
        val league: String,
        val totalMarkets: Int,
        val filteredMarkets: Int,
        val cyclesFound: Int,
    ) : SyncStatus
    data class Error(val message: String) : SyncStatus
}
