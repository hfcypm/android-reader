package com.hfcypm.reader.core.reader

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BookTextUtilsTest {
    @Test
    fun `decodes UTF-8 BOM and splits chinese chapters`() {
        val text = "\uFEFF第一章 春\n春风拂过原野。\n\n第二章 夏\n夏雨落在窗前。"
        val decoded = BookTextUtils.decode(text.toByteArray(Charsets.UTF_8))
        val chapters = BookTextUtils.chapterize(decoded, "测试")

        assertThat(decoded.startsWith("第一章")).isTrue()
        assertThat(chapters).hasSize(2)
        assertThat(chapters[0].title).isEqualTo("第一章 春")
        assertThat(chapters[0].content).contains("春风")
        assertThat(chapters[1].title).isEqualTo("第二章 夏")
    }

    @Test
    fun `long plain text is split into readable sections`() {
        val text = buildString { repeat(3_000) { append("一段用于测试的正文。") } }
        val chapters = BookTextUtils.chapterize(text, "长文本")
        assertThat(chapters.size).isGreaterThan(1)
        assertThat(chapters.map { it.index }.take(2)).containsExactly(0, 1).inOrder()
    }
}
