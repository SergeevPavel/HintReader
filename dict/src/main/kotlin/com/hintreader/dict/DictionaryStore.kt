package com.hintreader.dict

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Storage of the dictionary file ([DictionaryFile] describes its format). The app implements it
 * on Android's SQLite, tests and the build tool on JDBC.
 */
interface DictionaryStore {
    /**
     * Articles of [source] whose lowercased headword is [key] or, if [loose], whose
     * [DictionaryFile.looseKey] is [key] (and differs from the headword), in file order.
     */
    fun articles(source: String, key: String, loose: Boolean = false): List<StoredArticle>

    /** Whether [source] has an article for [key] (see [articles]). */
    fun hasHeadword(source: String, key: String, loose: Boolean = false): Boolean

    /** Lemmas of the lowercase word form [form] (the forms table), common ones first. */
    fun lemmas(form: String): List<Lemma>
}

/** @property body the article's source markup, decompressed. */
class StoredArticle(val headword: String, val body: String)

/** The forms table of a [DictionaryStore] as a [FormIndex]. */
class StoreFormIndex(private val store: DictionaryStore) : FormIndex {
    override fun lemmas(form: String): List<Lemma> = store.lemmas(form)
}

/**
 * Format of the dictionary file: one SQLite database, built by `:dictbuilder`.
 *
 * - `meta(key, value)`: `format` ([FORMAT]), `version` (data version, also in the file name),
 *   `sources` (what it was built from).
 * - `article(id, source, headword, body)`: `body` is the article's UTF-8 source markup,
 *   raw-deflate compressed ([compress] / [decompress]); `source` names the dictionary
 *   ([MuellerDictionary.SOURCE]), so several can share one file.
 * - `headword(key, article, loose)`: lowercased headword → article id (`loose` = 0), and the
 *   [looseKey] → article id when it differs (`loose` = 1): *pocketbook* → *pocket-book*.
 * - `form(form, lemma, uncommon, pos)`: lowercase word form → lowercase lemma (only lemmas that
 *   are headwords); `uncommon` = 1 when the form is archaic, obsolete, dialectal or nonstandard;
 *   `pos`: the parts of speech of the lemma it inflects ([PartOfSpeech.code]s, space-separated;
 *   empty when unknown).
 */
object DictionaryFile {
    const val FORMAT = 2

    val SCHEMA = listOf(
        "CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID",
        "CREATE TABLE article(id INTEGER PRIMARY KEY, source TEXT NOT NULL, headword TEXT NOT NULL, body BLOB NOT NULL)",
        "CREATE TABLE headword(key TEXT NOT NULL, loose INTEGER NOT NULL, article INTEGER NOT NULL, PRIMARY KEY(key, loose, article)) WITHOUT ROWID",
        "CREATE TABLE form(form TEXT NOT NULL, lemma TEXT NOT NULL, uncommon INTEGER NOT NULL, pos TEXT NOT NULL, PRIMARY KEY(form, lemma)) WITHOUT ROWID",
    )

    const val SELECT_ARTICLES =
        "SELECT a.headword, a.body FROM headword h JOIN article a ON a.id = h.article " +
            "WHERE h.key = ? AND h.loose = ? AND a.source = ? ORDER BY a.id"
    const val SELECT_HAS_HEADWORD =
        "SELECT 1 FROM headword h JOIN article a ON a.id = h.article " +
            "WHERE h.key = ? AND h.loose = ? AND a.source = ? LIMIT 1"
    const val SELECT_LEMMAS = "SELECT lemma, uncommon, pos FROM form WHERE form = ? ORDER BY uncommon, lemma"

    /** A headword without letter case and punctuation: only letters and digits. */
    fun looseKey(headword: String): String = headword.lowercase().filter { it.isLetterOrDigit() }

    fun compress(text: String): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        try {
            deflater.setInput(text.toByteArray(Charsets.UTF_8))
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    fun decompress(bytes: ByteArray): String {
        val inflater = Inflater(true)
        try {
            inflater.setInput(bytes)
            val out = ByteArrayOutputStream(bytes.size * 4)
            val buf = ByteArray(8192)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
            }
            return out.toString(Charsets.UTF_8.name())
        } finally {
            inflater.end()
        }
    }
}
