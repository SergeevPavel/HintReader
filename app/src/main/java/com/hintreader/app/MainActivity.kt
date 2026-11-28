package com.hintreader.app

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hintreader.app.ui.HintReaderNavHost
import com.hintreader.app.ui.theme.HintReaderTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    /** Book requested via [EXTRA_BOOK_ID] (e.g. `adb shell am start ... --el bookId 5`), consumed once. */
    private val openRequest = mutableStateOf<Long?>(null)

    /** A file from another app ("Open with", "Share to"), consumed once (M2 T12). */
    private val fileRequest = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        val settings = (application as HintReaderApplication).container.settings
        // Read before the first frame (a tiny local file), so the app never flashes the wrong theme.
        val initialTheme = runBlocking { settings.theme.first() }
        // Before the window is attached: the display cutout mode it sets is applied only then.
        // Set later, Android 9–14 kept the window out of the cutout while the bars were hidden
        // (a black band at the top) and resized it whenever they showed or hid (B-52).
        edgeToEdge(initialTheme.isDark(isNightMode()))
        setContent {
            val theme by settings.theme.collectAsStateWithLifecycle(initialValue = initialTheme)
            val dark = theme.isDark(isSystemInDarkTheme())
            // System bar icons follow the app's theme, not the device's dark mode.
            DisposableEffect(dark) {
                edgeToEdge(dark)
                onDispose {}
            }
            HintReaderTheme(darkTheme = dark) {
                HintReaderNavHost(
                    openBookRequest = openRequest.value,
                    onOpenRequestHandled = { openRequest.value = null },
                    openFileRequest = fileRequest.value,
                    onOpenFileHandled = { fileRequest.value = null },
                )
            }
        }
    }

    private fun edgeToEdge(dark: Boolean) = enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
    )

    private fun isNightMode() =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent == null) return
        val file = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        if (file != null) {
            fileRequest.value = file
            return
        }
        val id = intent.getLongExtra(EXTRA_BOOK_ID, -1L)
        if (id > 0) openRequest.value = id
    }

    companion object {
        const val EXTRA_BOOK_ID = "bookId"

        // Navigation bar scrims of `enableEdgeToEdge()`'s default style.
        private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
