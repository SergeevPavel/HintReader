#!/usr/bin/env bash
# Builds the English–Russian dictionary file bundled with the app
# (app/src/main/assets/dict/en-ru-<version>.db) from its sources, downloaded into
# build/dict-sources/ (git-ignored; kept between runs):
#   - Mueller's English–Russian dictionary, mueller-dict 3.1.1 (GPL-2.0): the articles
#   - English Wiktionary extracted by kaikki.org (CC BY-SA 4.0; ~530 MB): word forms → lemmas
# Bump VERSION whenever the data or the file format changes: the app copies a file with a new
# name to its storage and deletes the old one. Format: dict/.../DictionaryFile.
set -euo pipefail

VERSION=2
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/build/dict-sources"
OUT="$ROOT/app/src/main/assets/dict"
mkdir -p "$SRC"

MUELLER_URL="https://downloads.sourceforge.net/project/mueller-dict/dict/mueller-dict-3.1.1.tar.gz"
KAIKKI_URL="https://kaikki.org/dictionary/English/kaikki.org-dictionary-English.jsonl.gz"

if [[ ! -d "$SRC/mueller-dict-3.1.1/dict" ]]; then
  curl -sfL -o "$SRC/mueller.tar.gz" "$MUELLER_URL"
  tar xzf "$SRC/mueller.tar.gz" -C "$SRC"
fi
if [[ ! -s "$SRC/kaikki-en.jsonl.gz" ]]; then
  curl -sfL -o "$SRC/kaikki-en.jsonl.gz.part" "$KAIKKI_URL"
  mv "$SRC/kaikki-en.jsonl.gz.part" "$SRC/kaikki-en.jsonl.gz"
fi
KAIKKI_DATE="$(date -r "$SRC/kaikki-en.jsonl.gz" +%Y-%m-%d)"

rm -f "$OUT"/en-ru-*.db
"$ROOT/gradlew" -q -p "$ROOT" :dictbuilder:run --args="\
--mueller $SRC/mueller-dict-3.1.1/dict \
--kaikki $SRC/kaikki-en.jsonl.gz \
--out $OUT/en-ru-$VERSION.db \
--version $VERSION \
--sources mueller-dict-3.1.1;kaikki.org-English-$KAIKKI_DATE"
