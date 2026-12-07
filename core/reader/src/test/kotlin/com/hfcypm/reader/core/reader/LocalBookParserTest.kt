package com.hfcypm.reader.core.reader

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalBookParserTest {
    private val parser = LocalBookParser(RuntimeEnvironment.getApplication())

    @Test
    fun `parses epub metadata and spine content`() {
        val file = zipFile(
            "book.epub",
            mapOf(
                "mimetype" to "application/epub+zip",
                "META-INF/container.xml" to """
                    <?xml version="1.0"?>
                    <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
                    </container>
                """.trimIndent(),
                "OEBPS/content.opf" to """
                    <?xml version="1.0" encoding="utf-8"?>
                    <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                      <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>EPUB 测试书</dc:title><dc:creator>测试作者</dc:creator><dc:description>一本测试书。</dc:description>
                      </metadata>
                      <manifest><item id="c1" href="chapter1.xhtml" media-type="application/xhtml+xml"/></manifest>
                      <spine><itemref idref="c1"/></spine>
                    </package>
                """.trimIndent(),
                "OEBPS/chapter1.xhtml" to """
                    <html><head><title>第一章 起点</title></head><body>
                    <h1>第一章 起点</h1><p>这是第一章的完整正文，用来验证 EPUB 可以被正常解析。</p>
                    </body></html>
                """.trimIndent(),
            ),
        )

        val book = parser.parse(file, "book.epub") { _, _ -> }

        assertThat(book.title).isEqualTo("EPUB 测试书")
        assertThat(book.author).isEqualTo("测试作者")
        assertThat(book.format).isEqualTo("EPUB")
        assertThat(book.chapters).hasSize(1)
        assertThat(book.chapters.single().title).isEqualTo("第一章 起点")
        assertThat(book.chapters.single().content).contains("完整正文")
    }

    @Test
    fun `parses docx and odt documents`() {
        val docx = zipFile(
            "book.docx",
            mapOf(
                "word/document.xml" to """
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>
                    <w:p><w:r><w:t>第一章 开始</w:t></w:r></w:p>
                    <w:p><w:r><w:t>这是 Word 文档中的正文内容。</w:t></w:r></w:p>
                    </w:body></w:document>
                """.trimIndent(),
                "docProps/core.xml" to """
                    <cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Word 测试书</dc:title><dc:creator>作者甲</dc:creator>
                    </cp:coreProperties>
                """.trimIndent(),
            ),
        )
        val odt = zipFile(
            "book.odt",
            mapOf(
                "content.xml" to """
                    <office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0">
                    <office:body><office:text><text:h>第一章 ODT</text:h><text:p>这是开放文档中的正文内容。</text:p></office:text></office:body>
                    </office:document-content>
                """.trimIndent(),
                "meta.xml" to """
                    <office:document-meta xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <office:meta><dc:title>ODT 测试书</dc:title><dc:creator>作者乙</dc:creator></office:meta>
                    </office:document-meta>
                """.trimIndent(),
            ),
        )

        val word = parser.parse(docx, "book.docx") { _, _ -> }
        val openDocument = parser.parse(odt, "book.odt") { _, _ -> }

        assertThat(word.title).isEqualTo("Word 测试书")
        assertThat(word.author).isEqualTo("作者甲")
        assertThat(word.chapters.single().content).contains("Word 文档")
        assertThat(openDocument.title).isEqualTo("ODT 测试书")
        assertThat(openDocument.author).isEqualTo("作者乙")
        assertThat(openDocument.chapters.single().content).contains("开放文档")
    }

    @Test
    fun `parses markdown fb2 html and uncompressed mobi`() {
        val markdown = file("book.md", "# 第一章\n这是 Markdown 正文，足够用于测试。")
        val fb2 = file(
            "book.fb2",
            """
                <FictionBook><description><title-info><book-title>FB2 书</book-title>
                <author><first-name>张</first-name><last-name>三</last-name></author>
                </title-info></description><body><section><title><p>第一章</p></title>
                <p>这是 FB2 正文内容。</p></section></body></FictionBook>
            """.trimIndent(),
        )
        val html = file(
            "book.html",
            "<html><head><title>HTML 书</title></head><body><h1>第一章</h1><p>这是 HTML 正文内容。</p></body></html>",
        )
        val mobi = mobiFile()

        val markdownBook = parser.parse(markdown, "book.md") { _, _ -> }
        val fb2Book = parser.parse(fb2, "book.fb2") { _, _ -> }
        val htmlBook = parser.parse(html, "book.html") { _, _ -> }
        val mobiBook = parser.parse(mobi, "book.mobi") { _, _ -> }

        assertThat(markdownBook.chapters.single().title).isEqualTo("第一章")
        assertThat(fb2Book.title).isEqualTo("FB2 书")
        assertThat(fb2Book.author).isEqualTo("张 三")
        assertThat(htmlBook.title).isEqualTo("HTML 书")
        assertThat(mobiBook.title).isEqualTo("MOBI 测试")
        assertThat(mobiBook.chapters.single().content).contains("MOBI 正文")
    }

    private fun file(name: String, content: String): File =
        File(RuntimeEnvironment.getApplication().cacheDir, name).apply { writeText(content) }

    private fun zipFile(name: String, entries: Map<String, String>): File {
        val file = File(RuntimeEnvironment.getApplication().cacheDir, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return file
    }

    private fun mobiFile(): File {
        val title = "MOBI 测试".toByteArray(Charsets.UTF_8)
        val text = "第一章 MOBI\n这是 MOBI 正文内容。".toByteArray(Charsets.UTF_8)
        val record0 = ByteArray(256)
        writeU16(record0, 0, 1) // no compression
        writeU32(record0, 4, text.size.toLong())
        writeU16(record0, 8, 1) // one text record
        writeU16(record0, 10, 4096)
        "MOBI".toByteArray(Charsets.US_ASCII).copyInto(record0, 16)
        writeU32(record0, 20, 100)
        writeU32(record0, 28, 65001)
        writeU32(record0, 100, 128)
        writeU32(record0, 104, title.size.toLong())
        title.copyInto(record0, 128)

        val dataOffset = 78 + 16
        val result = ByteArray(dataOffset + record0.size + text.size)
        "TestMOBI".toByteArray(Charsets.US_ASCII).copyInto(result, 0)
        writeU16(result, 76, 2)
        writeU32(result, 78, dataOffset.toLong())
        writeU32(result, 86, (dataOffset + record0.size).toLong())
        record0.copyInto(result, dataOffset)
        text.copyInto(result, dataOffset + record0.size)
        return File(RuntimeEnvironment.getApplication().cacheDir, "book.mobi").apply { writeBytes(result) }
    }

    private fun writeU16(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value ushr 8).toByte()
        target[offset + 1] = value.toByte()
    }

    private fun writeU32(target: ByteArray, offset: Int, value: Long) {
        target[offset] = (value ushr 24).toByte()
        target[offset + 1] = (value ushr 16).toByte()
        target[offset + 2] = (value ushr 8).toByte()
        target[offset + 3] = value.toByte()
    }
}
