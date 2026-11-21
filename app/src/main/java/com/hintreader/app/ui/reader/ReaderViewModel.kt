package com.hintreader.app.ui.reader

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.library.LibraryRepository
import com.hintreader.app.reader.layout.Anchor
import com.hintreader.app.reader.layout.PageGeometry
import com.hintreader.app.reader.layout.Pagination
import com.hintreader.app.reader.layout.Paginator
import com.hintreader.app.reader.position.BookPosition
import com.hintreader.app.reader.position.PositionIndex
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.fb2.PullFb2Parser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

sealed interface ReaderState {
    /** [progress] in 0..1 while paginating, null while loading the file. */
    data class Loading(val title: String, val progress: Float?) : ReaderState
    data class Error(val title: String) : ReaderState
    data class Ready(
        val title: String,
        val book: StyledBook,
        val pagination: Pagination,
        val geometry: PageGeometry,
        val pageIndex: Int,
    ) : ReaderState
}

/**
 * Loads a book (parse + style once) and paginates it for the current page geometry.
 * The reading position is kept as an [Anchor], so re-pagination (rotation, resize) keeps it.
 */
class ReaderViewModel(
    private val bookId: Long,
    private val repository: LibraryRepository,
    /** Serial scope that outlives the ViewModel, so the last position write is not cancelled. */
    private val saveScope: CoroutineScope,
) : ViewModel() {

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading("", null))
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private var title = ""
    private var anchor = Anchor.START
    private var geometry: PageGeometry? = null
    private var paginateJob: Job? = null

    /** Set once the book is loaded; immutable and thread-safe. */
    @Volatile private var positions: PositionIndex? = null

    private val styled: Deferred<StyledBook?> = viewModelScope.async(Dispatchers.Default) { load() }

    private suspend fun load(): StyledBook? {
        val entity = repository.getBook(bookId)
        title = entity?.title.orEmpty()
        _state.value = ReaderState.Loading(title, null)
        if (entity == null) return fail("book #$bookId not found", null)
        repository.markOpened(bookId) // library order: last opened first
        return try {
            var t = System.nanoTime()
            val fb2 = withContext(Dispatchers.IO) {
                File(entity.filePath).inputStream().buffered().use { PullFb2Parser().parse(it) }
            }
            val parseMs = (System.nanoTime() - t) / 1_000_000
            t = System.nanoTime()
            val book = BlockStyler().style(fb2)
            Log.i(TAG, "Loaded #$bookId \"$title\": parse $parseMs ms, style ${(System.nanoTime() - t) / 1_000_000} ms, ${book.blocks.size} blocks")
            val index = PositionIndex(book)
            positions = index
            val offset = entity.positionOffset
            if (offset != null) {
                anchor = index.anchorOf(BookPosition(offset, entity.positionContext.orEmpty(), entity.readingProgress ?: 0f))
            } else if (entity.positionBlock > 0 || entity.positionChar > 0) {
                // Saved before v3 as a block index: valid for the current styling only, so
                // convert it now, before a future styling change can shift it.
                anchor = Anchor(entity.positionBlock.coerceIn(0, maxOf(0, book.blocks.lastIndex)), entity.positionChar)
                savePosition(anchor)
            }
            book
        } catch (e: Exception) {
            fail("cannot load #$bookId", e)
        }
    }

    private fun fail(message: String, e: Exception?): StyledBook? {
        Log.e(TAG, message, e)
        _state.value = ReaderState.Error(title)
        return null
    }

    /** Called by the UI with the page content size; (re)paginates when it changes. */
    fun onGeometry(newGeometry: PageGeometry) {
        if (newGeometry == geometry) return
        geometry = newGeometry
        paginateJob?.cancel()
        paginateJob = viewModelScope.launch {
            val book = styled.await() ?: return@launch
            val g = newGeometry.copy(locale = book.language?.let(Locale::forLanguageTag) ?: newGeometry.locale)
            _state.value = ReaderState.Loading(title, 0f)
            val t = System.nanoTime()
            var lastPercent = -1
            val pagination = Paginator(book, g).paginate { done, total ->
                val percent = done * 100 / total
                if (percent != lastPercent && paginateJob?.isActive == true) {
                    lastPercent = percent
                    _state.value = ReaderState.Loading(title, percent / 100f)
                }
            }
            ensureActive()
            Log.i(
                TAG,
                "Paginated #$bookId: ${pagination.pageCount} pages in ${(System.nanoTime() - t) / 1_000_000} ms " +
                    "(${g.widthPx}x${g.heightPx}, text ${g.textSizePx}px, ${g.locale})",
            )
            _state.value = ReaderState.Ready(title, book, pagination, g, pagination.pageFor(anchor))
        }
    }

    fun nextPage() = goTo { it + 1 }

    /** Jump to [pageIndex] (table of contents); saves the reading position. */
    fun goToPage(pageIndex: Int) = goTo { pageIndex }

    fun previousPage() = goTo { it - 1 }

    /** Main thread only (UI events), like all other state writes of a Ready state. */
    private inline fun goTo(change: (Int) -> Int) {
        val s = _state.value as? ReaderState.Ready ?: return
        val target = change(s.pageIndex).coerceIn(0, s.pagination.pageCount - 1)
        if (target == s.pageIndex) return
        anchor = s.pagination.pages[target].start
        _state.value = s.copy(pageIndex = target)
        savePosition(anchor)
    }

    @Volatile private var latestPosition: Anchor? = null
    private var savedPosition: Anchor? = null // guarded by saveLock
    private val saveLock = Mutex()

    /**
     * Writes are launched per page turn and may run in any order on [saveScope]; each one saves
     * the *latest* position under a lock, so the final stored value is always the newest.
     */
    private fun savePosition(position: Anchor) {
        latestPosition = position
        saveScope.launch {
            saveLock.withLock {
                val latest = latestPosition ?: return@withLock
                if (latest == savedPosition) return@withLock
                val index = positions ?: return@withLock
                repository.savePosition(bookId, index.positionOf(latest))
                savedPosition = latest
            }
        }
    }

    companion object {
        private const val TAG = "Reader"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                val bookId = createSavedStateHandle().get<Long>("bookId") ?: -1L
                ReaderViewModel(bookId, app.container.library, app.container.backgroundScope)
            }
        }
    }
}
