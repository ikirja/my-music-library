package com.kirill.musiclibrary.data

/** Static configuration for the remote catalogue and its local cache. */
object Catalogue {
    const val BASE_URL = "https://s3.ru1.storage.beget.cloud/b2dcc7566caf-my-music-library"
    const val LIBRARY_PATH = "library.json"
    const val LYRICS_PATH = "lyrics.json"
    const val COVERS_DIR = "covers"

    const val SUPPORTED_SCHEMA_VERSION = 1
    const val REFRESH_INTERVAL_MS = 60L * 60L * 1000L // 1 hour
    const val CONNECT_TIMEOUT_MS = 15_000
    const val READ_TIMEOUT_MS = 15_000
    const val USER_AGENT = "my-music-library-android/1.1.0"

    fun url(path: String): String = "$BASE_URL/$path"
}
