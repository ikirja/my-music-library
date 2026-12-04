package com.kirill.musiclibrary.domain

import com.kirill.musiclibrary.domain.model.Library
import com.kirill.musiclibrary.domain.model.Lyric

/** Lifecycle of the eagerly-parsed library graph. */
sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Ready(val library: Library, val index: LibraryIndex) : LibraryUiState
    data class Error(val message: String) : LibraryUiState
}

/** Outcome of a catalogue refresh attempt. */
sealed interface RefreshState {
    data object Idle : RefreshState
    data object Checking : RefreshState
    data class UpToDate(val generatedAt: String) : RefreshState
    data class Updated(val generatedAt: String) : RefreshState
    data class Failed(val message: String) : RefreshState
}

/**
 * Read-only access to the catalogue. The in-memory graph is built from the local cache on
 * first access and can be refreshed from the remote source; lyrics are loaded lazily and cached.
 */
interface LibraryRepository {
    val state: kotlinx.coroutines.flow.StateFlow<LibraryUiState>

    /** Progress/outcome of the most recent (or in-flight) refresh. */
    val refreshState: kotlinx.coroutines.flow.StateFlow<RefreshState>

    /** Parse the cached `library.json` once. Safe to call repeatedly; later calls are no-ops. */
    suspend fun load()

    /** Re-fetch the catalogue and swap the cache/graph when it changed. Coalesced when running. */
    suspend fun refresh(force: Boolean = false)

    /** Lazily parse and cache lyrics; returns the lyric for [trackId] or null. */
    suspend fun lyric(trackId: String): Lyric?

    /** The full lazily-loaded lyrics map (parsed once, cached). */
    suspend fun lyrics(): Map<String, Lyric>
}
