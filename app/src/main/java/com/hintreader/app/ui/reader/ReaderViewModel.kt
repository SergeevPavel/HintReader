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
import com.hintreader.app.reader.layout.Page
import com.hintreader.app.reader.layout.PageGeometry
import com.hintreader.app.reader.layout.PaginationCache
import com.hintreader.app.reader.layout.Pagination
import com.hintreader.app.reader.layout.Paginator
import com.hintreader.ai.AiResult
import com.hintreader.app.ai.ExplainState
import com.hintreader.app.ai.Explainer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import com.hintreader.app.data.LookupDao
import com.hintreader.app.data.LookupEntity
import kotlinx.coroutines.NonCancellable
import com.hintreader.app.reader.position.BookPosition
import com.hintreader.app.reader.position.PositionIndex
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.layout.WordHit
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.dict.LookupResult
import com.hintreader.dict.PhraseLookup
import com.hintreader.dict.SentenceContext
import com.hintreader.dict.Sentences
import com.hintreader.dict.WordLookup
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

sealed interface ReaderState {
    data class Loading(val title: String) : ReaderState
    data class Error(val title: String) : ReaderState
    data class Ready(
        val title: String,
        val book: StyledBook,
        val pagination: Pagination,
        val geometry: PageGeometry,
        val pageIndex: Int,
        /**
         * False while only the pages from the reading position on are known (B-1): page
         * numbers, the table of contents and turning back before them wait for the full
         * pagination.
         */
        val complete: Boolean = true,
        /** Title block of the chapter just opened from the contents; until the page is turned. */
        val openedChapter: Int? = null,
    ) : ReaderState {
        /**
         * The block whose chapter the page belongs to, for the footer, the bottom bar and the
         * contents: a page belongs to the chapter whose title is on it (the last one; after a
         * jump from the contents, the one chosen), otherwise to the one it continues.
         */
        fun chapterBlock(): Int {
            val shown = pagination.pages[pageIndex]
            return openedChapter?.takeIf { it in shown.start.blockIndex..shown.lastBlock } ?: shown.lastBlock
        }

        /** The book as it looks at [page] (dragging the slider); null or the current page: as it is. */
        fun at(page: Int?): Ready =
            if (page == null || page == pageIndex) this else copy(pageIndex = page.coerceIn(0, pagination.pageCount - 1), openedChapter = null)
    }
}

/** Progress of pagination number [run] of the open book: [done] of the work, 0..1. */
data class Preparation(val run: Int, val done: Float)

/**
 * Loads a book (parse + style once) and paginates it for the current page geometry.
 * The reading position is kept as an [Anchor], so re-pagination (rotation, resize) keeps it.
 */
class ReaderViewModel(
    private val bookId: Long,
    private val repository: LibraryRepository,
    /** Serial scope that outlives the ViewModel, so the last position write is not cancelled. */
    private val saveScope: CoroutineScope,
    /** Paginations saved between runs; null = always paginate (tests). */
    private val paginationCache: PaginationCache? = null,
    /** Word translation; the reader knows only this interface. */
    private val wordLookup: WordLookup = WordLookup { LookupResult(it, emptyList(), emptyList()) },
    /** The lookup history; null = lookups are not saved (tests). */
    private val history: LookupDao? = null,
    /** "Translate" with AI; null = not offered (tests). */
    private val explainer: Explainer? = null,
    /** Phrasal verbs and idioms around the pressed word; null = single words only (tests). */
    private val phrases: PhraseLookup? = null,
) : ViewModel() {

    private val _lookup = MutableStateFlow<LookupResult?>(null)

    /** The result for the word last pressed, null while none is shown (or it is being looked up). */
    val lookup: StateFlow<LookupResult?> = _lookup.asStateFlow()
    private var lookupJob: Job? = null

    private val _lookupContext = MutableStateFlow<SentenceContext?>(null)

    /** The sentence the word last pressed was read in; null when no word is shown. */
    val lookupContext: StateFlow<SentenceContext?> = _lookupContext.asStateFlow()

    private val _savedLookupId = MutableStateFlow<Long?>(null)

    /** The history row of the lookup shown, once it is saved (see [lookUp]). */
    val savedLookupId: StateFlow<Long?> = _savedLookupId.asStateFlow()

    private val _lookupWords = MutableStateFlow<List<IntRange>>(emptyList())

    /** Words of the expression the pressed word is part of (block offsets), highlighted with it. */
    val lookupWords: StateFlow<List<IntRange>> = _lookupWords.asStateFlow()

    private var saveJob: Job? = null

    /** Completed to save the shown lookup before [SAVE_AFTER_MS] (the reader asked for an explanation). */
    private var saveRequest: CompletableDeferred<Unit>? = null

    private val _explain = MutableStateFlow<ExplainState>(ExplainState.Ready)
    private var explainJob: Job? = null

    /** "Translate" for the word shown; null when no AI server is set up. */
    val explain: StateFlow<ExplainState?> =
        (explainer?.available ?: flowOf(false))
            .combine(_explain) { available, state -> if (available) state else null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Looks the pressed word up off the main thread; [lookup] gets the result, [lookupContext]
     * its sentence. The lookup goes into the history once its sheet has been open for
     * [SAVE_AFTER_MS], or at once when the reader asks for an explanation: a sheet closed
     * sooner (or replaced by another word) was a slip.
     */
    fun lookUp(hit: WordHit) {
        lookupJob?.cancel()
        saveJob?.cancel()
        explainJob?.cancel()
        _lookup.value = null
        _lookupContext.value = null
        _savedLookupId.value = null
        _lookupWords.value = emptyList()
        _explain.value = ExplainState.Ready
        lookupJob = viewModelScope.launch {
            val started = System.nanoTime()
            val block = styled.await()?.blocks?.getOrNull(hit.blockIndex) as? TextBlock
            val (result, phrase) = withContext(Dispatchers.IO) {
                val single = wordLookup.lookup(hit.text)
                val phrase = block?.let { phrases?.find(it.text, Sentences.span(it.text, hit.start, hit.end), hit.start until hit.end) }
                (phrase?.applyTo(single) ?: single) to phrase
            }
            Log.i(TAG, "Lookup \"${hit.text}\": ${result.entries.size} articles${phrase?.let { ", in \"${it.phrase.text}\"" }.orEmpty()} in ${(System.nanoTime() - started) / 1_000_000} ms")
            _lookupWords.value = phrase?.words.orEmpty()
            val context = block?.let { Sentences.around(it.text, hit.start, hit.end) }
            _lookupContext.value = context
            _lookup.value = result
            if (history != null && context != null) {
                val request = CompletableDeferred<Unit>().also { saveRequest = it }
                saveJob = viewModelScope.launch {
                    withTimeoutOrNull(SAVE_AFTER_MS) { request.await() }
                    _savedLookupId.value = saveLookup(result, context, hit, phrase?.phrase?.text)
                    Log.i(TAG, "Lookup \"${hit.text}\" saved to the history: #${_savedLookupId.value}")
                }
            }
        }
    }

    /** Asks the AI to translate and explain the word shown in its sentence; the answer is saved with the lookup. */
    fun explain() {
        val explainer = explainer ?: return
        val context = _lookupContext.value ?: return
        explainJob?.cancel()
        _explain.value = ExplainState.Loading
        saveRequest?.complete(Unit)
        explainJob = viewModelScope.launch {
            when (val result = explainer.explain(context, title, authors)) {
                is AiResult.Success -> {
                    _explain.value = ExplainState.Answered(result.value)
                    saveJob?.join()
                    val id = _savedLookupId.value ?: return@launch
                    withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { history?.saveAiAnswer(id, result.value.text, result.value.model) }
                    }
                }
                is AiResult.Failure -> _explain.value = ExplainState.Failed(result.error)
            }
        }
    }

    /** [phrase]: the expression the word was found in (*give up*), saved as the first headword. */
    private suspend fun saveLookup(result: LookupResult, context: SentenceContext, hit: WordHit, phrase: String?): Long? {
        val position = positions?.positionOf(Anchor(hit.blockIndex, hit.start))
        val entity = LookupEntity(
            lookedUpAt = System.currentTimeMillis(),
            word = hit.text,
            headwords = (listOfNotNull(phrase) + result.entries.map { it.headword }).distinct().joinToString("\n"),
            translation = result.entries.firstNotNullOfOrNull { it.article.shortTranslation(from = it.focus ?: 0) },
            sentence = context.text,
            wordStart = context.wordStart,
            wordEnd = context.wordEnd,
            bookId = bookId,
            bookTitle = title,
            bookAuthors = authors,
            positionOffset = position?.offset,
            positionContext = position?.context,
        )
        // Not cancelled by closing the sheet in the middle of the write.
        return withContext(NonCancellable + Dispatchers.IO) {
            runCatching { history?.insert(entity) }
                .onFailure { Log.e(TAG, "Saving the lookup failed", it) }
                .getOrNull()
        }
    }

    fun closeLookup() {
        lookupJob?.cancel()
        saveJob?.cancel()
        explainJob?.cancel()
        _lookup.value = null
        _lookupContext.value = null
        _savedLookupId.value = null
        _lookupWords.value = emptyList()
        _explain.value = ExplainState.Ready
    }

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading(""))
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    private val _preparation = MutableStateFlow(Preparation(run = 0, done = 0f))

    /**
     * How far the whole-book pagination has got while [ReaderState.Ready.complete] is false
     * (B-25). Separate from [state] so its updates redraw only the progress ring.
     */
    val preparation: StateFlow<Preparation> = _preparation.asStateFlow()

    /** Counts paginations: a cancelled one may still report progress from its worker threads. */
    private var generation = 0

    private var title = ""
    private var authors = ""
    private var fileHash: String? = null
    private var anchor = Anchor.START
    private var geometry: PageGeometry? = null
    private var paginateJob: Job? = null

    /** Set once the book is loaded; immutable and thread-safe. */
    @Volatile private var positions: PositionIndex? = null

    private val styled: Deferred<StyledBook?> = viewModelScope.async(Dispatchers.Default) { load() }

    private suspend fun load(): StyledBook? {
        val entity = repository.getBook(bookId)
        title = entity?.title.orEmpty()
        authors = entity?.authors.orEmpty()
        fileHash = entity?.fileHash
        _state.value = ReaderState.Loading(title)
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

    /**
     * Pages shown before the full pagination is ready (B-1): built forward from the reading
     * position by [paginator]; equal to the full pagination's pages from there on.
     */
    private class PartialPages(val paginator: Paginator, val pages: List<Page>, val reachedEnd: Boolean)

    private var partial: PartialPages? = null
    private var extendJob: Job? = null

    /** Back turns requested on the first partial page; applied once the full pagination is ready. */
    private var pendingBackTurns = 0

    /** Called by the UI with the page content size; (re)paginates when it changes. */
    fun onGeometry(newGeometry: PageGeometry) {
        if (newGeometry == geometry) return
        geometry = newGeometry
        paginateJob?.cancel()
        extendJob?.cancel()
        partial = null
        pendingBackTurns = 0
        val run = ++generation
        _preparation.value = Preparation(run, 0f)
        paginateJob = viewModelScope.launch {
            val book = styled.await() ?: return@launch
            val g = newGeometry.copy(locale = book.language?.let(Locale::forLanguageTag) ?: newGeometry.locale)
            val t = System.nanoTime()
            val hash = fileHash

            // 0. A pagination saved by an earlier run: complete at once.
            val cached = if (hash != null && paginationCache != null) {
                withContext(Dispatchers.IO) { paginationCache.load(hash, g, book) }
            } else {
                null
            }
            ensureActive()
            if (cached != null) {
                _state.value = ReaderState.Ready(title, book, cached, g, cached.pageFor(anchor), complete = true)
                saveShownPage()
                Log.i(TAG, "Pagination #$bookId from cache: ${cached.pageCount} pages in ${(System.nanoTime() - t) / 1_000_000} ms")
                return@launch
            }

            // 1. The page at the reading position and a few after it, at once.
            val start = anchor
            val paginator = Paginator(book, g)
            val first = withContext(Dispatchers.Default) { paginator.pagesFrom(start, PARTIAL_PAGES) }
            ensureActive()
            if (first.isNotEmpty()) {
                partial = PartialPages(paginator, first, reachedEnd = first.size < PARTIAL_PAGES)
                _state.value = ReaderState.Ready(title, book, Pagination(first), g, pageIndex = 0, complete = false)
                Log.i(TAG, "First page #$bookId in ${(System.nanoTime() - t) / 1_000_000} ms")
            }

            // 2. The exact pages of the current segment (usually a chapter): turning back works.
            val full = Paginator(book, g) { done ->
                _preparation.update { if (it.run == run && done > it.done) it.copy(done = done) else it }
            }
            val segment = full.paginateSegmentOf(start.blockIndex)
            ensureActive()
            addSegmentPages(segment)
            Log.i(TAG, "Segment #$bookId: ${segment.size} pages in ${(System.nanoTime() - t) / 1_000_000} ms")

            // 3. The whole book (segment layout reused): page numbers, the table of contents.
            val pagination = full.paginate()
            ensureActive()
            extendJob?.cancel()
            Log.i(
                TAG,
                "Paginated #$bookId: ${pagination.pageCount} pages in ${(System.nanoTime() - t) / 1_000_000} ms " +
                    "(${g.widthPx}x${g.heightPx}, text ${g.textSizePx}px, ${g.locale})",
            )
            // `anchor` follows the pages turned meanwhile.
            val target = (pagination.pageFor(anchor) - pendingBackTurns).coerceAtLeast(0)
            val moved = pendingBackTurns > 0
            partial = null
            pendingBackTurns = 0
            _state.value = ReaderState.Ready(title, book, pagination, g, target, complete = true)
            if (moved) {
                anchor = pagination.pages[target].start
                savePosition(pagination.pages[target])
            } else {
                saveShownPage()
            }
            if (hash != null && paginationCache != null) {
                saveScope.launch { paginationCache.save(hash, g, book, pagination) }
            }
        }
    }

    /**
     * Puts the exact pages of the current segment in front of the partial pages: the pages
     * before the reading position become available. Applies queued back turns.
     */
    private fun addSegmentPages(segment: List<Page>) {
        val s = _state.value as? ReaderState.Ready ?: return
        val p = partial ?: return
        if (s.complete || segment.isEmpty()) return
        val current = s.pagination.pages[s.pageIndex].start
        val lastSegmentStart = segment.last().start
        val pages = segment + p.pages.filter { it.start > lastSegmentStart }
        val merged = Pagination(pages)
        // Equal pages when the position was a page start of this geometry; otherwise (a position
        // saved at another page size) the page holding it.
        var index = pages.indexOfFirst { it.start == current }.takeIf { it >= 0 } ?: merged.pageFor(current)
        val back = minOf(pendingBackTurns, index)
        index -= back
        pendingBackTurns -= back
        partial = PartialPages(p.paginator, pages, p.reachedEnd)
        _state.value = s.copy(pagination = merged, pageIndex = index)
        if (back > 0) {
            anchor = pages[index].start
            savePosition(pages[index])
        }
    }

    fun nextPage() {
        val s = _state.value as? ReaderState.Ready ?: return
        if (!s.complete && s.pageIndex >= s.pagination.pageCount - 1) return // being extended (rare)
        goTo { it + 1 }
        extendPartialIfNeeded()
    }

    /** The page slide settled (or is settling) on [pageIndex]; keeps pages ready ahead. */
    fun showPage(pageIndex: Int) {
        goTo { pageIndex }
        extendPartialIfNeeded()
    }

    /** Jump to [pageIndex] (slider, "Go to page"); saves the reading position. */
    fun goToPage(pageIndex: Int) = goTo { pageIndex }

    /** Jump to a chapter from the table of contents: its title block and the page it is on. */
    fun goToChapter(blockIndex: Int, pageIndex: Int) {
        goTo { pageIndex }
        val s = _state.value as? ReaderState.Ready ?: return
        _state.value = s.copy(openedChapter = blockIndex)
    }

    fun previousPage() {
        val s = _state.value as? ReaderState.Ready ?: return
        if (!s.complete && s.pageIndex == 0) {
            if (pendingBackTurns < MAX_PENDING_TURNS) pendingBackTurns++
            return
        }
        goTo { it - 1 }
    }

    /** Main thread only (UI events), like all other state writes of a Ready state. */
    private inline fun goTo(change: (Int) -> Int) {
        val s = _state.value as? ReaderState.Ready ?: return
        val target = change(s.pageIndex).coerceIn(0, s.pagination.pageCount - 1)
        if (target == s.pageIndex) return
        anchor = s.pagination.pages[target].start
        _state.value = s.copy(pageIndex = target, openedChapter = null)
        savePosition(s.pagination.pages[target])
    }

    /** Keeps [PARTIAL_PAGES] / 2 pages ready ahead of the current partial page. */
    private fun extendPartialIfNeeded() {
        val s = _state.value as? ReaderState.Ready ?: return
        val p = partial ?: return
        if (s.complete || p.reachedEnd || extendJob?.isActive == true) return
        if (s.pageIndex < p.pages.size - PARTIAL_PAGES / 2) return
        val last = p.pages.last()
        extendJob = viewModelScope.launch {
            val more = withContext(Dispatchers.Default) { p.paginator.pagesFrom(last.start, PARTIAL_PAGES + 1).drop(1) }
            val current = _state.value as? ReaderState.Ready ?: return@launch
            if (current.complete || partial !== p) return@launch
            val pages = p.pages + more
            partial = PartialPages(p.paginator, pages, reachedEnd = more.size < PARTIAL_PAGES)
            _state.value = current.copy(pagination = Pagination(pages))
        }
    }

    /** A position to save: where the page starts and how far it has been read (its end). */
    private data class Saved(val start: Anchor, val readTo: Anchor)

    @Volatile private var latestPosition: Saved? = null
    private var savedPosition: Saved? = null // guarded by saveLock
    private val saveLock = Mutex()

    /**
     * Writes are launched per page turn and may run in any order on [saveScope]; each one saves
     * the *latest* position under a lock, so the final stored value is always the newest.
     */
    private fun savePosition(page: Page) = savePosition(page.start, page.end)

    /**
     * The shown page counts as read once the book is paginated, also without a page turn (a
     * one-page book, a book opened and closed; M2 QA F4). Only the progress moves: the position
     * stays [anchor], not the page start, so changing the page size back and forth never drifts.
     */
    private fun saveShownPage() {
        val s = _state.value as? ReaderState.Ready ?: return
        savePosition(anchor, s.pagination.pages[s.pageIndex].end)
    }

    private fun savePosition(start: Anchor, readTo: Anchor = start) {
        latestPosition = Saved(start, readTo)
        saveScope.launch {
            saveLock.withLock {
                val latest = latestPosition ?: return@withLock
                if (latest == savedPosition) return@withLock
                val index = positions ?: return@withLock
                repository.savePosition(bookId, index.positionOf(latest.start, latest.readTo))
                savedPosition = latest
            }
        }
    }

    companion object {
        private const val TAG = "Reader"

        /** A lookup whose sheet stays open this long is saved to the history. */
        const val SAVE_AFTER_MS = 1_500L

        /** Pages built ahead while the full pagination runs. */
        private const val PARTIAL_PAGES = 6
        private const val MAX_PENDING_TURNS = 20

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                val bookId = createSavedStateHandle().get<Long>("bookId") ?: -1L
                ReaderViewModel(
                    bookId, app.container.library, app.container.backgroundScope, app.container.paginationCache,
                    app.container.wordLookup, app.container.database.lookups(), app.container.explainer,
                    app.container.wordLookup,
                )
            }
        }
    }
}
