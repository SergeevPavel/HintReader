package com.hintreader.book

/** Inline (character-level) content. */
sealed interface Inline

data class Text(val text: String) : Inline

data class Styled(val style: Style, val children: List<Inline>) : Inline {
    enum class Style { Strong, Emphasis, Strikethrough, Sub, Sup, Code }
}

/** [href]: `#id` of a paragraph, section or quote of the book, or an external address. */
data class Link(val href: String, val isNote: Boolean, val children: List<Inline>) : Inline

data class InlineImage(val imageId: String?, val alt: String?) : Inline
