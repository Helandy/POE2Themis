@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.poe2themis.platform

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.js.Js
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.js.JsAny
import kotlin.js.JsString
import kotlin.js.Promise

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

@JsFun(
    """(cacheName, url) => {
        if (typeof caches === 'undefined' || (typeof window !== 'undefined' && !window.isSecureContext)) {
            return Promise.resolve('');
        }
        return caches.open(cacheName)
            .then(cache => cache.match(url))
            .then(resp => resp ? resp.text() : '')
            .catch(() => '');
    }"""
)
private external fun jsCacheMatchText(cacheName: String, url: String): Promise<JsString>

@JsFun(
    """(cacheName, url, content) => {
        if (typeof caches === 'undefined' || (typeof window !== 'undefined' && !window.isSecureContext)) {
            return Promise.resolve(false);
        }
        return caches.open(cacheName)
            .then(cache => {
                const response = new Response(content, {
                    status: 200,
                    headers: { 'Content-Type': 'application/json; charset=utf-8' }
                });
                return cache.put(url, response).then(() => true);
            })
            .catch(() => false);
    }"""
)
private external fun jsCachePutText(cacheName: String, url: String, content: String): Promise<JsAny>

@JsFun(
    """(cacheName, keepNewlineJoined) => {
        if (typeof caches === 'undefined' || (typeof window !== 'undefined' && !window.isSecureContext)) {
            return Promise.resolve(0);
        }
        const keep = new Set(keepNewlineJoined ? keepNewlineJoined.split('\n') : []);
        return caches.open(cacheName)
            .then(cache => cache.keys().then(keys =>
                Promise.all(keys
                    .filter(req => !keep.has(req.url))
                    .map(req => cache.delete(req))
                ).then(res => res.length)
            ))
            .catch(() => 0);
    }"""
)
private external fun jsCachePrune(cacheName: String, keepNewlineJoined: String): Promise<JsAny>

private val memoryStorageFallback = mutableMapOf<String, String>()
private var testCatalogProvider: (() -> String)? = null

fun registerBundledCatalogFallbackForTests(provider: () -> String) {
    testCatalogProvider = provider
}

actual fun currentEpochSeconds(): Long = (jsNowEpochMillis() / 1000.0).toLong()

actual fun localTimezoneOffsetSeconds(epochSeconds: Long): Int =
    -jsTimezoneOffsetMinutes(epochSeconds.toDouble() * 1000.0) * 60

@JsFun(
    """() => {
        try {
            if (typeof navigator !== 'undefined' && navigator.language) {
                return navigator.language.toLowerCase().startsWith('ru');
            }
        } catch (e) {}
        return null;
    }"""
)
private external fun jsBrowserLanguageIsRussian(): Boolean?

actual fun browserLanguageIsRussian(): Boolean? = jsBrowserLanguageIsRussian()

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

actual suspend fun readHttpCacheText(cacheName: String, url: String): String? =
    suspendCancellableCoroutine { cont ->
        val promise = jsCacheMatchText(cacheName, url)
        val ignored = promise.then(
            onFulfilled = { value ->
                if (cont.isActive) {
                    val text = value.toString()
                    cont.resume(text.takeIf { it.isNotEmpty() })
                }
                null
            },
            onRejected = {
                if (cont.isActive) cont.resume(null)
                null
            },
        )
        ignored.hashCode()
    }

actual suspend fun writeHttpCacheText(cacheName: String, url: String, content: String) {
    if (content.isEmpty()) return
    suspendCancellableCoroutine { cont ->
        val promise = jsCachePutText(cacheName, url, content)
        val ignored = promise.then(
            onFulfilled = {
                if (cont.isActive) cont.resume(Unit)
                null
            },
            onRejected = {
                if (cont.isActive) cont.resume(Unit)
                null
            },
        )
        ignored.hashCode()
    }
}

actual suspend fun pruneHttpCache(cacheName: String, keepUrls: Set<String>) {
    suspendCancellableCoroutine { cont ->
        val promise = jsCachePrune(cacheName, keepUrls.joinToString("\n"))
        val ignored = promise.then(
            onFulfilled = {
                if (cont.isActive) cont.resume(Unit)
                null
            },
            onRejected = {
                if (cont.isActive) cont.resume(Unit)
                null
            },
        )
        ignored.hashCode()
    }
}

actual fun loadBundledCatalogJsonOrNull(): String? =
    testCatalogProvider?.invoke()?.takeIf { it.isNotBlank() }

actual fun createDefaultHttpClientEngine(): HttpClientEngine = Js.create()
