package com.bookreader.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bookreader.app.BookReaderApplication
import com.bookreader.app.data.BookEntity
import com.bookreader.app.library.ImportResult
import com.bookreader.app.library.LibraryRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One-off messages shown as a snackbar. */
sealed interface LibraryMessage {
    data class NotFb2(val fileName: String) : LibraryMessage
    data class AlreadyInLibrary(val title: String) : LibraryMessage
}

class LibraryViewModel(private val repository: LibraryRepository) : ViewModel() {

    /** null until the first database emission (avoids flashing the empty state). */
    val books: StateFlow<List<BookEntity>?> =
        repository.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<LibraryMessage>(Channel.BUFFERED)
    val messages: Flow<LibraryMessage> = _messages.receiveAsFlow()

    fun import(uri: Uri) {
        viewModelScope.launch {
            when (val result = repository.import(uri)) {
                is ImportResult.Imported -> Unit // the list updates from the database
                is ImportResult.Duplicate -> _messages.send(LibraryMessage.AlreadyInLibrary(result.existing.title))
                is ImportResult.Invalid -> _messages.send(LibraryMessage.NotFb2(repository.displayName(uri)))
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BookReaderApplication
                LibraryViewModel(app.container.library)
            }
        }
    }
}
