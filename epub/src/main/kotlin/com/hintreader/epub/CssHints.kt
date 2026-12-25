package com.hintreader.epub

import com.hintreader.book.Styled.Style

/**
 * Classes that only make text bold, italic or superscript. Many books (calibre's conversions
 * above all) mark emphasis this way instead of with `<i>` and `<b>`, and it must not get lost.
 * Only selectors of a single class are read; everything else in a stylesheet is ignored.
 */
internal class CssHints private constructor(private val classes: Map<String, Set<Style>>) {

    fun styles(classNames: String?, inline: String?): Set<Style> {
        if (classNames == null && inline == null) return emptySet()
        val fromClasses = classNames.orEmpty().split(' ').flatMap { classes[it].orEmpty() }
        return (fromClasses + inline?.let(::declared).orEmpty()).toSet()
    }

    companion object {
        private val COMMENT = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
        private val RULE = Regex("([^{}]+)\\{([^{}]*)\\}")
        private val CLASS = Regex("^[a-z0-9]*\\.([\\w-]+)$", RegexOption.IGNORE_CASE)
        private val ITALIC = Regex("font-style\\s*:\\s*(italic|oblique)", RegexOption.IGNORE_CASE)
        private val BOLD = Regex("font-weight\\s*:\\s*(bold|[6-9]00)", RegexOption.IGNORE_CASE)
        private val SUPER = Regex("vertical-align\\s*:\\s*super", RegexOption.IGNORE_CASE)

        fun of(stylesheets: List<String>): CssHints {
            val classes = mutableMapOf<String, Set<Style>>()
            for (css in stylesheets) for (rule in RULE.findAll(css.replace(COMMENT, ""))) {
                val styles = declared(rule.groupValues[2])
                if (styles.isEmpty()) continue
                for (selector in rule.groupValues[1].split(',')) {
                    val name = CLASS.find(selector.trim())?.groupValues?.get(1) ?: continue
                    classes[name] = classes[name].orEmpty() + styles
                }
            }
            return CssHints(classes)
        }

        private fun declared(css: String): Set<Style> = buildSet {
            if (ITALIC.containsMatchIn(css)) add(Style.Emphasis)
            if (BOLD.containsMatchIn(css)) add(Style.Strong)
            if (SUPER.containsMatchIn(css)) add(Style.Sup)
        }
    }
}
