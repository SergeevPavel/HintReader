#!/usr/bin/env bash
# Downloads the QA corpus of real-world FB2 books into testdata/corpus/ (git-ignored:
# the files are large and third-party). Re-run any time; existing files are kept.
#
# - Russian public-domain classics from az.lib.ru (Lib.ru/Классика), zipped FB2 as distributed
#   (royallib.com was tried first but its downloads are behind a CAPTCHA)
# - Small edge-case fixtures from pandoc's FB2 reader tests (GPL test data, used only locally)
#
# No English real-world FB2 source without restrictions was found; English is covered by
# pandoc fixtures and generated books in the tests.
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
