package com.kirill.musiclibrary.data

/** Persists when the catalogue was last checked, so refresh can be skipped when fresh. */
interface RefreshStore {
    suspend fun lastCheckedAt(): Long
    suspend fun recordRefresh(checkedAtMs: Long, sourceHash: String, generatedAt: String)
}
