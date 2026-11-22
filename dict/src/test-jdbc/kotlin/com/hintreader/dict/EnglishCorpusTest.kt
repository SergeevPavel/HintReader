package com.hintreader.dict

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The normaliser and the bundled dictionary on the English QA corpus (testdata/corpus/br_en_*,
 * scripts/fetch-corpus.sh): how many words find an article, and samples of how they were
 * reached for review. Skipped when the corpus or the dictionary file is absent.
 */
class EnglishCorpusTest {

    @Test
    fun coverage() {
        val books = File("../testdata/corpus").listFiles { f -> f.name.startsWith("br_en_") && f.name.endsWith(".fb2") }
            ?.sorted().orEmpty()
        val file = JdbcStore.bundledFile()
        assumeTrue("English corpus or dictionary file missing", books.isNotEmpty() && file != null)
        JdbcStore(file!!).use { store ->
            val lookup = DictionaryLookup(EnglishNormalizer(StoreFormIndex(store)), listOf(MuellerDictionary(store)))
            val report = CoverageReport(lookup)
            for (book in books) report.add(book.name.removePrefix("br_en_").removeSuffix(".fb2"), fb2Text(book.readText()))
            println(report.summary(samples = 25))
            // Spike (M3 T1, Python prototype): 95.1 % of distinct words with Mueller.
            assertTrue("distinct coverage ${report.distinctCoverage}", report.distinctCoverage >= 0.951)
        }
    }

    /** Body text of an FB2 file, tags removed (good enough for word statistics). */
    private fun fb2Text(xml: String): String =
        xml.substring(xml.indexOf("<body").coerceAtLeast(0))
            .replace(Regex("(?s)<binary.*?</binary>"), " ") // embedded images (base64)
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
}
