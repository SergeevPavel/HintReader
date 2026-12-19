# Dictionary

How a pressed word becomes a dictionary article: the data, the file in the app, the
normalisation and the lookup rules. The reader side (which word is under the finger, the
sheet, the highlight) is in [ARCHITECTURE.md](ARCHITECTURE.md#word-translation); the sources'
licences in [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

`:dict` is pure Kotlin/JVM: tested on the JVM and, compiled into the Android test APK, on the
device ([DEVICE_TESTING.md](DEVICE_TESTING.md#instrumented-tests)).

## Boundaries

The app sees only `WordLookup.lookup(word) → LookupResult`: entries with headword, how the word
led there, `ArticleText` and source name, plus a trace of the forms tried.
- `DictionaryLookup` combines a `WordNormalizer` (language) with `Dictionary`s (sources, in
  order of preference).
- `Dictionary` and the forms table read a `DictionaryStore` (storage).
- `AppContainer` wires `BundledWordLookup`: the bundled file on Android's SQLite.

*Why:* the dictionary and the normalisation can be improved or replaced (another source,
better rules) without touching the UI (PM).

## Sources

- Articles: V. K. Mueller's English–Russian dictionary, 7th edition (mueller-dict 3.1.1,
  GPL-2.0; 53.7k headwords incl. abbreviations, names, places).
- Word forms: English Wiktionary via kaikki.org (CC BY-SA 4.0), only pairs whose lemma is a
  Mueller headword (~102k), see *Forms table*.
- Credits in Settings → About.

*Why:* the only complete open English–Russian dictionary found; Wiktionary has the most
complete inflection data.

## Article model

`ArticleText`: paragraphs (indent level) of styled runs (plain, marker, transcription, label).
The file stores each source's raw markup; `MuellerFormatter` converts it at lookup time (in
transcriptions also the colon after a long vowel into the length mark `ː`). A
paragraph opening a homonym or numbered part of speech carries its part of speech (first label
`_n.`, `_v.`, `_a.`, `_adv.`), the forms it lists ("2. _v. (led)") and whether its homonym is
obsolete, archaic, poetic or dialect.

The phrasal-verb (`#)`) and idiom (`*)`) sections are split into one paragraph per entry, all
at the section's indent, each with its `Phrase` (the English lead: *give up*, *to give smb.
the slip*). A part (between `;` outside parentheses) starts a new entry when it starts with
the headword and an English word (phrasal verbs) or with an English word (idioms), unless it
repeats the current entry's phrase (*come down with your money!*). `BundledDictionaryTest`
checks over the whole dictionary that no letter of any article is lost (1.8k phrasal verbs,
5k idioms).

*Why:* the UI renders one model for any source; better formatting never needs a data rebuild.
An entry of its own can be the focused block.

## Words

`Words`: letters with inner apostrophes and hyphens (*I'll*, *well-made*), soft hyphens
ignored, a trailing apostrophe kept for the normaliser (*goin'*). One definition for the word
under the finger and for corpus measurements.

*Why:* what the reader presses and what is measured are the same thing.

## Sentences

`Sentences.around(paragraph, word)` → `SentenceContext`: the sentence a pressed word was read
in, saved with lookups and sent to an AI model. A sentence ends at `.` `!` `?` `…` (with
closing quotes or brackets) unless a lowercase letter follows (*“Yes!” he said.* stays one),
the full stop belongs to an abbreviation (*Mr.*, *e.g.*) or an initial (*J. R. R.*), or no
space follows (*3.5*). A sentence of fewer than 6 words takes the previous one (the next one
at the paragraph's start); a context longer than 400 characters is cut at spaces around the
word, with "…". Soft hyphens are removed. Measured on the corpus (`SentencesCorpusTest`, 852k
words): 156 characters on average, two sentences for 2.6 % of the words, cut for 4.2 %.

*Why:* a sentence is the context a reader (and a model) needs; the paragraph is often far
longer, a single short line of dialogue too little.

## Normalisation

`EnglishNormalizer` produces candidates of four kinds:
- **exact:** the cleaned word, lowercase, with a leading apostrophe (*'tis*);
- **known:** the forms table; possessives; contractions from a closed table (*don't* → *do*,
  *I'll* → *I*, *'ll*, *will*); a dropped g (*goin'*); dialect *a-going*;
- **guess:** suffix rules for inflections and derivations (*-ies*, *-ed*, *-ing*, doubled
  consonants, *-ly*, *-ically*, *-ness*, British *-ise* → *-ize*); never for hyphenated words;
- **parts** of a compound (*innocent-looking* → *innocent*, *look*).

*Why:* measured on the corpus (`EnglishCorpusTest`): 96.2 % of distinct words of 10 classics,
95.2 % of Lord of the Rings; the misses are dialect and invented words.

## Lookup policy

- Every exact or known candidate with an article is shown (*went*: "went", then "go"), at most
  3 headwords; a guess only when nothing else matched (the first with an article); compound
  parts only when the whole word has no article.
- An all-capital headword (*IS*) is shown for an ordinary word only when nothing else has that
  key.
- A form whose lemma has one part of speech in the forms table opens the lemma's article at
  that block (`DictEntry.focus`): the block listing the form (*led*: lead II), else the only
  one outside uncommon homonyms (*tired*: tire III); none when several remain (*peering*: peer
  I or II) or when the article starts with it (*went*: go).
- `DictionarySheet` marks the focused block with a bar and, unless it is already in view at
  half height, scrolls it to the top; a short article gets empty space after it so it can
  scroll that far, and the sheet stays at half height so the pressed word stays visible.

*Why:* showing the word's own entry and its lemma covers ambiguous forms (*left*, *found*)
without guessing which is meant.

## Expressions

`PhraseFinder` (`PhraseLookup`) finds the expression a pressed word is part of, in its
sentence (`Sentences.span`):
- **multi-word headwords** of 2–4 neighbouring words (*ad hoc*);
- **entries** (`Phrase`) of the articles of the words up to 4 before and after the pressed one:
  every word of the phrase must occur in order, as one of its forms (*gave* = *give*), the
  pressed word among them. Phrasal verbs allow up to 2 words between their words (*gave it
  up*); idioms none. Placeholders: *smb.*/*smth.* 1–3 words, *one's* a possessive, *oneself* a
  reflexive. A leading *to* is dropped.
- The best match: more fixed words, then a tighter span, placeholders count against it.
- Skipped as too common to mean the expression: phrasal verbs of *be*, *have*, *do*; two-word
  phrases ending in *it* or *to* or starting with *to*; phrases with an ellipsis or ending in
  `!`.

The match goes first in the result, opened at its entry (`DictEntry.focus`, `via` "gave … up →
give up"); the app highlights all its words. Measured on the corpus (`PhraseFinderTest`, every
400th word): 7.6 % of presses find an expression; about 9 in 10 of the reviewed samples are
right (the misses are literal uses: "walked quickly over to Wilson" is not *walk over*). A
press with the search takes 110–160 ms on the tablet (single word: ~4 ms).

*Why:* the dictionary already has the expressions in its articles: no index or new file
version is needed. A wrong match costs a scroll in the right article.

## Forms table

Wiktionary form → lemma pairs, filtered:
- the lemma is a Mueller headword; the form has ≥ 2 letters and no apostrophe; no
  abbreviation-type links;
- a form that is a headword itself keeps only inflection links (*left* → *leave*, *better* →
  *good*, not *better* → *bettor*); when its article names some of its lemmas, only those,
  plus a verb if none of them is one (*does* → *do*, not *doe*; *leaves* → *leaf* and *leave*);
- pairs tagged archaic / obsolete / dialectal / nonstandard are marked uncommon and used only
  for words with no common reading (*went* → *go*, not *wend*);
- each pair keeps the parts of speech (noun, verb, adjective, adverb) of the Wiktionary entries
  that list it as an inflection (*minutest* → *minute*: adjective; *minutes*: noun, verb).

*Why:* Wiktionary links every variant spelling and letter plural (*is* = plural of *i*);
unfiltered they put wrong articles next to common words.

## Dictionary file

- One SQLite file (format in `DictionaryFile`): articles raw-deflated, `headword` and `form`
  tables `WITHOUT ROWID`; 12.7 MB, +8.2 MB in the APK.
- Articles are keyed by their real headword (lowercase). A word without an exact match is
  tried without its punctuation (*bles-sed*, split in the book, → *blessed*), then against
  headwords without theirs (*pocketbook* → *pocket-book*, *phd* → *Ph.D.*), so *hell* never
  shows *he'll*.
- Built deterministically by `:dictbuilder` (`scripts/build-dictionary.sh`, ~30 s after the
  download) and committed as `app/src/main/assets/dict/en-ru-<version>.db`; the version (in
  the script) is bumped on any data or format change.

*Why:* Android's own SQLite: no new app dependency. Rebuilding needs a 530 MB download, so the
result is committed.

## Dictionary licences

The file holds data under two licences in separate tables: `article` and `headword` from
Mueller (GPL-2.0-only), `form` from Wiktionary (CC BY-SA 4.0). It is data the app reads, not
part of the program; credited in [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) and in
the app.

*Why:* each table has exactly one licence, so one file is as clear as two; splitting it would
add a second copy step and store for nothing.

## Installing the file

SQLite cannot open a file inside the APK: on first use `BundledWordLookup` copies the asset to
`filesDir/dict/` (60 ms on the tablet), again when the app was updated after the copy, and
deletes other versions. Lookups take ~4 ms on the tablet.

*Why:* development builds change the data without a new version; there is nothing to compare
but the install time.

## Pitfalls

- **DICT index words** (Mueller's `.index`) have case and punctuation stripped: *he'll* is
  filed as "hell", *pocket-book* as "pocketbook". The real headword is the article's first line.
