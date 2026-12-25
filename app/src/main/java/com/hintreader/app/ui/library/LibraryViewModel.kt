package com.hintreader.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.ImportResult
import com.hintreader.app.library.LibraryRepository
import com.hintreader.app.library.LibrarySort
import com.hintreader.app.library.Shelf
import com.hintreader.app.library.byAuthor
import com.hintreader.app.library.byGenre
import com.hintreader.app.library.sortBooks
import com.hintreader.app.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One-off messages shown as a snackbar. */
sealed interface LibraryMessage {
    data class NotABook(val fileName: String) : LibraryMessage
    data class Protected(val fileName: String) : LibraryMessage
    data class AlreadyInLibrary(val title: String) : LibraryMessage
    /** A file from another app is in the library: open it in the reader. */
    data class Open(val bookId: Long) : LibraryMessage
}

/** The whole library, arranged for its views. */
data class LibraryState(
    /** Last opened first. */
    val recent: List<BookEntity>,
    val sort: LibrarySort = LibrarySort.DEFAULT,
    val asList: Boolean = false,
) {
    val books: List<BookEntity> = sortBooks(recent, sort)
    val authors: List<Shelf> = byAuthor(recent)
    val genres: List<Shelf> = byGenre(recent)
}

class LibraryViewModel(private val repository: LibraryRepository, private val settings: Settings) : ViewModel() {

    /** null until the first database emission (avoids flashing the empty state). */
    val state: StateFlow<LibraryState?> =
        combine(repository.books, settings.librarySort, settings.libraryAsList, ::LibraryState)
            .flowOn(Dispatchers.Default) // sorting and grouping
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<LibraryMessage>(Channel.BUFFERED)
    val messages: Flow<LibraryMessage> = _messages.receiveAsFlow()

    /** Number of imports in progress (drives the progress indicator). */
    private val _importing = MutableStateFlow(0)
    val importing: StateFlow<Int> = _importing.asStateFlow()

    init {
        viewModelScope.launch { repository.readMissingGenres() }
    }

    fun sort(sort: LibrarySort) {
        viewModelScope.launch { settings.setLibrarySort(sort) }
    }

    fun showAsList(asList: Boolean) {
        viewModelScope.launch { settings.setLibraryAsList(asList) }
    }

    /** A file picked with "+": added to the library, which then lists it. */
    fun import(uri: Uri) = importThen(uri) { result ->
        when (result) {
            is ImportResult.Imported -> Unit // the list updates from the database
            is ImportResult.Duplicate -> _messages.send(LibraryMessage.AlreadyInLibrary(result.existing.title))
            is ImportResult.Invalid -> _messages.send(refusal(result, uri))
        }
    }

    /** A file from another app: added (or found in the library) and opened. */
    fun open(uri: Uri) = importThen(uri) { result ->
        when (result) {
            is ImportResult.Imported -> _messages.send(LibraryMessage.Open(result.book.id))
            is ImportResult.Duplicate -> _messages.send(LibraryMessage.Open(result.existing.id))
            is ImportResult.Invalid -> _messages.send(refusal(result, uri))
        }
    }

    private suspend fun refusal(result: ImportResult.Invalid, uri: Uri): LibraryMessage {
        val name = repository.displayName(uri)
        return if (result.isProtected) LibraryMessage.Protected(name) else LibraryMessage.NotABook(name)
    }

    private fun importThen(uri: Uri, then: suspend (ImportResult) -> Unit) {
        viewModelScope.launch {
            _importing.update { it + 1 }
            val result = try {
                repository.import(uri)
            } finally {
                _importing.update { it - 1 }
            }
            then(result)
        }
    }

    fun delete(book: BookEntity) {
        viewModelScope.launch { repository.delete(book) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                LibraryViewModel(app.container.library, app.container.settings)
            }
        }
    }
}
