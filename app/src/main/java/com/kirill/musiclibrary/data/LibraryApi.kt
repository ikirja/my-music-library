package com.kirill.musiclibrary.data

/**
 * One `library.json` response. When [notModified] is true (HTTP 304 from a conditional GET),
 * [bytes] is null and the cached copy should be kept.
 */
class LibraryFetch(
    val bytes: ByteArray?,
    val etag: String?,
    val notModified: Boolean,
)

/** Remote catalogue transport. Implemented by [HttpLibraryApi]; faked in tests. */
interface LibraryApi {
    suspend fun fetchLibrary(etag: String? = null): LibraryFetch
    suspend fun fetchLyrics(): ByteArray

    /** [asset] is a relative path such as `covers/<albumId>.webp`. */
    suspend fun fetchCover(asset: String): ByteArray
}
