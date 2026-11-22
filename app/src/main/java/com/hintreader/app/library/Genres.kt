package com.hintreader.app.library

/**
 * English name of an FB2 genre code (`<genre>prose_classic</genre>` → "Classic prose").
 * Codes not in the table are made readable ("sf_steampunk" → "Sf steampunk") rather than hidden.
 */
fun genreName(code: String): String {
    val key = code.trim().lowercase()
    return GENRES[key] ?: key.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** The FB2 2.1 genre list (common codes). */
private val GENRES = mapOf(
    // Science fiction & fantasy
    "sf" to "Science fiction", "sf_history" to "Alternative history", "sf_action" to "Action science fiction",
    "sf_epic" to "Epic science fiction", "sf_heroic" to "Heroic fantasy", "sf_detective" to "Science fiction detective",
    "sf_cyberpunk" to "Cyberpunk", "sf_space" to "Space fiction", "sf_social" to "Social science fiction",
    "sf_horror" to "Horror & mystic", "sf_humor" to "Humorous science fiction", "sf_fantasy" to "Fantasy",
    "sf_postapocalyptic" to "Post-apocalyptic", "sf_stimpank" to "Steampunk", "sf_etc" to "Science fiction",
    // Detective & thriller
    "detective" to "Detective", "det_classic" to "Classic detective", "det_police" to "Police procedural",
    "det_action" to "Action", "det_irony" to "Ironic detective", "det_history" to "Historical detective",
    "det_espionage" to "Espionage", "det_crime" to "Crime", "det_political" to "Political detective",
    "det_maniac" to "Maniacs", "det_hard" to "Hard-boiled", "thriller" to "Thriller",
    // Prose
    "prose" to "Prose", "prose_classic" to "Classic prose", "prose_history" to "Historical prose",
    "prose_contemporary" to "Contemporary prose", "prose_counter" to "Counterculture",
    "prose_rus_classic" to "Russian classics", "prose_su_classics" to "Soviet classics",
    "prose_military" to "War prose", "literature_18" to "18th-century literature",
    "literature_19" to "19th-century literature", "literature_20" to "20th-century literature",
    // Romance
    "love" to "Romance", "love_contemporary" to "Contemporary romance", "love_history" to "Historical romance",
    "love_detective" to "Romantic suspense", "love_short" to "Short romance", "love_erotica" to "Erotica",
    "love_sf" to "Romantic fantasy",
    // Adventure
    "adventure" to "Adventure", "adv_western" to "Western", "adv_history" to "Historical adventure",
    "adv_indian" to "Adventures among Native Americans", "adv_maritime" to "Sea adventure",
    "adv_geo" to "Travel & geography", "adv_animal" to "Nature & animals",
    // Children
    "children" to "Children's books", "child_tale" to "Fairy tales", "child_verse" to "Verse for children",
    "child_prose" to "Prose for children", "child_sf" to "Science fiction for children",
    "child_det" to "Detective stories for children", "child_adv" to "Adventure for children",
    "child_education" to "Education for children",
    // Poetry & drama
    "poetry" to "Poetry", "dramaturgy" to "Drama",
    // Antique
    "antique" to "Antique literature", "antique_ant" to "Antique literature", "antique_european" to "European antique literature",
    "antique_russian" to "Old Russian literature", "antique_east" to "Ancient Eastern literature",
    "antique_myths" to "Myths & legends",
    // Science & education
    "science" to "Science", "sci_history" to "History", "sci_psychology" to "Psychology",
    "sci_culture" to "Cultural studies", "sci_religion" to "Religious studies", "sci_philosophy" to "Philosophy",
    "sci_politics" to "Politics", "sci_business" to "Business", "sci_juris" to "Law", "sci_linguistic" to "Linguistics",
    "sci_medicine" to "Medicine", "sci_phys" to "Physics", "sci_math" to "Mathematics", "sci_chem" to "Chemistry",
    "sci_biology" to "Biology", "sci_tech" to "Technology",
    // Computers
    "computers" to "Computers", "comp_www" to "Internet", "comp_programming" to "Programming",
    "comp_hard" to "Hardware", "comp_soft" to "Software", "comp_db" to "Databases", "comp_osnet" to "Operating systems & networks",
    // Reference
    "reference" to "Reference", "ref_encyc" to "Encyclopedias", "ref_dict" to "Dictionaries", "ref_ref" to "Reference",
    "ref_guide" to "Guidebooks",
    // Non-fiction
    "nonfiction" to "Non-fiction", "nonf_biography" to "Biography & memoirs", "nonf_publicism" to "Journalism",
    "nonf_criticism" to "Criticism", "design" to "Art & design", "nonf_military" to "Military history",
    // Religion
    "religion" to "Religion", "religion_rel" to "Religion", "religion_esoterics" to "Esoterics",
    "religion_self" to "Self-improvement",
    // Humor
    "humor" to "Humor", "humor_anecdote" to "Anecdotes", "humor_prose" to "Humorous prose", "humor_verse" to "Humorous verse",
    // Home & family
    "home" to "Home & family", "home_cooking" to "Cooking", "home_pets" to "Pets", "home_crafts" to "Hobbies & crafts",
    "home_entertain" to "Entertaining", "home_health" to "Health", "home_garden" to "Gardening", "home_diy" to "Do it yourself",
    "home_sport" to "Sports", "home_sex" to "Sex & relationships",
)
