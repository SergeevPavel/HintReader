package com.bookreader.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.bookreader.app.BookReaderApplication
import com.bookreader.app.library.ImportResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Debug-only import shortcut for automated device tests (bypasses the system file picker).
 *
 * Usage (see `scripts/device.sh import`):
 *   adb push book.fb2 /sdcard/Android/data/com.bookreader.app/files/debug-import/
 *   adb shell am broadcast -n com.bookreader.app/.debug.DebugImportReceiver --es file book.fb2
 *
 * Only files in the app's own external `debug-import` directory can be imported; the file is
 * deleted afterwards. The result is logged with tag `DebugImport`.
 */
class DebugImportReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("file")?.substringAfterLast('/')
        val dir = context.getExternalFilesDir("debug-import")
        val file = if (name != null && dir != null) File(dir, name) else null
        if (file == null || !file.isFile) {
            Log.w(TAG, "RESULT missing: '$name' not found in $dir")
            return
        }
        val pending = goAsync()
        val repository = (context.applicationContext as BookReaderApplication).container.library
        scope.launch {
            try {
                val result = file.inputStream().use { repository.import(it, file.name) }
                Log.i(TAG, "RESULT ${result.code()}: ${file.name}")
            } catch (e: Exception) {
                Log.e(TAG, "RESULT error: ${file.name}", e)
            } finally {
                file.delete()
                pending.finish()
            }
        }
    }

    private fun ImportResult.code() = when (this) {
        is ImportResult.Imported -> "imported id=${book.id}"
        is ImportResult.Duplicate -> "duplicate id=${existing.id}"
        is ImportResult.Invalid -> "invalid"
    }

    private companion object {
        const val TAG = "DebugImport"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
