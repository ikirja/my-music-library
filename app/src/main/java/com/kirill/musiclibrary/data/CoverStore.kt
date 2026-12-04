package com.kirill.musiclibrary.data

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Resolves a cover asset to raw bytes: disk cache first, then the network (writing the result
 * back to disk). Concurrent requests for the same asset are de-duplicated with a per-asset
 * mutex, so a grid of covers never issues duplicate downloads. Returns null when the asset is
 * unavailable (the UI then shows the placeholder).
 */
class CoverStore(
    private val cache: LibraryCache,
    private val api: LibraryApi,
) {
    private val mutexes = ConcurrentHashMap<String, Mutex>()

    suspend fun loadBytes(asset: String): ByteArray? {
        val mutex = mutexes.getOrPut(asset) { Mutex() }
        return mutex.withLock {
            cache.coverFile(asset).takeIf { it.isFile }?.readBytes()
                ?: runCatching {
                    api.fetchCover(asset).also { cache.writeCover(asset, it) }
                }.getOrNull()
        }
    }
}
