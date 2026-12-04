package com.kirill.musiclibrary.data

import com.google.common.truth.Truth.assertThat
import com.kirill.musiclibrary.domain.LibraryUiState
import com.kirill.musiclibrary.domain.RefreshState
import com.kirill.musiclibrary.domain.model.Album
import com.kirill.musiclibrary.domain.model.Artist
import com.kirill.musiclibrary.domain.model.Counts
import com.kirill.musiclibrary.domain.model.Disc
import com.kirill.musiclibrary.domain.model.Library
import com.kirill.musiclibrary.domain.model.Track
import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RemoteLibraryRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    private val trackId = "t-000000000001"

    private fun library(sourceHash: String, schemaVersion: Int = 1): ByteArray =
        json.encodeToString(
            Library.serializer(),
            Library(
                schemaVersion = schemaVersion,
                generatedAt = "2026-12-04T00:00:00Z",
                sourceHash = sourceHash,
                counts = Counts(1, 1, 1, 1, 0, 0, 1.0),
                artists = listOf(
                    Artist(
                        id = "a",
                        name = "A",
                        albums = listOf(
                            Album(
                                id = "a-2000-b",
                                folder = "A - 2000 - B",
                                title = "B",
                                year = 2000,
                                trackCount = 1,
                                durationSeconds = 1.0,
                                coverAsset = null,
                                discs = listOf(
                                    Disc(
                                        name = null,
                                        tracks = listOf(
                                            Track(
                                                id = trackId,
                                                title = "T",
                                                n = 1,
                                                durationSeconds = 1.0,
                                                sizeBytes = 1,
                                                file = "A/01.flac",
                                                usb = null,
                                                hasLyrics = false,
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ).toByteArray()

    private fun repo(
        cache: LibraryCache,
        api: LibraryApi,
        store: RefreshStore = FakeRefreshStore(fresh = true),
    ) = RemoteLibraryRepository(cache, api, json, store)

    @Test
    fun firstLoadFetchesAndCaches() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        val api = FakeApi(library("sha256:H1"))
        val repository = repo(cache, api, FakeRefreshStore(fresh = false))

        repository.load()

        assertThat(repository.state.value).isInstanceOf(LibraryUiState.Ready::class.java)
        assertThat(cache.readLibraryOrNull()).isNotNull()
        assertThat(repository.refreshState.value).isInstanceOf(RefreshState.Updated::class.java)
    }

    @Test
    fun unchangedSourceHashReportsUpToDateWithoutRewrite() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        cache.writeLibrary(library("sha256:H1"))
        val api = FakeApi(library("sha256:H1"))
        val repository = repo(cache, api)

        repository.load()
        repository.refresh()

        assertThat(repository.refreshState.value).isInstanceOf(RefreshState.UpToDate::class.java)
    }

    @Test
    fun changedSourceHashSwapsAndDropsLyrics() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        cache.writeLibrary(library("sha256:H1"))
        cache.writeLyrics("{}".toByteArray())
        val api = FakeApi(library("sha256:H2"))
        val repository = repo(cache, api)

        repository.load()
        repository.refresh()

        assertThat(repository.state.value).isInstanceOf(LibraryUiState.Ready::class.java)
        val cached = json.decodeFromString<Library>(cache.readLibraryOrNull()!!.decodeToString())
        assertThat(cached.sourceHash).isEqualTo("sha256:H2")
        assertThat(cache.readLyricsOrNull()).isNull()
    }

    @Test
    fun networkFailureWithCacheKeepsReady() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        cache.writeLibrary(library("sha256:H1"))
        val api = FakeApi(library("sha256:H1")).apply { fail = true }
        val repository = repo(cache, api, FakeRefreshStore(fresh = false))

        repository.load()

        assertThat(repository.state.value).isInstanceOf(LibraryUiState.Ready::class.java)
        assertThat(repository.refreshState.value).isInstanceOf(RefreshState.Failed::class.java)
    }

    @Test
    fun networkFailureWithoutCacheErrors() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        val api = FakeApi(library("sha256:H1")).apply { fail = true }
        val repository = repo(cache, api, FakeRefreshStore(fresh = false))

        repository.load()

        assertThat(repository.state.value).isInstanceOf(LibraryUiState.Error::class.java)
        assertThat(repository.refreshState.value).isInstanceOf(RefreshState.Failed::class.java)
    }

    @Test
    fun tooNewSchemaDoesNotReplaceCache() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        cache.writeLibrary(library("sha256:H1"))
        val api = FakeApi(library("sha256:H2", schemaVersion = 2))
        val repository = repo(cache, api)

        repository.load()
        repository.refresh()

        val cached = json.decodeFromString<Library>(cache.readLibraryOrNull()!!.decodeToString())
        assertThat(cached.sourceHash).isEqualTo("sha256:H1")
        assertThat(repository.refreshState.value).isInstanceOf(RefreshState.Failed::class.java)
    }

    @Test
    fun lyricsAreFetchedLazilyAndCached() = runTest {
        val cache = LibraryCache(tmp.newFolder())
        val api = FakeApi(
            library("sha256:H1"),
            lyrics = """{"$trackId":{"text":"hi","romaji":false,"source":"s"}}""".toByteArray(),
        )
        val repository = repo(cache, api, FakeRefreshStore(fresh = false))

        repository.load()
        val first = repository.lyrics()
        val second = repository.lyrics()

        assertThat(first).containsKey(trackId)
        assertThat(second).containsKey(trackId)
        assertThat(api.lyricsCalls).isEqualTo(1)
        assertThat(cache.readLyricsOrNull()).isNotNull()
    }

    private class FakeApi(
        private val library: ByteArray,
        private val lyrics: ByteArray = "{}".toByteArray(),
    ) : LibraryApi {
        var fail = false
        var libraryCalls = 0
        var lyricsCalls = 0

        override suspend fun fetchLibrary(etag: String?): LibraryFetch {
            libraryCalls++
            if (fail) throw IOException("offline")
            return LibraryFetch(library, "etag-1", false)
        }

        override suspend fun fetchLyrics(): ByteArray {
            lyricsCalls++
            if (fail) throw IOException("offline")
            return lyrics
        }

        override suspend fun fetchCover(asset: String): ByteArray {
            if (fail) throw IOException("offline")
            return ByteArray(0)
        }
    }

    private class FakeRefreshStore(fresh: Boolean = false) : RefreshStore {
        private var last: Long =
            if (fresh) System.currentTimeMillis() else 0L

        override suspend fun lastCheckedAt(): Long = last

        override suspend fun recordRefresh(checkedAtMs: Long, sourceHash: String, generatedAt: String) {
            last = checkedAtMs
        }
    }
}
