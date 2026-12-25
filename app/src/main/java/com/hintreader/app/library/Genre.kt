package com.hintreader.app.library

import com.hintreader.app.library.Genre.*

/**
 * The library's genres: one short list for the genre codes of FB2, the free-form subjects of EPUB
 * and the categories of Project Gutenberg. In the order they are shown: alphabetical, [Other] last.
 */
enum class Genre(val title: String) {
    Adventure("Adventure"),
    Arts("Arts and culture"),
    Biography("Biography"),
    Children("Children and young adults"),
    Classics("Classics"),
    Crime("Crime and mystery"),
    Reference("Education and reference"),
    Health("Health"),
    History("History"),
    Home("Home and hobbies"),
    Humour("Humour"),
    Myths("Myths and folklore"),
    Novels("Novels"),
    Philosophy("Philosophy and religion"),
    Plays("Plays"),
    Poetry("Poetry"),
    Romance("Romance"),
    Science("Science and technology"),
    Fantastic("Science fiction and fantasy"),
    ShortStories("Short stories"),
    Society("Society and business"),
    Travel("Travel"),
    Other("Other"),
}

/**
 * The genres of a book from what its file (or the catalog) says; several are common, [Other] if
 * nothing is known. Never empty.
 */
fun genresOf(raw: List<String>): Set<Genre> {
    val found = raw.flatMap { fromCode(it.trim().lowercase()) ?: fromSubject(it) }.toSortedSet()
    // "England -- Fiction" says only that it is a story: a novel, if nothing tells more.
    if (found.none { it in FICTION_WORDS } && raw.any { STORY.containsMatchIn(it) }) found += Novels
    if (found.size > 1) found -= Other
    return found.ifEmpty { setOf(Other) }
}

/** An FB2 genre code: the exact one, else its group (`sf_new_one` → `sf_`); null if it is not one. */
private fun fromCode(code: String): List<Genre>? =
    CODES[code] ?: if (CODE.matches(code)) GROUPS.entries.firstOrNull { code.startsWith(it.key) }?.value else null

private val CODE = Regex("[a-z]+_[a-z0-9_]+")

private val GROUPS = mapOf(
    "sf_" to listOf(Fantastic), "det_" to listOf(Crime), "thriller_" to listOf(Crime), "prose_" to listOf(Novels), "love_" to listOf(Romance),
    "adv_" to listOf(Adventure), "child_" to listOf(Children), "poetry_" to listOf(Poetry), "antique_" to listOf(Classics),
    "literature_" to listOf(Classics), "sci_" to listOf(Science), "comp_" to listOf(Science), "ref_" to listOf(Reference), "nonf_" to listOf(Arts),
    "religion_" to listOf(Philosophy), "humor_" to listOf(Humour), "home_" to listOf(Home),
)

private val CODES = mapOf(
    "sf" to listOf(Fantastic), "sf_detective" to listOf(Fantastic, Crime), "sf_humor" to listOf(Fantastic, Humour), "fantasy" to listOf(Fantastic),
    "detective" to listOf(Crime), "thriller" to listOf(Crime),
    "prose" to listOf(Novels), "prose_classic" to listOf(Classics), "prose_rus_classic" to listOf(Classics), "prose_su_classics" to listOf(Classics),
    "story" to listOf(ShortStories), "great_story" to listOf(ShortStories), "novelette" to listOf(ShortStories),
    "love" to listOf(Romance), "love_detective" to listOf(Romance, Crime), "love_sf" to listOf(Romance, Fantastic),
    "adventure" to listOf(Adventure), "adv_geo" to listOf(Adventure, Travel),
    "children" to listOf(Children), "child_verse" to listOf(Children, Poetry),
    "poetry" to listOf(Poetry), "dramaturgy" to listOf(Plays), "drama" to listOf(Plays), "comedy" to listOf(Plays), "tragedy" to listOf(Plays),
    "antique" to listOf(Classics), "antique_myths" to listOf(Myths), "folklore" to listOf(Myths), "folk_tale" to listOf(Myths), "epic" to listOf(Myths),
    "science" to listOf(Science), "sci_history" to listOf(History), "sci_psychology" to listOf(Society), "sci_culture" to listOf(Arts),
    "sci_religion" to listOf(Philosophy), "sci_philosophy" to listOf(Philosophy), "sci_politics" to listOf(Society), "sci_business" to listOf(Society),
    "sci_juris" to listOf(Society), "sci_linguistic" to listOf(Arts), "sci_medicine" to listOf(Health),
    "computers" to listOf(Science), "reference" to listOf(Reference), "ref_guide" to listOf(Travel),
    "nonfiction" to listOf(Other), "nonf_biography" to listOf(Biography), "nonf_military" to listOf(History), "design" to listOf(Arts),
    "religion" to listOf(Philosophy), "religion_self" to listOf(Society), "humor" to listOf(Humour), "humor_verse" to listOf(Humour, Poetry),
    "home" to listOf(Home), "home_health" to listOf(Health),
)

/**
 * A subject heading or a category in words: "Sea stories", "Pirates -- Fiction". What a story is
 * *about* is not its genre: "Great Britain -- History -- Fiction" is not a book on history.
 */
private fun fromSubject(subject: String): List<Genre> {
    val fiction = FICTION_WORDS.filterValues { it.containsMatchIn(subject) }.keys.toList()
    if (fiction.isNotEmpty()) return fiction
    if (STORY.containsMatchIn(subject)) return listOf(Novels).takeIf { NOVEL.containsMatchIn(subject) }.orEmpty()
    return FACT_WORDS.filterValues { it.containsMatchIn(subject) }.keys.toList()
}

private fun words(pattern: String) = Regex("(?<![\\p{L}])(?:$pattern)", RegexOption.IGNORE_CASE)

private val STORY = words("fiction|stories|novels?(?!\\p{L})|проза|роман")
private val NOVEL = words("(?:didactic|psychological|domestic|historical|political|epistolary|autobiographical|gothic|war|general|literary) fiction|novels?(?!\\p{L})|bildungsroman|проза|роман")

private val FICTION_WORDS = mapOf(
    Adventure to words("adventure|sea stories|pirates?(?!\\p{L})|treasure|shipwreck|whaling|western stories|приключен"),
    Children to words("child|juvenile|young adult|fairy tales|для детей|детск|сказк"),
    Classics to words("classics|классик|классическ"),
    Crime to words("detective|mystery|crime|murder|private investigators|thriller|spy stories|espionage|детектив|триллер"),
    Humour to words("humou?r|satir|comic|юмор|сатир"),
    Myths to words("mytholog|folklore|legends|fables|fairy tales|мифы|фольклор|легенд"),
    Plays to words("drama(?!\\p{L})|dramas|plays(?!\\p{L})|traged|comed|пьес|драматург"),
    Poetry to words("poetry|poems|poets|verse|sonnets|поэзи|стих"),
    Romance to words("love stories|romance|courtship|любовн"),
    Fantastic to words("science[- ]fiction|fantasy|time travel|dystopia|ghost stories|horror|supernatural|paranormal|vampires|steampunk|фантаст|фэнтези|ужас"),
    ShortStories to words("short stories|рассказ"),
)

private val FACT_WORDS = mapOf(
    Arts to words("arts?(?!\\p{L})|music|architect|painting|photograph|fashion|essays|criticism|language|linguist|journalism|искусств|культур|языкозн"),
    Biography to words("biograph|autobiograph|memoirs?|diaries|correspondence|биограф|мемуар"),
    Reference to words("dictionar|encyclop|handbooks|textbook|study and teaching|education|teaching|справочн|словар|образован"),
    Health to words("health|medicine|medical|diet|nutrition|disease|здоров|медицин"),
    History to words("history|histories|archaeolog|war(?!\\p{L})|истори"),
    Home to words("cook|garden|sports?(?!\\p{L})|games|hobb|crafts|pets|hunting|fishing|how to|кулинар|спорт"),
    Philosophy to words("philosoph|ethics|relig|christian|bible|theolog|buddhis|islam|spiritual|философ|религ"),
    Science to words("science(?!\\p{L})|physics|chemistry|biolog|mathemat|algebra|geometry|astronom|engineering|technolog|computer|natural history|evolution|geolog|botan|физик|математик|наук"),
    Society to words("politic|econom|business|management|sociolog|social|psycholog|psychiatr|law(?!\\p{L})|commerce|политик|экономик|бизнес|психолог"),
    Travel to words("travel|voyages|guidebooks|путешеств"),
)
