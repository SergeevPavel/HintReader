package com.hintreader.app.library

import com.hintreader.book.BookParser
import com.hintreader.fb2.PullFb2Parser

/** The parser for the library's books: the only place that knows the file formats. */
fun bookParser(): BookParser = PullFb2Parser()
