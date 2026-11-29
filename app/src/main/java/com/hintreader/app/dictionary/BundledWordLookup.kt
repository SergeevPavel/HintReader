package com.hintreader.app.dictionary

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.hintreader.dict.DictionaryLookup
import com.hintreader.dict.DictionaryStore
import com.hintreader.dict.EnglishNormalizer
import com.hintreader.dict.Lemma
import com.hintreader.dict.LookupResult
import com.hintreader.dict.MuellerDictionary
import com.hintreader.dict.PartOfSpeech
import com.hintreader.dict.PhraseFinder
import com.hintreader.dict.PhraseLookup
import com.hintreader.dict.PhraseMatch
import com.hintreader.dict.StoreFormIndex
import com.hintreader.dict.StoredArticle
import com.hintreader.dict.WordLookup
import com.hintreader.dict.DictionaryFile
import java.io.File

/**
 * The app's [WordLookup] and [PhraseLookup]: the dictionary file bundled in the assets (`dict/en-ru-<version>.db`,
 * built by scripts/build-dictionary.sh), Mueller's articles, English normalisation.
 *
 * SQLite cannot open a file inside the APK, so on first use the asset is copied to
 * `filesDir/dict/` under the same name, again after every app update (a development build
 * may change the data without a new version), and older copies are deleted. Blocking: the
 * first call may copy the file (~12 MB, ~60 ms on the tablet); call off the main thread.
 */
class BundledWordLookup(private val context: Context) : WordLookup, PhraseLookup {
    private val delegate: Pair<WordLookup, PhraseLookup> by lazy {
        val store = SqliteDictionaryStore(SQLiteDatabase.openDatabase(installedFile().path, null, SQLiteDatabase.OPEN_READONLY))
        val normalizer = EnglishNormalizer(StoreFormIndex(store))
        val words = DictionaryLookup(normalizer, listOf(MuellerDictionary(store)))
        words to PhraseFinder(normalizer, words)
    }

    override fun lookup(word: String): LookupResult = delegate.first.lookup(word)

    override fun find(text: String, span: IntRange, word: IntRange): PhraseMatch? = delegate.second.find(text, span, word)

    /** Opens the dictionary now (copying it if needed), so the first lookup is fast. */
    fun prepare() {
        delegate
    }

    /** One install at a time per process: several instances (app + tests) share the file. */
    private fun installedFile(): File = synchronized(INSTALL_LOCK) {
        val name = context.assets.list(ASSET_DIR).orEmpty().single { it.matches(FILE_NAME) }
        val dir = File(context.filesDir, ASSET_DIR).apply { mkdirs() }
        val target = File(dir, name)
        val appUpdated = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (!target.exists() || target.lastModified() < appUpdated) {
            val started = System.nanoTime()
            val part = File(dir, "$name.part")
            context.assets.open("$ASSET_DIR/$name").use { input -> part.outputStream().use { input.copyTo(it, 1 shl 16) } }
            check(part.renameTo(target)) { "cannot install $target" }
            Log.i(TAG, "installed $name in ${(System.nanoTime() - started) / 1_000_000} ms")
        }
        dir.listFiles()?.filter { it.name != name }?.forEach { it.delete() }
        target
    }

    private companion object {
        val INSTALL_LOCK = Any()
        const val TAG = "Dictionary"
        const val ASSET_DIR = "dict"
        val FILE_NAME = Regex("""en-ru-\d+\.db""")
    }
}

/** [DictionaryStore] on Android's SQLite. */
private class SqliteDictionaryStore(private val db: SQLiteDatabase) : DictionaryStore {
    override fun articles(source: String, key: String, loose: Boolean): List<StoredArticle> =
        db.rawQuery(DictionaryFile.SELECT_ARTICLES, arrayOf(key, if (loose) "1" else "0", source)).use { c ->
            buildList { while (c.moveToNext()) add(StoredArticle(c.getString(0), DictionaryFile.decompress(c.getBlob(1)))) }
        }

    override fun hasHeadword(source: String, key: String, loose: Boolean): Boolean =
        db.rawQuery(DictionaryFile.SELECT_HAS_HEADWORD, arrayOf(key, if (loose) "1" else "0", source)).use { it.moveToFirst() }

    override fun lemmas(form: String): List<Lemma> =
        db.rawQuery(DictionaryFile.SELECT_LEMMAS, arrayOf(form)).use { c ->
            buildList { while (c.moveToNext()) add(Lemma(c.getString(0), c.getInt(1) != 0, PartOfSpeech.parse(c.getString(2)))) }
        }
}
