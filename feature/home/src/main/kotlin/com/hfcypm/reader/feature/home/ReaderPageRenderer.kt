package com.hfcypm.reader.feature.home

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.hfcypm.reader.core.model.ReaderPageTheme
import com.hfcypm.reader.core.designsystem.R as DesignR
import java.util.Locale
import kotlin.math.roundToInt

data class ReaderPage(
    val chapterIndex: Int,
    val chapterTitle: String,
    val body: String,
    val isFirstPage: Boolean,
    val pageInChapter: Int,
    val pageCount: Int,
)

class ReaderPageStyle(
    private val resources: Resources,
    val width: Int,
    val height: Int,
    val fontSizeSp: Int,
    val pageTheme: ReaderPageTheme,
) {
    val noContent = resources.getString(DesignR.string.reader_no_content)
    fun pageMeta(page: Int, count: Int) = resources.getString(DesignR.string.reader_page_meta, page, count)
    private val density = resources.displayMetrics.density
    val densityValue: Float = density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    val horizontalPadding = maxOf(32 * density, (width - 640 * density) / 2f)
    val topPadding = 88 * density
    val bottomPadding = 128 * density
    val bodyWidth = (width - horizontalPadding * 2).roundToInt().coerceAtLeast(1)
    val bodyHeight = (height - topPadding - bottomPadding).roundToInt().coerceAtLeast((140 * density).toInt())
    val titleTextSize = 26 * scaledDensity
    val metaTextSize = 11 * scaledDensity
    val bodyTextSize = fontSizeSp * scaledDensity
    val footerTextSize = 10 * scaledDensity

    val backgroundColor: Int = when (pageTheme) {
        ReaderPageTheme.PAPER -> Color.rgb(250, 249, 246)
        ReaderPageTheme.GREEN -> Color.rgb(238, 233, 221)
        ReaderPageTheme.NIGHT -> Color.rgb(18, 20, 17)
    }
    val textColor: Int = when (pageTheme) {
        ReaderPageTheme.PAPER -> Color.rgb(57, 54, 47)
        ReaderPageTheme.GREEN -> Color.rgb(59, 55, 47)
        ReaderPageTheme.NIGHT -> Color.rgb(199, 205, 195)
    }
    val mutedColor: Int = when (pageTheme) {
        ReaderPageTheme.NIGHT -> Color.rgb(151, 160, 150)
        else -> Color.rgb(133, 138, 131)
    }
    fun bodyPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = bodyTextSize
        typeface = Typeface.SERIF
        letterSpacing = BODY_LETTER_SPACING
    }

    fun titlePaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = titleTextSize
        typeface = Typeface.SERIF
        letterSpacing = 0.01f
    }

    fun metaPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = metaTextSize
    }

    fun footerPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = footerTextSize
    }

    fun headerHeight(): Float {
        val title = TextUtils.ellipsize(
            "阅", titlePaint(), bodyWidth.toFloat(), TextUtils.TruncateAt.END,
        ).toString()
        val titleLayout = staticLayout(title, titlePaint(), bodyWidth, 1.12f)
        return titleLayout.height + 10 * density + metaTextSize + 26 * density
    }

    companion object {
        const val BODY_LINE_SPACING = 1.7f
        const val BODY_LETTER_SPACING = 0.015f

        fun staticLayout(
            text: String,
            paint: TextPaint,
            width: Int,
            lineSpacing: Float = BODY_LINE_SPACING,
        ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(true)
            .setLineSpacing(0f, lineSpacing)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
    }
}

object ReaderPaginator {
    fun paginate(
        chapterIndex: Int,
        chapterTitle: String,
        content: String,
        style: ReaderPageStyle,
    ): List<ReaderPage> {
        val text = content.ifBlank { style.noContent }
        val paint = style.bodyPaint()
        val fullLayout = ReaderPageStyle.staticLayout(text, paint, style.bodyWidth)
        val headerHeight = style.headerHeight()
        val chunks = mutableListOf<String>()
        var line = 0
        var first = true
        while (line < fullLayout.lineCount) {
            val available = (style.bodyHeight - if (first) headerHeight else 0f)
                .coerceAtLeast(style.bodyTextSize * 3)
            val startTop = fullLayout.getLineTop(line)
            var last = line
            while (last + 1 < fullLayout.lineCount) {
                val nextBottom = fullLayout.getLineBottom(last + 1) - startTop
                if (nextBottom > available) break
                last++
            }
            val start = fullLayout.getLineStart(line)
            val end = fullLayout.getLineEnd(last).coerceAtMost(text.length)
            chunks += text.substring(start, end).trim('\n')
            line = last + 1
            first = false
        }
        if (chunks.isEmpty()) chunks += text
        return chunks.mapIndexed { index, body ->
            ReaderPage(
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                body = body,
                isFirstPage = index == 0,
                pageInChapter = index,
                pageCount = chunks.size,
            )
        }
    }
}

object ReaderPageRenderer {
    fun drawPage(canvas: Canvas, page: ReaderPage, style: ReaderPageStyle) {
        canvas.drawColor(style.backgroundColor)
        val titlePaint = style.titlePaint()
        val metaPaint = style.metaPaint()
        val bodyPaint = style.bodyPaint()
        val footerPaint = style.footerPaint()
        val left = style.horizontalPadding
        var bodyTop = style.topPadding

        if (page.isFirstPage) {
            val title = TextUtils.ellipsize(
                page.chapterTitle,
                titlePaint,
                style.bodyWidth.toFloat(),
                TextUtils.TruncateAt.END,
            ).toString()
            val titleLayout = ReaderPageStyle.staticLayout(title, titlePaint, style.bodyWidth, 1.12f)
            canvas.save()
            canvas.translate(left, bodyTop)
            titleLayout.draw(canvas)
            canvas.restore()
            bodyTop += titleLayout.height + 10 * style.densityValue
            val meta = style.pageMeta(page.pageInChapter + 1, page.pageCount)
            canvas.drawText(meta, left, bodyTop + style.metaTextSize, metaPaint)
            bodyTop += style.metaTextSize + 26 * style.densityValue
        }

        val bodyLayout = ReaderPageStyle.staticLayout(page.body, bodyPaint, style.bodyWidth)
        canvas.save()
        canvas.translate(left, bodyTop)
        bodyLayout.draw(canvas)
        canvas.restore()

        val footerY = style.height - 48 * style.densityValue
        val footerTitle = TextUtils.ellipsize(
            page.chapterTitle,
            footerPaint,
            style.bodyWidth * 0.6f,
            TextUtils.TruncateAt.END,
        ).toString()
        canvas.drawText(footerTitle, left, footerY, footerPaint)
        val pageText = String.format(Locale.getDefault(), "%d / %d", page.pageInChapter + 1, page.pageCount)
        val pageWidth = footerPaint.measureText(pageText)
        canvas.drawText(pageText, style.width - left - pageWidth, footerY, footerPaint)
    }
}
