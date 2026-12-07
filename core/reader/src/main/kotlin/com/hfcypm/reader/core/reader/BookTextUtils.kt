package com.hfcypm.reader.core.reader

import com.hfcypm.reader.core.model.BookChapter
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal object BookTextUtils {
    private val chapterHeading = Regex(
        pattern = """^[\t \u3000]*(第[零一二三四五六七八九十百千万两0-9]{1,12}[章节卷回部篇集](?:[\t :：、._—-]+[^\n]{0,38})?|序章[^\n]{0,24}|楔子[^\n]{0,24}|尾声[^\n]{0,24}|Chapter[\t ]+[0-9IVXLCDM]+[^\n]{0,38}|CHAPTER[\t ]+[0-9IVXLCDM]+[^\n]{0,38})[\t ]*$""",
        options = setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE),
    )

    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val strictUtf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        return (strictUtf8 ?: String(bytes, charset("GB18030")))
            .trimStart('\uFEFF')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
    }

    fun chapterize(raw: String, fallbackTitle: String): List<BookChapter> {
        val text = raw.replace("\u0000", "").trim()
        if (text.isBlank()) return emptyList()
        val headings = chapterHeading.findAll(text).toList()
        if (headings.isEmpty()) return chunk(text)

        val chapters = mutableListOf<BookChapter>()
        val preface = text.substring(0, headings.first().range.first).trim()
        if (preface.length >= 80) {
            chapters += BookChapter(0, "序", preface)
        }
        headings.forEachIndexed { index, match ->
            val bodyStart = match.range.last + 1
            val bodyEnd = headings.getOrNull(index + 1)?.range?.first ?: text.length
            val body = text.substring(bodyStart, bodyEnd).trim()
            // A heading is enough to form a chapter; poems and very short chapters
            // must not disappear just because their body is under a fixed length.
            if (body.isNotEmpty()) {
                chapters += BookChapter(
                    index = chapters.size,
                    title = match.value.trim().take(60),
                    content = body,
                )
            }
        }
        return if (chapters.isEmpty()) chunk(text) else chapters
    }

    fun summaryOf(text: String, limit: Int = 120): String {
        val compact = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return if (compact.length <= limit) compact else compact.take(limit).trimEnd() + "…"
    }

    fun wordCount(text: String): Int = text.count { !it.isWhitespace() }

    private fun chunk(text: String): List<BookChapter> {
        val chunkSize = 8_000
        if (text.length <= chunkSize) return listOf(BookChapter(0, "正文", text))
        val result = mutableListOf<BookChapter>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + chunkSize, text.length)
            if (end < text.length) {
                val paragraphBreak = text.lastIndexOf('\n', end)
                if (paragraphBreak > start + chunkSize / 2) end = paragraphBreak
            }
            val content = text.substring(start, end).trim()
            if (content.isNotEmpty()) {
                result += BookChapter(result.size, "第 ${result.size + 1} 节", content)
            }
            start = if (end <= start) minOf(start + chunkSize, text.length) else end
        }
        return result.ifEmpty { listOf(BookChapter(0, "正文", text)) }
    }
}
