package com.hintreader.app.debug

import android.app.Activity
import android.os.Bundle
import android.util.Log
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.library.ImportResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Debug-only import shortcut for automated device tests (bypasses the system file picker).
 * An invisible activity rather than a broadcast receiver: the baseline Huawei device may block
 * broadcasts to the app ("targets O+, restricted"), but activity starts from adb always work.
 *
 * Usage (see `scripts/device.sh import`):
 *   adb push book.fb2 /sdcard/Android/data/com.hintreader.app/files/debug-import/
 *   adb shell am start -n com.hintreader.app/.debug.DebugImportActivity --es file book.fb2
 *
 * Only files in the app's own external `debug-import` directory can be imported; the file is
 * deleted afterwards. The result is logged with tag `DebugImport` (`RESULT ...`).
 */
class DebugImportActivity : Activity() {

    private val scope: CoroutineScope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val name = intent.getStringExtra("file")?.substringAfterLast('/')
        val dir = getExternalFilesDir("debug-import")
        val file = if (name != null && dir != null) File(dir, name) else null
        if (file == null || !file.isFile) {
            Log.w(TAG, "RESULT missing: '$name' not found in $dir")
            finish()
            return
        }
        val repository = (application as HintReaderApplication).container.library
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { file.inputStream().use { repository.import(it, file.name) } }
                Log.i(TAG, "RESULT ${result.code()}: ${file.name}")
            } catch (e: Exception) {
                Log.e(TAG, "RESULT error: ${file.name}", e)
            } finally {
                file.delete()
                finish()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun ImportResult.code() = when (this) {
        is ImportResult.Imported -> "imported id=${book.id}"
        is ImportResult.Duplicate -> "duplicate id=${existing.id}"
        is ImportResult.Invalid -> "invalid"
    }

    private companion object {
        const val TAG = "DebugImport"
    }
}
