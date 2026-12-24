@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.poe2themis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeViewport
import com.poe2themis.platform.createDefaultHttpClientEngine
import com.poe2themis.platform.resolvePageAssetUrl
import com.poe2themis.presentation.Poe2ThemisApp
import com.poe2themis.presentation.theme.LocalThemisMonoFont
import com.poe2themis.presentation.theme.LocalThemisSansFont
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.browser.document
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@JsFun("() => { const el = document.getElementById('loading-overlay'); if (el) el.remove(); }")
private external fun hideLoadingOverlay()

private data class LoadedWebFonts(
    val sans: FontFamily?,
    val mono: FontFamily,
    val fallbacks: List<FontFamily>,
)

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val root = document.getElementById("ComposeTarget") ?: document.body ?: return

    ComposeViewport(root) {
        val fontResolver = LocalFontFamilyResolver.current
        var fontsState by remember { mutableStateOf<LoadedWebFonts?>(null) }
        val viewModel = remember { ThemisViewModel(autoStart = false) }

        LaunchedEffect(Unit) {
            val loaded = loadWebFonts()
            for (fallback in loaded.fallbacks) {
                try {
                    fontResolver.preload(fallback)
                } catch (_: Throwable) {
                }
            }
            loaded.sans?.let {
                try {
                    fontResolver.preload(it)
                } catch (_: Throwable) {
                }
            }
            try {
                fontResolver.preload(loaded.mono)
            } catch (_: Throwable) {
            }
            fontsState = loaded
            hideLoadingOverlay()
            viewModel.start()
        }

        DisposableEffect(viewModel) {
            onDispose {
                viewModel.close()
            }
        }

        val fonts = fontsState
        if (fonts == null) {
            Box(
                modifier = Modifier.fillMaxSize().background(ThemisColors.Background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = ThemisColors.Gold)
            }
        } else {
            CompositionLocalProvider(
                LocalThemisSansFont provides fonts.sans,
                LocalThemisMonoFont provides fonts.mono,
            ) {
                Poe2ThemisApp(viewModel)
            }
        }
    }
}

private suspend fun loadWebFonts(): LoadedWebFonts = coroutineScope {
    val client = HttpClient(createDefaultHttpClientEngine())
    try {
        suspend fun fetchFont(path: String): ByteArray? = runCatching {
            val response = client.get(resolvePageAssetUrl(path))
            if (response.status.isSuccess()) response.readRawBytes() else null
        }.getOrNull()?.takeIf { it.isNotEmpty() }

        val sansRegDef = async { fetchFont("fonts/NotoSans-Regular.ttf") }
        val sansBoldDef = async { fetchFont("fonts/NotoSans-Bold.ttf") }
        val monoRegDef = async { fetchFont("fonts/JetBrainsMono-Regular.ttf") }
        val monoBoldDef = async { fetchFont("fonts/JetBrainsMono-Bold.ttf") }
        val sym1Def = async { fetchFont("fonts/NotoSansSymbols-Regular.ttf") }
        val sym2Def = async { fetchFont("fonts/NotoSansSymbols2-Regular.ttf") }
        val runicDef = async { fetchFont("fonts/NotoSansRunic-Regular.ttf") }
        val mathDef = async { fetchFont("fonts/NotoSansMath-Regular.ttf") }

        val sansFonts = buildList {
            sansRegDef.await()?.let { add(Font("NotoSans-Regular", it, FontWeight.Normal)) }
            sansBoldDef.await()?.let {
                add(Font("NotoSans-SemiBold", it, FontWeight.SemiBold))
                add(Font("NotoSans-Bold", it, FontWeight.Bold))
            }
        }
        val monoFonts = buildList {
            monoRegDef.await()?.let { add(Font("JetBrainsMono-Regular", it, FontWeight.Normal)) }
            monoBoldDef.await()?.let {
                add(Font("JetBrainsMono-SemiBold", it, FontWeight.SemiBold))
                add(Font("JetBrainsMono-Bold", it, FontWeight.Bold))
            }
        }
        val fallbacks = buildList {
            sym1Def.await()?.let { add(FontFamily(Font("NotoSansSymbols", it, FontWeight.Normal))) }
            sym2Def.await()?.let { add(FontFamily(Font("NotoSansSymbols2", it, FontWeight.Normal))) }
            runicDef.await()?.let { add(FontFamily(Font("NotoSansRunic", it, FontWeight.Normal))) }
            mathDef.await()?.let { add(FontFamily(Font("NotoSansMath", it, FontWeight.Normal))) }
        }

        LoadedWebFonts(
            sans = if (sansFonts.isNotEmpty()) FontFamily(sansFonts) else null,
            mono = if (monoFonts.isNotEmpty()) FontFamily(monoFonts) else FontFamily.Monospace,
            fallbacks = fallbacks,
        )
    } finally {
        client.close()
    }
}
