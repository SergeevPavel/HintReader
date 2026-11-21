package com.bookreader.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.bookreader.app.ui.BookReaderNavHost
import com.bookreader.app.ui.theme.BookReaderTheme

class MainActivity : ComponentActivity() {

    /** Book requested via [EXTRA_BOOK_ID] (e.g. `adb shell am start ... --el bookId 5`), consumed once. */
    private val openRequest = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            BookReaderTheme {
                BookReaderNavHost(openBookRequest = openRequest.value, onOpenRequestHandled = { openRequest.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_BOOK_ID, -1L) ?: -1L
        if (id > 0) openRequest.value = id
    }

    companion object {
        const val EXTRA_BOOK_ID = "bookId"
    }
}
