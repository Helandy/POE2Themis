package com.poe2themis.scheduler

import androidx.compose.ui.graphics.ImageBitmap
import com.poe2themis.data.remote.PoeNinjaCatalogClient
import com.poe2themis.presentation.util.decodeImageBitmap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Загрузка и in-memory кэш иконок предметов.
 *
 * Сеть и декодирование выполняются только из suspend [load] на
 * Dispatchers.Default (вызывающий — [ThemisViewModel] на своём Default-scope).
 * [Mutex] сериализует проверку кэша и запись, чтобы параллельные загрузки
 * одного пути не тянули байты дважды и не гонялись за [cache].
 */
internal class IconLoader(
    private val poeNinjaClient: PoeNinjaCatalogClient,
) {

    private val cache = HashMap<String, ImageBitmap>()
    private val cacheMutex = Mutex()

    /** Быстрый путь для UI: только чтение кэша, без сети. */
    fun getCached(iconPath: String): ImageBitmap? = cache[iconPath]

    suspend fun load(iconPath: String): ImageBitmap? {
        if (iconPath.isBlank()) return null
        cacheMutex.withLock {
            cache[iconPath]?.let { return it }
            val bytes = poeNinjaClient.fetchIconBytes(iconPath) ?: return null
            val bitmap = decodeImageBitmap(bytes) ?: return null
            cache[iconPath] = bitmap
            return bitmap
        }
    }
}
