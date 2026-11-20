package com.bookreader.fb2.model

/** Inline (character-level) FB2 content. */
sealed interface Inline

data class Text(val text: String) : Inline

data class Styled(val style: Style, val children: List<Inline>) : Inline {
    enum class Style { Strong, Emphasis, Strikethrough, Sub, Sup, Code }
}

/** `<a l:href="...">`; [type] is "note" for footnote references. */
data class Link(val href: String, val type: String?, val children: List<Inline>) : Inline

data class InlineImage(val href: String, val alt: String?) : Inline
