package com.kirill.musiclibrary.data

import java.io.File
import java.io.IOException

/**
 * On-disk cache for the catalogue under a single root directory (normally
 * `filesDir/catalogue`). All writes are atomic (temp + rename), so a reader never sees a
 * truncated file.
 */
class LibraryCache(private val root: File) {

    private val coversDir get() = File(root, Catalogue.COVERS_DIR)

    fun hasLibrary(): Boolean = File(root, Catalogue.LIBRARY_PATH).isFile

    fun readLibraryOrNull(): ByteArray? = readOrNull(File(root, Catalogue.LIBRARY_PATH))

    fun readLyricsOrNull(): ByteArray? = readOrNull(File(root, Catalogue.LYRICS_PATH))

    fun writeLibrary(bytes: ByteArray) = atomicWrite(File(root, Catalogue.LIBRARY_PATH), bytes)

    fun writeLyrics(bytes: ByteArray) = atomicWrite(File(root, Catalogue.LYRICS_PATH), bytes)

    fun deleteLyrics() {
        File(root, Catalogue.LYRICS_PATH).delete()
    }

    /** [asset] is a relative path such as `covers/<albumId>.webp`. */
    fun coverFile(asset: String): File = File(root, asset)

    fun writeCover(asset: String, bytes: ByteArray) = atomicWrite(coverFile(asset), bytes)

    /** Deletes cached cover files whose name is not in [referencedNames]. */
    fun pruneCovers(referencedNames: Set<String>) {
        val files = coversDir.listFiles() ?: return
        for (file in files) {
            if (file.isFile && file.name !in referencedNames) file.delete()
        }
    }

    private fun readOrNull(file: File): ByteArray? = if (file.isFile) file.readBytes() else null

    private fun atomicWrite(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("could not write ${target.name}")
        }
    }
}
