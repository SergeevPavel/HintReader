package com.hintreader.book

/**
 * Collapses XML whitespace (space, tab, CR, LF) inside a paragraph to single spaces — across
 * styled spans too — and trims the paragraph's start and end. Non-breaking spaces are kept
 * inside the text but trimmed at the paragraph's edges (lib.ru uses a leading NBSP as indent).
 * Empty text nodes and empty styled spans are dropped.
 */
fun normalizeWhitespace(inlines: List<Inline>): List<Inline> {
    var prevSpace = true // true at the start => leading whitespace is dropped
    var atStart = true // nothing visible emitted yet => leading NBSPs are dropped too
    fun collapse(list: List<Inline>): List<Inline> = list.mapNotNull { node ->
        when (node) {
            is Text -> {
                val sb = StringBuilder(node.text.length)
                for (c in node.text) {
                    if (atStart && c == '\u00A0') continue
                    if (c != ' ' && c != '\n' && c != '\t' && c != '\r') atStart = false
                    if (c == ' ' || c == '\n' || c == '\t' || c == '\r') {
                        if (!prevSpace) { sb.append(' '); prevSpace = true }
                    } else {
                        sb.append(c); prevSpace = false
                    }
                }
                if (sb.isEmpty()) null else Text(sb.toString())
            }
            is Styled -> collapse(node.children).takeIf { it.isNotEmpty() }?.let { node.copy(children = it) }
            is Link -> node.copy(children = collapse(node.children))
            is InlineImage -> node.also { prevSpace = false; atStart = false }
        }
    }

    /** Drops a trailing space at the very end of the paragraph (possibly nested in spans). */
    fun trimEnd(list: List<Inline>): List<Inline> {
        val last = list.lastOrNull() ?: return list
        val trimmed: Inline? = when (last) {
            is Text -> last.text.trimEnd(' ', '\u00A0').takeIf { it.isNotEmpty() }?.let(::Text)
            is Styled -> trimEnd(last.children).takeIf { it.isNotEmpty() }?.let { last.copy(children = it) }
            is Link -> last.copy(children = trimEnd(last.children))
            is InlineImage -> last
        }
        return list.dropLast(1) + listOfNotNull(trimmed)
    }

    return trimEnd(collapse(inlines))
}
