package com.kirill.musiclibrary.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [LibraryApi] backed by [HttpURLConnection] — no third-party HTTP dependency. HTTPS only,
 * gzip is negotiated and transparently decoded, redirects are followed (S3 may 301 to a
 * region), and a conditional `If-None-Match` is sent only when an ETag is already known.
 */
class HttpLibraryApi : LibraryApi {

    override suspend fun fetchLibrary(etag: String?): LibraryFetch = withContext(Dispatchers.IO) {
        get(Catalogue.url(Catalogue.LIBRARY_PATH), etag) { conn, bytes, code ->
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                LibraryFetch(null, etag, true)
            } else {
                LibraryFetch(bytes, conn.getHeaderField("ETag"), false)
            }
        }
    }

    override suspend fun fetchLyrics(): ByteArray = withContext(Dispatchers.IO) {
        get(Catalogue.url(Catalogue.LYRICS_PATH), null) { _, bytes, _ -> bytes }
    }

    override suspend fun fetchCover(asset: String): ByteArray = withContext(Dispatchers.IO) {
        get(Catalogue.url(asset), null) { _, bytes, _ -> bytes }
    }

    private fun <T> get(
        url: String,
        etag: String?,
        transform: (HttpURLConnection, ByteArray, Int) -> T,
    ): T {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = Catalogue.CONNECT_TIMEOUT_MS
            readTimeout = Catalogue.READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", Catalogue.USER_AGENT)
            if (etag != null) setRequestProperty("If-None-Match", etag)
        }
        try {
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return transform(conn, ByteArray(0), code)
            }
            if (code !in 200..299) {
                conn.errorStream?.use { it.readBytes() }
                throw IOException("HTTP $code for $url")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            return transform(conn, bytes, code)
        } finally {
            conn.disconnect()
        }
    }
}
