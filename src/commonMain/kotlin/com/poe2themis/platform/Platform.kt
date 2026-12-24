package com.poe2themis.platform

import io.ktor.client.engine.HttpClientEngine

expect fun currentEpochSeconds(): Long

/**
 * Возвращает смещение локального часового пояса относительно UTC в секундах
 * (например, +10800 для UTC+3) для указанного Unix-времени.
 */
expect fun localTimezoneOffsetSeconds(epochSeconds: Long): Int

/** Язык браузера (`navigator.language`): `true` — русский (`ru*`), `false` — прочий; `null`, если недоступно. */
expect fun browserLanguageIsRussian(): Boolean?

expect fun readStorageItem(key: String): String?

expect fun writeStorageItem(key: String, value: String)

expect fun copyTextToClipboard(text: String)

/**
 * Преобразует относительный путь к статическому ассету (например, `data/manifest.json` или `icons/x.png`)
 * в полный URL относительно текущей директории страницы (поддерживает подпути GitHub Pages `/<repo>/`).
 */
expect fun resolvePageAssetUrl(relativePath: String): String

/**
 * Читает текстовый ресурс из персистентного браузерного кэша (`Cache API`) по полному URL.
 * В тестовом окружении или при недоступности `Cache API` возвращает `null`.
 */
expect suspend fun readHttpCacheText(cacheName: String, url: String): String?

/**
 * Сохраняет текстовый ответ в персистентный браузерный кэш (`Cache API`),
 * чтобы повторные визиты не скачивали неизменяемые часовые снимки заново.
 */
expect suspend fun writeHttpCacheText(cacheName: String, url: String, content: String)

/**
 * Удаляет из браузерного кэша записи, чьи URL не входят в [keepUrls],
 * ограничивая объём данных на диске пользователя скользящим окном истории.
 */
expect suspend fun pruneHttpCache(cacheName: String, keepUrls: Set<String>)

/**
 * В окружении Node.js (юнит-тесты) синхронно читает `item_catalog.json`,
 * а в браузере возвращает `null`, чтобы каталог загрузился асинхронно по HTTP без раздувания `.wasm`.
 */
expect fun loadBundledCatalogJsonOrNull(): String?

expect fun createDefaultHttpClientEngine(): HttpClientEngine
