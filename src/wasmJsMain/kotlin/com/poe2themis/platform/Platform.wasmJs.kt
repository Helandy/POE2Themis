@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.poe2themis.platform

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.js.Js

@JsFun("() => Date.now()")
private external fun jsNowEpochMillis(): Double

@JsFun("(ms) => new Date(ms).getTimezoneOffset()")
private external fun jsTimezoneOffsetMinutes(epochMillis: Double): Int

@JsFun(
    """(k) => {
        try {
            if (typeof localStorage !== 'undefined') {
                const v = localStorage.getItem(k);
                return v === null ? '' : v;
            }
        } catch (e) {}
        return '';
    }"""
)
private external fun jsReadLocalStorage(key: String): String

@JsFun(
    """(k, v) => {
        try {
            if (typeof localStorage !== 'undefined') {
                localStorage.setItem(k, v);
                return true;
            }
        } catch (e) {}
        return false;
    }"""
)
private external fun jsWriteLocalStorage(key: String, value: String): Boolean

@JsFun(
    """(t) => {
        try {
            if (typeof navigator !== 'undefined' && navigator.clipboard) {
                navigator.clipboard.writeText(t);
            }
        } catch (e) {}
    }"""
)
private external fun jsCopyClipboard(text: String)

@JsFun(
    """(p) => {
        try {
            const clean = p.replace(/^\/+/, '');
            if (typeof window !== 'undefined' && window.location) {
                const base = window.location.origin + window.location.pathname;
                const dir = base.endsWith('/') ? base : base.substring(0, base.lastIndexOf('/') + 1);
                return new URL(clean, dir).href;
            }
            return 'http://localhost/' + clean;
        } catch (e) {
            return 'http://localhost/' + p;
        }
    }"""
)
private external fun jsResolveAssetUrl(relativePath: String): String

private val memoryStorageFallback = mutableMapOf<String, String>()
private var testCatalogProvider: (() -> String)? = null

fun registerBundledCatalogFallbackForTests(provider: () -> String) {
    testCatalogProvider = provider
}

actual fun currentEpochSeconds(): Long = (jsNowEpochMillis() / 1000.0).toLong()

actual fun localTimezoneOffsetSeconds(epochSeconds: Long): Int =
    -jsTimezoneOffsetMinutes(epochSeconds.toDouble() * 1000.0) * 60

actual fun readStorageItem(key: String): String? {
    val fromLs = jsReadLocalStorage(key)
    if (fromLs.isNotEmpty()) return fromLs
    return memoryStorageFallback[key]
}

actual fun writeStorageItem(key: String, value: String) {
    memoryStorageFallback[key] = value
    jsWriteLocalStorage(key, value)
}

actual fun copyTextToClipboard(text: String) {
    jsCopyClipboard(text)
}

actual fun resolvePageAssetUrl(relativePath: String): String =
    jsResolveAssetUrl(relativePath)

actual fun loadBundledCatalogJsonOrNull(): String? =
    testCatalogProvider?.invoke()?.takeIf { it.isNotBlank() }

actual fun createDefaultHttpClientEngine(): HttpClientEngine = Js.create()
