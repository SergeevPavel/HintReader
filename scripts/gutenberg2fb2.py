#!/usr/bin/env python3
"""Converts a Project Gutenberg HTML edition (NNNN-h.htm) into a simple FB2 file.

Test-corpus tool, not a general converter: chapters start at <h2>/<h3> headings, paragraphs
are <p>, emphasis and strong are kept, everything else becomes plain text. The Project
Gutenberg header and licence (outside the "*** START/END OF ..." markers) are dropped.

Usage: gutenberg2fb2.py <book.html> <out.fb2> <lang> <title> <author first> <author last>
"""
import re
import sys
from html.parser import HTMLParser
from xml.sax.saxutils import escape

INLINE = {"i": "emphasis", "em": "emphasis", "b": "strong", "strong": "strong"}
HEADINGS = {"h1", "h2", "h3"}
BLOCKS = {"p", "blockquote", "li", "td", "pre"} | HEADINGS
SKIP = {"style", "script", "head"}


class Converter(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.blocks = []  # (kind, text) with kind in {"title", "p"}
        self.buf = []
        self.kind = None
        self.skip = 0
        self.inline = []

    def flush(self):
        text = re.sub(r"\s+", " ", "".join(self.buf)).strip()
        for tag in reversed(self.inline):
            text += f"</{tag}>"
        if re.sub(r"<[^>]+>", "", text).strip():
            self.blocks.append((self.kind or "p", text))
        self.buf = []
        if self.inline:  # reopen inline tags that span block boundaries
            self.buf = [f"<{t}>" for t in self.inline]

    def handle_starttag(self, tag, attrs):
        if tag in SKIP:
            self.skip += 1
        elif tag in BLOCKS:
            self.flush()
            self.kind = "title" if tag in HEADINGS else "p"
        elif tag == "br":
            self.buf.append(" ")
        elif tag in INLINE and not self.skip:
            self.inline.append(INLINE[tag])
            self.buf.append(f"<{INLINE[tag]}>")

    def handle_endtag(self, tag):
        if tag in SKIP:
            self.skip = max(0, self.skip - 1)
        elif tag in BLOCKS:
            self.flush()
            self.kind = None
        elif tag in INLINE and self.inline and self.inline[-1] == INLINE[tag]:
            self.inline.pop()
            self.buf.append(f"</{INLINE[tag]}>")

    def handle_data(self, data):
        if not self.skip:
            self.buf.append(escape(data))


def main():
    src, out, lang, title, first, last = sys.argv[1:7]
    text = open(src, encoding="utf-8", errors="replace").read()
    start = re.search(r"\*\*\* ?START OF[^\n]*", text)
    end = re.search(r"\*\*\* ?END OF", text)
    if start and end:
        # Keep from the tag that follows the start marker to the one before the end marker.
        text = text[text.find(">", start.end()) + 1 : end.start()]
    conv = Converter()
    conv.feed(text)
    conv.flush()

    body = []
    open_section = False
    for kind, content in conv.blocks:
        if kind == "title":
            if open_section:
                body.append("</section>")
            body.append(f"<section><title><p>{content}</p></title>")
            open_section = True
        else:
            if not open_section:
                body.append("<section>")
                open_section = True
            body.append(f"<p>{content}</p>")
    if open_section:
        body.append("</section>")

    fb2 = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0">\n'
        "<description><title-info><genre>prose_classic</genre>"
        f"<author><first-name>{escape(first)}</first-name><last-name>{escape(last)}</last-name></author>"
        f"<book-title>{escape(title)}</book-title><lang>{lang}</lang></title-info>"
        "<document-info><program-used>gutenberg2fb2.py</program-used></document-info>"
        "</description>\n<body>\n" + "\n".join(body) + "\n</body>\n</FictionBook>\n"
    )
    with open(out, "w", encoding="utf-8") as f:
        f.write(fb2)


if __name__ == "__main__":
    main()
