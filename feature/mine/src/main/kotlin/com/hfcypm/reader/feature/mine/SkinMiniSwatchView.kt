package com.hfcypm.reader.feature.mine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.View
import com.hfcypm.reader.core.designsystem.theme.ReaderSkin

internal data class SkinPreviewPalette(
    val bgTop: Int, val bgMid: Int, val bgBottom: Int,
    val card: Int, val cardBorder: Int, val textPrimary: Int, val textSecondary: Int, val accent: Int,
)

internal class SkinMiniSwatchView(
    context: Context,
    private val skin: ReaderSkin,
    private val palette: SkinPreviewPalette,
) : View(context) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val rect = RectF()
    private val path = Path()

    init {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(palette.bgTop, palette.bgMid, palette.bgBottom),
        ).apply {
            cornerRadius = (12 * context.resources.displayMetrics.density + 0.5f).toInt().toFloat()
        }
        clipToOutline = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density

        // Top simulated title skeleton bars
        fillPaint.color = (palette.textPrimary and 0x00FFFFFF) or 0xBF000000.toInt()
        rect.set(10f * d, 10f * d, 64f * d, 16f * d)
        canvas.drawRoundRect(rect, 99f * d, 99f * d, fillPaint)

        fillPaint.color = (palette.textSecondary and 0x00FFFFFF) or 0x8C000000.toInt()
        rect.set(10f * d, 22f * d, 86f * d, 27f * d)
        canvas.drawRoundRect(rect, 99f * d, 99f * d, fillPaint)

        // Bottom simulated glass card
        val cardTop = h - 34f * d
        val cardBottom = h - 8f * d
        rect.set(10f * d, cardTop, w - 10f * d, cardBottom)
        fillPaint.color = palette.card
        canvas.drawRoundRect(rect, 8f * d, 8f * d, fillPaint)
        strokePaint.color = palette.cardBorder
        strokePaint.strokeWidth = 0.75f * d
        canvas.drawRoundRect(rect, 8f * d, 8f * d, strokePaint)

        // Accent dot inside miniature card
        fillPaint.color = palette.accent
        canvas.drawCircle(22f * d, (cardTop + cardBottom) * 0.5f, 6f * d, fillPaint)

        // Right-side holiday SkinGlyph vector ornament
        drawHolidayGlyph(canvas, w - 24f * d, h - 22f * d, d)
    }

    private fun drawHolidayGlyph(canvas: Canvas, cx: Float, cy: Float, d: Float) {
        when (skin) {
            ReaderSkin.CLASSIC, ReaderSkin.GREEN, ReaderSkin.OCEAN, ReaderSkin.AMBER -> {
                // Classic sparkle diamond
                fillPaint.color = (palette.accent and 0x00FFFFFF) or 0x55000000
                path.reset()
                path.moveTo(cx, cy - 9f * d)
                path.lineTo(cx + 3f * d, cy - 3f * d)
                path.lineTo(cx + 9f * d, cy)
                path.lineTo(cx + 3f * d, cy + 3f * d)
                path.lineTo(cx, cy + 9f * d)
                path.lineTo(cx - 3f * d, cy + 3f * d)
                path.lineTo(cx - 9f * d, cy)
                path.lineTo(cx - 3f * d, cy - 3f * d)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            ReaderSkin.SPRING_FESTIVAL -> {
                // Red & gold lantern
                strokePaint.color = 0xFFD97706.toInt()
                strokePaint.strokeWidth = 1.5f * d
                canvas.drawLine(cx, cy - 13f * d, cx, cy - 8f * d, strokePaint)
                fillPaint.color = 0xFFDC2626.toInt()
                rect.set(cx - 9f * d, cy - 8f * d, cx + 9f * d, cy + 6f * d)
                canvas.drawOval(rect, fillPaint)
                fillPaint.color = 0xFFF59E0B.toInt()
                rect.set(cx - 5f * d, cy - 9f * d, cx + 5f * d, cy - 6.5f * d)
                canvas.drawRoundRect(rect, 2f * d, 2f * d, fillPaint)
                canvas.drawLine(cx, cy + 6f * d, cx, cy + 12f * d, strokePaint)
            }
            ReaderSkin.CHRISTMAS -> {
                // Pine tree + gold star
                fillPaint.color = 0xFF15803D.toInt()
                path.reset()
                path.moveTo(cx, cy - 11f * d)
                path.lineTo(cx + 9f * d, cy + 6f * d)
                path.lineTo(cx - 9f * d, cy + 6f * d)
                path.close()
                canvas.drawPath(path, fillPaint)
                fillPaint.color = 0xFFFBBF24.toInt()
                canvas.drawCircle(cx, cy - 11f * d, 2.5f * d, fillPaint)
            }
            ReaderSkin.HALLOWEEN -> {
                // Jack-o'-lantern pumpkin
                fillPaint.color = 0xFFEA580C.toInt()
                rect.set(cx - 10f * d, cy - 7f * d, cx + 10f * d, cy + 8f * d)
                canvas.drawOval(rect, fillPaint)
                strokePaint.color = 0xFF166534.toInt()
                strokePaint.strokeWidth = 2f * d
                canvas.drawLine(cx, cy - 11f * d, cx + 2f * d, cy - 7f * d, strokePaint)
            }
            ReaderSkin.MID_AUTUMN -> {
                // Full golden moon + cloud wisp
                fillPaint.color = 0xFFFACC15.toInt()
                canvas.drawCircle(cx, cy - 1f * d, 9f * d, fillPaint)
                fillPaint.color = 0x99FFFFFF.toInt()
                rect.set(cx - 11f * d, cy + 3f * d, cx + 6f * d, cy + 8f * d)
                canvas.drawRoundRect(rect, 4f * d, 4f * d, fillPaint)
            }
            ReaderSkin.QIXI -> {
                // Twin stars + magpie arc
                strokePaint.color = palette.accent
                strokePaint.strokeWidth = 1.6f * d
                rect.set(cx - 10f * d, cy - 6f * d, cx + 10f * d, cy + 10f * d)
                canvas.drawArc(rect, 200f, 140f, false, strokePaint)
                fillPaint.color = palette.accent
                canvas.drawCircle(cx - 7f * d, cy - 5f * d, 2.5f * d, fillPaint)
                canvas.drawCircle(cx + 7f * d, cy - 5f * d, 2.5f * d, fillPaint)
            }
            ReaderSkin.DUANWU -> {
                // Zongzi bamboo triangle
                fillPaint.color = 0xFF15803D.toInt()
                path.reset()
                path.moveTo(cx, cy - 10f * d)
                path.lineTo(cx + 10f * d, cy + 7f * d)
                path.lineTo(cx - 10f * d, cy + 7f * d)
                path.close()
                canvas.drawPath(path, fillPaint)
                strokePaint.color = 0xFFFDE047.toInt()
                strokePaint.strokeWidth = 1.5f * d
                canvas.drawLine(cx - 5f * d, cy - 1f * d, cx + 5f * d, cy - 1f * d, strokePaint)
            }
        }
    }
}

