package com.hfcypm.reader.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.hfcypm.reader.core.model.ReaderPageTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Geometry of the lifted paper corner while a finger is turning the page. */
internal data class PageCurlCorner(
    val anchorX: Float,
    val anchorY: Float,
    val currentX: Float,
    val currentY: Float,
) {
    val isResting: Boolean
        get() = abs(currentX - anchorX) < 0.5f && abs(currentY - anchorY) < 0.5f
}

/**
 * A single-sheet page curl driven by the lifted corner.
 *
 * The fold line is the perpendicular bisector between the corner and its current position. The
 * part of the sheet beyond that line is wrapped around a soft cylinder while the rest stays flat.
 * The lifted sheet is drawn as a separate mesh pass so its back always overlays the stationary
 * paper, including for top-left and bottom-left reverse turns.
 */
internal class PageCurlRenderer(private val density: Float) {
    private val meshColumns = 48
    private val meshRows = 32
    private val vertexCount = (meshColumns + 1) * (meshRows + 1)
    private val vertices = FloatArray(vertexCount * 2)
    private val colors = IntArray(vertexCount)

    private val meshPaint = Paint(
        Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG,
    )
    private val backdropPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val backdropRect = RectF()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val foldPath = Path()

    fun clear() = Unit

    /** Convenience entry point used by previews/tests; interaction uses [drawCorner]. */
    fun draw(
        canvas: Canvas,
        destination: Bitmap,
        turning: Bitmap,
        progress: Float,
        forward: Boolean,
        theme: ReaderPageTheme,
        destinationBackdrop: Bitmap? = null,
        backdropBlur: Float = 0f,
    ) {
        val width = canvas.width.toFloat()
        val height = canvas.height.toFloat()
        val anchorX = if (forward) width else 0f
        val cornerX = anchorX + if (forward) -2f * width * progress else 2f * width * progress
        drawCorner(
            canvas = canvas,
            destination = destination,
            turning = turning,
            anchorX = anchorX,
            anchorY = height,
            cornerX = cornerX,
            cornerY = height,
            theme = theme,
            destinationBackdrop = destinationBackdrop,
            backdropBlur = backdropBlur,
        )
    }

    fun drawCorner(
        canvas: Canvas,
        destination: Bitmap,
        turning: Bitmap,
        anchorX: Float,
        anchorY: Float,
        cornerX: Float,
        cornerY: Float,
        theme: ReaderPageTheme,
        destinationBackdrop: Bitmap? = null,
        backdropBlur: Float = 0f,
    ) {
        val dx = cornerX - anchorX
        val dy = cornerY - anchorY
        val foldLength = hypot(dx, dy)
        if (foldLength < 0.75f) {
            canvas.drawBitmap(turning, 0f, 0f, null)
            return
        }

        val width = canvas.width.toFloat()
        val height = canvas.height.toFloat()
        val normalX = dx / foldLength
        val normalY = dy / foldLength
        val midX = anchorX + dx * 0.5f
        val midY = anchorY + dy * 0.5f
        val radius = foldLength * 0.5f
        val curlPresence = (foldLength / (width * 0.6f)).coerceIn(0f, 1f)

        canvas.drawBitmap(destination, 0f, 0f, null)
        if (destinationBackdrop != null && backdropBlur > 0.001f) {
            backdropPaint.alpha = (backdropBlur.coerceIn(0f, 1f) * 255).toInt()
            backdropRect.set(0f, 0f, width, height)
            canvas.drawBitmap(destinationBackdrop, null, backdropRect, backdropPaint)
        }
        drawFoldShadow(canvas, width, height, midX, midY, normalX, normalY, curlPresence)
        drawSheetPass(
            canvas = canvas,
            bitmap = turning,
            width = width,
            height = height,
            midX = midX,
            midY = midY,
            normalX = normalX,
            normalY = normalY,
            radius = radius,
            curlPresence = curlPresence,
            flapPass = false,
            theme = theme,
        )
        drawSheetPass(
            canvas = canvas,
            bitmap = turning,
            width = width,
            height = height,
            midX = midX,
            midY = midY,
            normalX = normalX,
            normalY = normalY,
            radius = radius,
            curlPresence = curlPresence,
            flapPass = true,
            theme = theme,
        )
        drawFoldLine(canvas, width, height, midX, midY, normalX, normalY, theme)
    }

    private fun drawSheetPass(
        canvas: Canvas,
        bitmap: Bitmap,
        width: Float,
        height: Float,
        midX: Float,
        midY: Float,
        normalX: Float,
        normalY: Float,
        radius: Float,
        curlPresence: Float,
        flapPass: Boolean,
        theme: ReaderPageTheme,
    ) {
        val shadowWidth = 36f * density
        var vertex = 0
        for (row in 0..meshRows) {
            val y = height * row / meshRows
            for (column in 0..meshColumns) {
                val x = width * column / meshColumns
                val signedDistance = (x - midX) * normalX + (y - midY) * normalY
                val onTurningSide = signedDistance < 0f
                val destinationX: Float
                val destinationY: Float
                val color: Int
                if (!flapPass && !onTurningSide) {
                    destinationX = x
                    destinationY = y
                    val localShadow = exp(-signedDistance / shadowWidth) * curlPresence
                    color = neutralShade(1f - 0.12f * localShadow, theme, warm = false)
                } else if (flapPass && onTurningSide) {
                    val distance = -signedDistance
                    val foldX = x - signedDistance * normalX
                    val foldY = y - signedDistance * normalY
                    val theta = (distance / radius * (PI.toFloat() / 2f)).coerceAtMost(PI.toFloat())
                    val offset = radius * sin(theta)
                    destinationX = foldX + offset * normalX
                    destinationY = foldY + offset * normalY
                    color = curlShade(theta, theme)
                } else {
                    // The inactive side of each pass collapses onto the fold line. This keeps the
                    // lifted flap in a separate, correctly ordered mesh pass.
                    destinationX = x - signedDistance * normalX
                    destinationY = y - signedDistance * normalY
                    color = Color.WHITE
                }
                val offset = vertex * 2
                vertices[offset] = destinationX
                vertices[offset + 1] = destinationY
                colors[vertex] = color
                vertex++
            }
        }
        canvas.drawBitmapMesh(
            bitmap,
            meshColumns,
            meshRows,
            vertices,
            0,
            colors,
            0,
            meshPaint,
        )
    }

    private fun drawFoldShadow(
        canvas: Canvas,
        width: Float,
        height: Float,
        midX: Float,
        midY: Float,
        normalX: Float,
        normalY: Float,
        presence: Float,
    ) {
        val diagonal = hypot(width, height)
        val reach = 48f * density
        canvas.save()
        canvas.translate(midX, midY)
        canvas.rotate(Math.toDegrees(atan2(normalY, normalX).toDouble()).toFloat())
        shadowPaint.shader = LinearGradient(
            0f,
            0f,
            reach,
            0f,
            intArrayOf(0x2A000000, 0x00000000),
            null,
            Shader.TileMode.CLAMP,
        )
        shadowPaint.alpha = (255 * (0.32f + 0.42f * presence)).toInt().coerceIn(0, 255)
        // The lifted sheet is on the negative local-X side of the crease. Its shadow falls on the
        // still-flat destination paper on the positive side.
        canvas.drawRect(0f, -diagonal, reach, diagonal, shadowPaint)
        shadowPaint.alpha = 255
        shadowPaint.shader = null
        canvas.restore()
    }

    private fun drawFoldLine(
        canvas: Canvas,
        width: Float,
        height: Float,
        midX: Float,
        midY: Float,
        normalX: Float,
        normalY: Float,
        theme: ReaderPageTheme,
    ) {
        val tangentX = -normalY
        val tangentY = normalX
        val endpoints = foldEndpoints(width, height, midX, midY, tangentX, tangentY) ?: return
        foldPath.reset()
        foldPath.moveTo(endpoints[0], endpoints[1])
        foldPath.lineTo(endpoints[2], endpoints[3])
        edgePaint.strokeWidth = 0.9f * density
        edgePaint.color = if (theme == ReaderPageTheme.NIGHT) 0x44000000 else 0x28000000
        canvas.drawPath(foldPath, edgePaint)
        edgePaint.strokeWidth = 0.55f * density
        edgePaint.color = if (theme == ReaderPageTheme.NIGHT) 0x24FFFFFF else 0x42FFFFFF
        canvas.drawPath(foldPath, edgePaint)
    }

    private fun foldEndpoints(
        width: Float,
        height: Float,
        midX: Float,
        midY: Float,
        directionX: Float,
        directionY: Float,
    ): FloatArray? {
        val points = FloatArray(8)
        var count = 0
        if (abs(directionX) > 0.0001f) {
            val tLeft = (0f - midX) / directionX
            val yLeft = midY + tLeft * directionY
            if (yLeft in 0f..height) {
                points[count++] = 0f
                points[count++] = yLeft
            }
            val tRight = (width - midX) / directionX
            val yRight = midY + tRight * directionY
            if (yRight in 0f..height) {
                points[count++] = width
                points[count++] = yRight
            }
        }
        if (abs(directionY) > 0.0001f) {
            val tTop = (0f - midY) / directionY
            val xTop = midX + tTop * directionX
            if (xTop in 0f..width) {
                points[count++] = xTop
                points[count++] = 0f
            }
            val tBottom = (height - midY) / directionY
            val xBottom = midX + tBottom * directionX
            if (xBottom in 0f..width) {
                points[count++] = xBottom
                points[count++] = height
            }
        }
        if (count < 4) return null
        if (count == 4) return points.copyOf(4)
        var bestDistance = -1f
        var bestIndex = 0
        var secondIndex = 2
        for (i in 0 until count step 2) {
            for (j in i + 2 until count step 2) {
                val dx = points[i] - points[j]
                val dy = points[i + 1] - points[j + 1]
                val distance = dx * dx + dy * dy
                if (distance > bestDistance) {
                    bestDistance = distance
                    bestIndex = i
                    secondIndex = j
                }
            }
        }
        return floatArrayOf(
            points[bestIndex],
            points[bestIndex + 1],
            points[secondIndex],
            points[secondIndex + 1],
        )
    }

    private fun neutralShade(shade: Float, theme: ReaderPageTheme, warm: Boolean): Int {
        val s = shade.coerceIn(0.45f, 1f)
        return when {
            warm && theme != ReaderPageTheme.NIGHT -> Color.rgb(
                (255 * s).toInt(),
                (247 * s).toInt(),
                (232 * s).toInt(),
            )
            else -> {
                val channel = (255 * s).toInt()
                Color.rgb(channel, channel, channel)
            }
        }
    }

    private fun curlShade(theta: Float, theme: ReaderPageTheme): Int {
        val normalZ = cos(theta)
        val normalAlongFold = sin(theta)
        val diffuse = max(0f, normalZ * 0.88f + normalAlongFold * 0.34f)
        val specular = (1f - abs(theta - 0.82f) / 0.34f).coerceIn(0f, 1f) * 0.035f
        val backside = theta > PI.toFloat() / 2f
        var shade = 0.70f + 0.30f * diffuse + specular
        if (backside) shade *= if (theme == ReaderPageTheme.NIGHT) 0.86f else 0.93f
        return neutralShade(shade, theme, warm = backside && theme != ReaderPageTheme.NIGHT)
    }
}