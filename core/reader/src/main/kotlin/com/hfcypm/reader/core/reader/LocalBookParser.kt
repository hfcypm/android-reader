package com.hfcypm.reader.core.reader

import android.content.Context
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.BookFormats
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.net.URLDecoder
import java.util.Locale
import java.util.zip.ZipFile
import javax.inject.Inject

/** Converts the formats offered by the system file picker into a common chapter model. */
class LocalBookParser @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun parse(
        file: File,
        originalName: String,
        onProgress: (percent: Int, message: String) -> Unit,
    ): ParsedBook {
        val extension = BookFormats.extensionOf(originalName)
        val fallbackTitle = originalName.substringBeforeLast('.').replace('_', ' ').trim()
            .ifBlank { "未命名书籍" }
        onProgress(8, "正在识别 ${BookFormats.displayName(extension)} 文件")
        return when (extension) {
            "txt", "text", "log" -> parseText(file, fallbackTitle, onProgress)
            "md", "markdown" -> parseMarkdown(file, fallbackTitle, onProgress)
            "epub" -> parseEpub(file, fallbackTitle, onProgress)
            "pdf" -> parsePdf(file, fallbackTitle, onProgress)
            "mobi", "prc", "azw", "azw3" -> parseMobi(file, fallbackTitle, extension, onProgress)
            "fb2" -> parseFb2(file, fallbackTitle, onProgress)
            "html", "htm", "xhtml" -> parseHtml(file, fallbackTitle, onProgress)
            "docx" -> parseDocx(file, fallbackTitle, onProgress)
            "odt" -> parseOdt(file, fallbackTitle, onProgress)
            "rtf" -> parseRtf(file, fallbackTitle, onProgress)
            else -> throw BookParseException("暂不支持 .$extension 格式，请选择 TXT、EPUB、PDF 等常见电子书")
        }
    }

    private fun parseText(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        onProgress(28, "正在检测文本编码")
        val text = BookTextUtils.decode(file.readBytes())
        onProgress(68, "正在整理章节")
        val chapters = requireChapters(BookTextUtils.chapterize(text, fallbackTitle), "TXT 中没有可读取的正文")
        return textResult(fallbackTitle, chapters, "TXT")
    }

    private fun parseMarkdown(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        onProgress(35, "正在解析 Markdown 文档")
        val text = BookTextUtils.decode(file.readBytes())
        // Accept ordinary Markdown headings; links/images are simplified for comfortable reading.
        val markdownHeading = Regex("(?m)^#{1,6}\\s+.+$")
        val matches = markdownHeading.findAll(text).toList()
        val chapters = mutableListOf<BookChapter>()
        if (matches.isEmpty()) {
            chapters += BookChapter(0, fallbackTitle, cleanMarkdown(text))
        } else {
            val preface = text.substring(0, matches.first().range.first).trim()
            if (preface.length > 40) chapters += BookChapter(0, "前言", cleanMarkdown(preface))
            matches.forEachIndexed { index, match ->
                val end = matches.getOrNull(index + 1)?.range?.first ?: text.length
                val title = match.value.trimStart('#').trim().take(60)
                val body = cleanMarkdown(text.substring(match.range.last + 1, end))
                if (body.isNotBlank()) chapters += BookChapter(chapters.size, title, body)
            }
        }
        onProgress(82, "正在生成阅读目录")
        return textResult(fallbackTitle, requireChapters(chapters, "Markdown 中没有可读取的正文"), "Markdown")
    }

    private fun parseEpub(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook = ZipFile(file).use { zip ->
        onProgress(15, "正在读取 EPUB 书籍信息")
        val container = zip.readEntry("META-INF/container.xml")
            ?: throw BookParseException("EPUB 缺少 container.xml，文件可能已损坏")
        val opfPath = parseContainer(container)
        val opf = zip.readEntry(opfPath)
            ?: throw BookParseException("EPUB 缺少内容清单，文件可能已损坏")
        val metadata = parseOpf(opf)
        val opfDirectory = opfPath.substringBeforeLast('/', "")
        val chapters = mutableListOf<BookChapter>()
        metadata.spine.forEachIndexed { index, id ->
            val href = metadata.manifest[id] ?: return@forEachIndexed
            val path = resolveZipPath(opfDirectory, href)
            val bytes = zip.readEntry(path) ?: zip.findEntry(path)?.let { zip.readEntryBytes(it) }
            if (bytes != null) {
                val document = Jsoup.parse(BookTextUtils.decode(bytes))
                val content = document.body()?.wholeText()?.trim().orEmpty()
                if (content.isNotBlank()) {
                    val title = document.selectFirst("h1, h2, h3")?.text()?.takeIf { it.isNotBlank() }
                        ?: document.title().takeIf { it.isNotBlank() }
                        ?: "第 ${chapters.size + 1} 章"
                    chapters += BookChapter(chapters.size, title.take(60), content)
                }
            }
            onProgress(20 + (index + 1) * 65 / metadata.spine.size.coerceAtLeast(1), "正在解析 EPUB · ${index + 1}/${metadata.spine.size}")
        }
        if (chapters.isEmpty()) {
            val htmlEntries = zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.substringAfterLast('.').lowercase() in setOf("xhtml", "html", "htm") }
                .sortedBy { it.name }
                .toList()
            htmlEntries.forEachIndexed { index, entry ->
                val document = Jsoup.parse(BookTextUtils.decode(zip.readEntryBytes(entry)))
                val content = document.body()?.wholeText()?.trim().orEmpty()
                if (content.isNotBlank()) {
                    val title = document.selectFirst("h1, h2, h3")?.text()?.takeIf { it.isNotBlank() }
                        ?: "第 ${index + 1} 章"
                    chapters += BookChapter(chapters.size, title.take(60), content)
                }
            }
        }
        requireChapters(chapters, "EPUB 中没有可读取的章节，可能使用了 DRM 加密")
        val title = metadata.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val summary = metadata.description?.let { Jsoup.parse(it).text() }?.takeIf { it.isNotBlank() }
            ?: BookTextUtils.summaryOf(chapters.first().content)
        ParsedBook(
            title = title,
            author = metadata.creator?.takeIf { it.isNotBlank() } ?: "佚名",
            summary = BookTextUtils.summaryOf(summary, 1_000),
            format = BookFormats.displayName("epub"),
            chapters = chapters,
        )
    }

    private fun parsePdf(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        PDFBoxResourceLoader.init(context)
        PDDocument.load(file).use { document ->
            if (document.isEncrypted) throw BookParseException("该 PDF 已加密，暂时无法导入")
            val info = document.documentInformation
            val pageCount = document.numberOfPages
            if (pageCount <= 0) throw BookParseException("PDF 中没有页面")
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            val chapters = mutableListOf<BookChapter>()
            val pagesPerChapter = 8
            var start = 1
            while (start <= pageCount) {
                val end = minOf(start + pagesPerChapter - 1, pageCount)
                stripper.startPage = start
                stripper.endPage = end
                val content = stripper.getText(document).trim()
                if (content.isNotBlank()) {
                    chapters += BookChapter(chapters.size, "第 $start–$end 页", content)
                }
                onProgress(18 + end * 70 / pageCount, "正在识别 PDF · $end/$pageCount 页")
                start = end + 1
            }
            requireChapters(chapters, "PDF 中没有可提取的文字，可能是扫描件")
            return ParsedBook(
                title = info?.title?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                author = info?.author?.trim()?.takeIf { it.isNotBlank() } ?: "佚名",
                summary = BookTextUtils.summaryOf(chapters.first().content),
                format = BookFormats.displayName("pdf"),
                chapters = chapters,
            )
        }
    }

    private fun parseMobi(
        file: File,
        fallbackTitle: String,
        extension: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        onProgress(20, "正在读取 MOBI/AZW 书籍结构")
        val bytes = file.readBytes()
        if (bytes.size < 86) throw BookParseException("电子书文件过小或已损坏")
        val recordCount = u16(bytes, 76)
        if (recordCount <= 0 || 78 + recordCount * 8 > bytes.size) {
            throw BookParseException("无法识别该 MOBI/AZW 文件结构")
        }
        val offsets = IntArray(recordCount) { index -> u32(bytes, 78 + index * 8).toInt() }
        fun record(index: Int): ByteArray {
            val start = offsets[index]
            val end = if (index + 1 < recordCount) offsets[index + 1] else bytes.size
            if (start < 0 || end < start || end > bytes.size) throw BookParseException("电子书记录已损坏")
            return bytes.copyOfRange(start, end)
        }
        val header = record(0)
        if (header.size < 16) throw BookParseException("电子书头信息不完整")
        val compression = u16(header, 0)
        if (compression == 17480) {
            throw BookParseException("该文件使用 HUFF/CDIC 压缩，暂时无法解析，建议转换为 EPUB 后导入")
        }
        if (compression !in setOf(1, 2)) throw BookParseException("暂不支持这种 MOBI/AZW 压缩方式")
        val textRecords = u16(header, 8).coerceAtMost(recordCount - 1)
        val hasMobi = header.size > 40 && header.copyOfRange(16, 20).toString(Charsets.US_ASCII) == "MOBI"
        val mobiHeaderLength = if (hasMobi) u32(header, 20).toInt() else 0
        val encoding = if (hasMobi) u32(header, 28).toInt() else 1252
        var title = fallbackTitle
        var author = "佚名"
        if (hasMobi && mobiHeaderLength in 24..(header.size - 16)) {
            readPalmFullName(header, mobiHeaderLength)?.let { if (it.isNotBlank()) title = it }
            val exth = readExth(header, mobiHeaderLength)
            exth[503]?.firstOrNull()?.let { if (it.isNotBlank()) title = it }
            exth[100]?.firstOrNull()?.let { if (it.isNotBlank()) author = it }
        }
        val charset = if (encoding == 65001) Charsets.UTF_8 else charset("windows-1252")
        val html = StringBuilder()
        for (index in 1..textRecords) {
            val data = record(index)
            val unpacked = if (compression == 2) decompressPalmDoc(data) else data
            html.append(String(unpacked, charset))
            onProgress(25 + index * 55 / textRecords.coerceAtLeast(1), "正在解压 MOBI/AZW · $index/$textRecords")
        }
        onProgress(86, "正在整理 MOBI/AZW 章节")
        val text = Jsoup.parse(html.toString()).body()?.wholeText().orEmpty()
        val chapters = requireChapters(BookTextUtils.chapterize(text, title), "MOBI/AZW 中没有可读取的正文")
        return ParsedBook(
            title = title,
            author = author,
            summary = BookTextUtils.summaryOf(chapters.first().content),
            format = BookFormats.displayName(extension),
            chapters = chapters,
        )
    }

    private fun parseFb2(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        onProgress(25, "正在读取 FB2 书籍结构")
        val document = Jsoup.parse(BookTextUtils.decode(file.readBytes()), "", Parser.xmlParser())
        val title = document.selectFirst("book-title")?.text()?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val author = document.selectFirst("title-info > author")?.let { authorElement ->
            listOfNotNull(
                authorElement.selectFirst("first-name")?.text(),
                authorElement.selectFirst("middle-name")?.text(),
                authorElement.selectFirst("last-name")?.text(),
                authorElement.selectFirst("nickname")?.text(),
            ).filter { it.isNotBlank() }.joinToString(" ")
        }?.takeIf { it.isNotBlank() } ?: "佚名"
        val summary = document.selectFirst("annotation")?.wholeText()?.trim()
            ?.takeIf { it.isNotBlank() }
        val chapters = mutableListOf<BookChapter>()
        document.select("body").forEach { body ->
            val sections = body.children().filter { it.tagName().equals("section", ignoreCase = true) }
            if (sections.isEmpty()) {
                val content = body.wholeText().trim()
                if (content.isNotBlank()) chapters += BookChapter(0, "正文", content)
            } else {
                sections.forEach { collectFb2Section(it, chapters) }
            }
        }
        onProgress(85, "正在生成 FB2 阅读目录")
        requireChapters(chapters, "FB2 中没有可读取的章节")
        return ParsedBook(
            title = title,
            author = author,
            summary = summary?.let { BookTextUtils.summaryOf(it, 1_000) } ?: BookTextUtils.summaryOf(chapters.first().content),
            format = BookFormats.displayName("fb2"),
            chapters = chapters,
        )
    }

    private fun collectFb2Section(section: Element, output: MutableList<BookChapter>) {
        val title = section.children().firstOrNull { it.tagName().equals("title", true) }?.wholeText()
            ?.trim()?.takeIf { it.isNotBlank() }
        val ownText = section.children()
            .filterNot { it.tagName().equals("section", true) || it.tagName().equals("title", true) }
            .mapNotNull { it.wholeText().trim().takeIf(String::isNotBlank) }
            .joinToString("\n\n")
        val nested = section.children().filter { it.tagName().equals("section", true) }
        if (ownText.length >= 10) {
            output += BookChapter(output.size, (title ?: "第 ${output.size + 1} 章").take(60), ownText)
        }
        nested.forEach { collectFb2Section(it, output) }
    }

    private fun parseHtml(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        onProgress(35, "正在解析 HTML 文档")
        val document = Jsoup.parse(BookTextUtils.decode(file.readBytes()))
        val title = document.title().takeIf { it.isNotBlank() } ?: fallbackTitle
        val text = document.body()?.wholeText()?.trim().orEmpty()
        onProgress(75, "正在整理正文")
        val chapters = requireChapters(BookTextUtils.chapterize(text, title), "HTML 中没有可读取的正文")
        return ParsedBook(
            title = title,
            author = document.selectFirst("meta[name=author]")?.attr("content")?.takeIf { it.isNotBlank() } ?: "佚名",
            summary = BookTextUtils.summaryOf(chapters.first().content),
            format = BookFormats.displayName("html"),
            chapters = chapters,
        )
    }

    private fun parseDocx(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook = ZipFile(file).use { zip ->
        onProgress(20, "正在读取 Word 文档")
        val xml = zip.readEntry("word/document.xml")
            ?: throw BookParseException("DOCX 内容缺失，文件可能已损坏")
        val text = parseWordDocument(xml)
        val properties = zip.readEntry("docProps/core.xml")?.let(::parseCoreProperties).orEmpty()
        onProgress(75, "正在整理 Word 章节")
        val chapters = requireChapters(BookTextUtils.chapterize(text, fallbackTitle), "Word 文档中没有可读取的正文")
        ParsedBook(
            title = properties["title"]?.takeIf { it.isNotBlank() } ?: fallbackTitle,
            author = properties["creator"]?.takeIf { it.isNotBlank() } ?: "佚名",
            summary = properties["description"]?.takeIf { it.isNotBlank() }
                ?.let { BookTextUtils.summaryOf(it, 1_000) }
                ?: BookTextUtils.summaryOf(chapters.first().content),
            format = BookFormats.displayName("docx"),
            chapters = chapters,
        )
    }

    private fun parseOdt(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook = ZipFile(file).use { zip ->
        onProgress(20, "正在读取 OpenDocument 文档")
        val content = zip.readEntry("content.xml")
            ?: throw BookParseException("ODT 内容缺失，文件可能已损坏")
        val text = parseOdtContent(content)
        val properties = zip.readEntry("meta.xml")?.let(::parseCoreProperties).orEmpty()
        onProgress(80, "正在整理 ODT 章节")
        val chapters = requireChapters(BookTextUtils.chapterize(text, fallbackTitle), "ODT 文档中没有可读取的正文")
        ParsedBook(
            title = properties["title"]?.takeIf { it.isNotBlank() } ?: fallbackTitle,
            author = properties["creator"]?.takeIf { it.isNotBlank() } ?: "佚名",
            summary = properties["description"]?.takeIf { it.isNotBlank() }
                ?.let { BookTextUtils.summaryOf(it, 1_000) }
                ?: BookTextUtils.summaryOf(chapters.first().content),
            format = BookFormats.displayName("odt"),
            chapters = chapters,
        )
    }

    private fun parseRtf(
        file: File,
        fallbackTitle: String,
        onProgress: (Int, String) -> Unit,
    ): ParsedBook {
        onProgress(35, "正在解析 RTF 文档")
        val text = stripRtf(String(file.readBytes(), Charsets.ISO_8859_1))
        onProgress(78, "正在整理 RTF 正文")
        val chapters = requireChapters(BookTextUtils.chapterize(text, fallbackTitle), "RTF 中没有可读取的正文")
        return textResult(fallbackTitle, chapters, "RTF")
    }

    private fun textResult(title: String, chapters: List<BookChapter>, format: String) = ParsedBook(
        title = title,
        author = "佚名",
        summary = BookTextUtils.summaryOf(chapters.first().content),
        format = format,
        chapters = chapters,
    )

    private fun requireChapters(chapters: List<BookChapter>, message: String): List<BookChapter> {
        if (chapters.isEmpty() || chapters.all { it.content.isBlank() }) throw BookParseException(message)
        return chapters.mapIndexed { index, chapter -> chapter.copy(index = index) }
    }

    private data class OpfMetadata(
        val title: String?,
        val creator: String?,
        val description: String?,
        val manifest: Map<String, String>,
        val spine: List<String>,
    )

    private fun parseContainer(bytes: ByteArray): String {
        val parser = newXmlParser(bytes)
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name.substringAfter(':') == "rootfile") {
                return parser.getAttributeValue(null, "full-path")
                    ?: throw BookParseException("EPUB 内容清单路径缺失")
            }
            parser.next()
        }
        throw BookParseException("EPUB container.xml 中没有 rootfile")
    }

    private fun parseOpf(bytes: ByteArray): OpfMetadata {
        val parser = newXmlParser(bytes)
        var title: String? = null
        var creator: String? = null
        var description: String? = null
        val manifest = linkedMapOf<String, String>()
        val spine = mutableListOf<String>()
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (parser.name.substringAfter(':').lowercase(Locale.US)) {
                    "title" -> if (title == null) title = readElementText(parser)
                    "creator" -> if (creator == null) creator = readElementText(parser)
                    "description" -> if (description == null) description = readElementText(parser)
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        if (!id.isNullOrBlank() && !href.isNullOrBlank()) manifest[id] = href
                    }
                    "itemref" -> parser.getAttributeValue(null, "idref")?.let(spine::add)
                }
            }
            parser.next()
        }
        val readableSpine = spine.filter { manifest[it] != null }
        val htmlManifest = manifest.filterValues { it.substringBefore('?').substringAfterLast('.').lowercase() in setOf("xhtml", "html", "htm") }
        return OpfMetadata(
            title = title?.trim(),
            creator = creator?.trim(),
            description = description?.trim(),
            manifest = manifest,
            spine = readableSpine.ifEmpty { htmlManifest.keys.toList() },
        )
    }

    private fun newXmlParser(bytes: ByteArray): XmlPullParser {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        parser.setInput(bytes.inputStream(), null)
        return parser
    }

    private fun readElementText(parser: XmlPullParser): String {
        val result = StringBuilder()
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> result.append(parser.text)
                XmlPullParser.END_TAG -> return result.toString()
            }
        }
        return result.toString()
    }

    private fun resolveZipPath(directory: String, href: String): String {
        val raw = if (directory.isBlank()) href else "$directory/$href"
        val parts = ArrayDeque<String>()
        raw.substringBefore('#').substringBefore('?').split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(part)
            }
        }
        return parts.joinToString("/")
    }

    private fun ZipFile.readEntry(name: String): ByteArray? {
        val entry = getEntry(name) ?: getEntry(decodePath(name)) ?: return null
        return getInputStream(entry).use { it.readBytes() }
    }

    private fun ZipFile.findEntry(path: String) = entries().asSequence().firstOrNull {
        !it.isDirectory && (it.name == path || it.name.endsWith("/$path") || decodePath(it.name) == path)
    }

    private fun decodePath(path: String): String = runCatching {
        URLDecoder.decode(path.replace("+", "%2B"), "UTF-8")
    }.getOrDefault(path)

    private fun cleanMarkdown(text: String): String = text.lineSequence().joinToString("\n") { line ->
        line.replace(Regex("^#{1,6}\\s*"), "")
            .replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "${'\$'}1")
            .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "${'\$'}1")
            .replace(Regex("^>\\s?"), "")
            .replace(Regex("[*_~`]"), "")
            .trimEnd()
    }.trim()

    private fun parseOdtContent(bytes: ByteArray): String {
        val parser = newXmlParser(bytes)
        val paragraphs = mutableListOf<String>()
        val current = StringBuilder()
        var inParagraph = false
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "p", "h" -> {
                        current.clear()
                        inParagraph = true
                    }
                    "tab" -> if (inParagraph) current.append('\t')
                    "line-break" -> if (inParagraph) current.append('\n')
                    "s" -> if (inParagraph) {
                        val count = (0 until parser.attributeCount)
                            .firstOrNull { parser.getAttributeName(it).substringAfter(':') == "c" }
                            ?.let { parser.getAttributeValue(it).toIntOrNull() }
                            ?.coerceIn(1, 20) ?: 1
                        repeat(count) { current.append(' ') }
                    }
                }
                XmlPullParser.TEXT -> if (inParagraph) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "p", "h" -> {
                        paragraphs += current.toString().trim()
                        current.clear()
                        inParagraph = false
                    }
                }
            }
            parser.next()
        }
        return paragraphs.filter { it.isNotBlank() }.joinToString("\n\n")
    }

    private fun parseWordDocument(bytes: ByteArray): String {
        val parser = newXmlParser(bytes)
        val paragraphs = mutableListOf<String>()
        val current = StringBuilder()
        var inText = false
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "t" -> inText = true
                    "tab" -> current.append('\t')
                    "br" -> current.append('\n')
                }
                XmlPullParser.TEXT -> if (inText) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "t" -> inText = false
                    "p" -> {
                        paragraphs += current.toString().trim()
                        current.clear()
                    }
                }
            }
            parser.next()
        }
        return paragraphs.filter { it.isNotBlank() }.joinToString("\n\n")
    }

    private fun parseCoreProperties(bytes: ByteArray): Map<String, String> {
        val parser = newXmlParser(bytes)
        val values = mutableMapOf<String, String>()
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (parser.name.substringAfter(':').lowercase(Locale.US)) {
                    "title", "creator", "description" -> values[parser.name.substringAfter(':').lowercase()] = readElementText(parser).trim()
                }
            }
            parser.next()
        }
        return values
    }

    private fun stripRtf(input: String): String {
        val output = StringBuilder()
        var index = 0
        while (index < input.length) {
            val char = input[index]
            when {
                char == '{' || char == '}' -> index++
                char != '\\' -> {
                    output.append(char)
                    index++
                }
                index + 1 >= input.length -> index++
                input[index + 1] == '\'' -> {
                    if (index + 3 < input.length) {
                        val value = input.substring(index + 2, index + 4).toIntOrNull(16)
                        if (value != null) output.append(value.toChar())
                        index += 4
                    } else index++
                }
                input[index + 1].isLetter() -> {
                    var cursor = index + 1
                    while (cursor < input.length && input[cursor].isLetter()) cursor++
                    val word = input.substring(index + 1, cursor)
                    while (cursor < input.length && (input[cursor].isDigit() || input[cursor] == '-')) cursor++
                    if (cursor < input.length && input[cursor] == ' ') cursor++
                    when (word) {
                        "par", "line" -> output.append('\n')
                        "tab" -> output.append('\t')
                        "u" -> {
                            val number = input.substring(index + 2, cursor).trim().toIntOrNull()
                            if (number != null) output.append((if (number < 0) number + 65536 else number).toChar())
                            if (cursor < input.length) cursor++
                        }
                    }
                    index = cursor
                }
                else -> {
                    output.append(input[index + 1])
                    index += 2
                }
            }
        }
        return output.toString()
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun readPalmFullName(header: ByteArray, mobiHeaderLength: Int): String? {
        val base = 16
        if (base + 96 > header.size) return null
        val offset = u32(header, base + 84).toInt()
        val length = u32(header, base + 88).toInt()
        return if (offset > 0 && length > 0 && offset + length <= header.size) {
            String(header, offset, length, Charsets.UTF_8).trim()
        } else null
    }

    private fun readExth(header: ByteArray, mobiHeaderLength: Int): Map<Int, List<String>> {
        val exthStart = 16 + mobiHeaderLength
        if (exthStart + 12 > header.size) return emptyMap()
        if (header.copyOfRange(exthStart, exthStart + 4).toString(Charsets.US_ASCII) != "EXTH") return emptyMap()
        val count = u32(header, exthStart + 8).toInt()
        val result = mutableMapOf<Int, MutableList<String>>()
        var cursor = exthStart + 12
        repeat(count.coerceAtMost(200)) {
            if (cursor + 8 > header.size) return result
            val type = u32(header, cursor).toInt()
            val length = u32(header, cursor + 4).toInt()
            if (length < 8 || cursor + length > header.size) return result
            val value = String(header, cursor + 8, length - 8, Charsets.UTF_8).trim('\u0000', ' ')
            result.getOrPut(type) { mutableListOf() } += value
            cursor += length
        }
        return result
    }

    private fun decompressPalmDoc(input: ByteArray): ByteArray {
        val output = ArrayList<Byte>(input.size * 2)
        var index = 0
        while (index < input.size) {
            val value = input[index].toInt() and 0xFF
            index++
            when {
                value == 0 -> output += 0
                value in 1..8 -> repeat(value) {
                    if (index < input.size) output += input[index++]
                }
                value <= 0x7F -> output += value.toByte()
                value in 0x80..0xBF -> {
                    if (index >= input.size) break
                    val pair = ((value and 0x3F) shl 8) or (input[index++].toInt() and 0xFF)
                    val distance = pair shr 3
                    val length = (pair and 7) + 3
                    if (distance <= 0 || distance > output.size) continue
                    repeat(length) {
                        output += output[output.size - distance]
                    }
                }
                else -> {
                    output += ' '.code.toByte()
                    output += (value xor 0x80).toByte()
                }
            }
        }
        return output.toByteArray()
    }

    private fun u16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    private fun u32(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0xFF) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
            (bytes[offset + 3].toLong() and 0xFF)
}

private fun ZipFile.readEntryBytes(entry: java.util.zip.ZipEntry): ByteArray =
    getInputStream(entry).use { it.readBytes() }
