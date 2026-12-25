package com.poe2themis.data.settings

import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.platform.readStorageItem
import com.poe2themis.platform.writeStorageItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AppSettings(
    val league: String = "Conquerors of Wraeclast",
    val minPairVolume: Long = 50L,
    val maxGoldFee: Long = 1000L,
    val minProfitPercent: Double = 3.0,
    val maxCycleLength: Int = 3,
    val rateMode: RateMode = RateMode.MID,
    val timeWindow: TimeWindow = TimeWindow.HOUR_1,
    val minSpreadPercent: Double = 8.0,
    val minAnomalyDeviationPercent: Double = 15.0,
    // Данные публикует GitHub Actions раз в час, чаще опрашивать бессмысленно.
    val pollIntervalMinutes: Int = 60,
    val autoRefreshEnabled: Boolean = true,
    val excludedCurrenciesRaw: String = "",
) {
    val excludedCurrencies: Set<String>
        get() = excludedCurrenciesRaw
            .split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
}

class SettingsRepository(
    private val storageKey: String = DEFAULT_STORAGE_KEY,
) {
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): AppSettings {
        val raw = readStorageItem(storageKey) ?: return AppSettings()
        return runCatching {
            json.decodeFromString<AppSettings>(raw)
        }.getOrDefault(AppSettings())
    }

    fun save(settings: AppSettings) {
        try {
            writeStorageItem(storageKey, json.encodeToString(settings))
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val DEFAULT_STORAGE_KEY = "poe2themis.settings.v1"
    }
}
