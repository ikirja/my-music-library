package com.kirill.musiclibrary

import android.app.Application
import android.content.Context
import com.kirill.musiclibrary.data.Catalogue
import com.kirill.musiclibrary.data.CoverStore
import com.kirill.musiclibrary.data.HttpLibraryApi
import com.kirill.musiclibrary.data.LibraryApi
import com.kirill.musiclibrary.data.LibraryCache
import com.kirill.musiclibrary.data.RemoteLibraryRepository
import com.kirill.musiclibrary.data.SettingsRepository
import com.kirill.musiclibrary.domain.LibraryRepository
import java.io.File
import kotlinx.serialization.json.Json

/**
 * Manual dependency container (the plan allows manual DI over Hilt for this small,
 * single-module app). The optional [libraryApi] parameter is the single test seam for
 * injecting a fake transport.
 */
class AppContainer(
    context: Context,
    libraryApi: LibraryApi = HttpLibraryApi(),
) {
    val json: Json = Json { ignoreUnknownKeys = true }
    val settingsRepository: SettingsRepository = SettingsRepository(context.applicationContext)

    private val cache = LibraryCache(File(context.applicationContext.filesDir, "catalogue"))
    val coverStore: CoverStore = CoverStore(cache, libraryApi)
    val libraryRepository: LibraryRepository =
        RemoteLibraryRepository(cache, libraryApi, json, settingsRepository)
}

class MusicLibraryApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
