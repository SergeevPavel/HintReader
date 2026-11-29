package com.hintreader.dict

import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/** [DictionaryStore] on JDBC, for tests against the real dictionary file. */
class JdbcStore(file: File) : DictionaryStore, AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:${file.path}?open_mode=1")

    override fun articles(source: String, key: String, loose: Boolean): List<StoredArticle> =
        db.prepareStatement(DictionaryFile.SELECT_ARTICLES).use { st ->
            st.setString(1, key); st.setInt(2, if (loose) 1 else 0); st.setString(3, source)
            st.executeQuery().use { rs ->
                buildList { while (rs.next()) add(StoredArticle(rs.getString(1), DictionaryFile.decompress(rs.getBytes(2)))) }
            }
        }

    override fun hasHeadword(source: String, key: String, loose: Boolean): Boolean =
        db.prepareStatement(DictionaryFile.SELECT_HAS_HEADWORD).use { st ->
            st.setString(1, key); st.setInt(2, if (loose) 1 else 0); st.setString(3, source)
            st.executeQuery().use { it.next() }
        }

    override fun lemmas(form: String): List<Lemma> =
        db.prepareStatement(DictionaryFile.SELECT_LEMMAS).use { st ->
            st.setString(1, form)
            st.executeQuery().use { rs -> buildList { while (rs.next()) add(Lemma(rs.getString(1), rs.getInt(2) != 0, PartOfSpeech.parse(rs.getString(3)))) } }
        }

    fun meta(key: String): String? =
        db.prepareStatement("SELECT value FROM meta WHERE key = ?").use { st ->
            st.setString(1, key)
            st.executeQuery().use { if (it.next()) it.getString(1) else null }
        }

    /** Every article: headword and raw body (whole-dictionary tests). */
    fun allArticles(): Sequence<Pair<String, String>> = sequence {
        db.prepareStatement("SELECT headword, body FROM article").use { st ->
            st.executeQuery().use { rs -> while (rs.next()) yield(rs.getString(1) to DictionaryFile.decompress(rs.getBytes(2))) }
        }
    }

    override fun close() = db.close()

    companion object {
        /** The dictionary file bundled with the app, or null if it has not been built. */
        fun bundledFile(): File? =
            File("../app/src/main/assets/dict").listFiles { f -> f.name.matches(Regex("en-ru-\\d+\\.db")) }?.singleOrNull()
    }
}
