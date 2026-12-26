package com.hintreader.app.catalog

import android.util.Log
import com.hintreader.app.library.CatalogOrigin
import com.hintreader.app.library.ImportResult
import com.hintreader.catalog.Catalog
import com.hintreader.catalog.CatalogDetails
import com.hintreader.catalog.CatalogError
import com.hintreader.catalog.CatalogException
import com.hintreader.catalog.CatalogFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

sealed interface DownloadState {
    /** [total] as the catalog says, 0 if it does not. */
    data class Running(val bytes: Long, val total: Long) : DownloadState
    data class Failed(val error: CatalogError) : DownloadState
}

/**
 * Downloads from the catalog into the library. They belong to the app, not to a screen: the reader
 * may leave the book's page meanwhile. A finished one is no longer in [states]; the book is then
 * in the library, with its number in the catalog.
 */
class Downloads(
    private val catalog: Catalog,
    private val dir: File,
    private val scope: CoroutineScope,
    /** Into the library: the file, a name for it, where it comes from. */
    private val import: suspend (InputStream, String, CatalogOrigin) -> ImportResult,
    private val log: (String) -> Unit = { Log.w("Downloads", it) },
) {
    /** Guarded by itself, together with the changes of [states]. */
    private val jobs = HashMap<Int, Job>()
    private val _states = MutableStateFlow<Map<Int, DownloadState>>(emptyMap())

    /** Parts of files left when the system closed the app during a download. */
    private val cleaning = scope.launch { dir.listFiles()?.forEach { it.delete() } }

    /** By the number of the book in the catalog. */
    val states: StateFlow<Map<Int, DownloadState>> = _states.asStateFlow()

    /** Does nothing if the book is being downloaded or has no file. */
    fun start(book: CatalogDetails) {
        val file = book.epub ?: return
        val job = scope.launch(start = CoroutineStart.LAZY) { run(book, file, coroutineContext.job) }
        synchronized(jobs) {
            if (book.id in jobs) return job.cancel()
            jobs[book.id] = job
            _states.update { it + (book.id to DownloadState.Running(0, file.size)) }
        }
        job.start()
    }

    /** Over at once for the reader; the thread stops with the next piece of the file. */
    fun cancel(bookId: Int) = synchronized(jobs) {
        jobs.remove(bookId)?.cancel()
        _states.update { it - bookId }
    }

    private suspend fun run(book: CatalogDetails, file: CatalogFile, job: Job) {
        var target: File? = null
        cleaning.join()
        val failure = try {
            dir.mkdirs()
            target = File.createTempFile("book-${book.id}-", ".epub", dir)
            catalog.download(file, target) { bytes ->
                job.ensureActive()
                show(book.id, job, DownloadState.Running(bytes, file.size))
            }
            val origin = CatalogOrigin(book.id, book.categories.ifEmpty { book.subjects })
            val result = target.inputStream().use { import(it, book.title, origin) }
            if (result is ImportResult.Invalid) throw CatalogException(CatalogError.BadAnswer, result.reason)
            null
        } catch (e: CatalogException) {
            log("Download of ${book.id} failed: ${e.error}: ${e.message}")
            DownloadState.Failed(e.error)
        } catch (e: IOException) {
            log("Download of ${book.id} cannot be saved: ${e.message}")
            DownloadState.Failed(CatalogError.Storage)
        } finally {
            target?.delete()
        }
        synchronized(jobs) {
            show(book.id, job, failure)
            if (jobs[book.id] === job) jobs.remove(book.id)
        }
    }

    /** Unless [job] was cancelled: the book may be downloading anew. */
    private fun show(bookId: Int, job: Job, state: DownloadState?) = synchronized(jobs) {
        if (jobs[bookId] === job) _states.update { if (state == null) it - bookId else it + (bookId to state) }
    }
}
