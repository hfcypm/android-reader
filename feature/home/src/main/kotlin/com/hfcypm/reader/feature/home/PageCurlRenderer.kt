package com.hfcypm.reader.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.hfcypm.reader.core.model.ReaderPageTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a page as a curved sheet rather than a flat translated bitmap.
 *
 * The turning half of the page is wrapped around a soft cylinder. A dense mesh supplies the
 * curvature, mirrored paper back, directional lighting and a shallow arc at the top/bottom edges.
 * All shading stays in the original paper palette so the effect works with paper, eye-care and
 * night themes.
 */
internal class PageCurlRenderer(private val density: Float) {
    private val meshColumns = 52
    private val meshRows = 16
    private val vertexCount = (meshColumns + 1) * (meshRows + 1)
    private val vertices = FloatArray(vertexCount * 2)
    private val colors = IntArray(vertexCount)

    private val meshPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val silhouettePath = Path()
    private val foldPath = Path()
    private val rimPath = Path()
    private val mirrorMatrix = Matrix()

    private var mirroredSource: Bitmap? = null
    private var mirroredBitmap: Bitmap? = null

    fun clear() {
        mirroredBitmap?.recycle()
        mirroredBitmap = null
        mirroredSource = null
    }

    fun draw(
        canvas: Canvas,
        destination: Bitmap,
        turning: Bitmap,
        progress: Float,
        forward: Boolean,
        theme: ReaderPageTheme,
    ) {
        val p = progress.coerceIn(0f, 1f)
        when {
            p <= 0.001f -> {
                canvas.drawBitmap(turning, 0f, 0f, null)
                return
            }
            p >= 0.999f -> {
                canvas.drawBitmap(destination, 0f, 0f, null)
                return
            }
        }

        canvas.drawBitmap(destination, 0f, 0f, null)
        val width = canvas.width.toFloat()
        val height = canvas.height.toFloat()
        val curlPresence = sin(PI * p).toFloat()
        val curlExtent = min(width * 0.28f, 132f * density) * curlPresence
        // Keep the projected sheet + revealed page proportional to the gesture: the fold moves
        // underneath the lifted flap instead of leaving a dead zone at the start of the drag.
        val fold = width * (1f - p) - curlExtent
        val bow = 7f * density * curlPresence
        val tilt = 4f * density * curlPresence

        drawDestinationShadow(canvas, width, height, fold, curlExtent, bow, tilt, forward)
        drawTurningSheet(
            canvas = canvas,
            bitmap = if (forward) turning else mirrored(turning),
            width = width,
            height = height,
            progress = p,
            fold = fold,
            curlExtent = curlExtent,
            bow = bow,
            tilt = tilt,
            forward = forward,
            theme = theme,
        )
        drawPaperEdges(canvas, width, height, fold, curlExtent, bow, tilt, forward, theme)
    }

    private fun mirrored(source: Bitmap): Bitmap {
        mirroredBitmap?.let { cached ->
            if (mirroredSource === source && !cached.isRecycled) return cached
        }
        clear()
        mirrorMatrix.reset()
        mirrorMatrix.setScale(-1f, 1f, source.width * 0.5f, source.height * 0.5f)
        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            mirrorMatrix,
            true,
        ).also {
            mirroredSource = source
            mirroredBitmap = it
        }
    }

    private fun drawTurningSheet(
        canvas: Canvas,
        bitmap: Bitmap,
        width: Float,
        height: Float,
        progress: Float,
        fold: Float,
        curlExtent: Float,
        bow: Float,
        tilt: Float,
        forward: Boolean,
        theme: ReaderPageTheme,
    ) {
        val curlPresence = sin(PI * progress).toFloat()
        val curlSpan = (width - fold).coerceAtLeast(1f)
        val shadowWidth = 34f * density
        var vertex = 0
        for (row in 0..meshRows) {
            val y = height * row / meshRows
            val verticalCurve = sin(PI * y / height).toFloat()
            val foldAtY = fold + bow * verticalCurve + tilt * (y / height - 0.5f)
            val extentAtY = curlExtent * (0.94f + 0.06f * verticalCurve)
            for (column in 0..meshColumns) {
                // The bitmap's implicit source grid is uniform. For a reverse turn it is sampled
                // through a mirrored copy, while the destination folds from the opposite edge.
                val spineDistance = width * column / meshColumns
                val destinationDistance: Float
                val destinationY: Float
                val color: Int
                if (spineDistance <= foldAtY) {
                    destinationDistance = spineDistance
                    destinationY = y
                    val distanceFromFold = (foldAtY - spineDistance).coerceAtLeast(0f)
                    val localShadow = (1f - distanceFromFold / shadowWidth).coerceIn(0f, 1f)
                    val shade = 1f - 0.19f * localShadow * localShadow * curlPresence
                    color = neutralShade(shade, theme, warm = false)
                } else {
                    val t = ((spineDistance - foldAtY) / curlSpan).coerceIn(0f, 1f)
                    val theta = (PI * t).toFloat()
                    val sinTheta = sin(theta)
                    destinationDistance = foldAtY + extentAtY * sinTheta
                    destinationY = y - 3.2f * density * curlPresence * sinTheta * verticalCurve
                    color = curlShade(theta, theme)
                }
                val destinationX = if (forward) destinationDistance else width - destinationDistance
                val offset = vertex * 2
                vertices[offset] = destinationX.coerceIn(-2f, width + 2f)
                vertices[offset + 1] = destinationY.coerceIn(-2f, height + 2f)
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

    private fun neutralShade(shade: Float, theme: ReaderPageTheme, warm: Boolean): Int {
        val s = shade.coerceIn(0.4f, 1f)
        return when {
            theme == ReaderPageTheme.NIGHT -> {
                val channel = (255 * s).toInt()
                Color.rgb(channel, channel, channel)
            }
            warm -> Color.rgb(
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
        val normalX = sin(theta)
        val normalZ = cos(theta)
        val diffuse = max(0f, normalX * 0.46f + normalZ * 0.86f)
        val specular = (1f - abs(theta - 0.82f) / 0.34f).coerceIn(0f, 1f) * 0.055f
        val backside = theta > PI.toFloat() / 2f
        var shade = 0.64f + 0.36f * diffuse + specular
        if (backside) shade *= if (theme == ReaderPageTheme.NIGHT) 0.80f else 0.88f
        return neutralShade(shade, theme, warm = backside && theme != ReaderPageTheme.NIGHT)
    }

    private fun drawDestinationShadow(
        canvas: Canvas,
        width: Float,
        height: Float,
        fold: Float,
        extent: Float,
        bow: Float,
        tilt: Float,
        forward: Boolean,
    ) {
        val revealSign = if (forward) 1f else -1f
        val middleY = height * 0.5f
        val foldMiddle = fold + tilt * (middleY / height - 0.5f)
        val nearFold = screenX(foldMiddle, width, forward)
        val shadowReach = 64f * density

        shadowPaint.shader = LinearGradient(
            nearFold,
            0f,
            nearFold + revealSign * shadowReach,
            0f,
            intArrayOf(0x38000000, 0x14000000, 0x00000000),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP,
        )
        val left = min(nearFold, nearFold + revealSign * shadowReach)
        val right = max(nearFold, nearFold + revealSign * shadowReach)
        canvas.drawRect(left, 0f, right, height, shadowPaint)
        shadowPaint.shader = null

        if (extent <= 0.5f) return
        buildSilhouette(silhouettePath, width, height, fold, extent, bow, tilt, forward, 7f * density)
        val far = screenX(foldMiddle + extent, width, forward) + revealSign * 7f * density
        shadowPaint.shader = LinearGradient(
            nearFold + revealSign * 3f * density,
            0f,
            far + revealSign * 26f * density,
            0f,
            intArrayOf(0x46000000, 0x25000000, 0x00000000),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(silhouettePath, shadowPaint)
        shadowPaint.shader = null
    }

    private fun drawPaperEdges(
        canvas: Canvas,
        width: Float,
        height: Float,
        fold: Float,
        extent: Float,
        bow: Float,
        tilt: Float,
        forward: Boolean,
        theme: ReaderPageTheme,
    ) {
        foldPath.reset()
        rimPath.reset()
        val rows = 18
        for (row in 0..rows) {
            val y = height * row / rows
            val curve = sin(PI * y / height).toFloat()
            val foldAtY = fold + bow * curve + tilt * (y / height - 0.5f)
            val foldX = screenX(foldAtY, width, forward)
            val rimX = screenX(foldAtY + extent * (0.94f + 0.06f * curve), width, forward)
            if (row == 0) {
                foldPath.moveTo(foldX, y)
                rimPath.moveTo(rimX, y)
            } else {
                foldPath.lineTo(foldX, y)
                rimPath.lineTo(rimX, y)
            }
        }
        edgePaint.strokeWidth = 0.85f * density
        edgePaint.shader = null
        edgePaint.color = if (theme == ReaderPageTheme.NIGHT) 0x52000000 else 0x38000000
        canvas.drawPath(foldPath, edgePaint)

        edgePaint.strokeWidth = 0.7f * density
        edgePaint.color = if (theme == ReaderPageTheme.NIGHT) 0x30FFFFFF else 0x72FFFFFF
        canvas.drawPath(rimPath, edgePaint)
    }

    private fun buildSilhouette(
        path: Path,
        width: Float,
        height: Float,
        fold: Float,
        extent: Float,
        bow: Float,
        tilt: Float,
        forward: Boolean,
        offset: Float,
    ) {
        path.reset()
        val revealSign = if (forward) 1f else -1f
        val rows = 16
        for (row in 0..rows) {
            val y = height * row / rows
            val curve = sin(PI * y / height).toFloat()
            val foldAtY = fold + bow * curve + tilt * (y / height - 0.5f)
            val right = foldAtY + extent * (0.94f + 0.06f * curve)
            val x = screenX(right, width, forward) + revealSign * offset
            if (row == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        for (row in rows downTo 0) {
            val y = height * row / rows
            val curve = sin(PI * y / height).toFloat()
            val foldAtY = fold + bow * curve + tilt * (y / height - 0.5f)
            val x = screenX(foldAtY, width, forward) + revealSign * offset
            path.lineTo(x, y)
        }
        path.close()
    }

    private fun screenX(distanceFromSpine: Float, width: Float, forward: Boolean): Float =
        if (forward) distanceFromSpine else width - distanceFromSpine
}