package io.github.abooodbah.leanmark

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * The remembered reading positions (docs/reading-positions.md), one line per
 * document in [file]. The desktop core has the rules for a key, a place and
 * the store's limits; this class reads and replaces the file. A missing,
 * damaged or unreadable file counts as an empty one, and nothing here ever
 * keeps a document from opening.
 */
class ReadingPlaces(private val file: File) {
    private val unfinished = File(file.path + ".new")

    /** The key and the place for a document, or an empty place. */
    data class Remembered(val key: String, val place: String)

    /** Waits for saves that were asked for before it. Not for the main thread. */
    fun find(name: String, markdown: ByteArray): Remembered = try {
        val key = MarkdownCore.placeKey(identity(name, markdown))
        Remembered(key, worker.submit(Callable { MarkdownCore.placeIn(read(), key) }).get())
    } catch (error: Exception) {
        Remembered("", "")
    }

    /** Saves the page's "key|place"; an empty place forgets that document. */
    fun save(message: String) {
        val seconds = System.currentTimeMillis() / 1000
        worker.execute {
            try {
                // Null when the core refuses the message.
                MarkdownCore.placesWith(read(), message.toByteArray(Charsets.UTF_8), seconds)?.let(::replace)
            } catch (error: IOException) {
                // Reading goes on; the place is lost.
            }
        }
    }

    /** Removes the store, then calls [done] on a worker thread. */
    fun forget(done: (Boolean) -> Unit) {
        worker.execute {
            unfinished.delete()
            file.delete()
            done(!file.exists())
        }
    }

    private fun read(): ByteArray = try {
        file.inputStream().use { DocumentReader.readLimited(it, MAX_STORE_BYTES) }
    } catch (error: Exception) {
        ByteArray(0)
    }

    // A whole new file, renamed over the old one, so a process that is
    // stopped half way leaves the old one.
    private fun replace(store: ByteArray) {
        FileOutputStream(unfinished).use {
            it.write(store)
            it.fd.sync()
        }
        if (!unfinished.renameTo(file)) unfinished.delete()
    }

    companion object {
        // The core's kMaximumPlacesFileBytes.
        private const val MAX_STORE_BYTES = 256L * 1024
        private const val HEAD_BYTES = 4096
        private const val LINE_LENGTH = 200

        // One for the process: a save from the activity that is closing comes
        // before the read of the one that opens. The thread ends when idle.
        private val worker = ThreadPoolExecutor(0, 1, 10, TimeUnit.SECONDS, LinkedBlockingQueue())

        /**
         * What a document is recognised by: its file name and its first line
         * that has a letter or a digit. Android gives the app no path, and a
         * content URI changes with the app that shares the file. The name
         * alone would mix up every README.md. Only a hash of this is kept.
         */
        fun identity(name: String, markdown: ByteArray): ByteArray {
            val head = String(markdown, 0, minOf(markdown.size, HEAD_BYTES), Charsets.UTF_8)
            val line = head.lineSequence().firstOrNull { line -> line.any(Char::isLetterOrDigit) }.orEmpty()
            return (name + "\n" + line.trim('\uFEFF', ' ', '\t').take(LINE_LENGTH)).toByteArray(Charsets.UTF_8)
        }
    }
}
