package com.poe2themis.platform

import io.ktor.client.engine.HttpClientEngine

expect fun currentEpochSeconds(): Long

/**
 * Возвращает смещение локального часового пояса относительно UTC в секундах
 * (например, +10800 для UTC+3) для указанного Unix-времени.
 */
expect fun localTimezoneOffsetSeconds(epochSeconds: Long): Int

expect fun readStorageItem(key: String): String?

expect fun writeStorageItem(key: String, value: String)

expect fun copyTextToClipboard(text: String)

/**
 * Преобразует относительный путь к статическому ассету (например, `data/manifest.json` или `icons/x.png`)
 * в полный URL относительно текущей директории страницы (поддерживает подпути GitHub Pages `/<repo>/`).
 */
expect fun resolvePageAssetUrl(relativePath: String): String

/**
 * В окружении Node.js (юнит-тесты) синхронно читает `item_catalog.json`,
 * а в браузере возвращает `null`, чтобы каталог загрузился асинхронно по HTTP без раздувания `.wasm`.
 */
expect fun loadBundledCatalogJsonOrNull(): String?

expect fun createDefaultHttpClientEngine(): HttpClientEngine
