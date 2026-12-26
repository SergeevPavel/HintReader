#!/usr/bin/env bash
# Downloads the QA corpus of real-world books into testdata/corpus/ (git-ignored:
# the files are large and third-party). Re-run any time; existing files are kept.
#
# - Russian public-domain classics from az.lib.ru (Lib.ru/Классика), zipped FB2 as distributed
#   (royallib.com was tried first but its downloads are behind a CAPTCHA)
# - Small edge-case fixtures from pandoc's FB2 reader tests (GPL test data, used only locally)
#
# - English public-domain classics from Project Gutenberg (its official mirror
#   gutenberg.pglaf.org), HTML editions converted to FB2 by scripts/gutenberg2fb2.py: no
#   unrestricted source of real-world English FB2 files was found
#
# - EPUB 3 editions of some of them from the same mirror, and the sample books of the EPUB
#   standard (github.com/IDPF/epub3-samples): unusual but valid structures
#
# File names start with br_ so they can be pushed to the test device (scripts/device.sh).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DIR="$ROOT/testdata/corpus"
mkdir -p "$DIR"

AZLIB=(
  "br_ru_war_and_peace_1.fb2.zip   t/tolstoj_lew_nikolaewich/tolstoj_lew_nikolaewich-text_0040"
  "br_ru_war_and_peace_4.fb2.zip   t/tolstoj_lew_nikolaewich/tolstoj_lew_nikolaewich-text_0070"
  "br_ru_onegin.fb2.zip            p/pushkin_a_s/pushkin_a_s-text_0170"
  "br_ru_pushkin_poems.fb2.zip     p/pushkin_a_s/pushkin_a_s-text_1836_poe"
  "br_ru_dead_souls.fb2.zip        g/gogolx_n_w/gogolx_n_w-text_0140"
  "br_ru_chekhov_stories.fb2.zip   c/chehow_a_p/chehow_a_p-text_0040"
)
GUTENBERG=( # id|file stem|title|author first name|last name
  "1342|pride_and_prejudice|Pride and Prejudice|Jane|Austen"
  "1400|great_expectations|Great Expectations|Charles|Dickens"
  "1661|sherlock_holmes|The Adventures of Sherlock Holmes|Arthur Conan|Doyle"
  "76|huckleberry_finn|Adventures of Huckleberry Finn|Mark|Twain"
  "11|alice|Alice's Adventures in Wonderland|Lewis|Carroll"
  "120|treasure_island|Treasure Island|Robert Louis|Stevenson"
  "35|time_machine|The Time Machine|H. G.|Wells"
  "308|three_men_in_a_boat|Three Men in a Boat|Jerome K.|Jerome"
  "64317|great_gatsby|The Great Gatsby|F. Scott|Fitzgerald"
  "174|dorian_gray|The Picture of Dorian Gray|Oscar|Wilde"
)
GUTENBERG_EPUB=( # id|file stem: the EPUB 3 editions with pictures
  "11|alice" "35|time_machine" "120|treasure_island" "174|dorian_gray"
  "1342|pride_and_prejudice" "1661|sherlock_holmes" "2701|moby_dick"
)
EPUB_SAMPLES=(accessible_epub_3 childrens-literature epub30-spec georgia-cfi GhV-oeb-page hefty-water
  indexing-for-eds-and-auths-3f internallinks israelsailing linear-algebra moby-dick regime-anticancer-arabic
  sous-le-vent svg-in-spine trees wasteland wasteland-otf-obf)
PANDOC=(emphasis epigraph meta notes poem titles)

fetch() { # <file> <url>
  local file="$DIR/$1" url="$2"
  if [[ -s "$file" ]]; then echo "have  $1"; return; fi
  curl -sfL -A 'Mozilla/5.0' --max-time 120 -o "$file.part" "$url" \
    && { [[ "$1" != *.zip ]] || unzip -tq "$file.part" >/dev/null 2>&1; } \
    && mv "$file.part" "$file" \
    && echo "got   $1 ($(wc -c < "$file" | tr -d ' ') bytes)" \
    || { rm -f "$file.part"; echo "FAIL  $1 <- $url"; }
}

for entry in "${AZLIB[@]}"; do
  read -r name path <<<"$entry"
  fetch "$name" "http://az.lib.ru/$path.fb2.zip"
  sleep 1 # be polite
done
for name in "${PANDOC[@]}"; do
  fetch "br_pandoc_$name.fb2" "https://raw.githubusercontent.com/jgm/pandoc/main/test/fb2/reader/$name.fb2"
done
for name in "${EPUB_SAMPLES[@]}"; do
  fetch "br_sample_$name.epub" "https://github.com/IDPF/epub3-samples/releases/download/20230704/$name.epub"
done
for entry in "${GUTENBERG_EPUB[@]}"; do
  IFS='|' read -r id stem <<<"$entry"
  fetch "br_en_$stem.epub" "https://gutenberg.pglaf.org/cache/epub/$id/pg$id-images-3.epub"
done
for entry in "${GUTENBERG[@]}"; do
  IFS='|' read -r id stem title first last <<<"$entry"
  file="$DIR/br_en_$stem.fb2"
  if [[ -s "$file" ]]; then echo "have  br_en_$stem.fb2"; continue; fi
  # Mirror layout: digits of the id but the last as directories, then <id>/<id>-h/<id>-h.htm
  dirs="$(echo "${id%?}" | sed 's/./&\//g')"
  html="$(mktemp)"
  if curl -sfL --max-time 120 -o "$html" "https://gutenberg.pglaf.org/$dirs$id/$id-h/$id-h.htm" \
    && python3 -I "$ROOT/scripts/gutenberg2fb2.py" "$html" "$file" en "$title" "$first" "$last"; then
    echo "got   br_en_$stem.fb2 ($(wc -c < "$file" | tr -d ' ') bytes)"
  else
    rm -f "$file"; echo "FAIL  br_en_$stem.fb2 <- Gutenberg #$id"
  fi
  rm -f "$html"
  sleep 1 # be polite
done
