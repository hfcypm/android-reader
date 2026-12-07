package com.hfcypm.reader.core.reader

import com.hfcypm.reader.core.model.BookChapter

data class ParsedBook(
    val title: String,
    val author: String,
    val summary: String,
    val format: String,
    val chapters: List<BookChapter>,
) {
    val wordCount: Int = chapters.sumOf { BookTextUtils.wordCount(it.content) }
    val totalMinutes: Int = (wordCount / 350).coerceAtLeast(1)
}

class BookParseException(message: String, cause: Throwable? = null) : Exception(message, cause)
