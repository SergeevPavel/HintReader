package com.hintreader.dictbuilder

import com.hintreader.dict.DictionaryFile
import com.hintreader.dict.MuellerDictionary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.zip.GZIPInputStream
import kotlin.system.exitProcess

/**
 * Builds the dictionary file ([DictionaryFile]) from the downloaded sources:
 * - Mueller's English–Russian dictionary in DICT format (`mueller-*.index` + `.dict.dz`):
 *   the articles;
 * - English Wiktionary as extracted by kaikki.org (JSON lines, gzipped): the forms table
 *   (inflected form → lemma), kept only for lemmas that are Mueller headwords.
 *
 * Usage: `--mueller <dict dir> --kaikki <jsonl.gz> --out <file.db> --version <n> --sources <text>`
 * (see scripts/build-dictionary.sh).
 */
fun main(args: Array<String>) {
    val opts = args.toList().chunked(2).associate { (k, v) -> k.removePrefix("--") to v }
    val mueller = File(opts["mueller"] ?: usage())
    val kaikki = File(opts["kaikki"] ?: usage())
    val out = File(opts["out"] ?: usage())
    val version = opts["version"] ?: usage()
    val sources = opts["sources"] ?: usage()

    out.parentFile.mkdirs()
    out.delete()
    DriverManager.getConnection("jdbc:sqlite:${out.path}").use { db ->
        db.autoCommit = false
        db.createStatement().use { st -> DictionaryFile.SCHEMA.forEach(st::executeUpdate) }
        val keys = writeMueller(db, mueller)
        println("Mueller: ${keys.size} headword keys")
        val forms = readForms(kaikki, keys)
        writeForms(db, forms)
        println("Forms: ${forms.size} form → lemma pairs")
        db.prepareStatement("INSERT INTO meta(key, value) VALUES (?, ?)").use { st ->
            for ((k, v) in listOf("format" to DictionaryFile.FORMAT.toString(), "version" to version, "sources" to sources)) {
                st.setString(1, k); st.setString(2, v); st.executeUpdate()
            }
        }
        db.commit()
        db.autoCommit = true
        db.createStatement().use { it.executeUpdate("VACUUM") }
    }
    println("Wrote ${out.path} (${out.length() / 1024} KB)")
}

private fun usage(): Nothing {
    System.err.println("usage: --mueller <dir> --kaikki <jsonl.gz> --out <file.db> --version <n> --sources <text>")
    exitProcess(2)
}

/** Mueller's parts, in the order their articles are listed under one headword. */
private val MUELLER_PARTS = listOf("mueller-base", "mueller-abbrev", "mueller-names", "mueller-geo")

/** Writes all Mueller articles; returns the lowercased headwords. */
private fun writeMueller(db: Connection, dir: File): Set<String> {
    val keys = HashSet<String>()
    val article = db.prepareStatement("INSERT INTO article(id, source, headword, body) VALUES (?, ?, ?, ?)")
    val headword = db.prepareStatement("INSERT OR IGNORE INTO headword(key, loose, article) VALUES (?, ?, ?)")
    var id = 0L
    for (part in MUELLER_PARTS) {
        val data = GZIPInputStream(File(dir, "$part.dict.dz").inputStream()).use { it.readBytes() }
        val seen = HashSet<Pair<Long, Long>>()
        File(dir, "$part.index").forEachLine(Charsets.UTF_8) { line ->
            val (word, offset, length) = line.split('\t')
            if (word.startsWith("00database")) return@forEachLine // DICT metadata entries
            val at = decodeDictNumber(offset) to decodeDictNumber(length)
            if (!seen.add(at)) return@forEachLine
            val body = String(data, at.first.toInt(), at.second.toInt(), Charsets.UTF_8)
            // The index word has case and punctuation stripped (he'll → "hell"); the real
            // headword is the article's first line.
            val real = body.substringBefore('\n').trim()
            id++
            article.setLong(1, id); article.setString(2, MuellerDictionary.SOURCE)
            article.setString(3, real); article.setBytes(4, DictionaryFile.compress(body))
            article.executeUpdate()
            val key = real.lowercase()
            val loose = DictionaryFile.looseKey(real)
            headword.setString(1, key); headword.setInt(2, 0); headword.setLong(3, id); headword.executeUpdate()
            if (loose != key && loose.isNotEmpty()) {
                headword.setString(1, loose); headword.setInt(2, 1); headword.setLong(3, id); headword.executeUpdate()
            }
            keys += key
        }
    }
    article.close(); headword.close()
    return keys
}

/** DICT index numbers: base64 digits, most significant first. */
private fun decodeDictNumber(s: String): Long {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    return s.fold(0L) { n, c -> n * 64 + alphabet.indexOf(c).also { require(it >= 0) { "bad DICT number $s" } } }
}

/** Form tags that are not word forms (table headers, templates, transliterations). */
private val NOT_FORMS = setOf("table-tags", "inflection-template", "romanization")

/** Sense tags of `alt_of` links that are not spellings of the same word (*break* → *breakpoint*). */
private val NOT_SPELLINGS = setOf("abbreviation", "acronym", "initialism", "clipping", "ellipsis", "contraction")

/** Tags that make a form an uncommon reading of its lemma. */
private val UNCOMMON = setOf("archaic", "obsolete", "dialectal", "nonstandard", "rare", "poetic", "eye-dialect", "misspelling")

/** Tags of real inflections (as opposed to variants, related words, other parts of speech). */
private val INFLECTIONS = setOf(
    "past", "plural", "participle", "present", "third-person", "comparative", "superlative", "gerund",
)

/**
 * Reads form → lemma pairs (lowercase) from the kaikki.org extract; the value is true when
 * every occurrence of the pair is tagged uncommon.
 *
 * Kept: lemmas that are Mueller headwords, of more than one letter (*is* is also the plural of
 * the letter *i*), without apostrophes (*we'll* as a dialect spelling of *well* would make it a
 * lemma of *better*), without abbreviation-type links. A form that is a headword itself keeps
 * only inflection links (*left* → *leave*, *better* → *good*; not *better* → *bettor*, an
 * alternative spelling): its own article covers the rest.
 */
private fun readForms(file: File, headwords: Set<String>): Map<Pair<String, String>, Boolean> {
    val json = Json { ignoreUnknownKeys = true }
    val pairs = HashMap<Pair<String, String>, Boolean>()
    fun add(form: String, lemma: String, tags: List<String>) {
        val f = form.lowercase()
        val l = lemma.lowercase()
        if (f == l || ' ' in f || l !in headwords || l.count { it.isLetter() } < 2 || '\'' in l) return
        if (tags.any { it in NOT_SPELLINGS }) return
        if (f in headwords && tags.none { it in INFLECTIONS }) return
        val uncommon = tags.any { it in UNCOMMON }
        pairs[f to l] = (pairs[f to l] ?: true) && uncommon
    }
    fun JsonObject.tags() = (this["tags"] as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty()
    var lines = 0
    GZIPInputStream(file.inputStream(), 1 shl 16).bufferedReader(Charsets.UTF_8).useLines { seq ->
        for (line in seq) {
            lines++
            if ("\"forms\"" !in line && "\"form_of\"" !in line && "\"alt_of\"" !in line) continue
            val e = json.parseToJsonElement(line).jsonObject
            if (e.str("lang_code") != "en") continue
            val word = e.str("word") ?: continue
            (e["forms"] as? JsonArray)?.forEach { f ->
                val o = f.jsonObject
                val tags = o.tags()
                val form = o.str("form")
                if (form != null && tags.none { it in NOT_FORMS }) add(form, word, tags)
            }
            (e["senses"] as? JsonArray)?.forEach { s ->
                val sense = s.jsonObject
                val tags = sense.tags()
                for (k in listOf("form_of", "alt_of")) {
                    if (k == "alt_of" && tags.any { it in NOT_SPELLINGS }) continue
                    (sense[k] as? JsonArray)?.forEach { b -> b.jsonObject.str("word")?.let { add(word, it, tags) } }
                }
            }
        }
    }
    println("Wiktionary: $lines entries read")
    return pairs
}

private fun JsonObject.str(key: String): String? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.content

private fun writeForms(db: Connection, pairs: Map<Pair<String, String>, Boolean>) {
    db.prepareStatement("INSERT INTO form(form, lemma, uncommon) VALUES (?, ?, ?)").use { st ->
        for ((pair, uncommon) in pairs.entries.sortedWith(compareBy({ it.key.first }, { it.key.second }))) {
            st.setString(1, pair.first); st.setString(2, pair.second); st.setInt(3, if (uncommon) 1 else 0)
            st.executeUpdate()
        }
    }
}
