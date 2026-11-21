package com.hintreader.fb2

import com.hintreader.fb2.model.InlineImage
import com.hintreader.fb2.model.Inline
import com.hintreader.fb2.model.Link
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Text
import java.io.InputStream

fun Any.resource(name: String): InputStream =
    javaClass.classLoader!!.getResourceAsStream(name) ?: error("Missing test resource $name")

fun Paragraph.plain(): String = inlines.plain()

fun List<Inline>.plain(): String = joinToString("") {
    when (it) {
        is Text -> it.text
        is Styled -> it.children.plain()
        is Link -> it.children.plain()
        is InlineImage -> ""
    }
}

/** Minimal FB2 document wrapping [bodyXml] in a single section. */
fun fb2(bodyXml: String, encoding: String = "UTF-8", title: String = "T"): String =
    """<?xml version="1.0" encoding="$encoding"?>""" + "\n" +
        """<FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0" xmlns:l="http://www.w3.org/1999/xlink">""" +
        """<description><title-info><book-title>$title</book-title></title-info></description>""" +
        """<body><section>$bodyXml</section></body></FictionBook>"""
