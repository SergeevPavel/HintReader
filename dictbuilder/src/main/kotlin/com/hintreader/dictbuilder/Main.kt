package com.hintreader.dictbuilder

import com.hintreader.dict.DictionaryFile
import com.hintreader.dict.MuellerDictionary
import com.hintreader.dict.PartOfSpeech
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
        val articles = writeMueller(db, mueller)
        println("Mueller: ${articles.size} headword keys")
        val forms = readForms(kaikki, articles)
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

/** Writes all Mueller articles; returns their text by lowercased headword. */
private fun writeMueller(db: Connection, dir: File): Map<String, String> {
    val keys = HashMap<String, String>()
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
            keys.merge(key, body) { a, b -> "$a\n$b" }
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
 * A form → lemma link: [uncommon] when every occurrence is tagged uncommon; [parts] the parts of
 * speech of the lemma entries listing it as an inflection (*minutest*: adjective).
 */
private class FormLink(var uncommon: Boolean, val parts: MutableSet<PartOfSpeech> = mutableSetOf())

/** Wiktionary's parts of speech that the forms table records. */
private val PARTS_OF_SPEECH = mapOf(
    "noun" to PartOfSpeech.Noun, "verb" to PartOfSpeech.Verb, "adj" to PartOfSpeech.Adjective, "adv" to PartOfSpeech.Adverb,
)

/**
 * Reads form → lemma links (lowercase) from the kaikki.org extract.
 *
 * Kept: lemmas that are Mueller headwords, of more than one letter (*is* is also the plural of
 * the letter *i*), without apostrophes (*we'll* as a dialect spelling of *well* would make it a
 * lemma of *better*), without abbreviation-type links. A form that is a headword itself keeps
 * only inflection links (*left* → *leave*, *better* → *good*; not *better* → *bettor*, an
 * alternative spelling): its own article covers the rest. Of those, only links its Mueller
 * article confirms (*said*: "от say", *was*: "гл. to be") or regular inflections of a lemma of
 * ≥ 3 letters (*leaves* → *leave*) — not *his* → *hi*, *has* → *ha*, *went* → *wend*.
 */
private fun readForms(file: File, mueller: Map<String, String>): Map<Pair<String, String>, FormLink> {
    val headwords = mueller.keys
    val json = Json { ignoreUnknownKeys = true }
    val pairs = HashMap<Pair<String, String>, FormLink>()
    fun add(form: String, lemma: String, tags: List<String>, pos: String?) {
        val f = form.lowercase()
        val l = lemma.lowercase()
        if (f == l || ' ' in f || l !in headwords || l.count { it.isLetter() } < 2 || '\'' in l) return
        if (tags.any { it in NOT_SPELLINGS }) return
        if (f in headwords && (tags.none { it in INFLECTIONS } || !confirmed(f, l, mueller.getValue(f), byReference = false))) return
        val uncommon = tags.any { it in UNCOMMON }
        val link = pairs.getOrPut(f to l) { FormLink(uncommon = true) }
        link.uncommon = link.uncommon && uncommon
        // Only real inflections tell the part of speech (a spelling variant may be any).
        if (tags.any { it in INFLECTIONS }) PARTS_OF_SPEECH[pos]?.let(link.parts::add)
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
            val pos = e.str("pos")
            (e["forms"] as? JsonArray)?.forEach { f ->
                val o = f.jsonObject
                val tags = o.tags()
                val form = o.str("form")
                if (form != null && tags.none { it in NOT_FORMS }) add(form, word, tags, pos)
            }
            (e["senses"] as? JsonArray)?.forEach { s ->
                val sense = s.jsonObject
                val tags = sense.tags()
                for (k in listOf("form_of", "alt_of")) {
                    if (k == "alt_of" && tags.any { it in NOT_SPELLINGS }) continue
                    (sense[k] as? JsonArray)?.forEach { b -> b.jsonObject.str("word")?.let { add(word, it, tags, pos) } }
                }
            }
        }
    }
    println("Wiktionary: $lines entries read")
    keepReferenced(pairs, mueller)
    return pairs
}

/** Mueller's article for [form] names [lemma] as its base ("от say", "гл. to be"). */
private fun referenced(lemma: String, article: String): Boolean =
    Regex("(?:от|гл\\.)\\s+(?:to\\s+)?" + Regex.escape(lemma) + "(?![\\p{L}'-])", RegexOption.IGNORE_CASE).containsMatchIn(article)

/** [lemma] is referenced by [form]'s article or, if [byReference] is false, [form] regularly inflects it. */
private fun confirmed(form: String, lemma: String, article: String, byReference: Boolean): Boolean =
    referenced(lemma, article) || (!byReference && lemma.length >= 3 && form in regularInflections(lemma))

/** Regular English inflections of [lemma]: -s/-es/-ies, -ed/-d/-ied, -ing, doubled consonants. */
private fun regularInflections(lemma: String): Set<String> {
    val out = mutableSetOf(lemma + "s", lemma + "es", lemma + "ed", lemma + "ing")
    if (lemma.endsWith("e")) out += setOf(lemma + "d", lemma.dropLast(1) + "ing")
    if (lemma.endsWith("y")) lemma.dropLast(1).let { out += setOf(it + "ies", it + "ied") }
    val last = lemma.last()
    if (last !in "aeiouwxy") out += setOf(lemma + last + "ed", lemma + last + "ing")
    return out
}

/**
 * For a form that is a headword: when its article names any of its lemmas, keep only those
 * (*does*: "гл. do" → *do*, not *doe*; *says* → *say*, not *saith*), and a verb when the named
 * ones have none: the article explains the noun reading only (*leaves*: "pl. от leaf" — also
 * *she leaves* → *leave*; *lives* → *life*, *live*; *imagines* → *imago*, *imagine*).
 */
private fun keepReferenced(pairs: MutableMap<Pair<String, String>, FormLink>, mueller: Map<String, String>) {
    val byForm = pairs.keys.filter { it.first in mueller }.groupBy { it.first }
    for ((form, links) in byForm) {
        val article = mueller.getValue(form)
        val referenced = links.filter { referenced(it.second, article) }
        if (referenced.isEmpty()) continue
        val namedVerb = referenced.any { PartOfSpeech.Verb in pairs.getValue(it).parts }
        for (link in links - referenced.toSet()) {
            if (!namedVerb && PartOfSpeech.Verb in pairs.getValue(link).parts) continue
            pairs.remove(link)
        }
    }
}

private fun JsonObject.str(key: String): String? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.content

private fun writeForms(db: Connection, pairs: Map<Pair<String, String>, FormLink>) {
    db.prepareStatement("INSERT INTO form(form, lemma, uncommon, pos) VALUES (?, ?, ?, ?)").use { st ->
        for ((pair, link) in pairs.entries.sortedWith(compareBy({ it.key.first }, { it.key.second }))) {
            st.setString(1, pair.first); st.setString(2, pair.second); st.setInt(3, if (link.uncommon) 1 else 0)
            st.setString(4, PartOfSpeech.format(link.parts))
            st.executeUpdate()
        }
    }
}
