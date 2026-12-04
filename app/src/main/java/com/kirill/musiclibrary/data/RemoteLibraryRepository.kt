package com.kirill.musiclibrary.data

import com.kirill.musiclibrary.domain.LibraryIndex
import com.kirill.musiclibrary.domain.LibraryRepository
import com.kirill.musiclibrary.domain.LibraryUiState
import com.kirill.musiclibrary.domain.RefreshState
import com.kirill.musiclibrary.domain.model.Library
import com.kirill.musiclibrary.domain.model.Lyric
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Cache-first repository over the remote catalogue. The cached graph is emitted immediately on
 * [load]; [refresh] re-fetches `library.json`, compares `sourceHash`, and atomically swaps the
 * cache and the in-memory graph when the catalogue changed. A failed refresh with a cache is
 * non-fatal. Lyrics are lazy and secondary: parsed from cache on first use, otherwise fetched;
 * a lyrics failure degrades to an empty map.
 */
class RemoteLibraryRepository(
    private val cache: LibraryCache,
    private val api: LibraryApi,
    private val json: Json,
    private val refreshStore: RefreshStore,
) : LibraryRepository {

    private val _state = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    override val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private val _refreshState = MutableStateFlow<RefreshState>(RefreshState.Idle)
    override val refreshState: StateFlow<RefreshState> = _refreshState.asStateFlow()

    private val loadMutex = Mutex()
    private val refreshMutex = Mutex()

    @Volatile private var loaded = false
    @Volatile private var lyricsCache: Map<String, Lyric>? = null
    @Volatile private var lastEtag: String? = null

    override suspend fun load() {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            val cached = cache.readLibraryOrNull()?.let { decodeLibrary(it) }
            if (cached != null) {
                _state.value = LibraryUiState.Ready(cached, LibraryIndex.from(cached))
            }
            loaded = true
        }
        val stale = cache.readLibraryOrNull() == null ||
            System.currentTimeMillis() - refreshStore.lastCheckedAt() > Catalogue.REFRESH_INTERVAL_MS
        if (stale) refresh()
    }

    override suspend fun refresh(force: Boolean) {
        if (!refreshMutex.tryLock()) return // another refresh is already running
        try {
            _refreshState.value = RefreshState.Checking
            val fetch = api.fetchLibrary(lastEtag)

            if (fetch.notModified) {
                val cached = cache.readLibraryOrNull()?.let { decodeLibrary(it) }
                _refreshState.value = RefreshState.UpToDate(cached?.generatedAt.orEmpty())
                refreshStore.recordRefresh(
                    System.currentTimeMillis(),
                    cached?.sourceHash.orEmpty(),
                    cached?.generatedAt.orEmpty(),
                )
                return
            }

            val bytes = fetch.bytes ?: return
            val parsed = decodeLibrary(bytes) ?: throw IllegalStateException("Malformed catalogue")

            if (parsed.schemaVersion > Catalogue.SUPPORTED_SCHEMA_VERSION) {
                _refreshState.value = RefreshState.Failed("App update required")
                return
            }
            lastEtag = fetch.etag

            val cached = cache.readLibraryOrNull()?.let { decodeLibrary(it) }
            if (!force && cached != null && cached.sourceHash == parsed.sourceHash) {
                _refreshState.value = RefreshState.UpToDate(parsed.generatedAt)
            } else {
                cache.writeLibrary(bytes)
                cache.deleteLyrics()
                lyricsCache = null
                cache.pruneCovers(parsed.coverFileNames())
                _state.value = LibraryUiState.Ready(parsed, LibraryIndex.from(parsed))
                _refreshState.value = RefreshState.Updated(parsed.generatedAt)
            }
            refreshStore.recordRefresh(
                System.currentTimeMillis(),
                parsed.sourceHash,
                parsed.generatedAt,
            )
        } catch (e: Exception) {
            _refreshState.value = RefreshState.Failed(e.message ?: "Update failed")
            if (_state.value !is LibraryUiState.Ready) {
                val message = if (cache.hasLibrary()) {
                    e.message ?: "Failed to load the library data"
                } else {
                    "Catalogue not downloaded yet. Check your connection and try again."
                }
                _state.value = LibraryUiState.Error(message)
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    override suspend fun lyrics(): Map<String, Lyric> {
        lyricsCache?.let { return it }
        return withContext(Dispatchers.IO) {
            val bytes = cache.readLyricsOrNull()
                ?: runCatching { api.fetchLyrics().also { cache.writeLyrics(it) } }.getOrNull()
            val parsed = bytes
                ?.let { runCatching { json.decodeFromString<Map<String, Lyric>>(it.decodeToString()) }.getOrNull() }
                ?: emptyMap()
            lyricsCache = parsed
            parsed
        }
    }

    override suspend fun lyric(trackId: String): Lyric? = lyrics()[trackId]

    private fun decodeLibrary(bytes: ByteArray): Library? =
        runCatching { json.decodeFromString<Library>(bytes.decodeToString()) }.getOrNull()
}

/** Cover asset file names referenced by [this] tree (last path segment only). */
private fun Library.coverFileNames(): Set<String> =
    artists.flatMap { artist -> artist.albums.mapNotNull { it.coverAsset?.substringAfterLast('/') } }
        .toSet()
