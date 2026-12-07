package com.hfcypm.reader.feature.mine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * A small native interpretation of the Lazy Float Pool reference: soft water,
 * a few unhurried floaters and touch-driven ripples. Everything is drawn on a
 * single canvas so it stays inexpensive inside a scrolling card list.
 */
class FloatPoolView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wavePath = Path()
    private val clipPath = Path()
    private val oval = RectF()
    private val ripples = mutableListOf<Ripple>()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var startNanos = System.nanoTime()
    private var running = false
    private var downX = 0f
    private var downY = 0f
    private var lastRippleX = 0f
    private var lastRippleY = 0f
    private var waterDrag = false

    private data class Ripple(val x: Float, val y: Float, val bornNanos: Long)

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startFrames()
    }

    override fun onDetachedFromWindow() {
        stopFrames()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) startFrames() else stopFrames()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isShown) startFrames() else stopFrames()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val radius = 24f * density
        clipPath.reset()
        clipPath.addRoundRect(
            RectF(0f, 0f, w.toFloat(), h.toFloat()),
            floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
            Path.Direction.CW,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val time = if (motionEnabled()) (System.nanoTime() - startNanos) / 1_000_000_000f else 0f
        canvas.save()
        canvas.clipPath(clipPath)
        drawWater(canvas, time)
        drawScene(canvas, time)
        drawRipples(canvas)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastRippleX = event.x
                lastRippleY = event.y
                waterDrag = false
                addRipple(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> {
                val totalX = event.x - downX
                val totalY = event.y - downY
                if (!waterDrag && hypot(totalX, totalY) > touchSlop) {
                    waterDrag = abs(totalX) > abs(totalY)
                    // Let the card list own mostly vertical gestures.
                    parent?.requestDisallowInterceptTouchEvent(waterDrag)
                }
                if (waterDrag &&
                    hypot(event.x - lastRippleX, event.y - lastRippleY) > 22f * density
                ) {
                    lastRippleX = event.x
                    lastRippleY = event.y
                    addRipple(event.x, event.y)
                }
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val moved = abs(event.x - downX) + abs(event.y - downY)
                if (!waterDrag && moved < touchSlop) performClick()
                waterDrag = false
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                waterDrag = false
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun addRipple(x: Float, y: Float) {
        if (!motionEnabled()) return
        if (ripples.size >= 8) ripples.removeAt(0)
        ripples += Ripple(x, y, System.nanoTime())
        invalidate()
    }

    private fun drawWater(canvas: Canvas, time: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(
                Color.rgb(166, 216, 218),
                Color.rgb(118, 185, 194),
                Color.rgb(72, 145, 161),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Quiet tile seams beneath the surface.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.7f * density
        paint.color = Color.argb(20, 255, 255, 255)
        val tile = 46f * density
        var x = -tile
        while (x < w + tile) {
            canvas.drawLine(x, 0f, x + 16f * density, h, paint)
            x += tile
        }
        var y = tile * 0.5f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, paint)
            y += tile
        }

        // Soft sunlight near the surface.
        val sunX = w * 0.24f + sin(time * 0.31f) * 10f * density
        paint.shader = RadialGradient(
            sunX,
            h * 0.16f,
            w * 0.42f,
            intArrayOf(Color.argb(52, 255, 250, 224), Color.argb(0, 255, 250, 224)),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Fine caustic lines, intentionally low contrast.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f * density
        for (row in 0..5) {
            wavePath.reset()
            val baseY = h * (0.14f + row * 0.145f)
            var px = 0f
            wavePath.moveTo(0f, baseY)
            while (px <= w + 12f * density) {
                val wave = sin(px / (52f * density) + time * 0.82f + row * 0.8f)
                val cross = cos(px / (83f * density) - time * 0.48f + row)
                val py = baseY + wave * 4.5f * density + cross * 2.4f * density
                wavePath.lineTo(px, py)
                px += 12f * density
            }
            paint.color = Color.argb(22 + row * 2, 255, 255, 255)
            canvas.drawPath(wavePath, paint)
        }

        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f,
            h * 0.55f,
            0f,
            h,
            intArrayOf(Color.argb(0, 8, 69, 84), Color.argb(52, 8, 69, 84)),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, h * 0.55f, w, h, paint)
        paint.shader = null
    }

    private fun drawScene(canvas: Canvas, time: Float) {
        val base = min(width / 360f, height / 236f)
        drawBear(canvas, time, base * 0.78f)
        drawOtter(canvas, time, base)
        drawPenguin(canvas, time, base * 0.62f)
        drawFrog(canvas, time, base * 0.48f)
    }

    private fun drawBear(canvas: Canvas, time: Float, scale: Float) {
        val x = width * 0.22f + sin(time * 0.23f) * 4f * density
        val y = height * 0.68f + cos(time * 0.29f) * 3f * density
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(sin(time * 0.19f) * 5f)
        drawShadow(canvas, scale, 52f, 18f)
        // Lilo.
        oval.set(-54f * scale, -16f * scale, 54f * scale, 20f * scale)
        fill(Color.rgb(116, 175, 190))
        canvas.drawRoundRect(oval, 18f * scale, 18f * scale, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * scale
        paint.color = Color.argb(100, 236, 251, 250)
        canvas.drawLine(-38f * scale, -2f * scale, 38f * scale, -2f * scale, paint)
        // Body and head.
        oval.set(-31f * scale, -37f * scale, 27f * scale, 14f * scale)
        fill(Color.rgb(160, 126, 92))
        canvas.drawOval(oval, paint)
        fill(Color.rgb(172, 139, 103))
        canvas.drawCircle(17f * scale, -28f * scale, 20f * scale, paint)
        canvas.drawCircle(4f * scale, -43f * scale, 7f * scale, paint)
        canvas.drawCircle(27f * scale, -44f * scale, 7f * scale, paint)
        fill(Color.rgb(216, 190, 155))
        canvas.drawCircle(23f * scale, -23f * scale, 9f * scale, paint)
        closedEye(canvas, 12f * scale, -30f * scale, 3.5f * scale)
        closedEye(canvas, 24f * scale, -30f * scale, 3.5f * scale)
        canvas.restore()
    }

    private fun drawOtter(canvas: Canvas, time: Float, scale: Float) {
        val x = width * 0.53f + sin(time * 0.42f) * 9f * density
        val y = height * 0.57f + cos(time * 0.55f) * 4f * density
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(-7f + sin(time * 0.3f) * 4f)
        drawShadow(canvas, scale, 58f, 20f)
        // Ring.
        oval.set(-56f * scale, -24f * scale, 56f * scale, 30f * scale)
        fill(Color.rgb(224, 153, 99))
        canvas.drawOval(oval, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f * scale
        paint.color = Color.argb(130, 255, 222, 185)
        canvas.drawOval(oval, paint)
        oval.set(-34f * scale, -10f * scale, 34f * scale, 17f * scale)
        fill(Color.rgb(99, 171, 181))
        canvas.drawOval(oval, paint)
        // Body and head.
        oval.set(-30f * scale, -31f * scale, 24f * scale, 14f * scale)
        fill(Color.rgb(132, 94, 69))
        canvas.drawOval(oval, paint)
        fill(Color.rgb(145, 105, 77))
        canvas.drawCircle(27f * scale, -25f * scale, 20f * scale, paint)
        canvas.drawCircle(13f * scale, -41f * scale, 6f * scale, paint)
        canvas.drawCircle(35f * scale, -42f * scale, 6f * scale, paint)
        fill(Color.rgb(221, 194, 158))
        canvas.drawCircle(32f * scale, -19f * scale, 10f * scale, paint)
        closedEye(canvas, 21f * scale, -27f * scale, 4f * scale)
        closedEye(canvas, 34f * scale, -27f * scale, 4f * scale)
        fill(Color.rgb(58, 48, 43))
        canvas.drawCircle(33f * scale, -20f * scale, 2.2f * scale, paint)
        canvas.restore()
    }

    private fun drawPenguin(canvas: Canvas, time: Float, scale: Float) {
        val travel = (sin(time * 0.32f) + 1f) * 0.5f
        val x = width * (0.18f + 0.64f * travel)
        val y = height * 0.27f + sin(time * 0.8f) * 5f * density
        val facing = if (cos(time * 0.32f) >= 0f) 1f else -1f
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(facing * scale, scale)
        drawShadow(canvas, 1f, 24f, 10f)
        // Flippers.
        val stroke = sin(time * 6.5f) * 0.45f
        canvas.save()
        canvas.rotate(stroke * 40f)
        oval.set(-26f, -18f, -13f, 14f)
        fill(Color.rgb(39, 57, 63))
        canvas.drawOval(oval, paint)
        canvas.restore()
        canvas.save()
        canvas.rotate(-stroke * 40f)
        oval.set(12f, -18f, 25f, 14f)
        fill(Color.rgb(39, 57, 63))
        canvas.drawOval(oval, paint)
        canvas.restore()
        // Body and face.
        oval.set(-19f, -30f, 19f, 28f)
        fill(Color.rgb(35, 52, 58))
        canvas.drawOval(oval, paint)
        oval.set(-12f, -17f, 12f, 22f)
        fill(Color.rgb(239, 243, 235))
        canvas.drawOval(oval, paint)
        fill(Color.rgb(35, 52, 58))
        canvas.drawCircle(-6f, -17f, 2.2f, paint)
        canvas.drawCircle(6f, -17f, 2.2f, paint)
        val beak = Path().apply {
            moveTo(12f, -11f)
            lineTo(24f, -7f)
            lineTo(12f, -4f)
            close()
        }
        fill(Color.rgb(224, 157, 75))
        canvas.drawPath(beak, paint)
        canvas.restore()
    }

    private fun drawFrog(canvas: Canvas, time: Float, scale: Float) {
        val bob = (sin(time * 1.1f) + 1f) * 0.5f
        val x = width * 0.81f
        val y = height * (0.73f + bob * 0.018f)
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(sin(time * 0.6f) * 5f)
        drawShadow(canvas, scale, 26f, 10f)
        fill(Color.rgb(101, 151, 101))
        canvas.drawCircle(0f, 0f, 22f * scale, paint)
        canvas.drawCircle(-11f * scale, -17f * scale, 9f * scale, paint)
        canvas.drawCircle(11f * scale, -17f * scale, 9f * scale, paint)
        fill(Color.rgb(235, 241, 222))
        canvas.drawCircle(-11f * scale, -18f * scale, 5.5f * scale, paint)
        canvas.drawCircle(11f * scale, -18f * scale, 5.5f * scale, paint)
        fill(Color.rgb(42, 58, 45))
        canvas.drawCircle(-11f * scale, -18f * scale, 2.4f * scale, paint)
        canvas.drawCircle(11f * scale, -18f * scale, 2.4f * scale, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * scale
        paint.color = Color.rgb(57, 96, 67)
        oval.set(-8f * scale, -2f * scale, 8f * scale, 8f * scale)
        canvas.drawArc(oval, 15f, 150f, false, paint)
        canvas.restore()
    }

    private fun drawShadow(canvas: Canvas, scale: Float, halfWidth: Float, halfHeight: Float) {
        oval.set(-halfWidth * scale, 15f * scale, halfWidth * scale, (15f + halfHeight) * scale)
        fill(Color.argb(28, 12, 52, 59))
        canvas.drawOval(oval, paint)
    }

    private fun closedEye(canvas: Canvas, x: Float, y: Float, radius: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (radius * 0.38f).coerceAtLeast(1f)
        paint.color = Color.rgb(60, 52, 46)
        oval.set(x - radius, y - radius * 0.45f, x + radius, y + radius * 0.7f)
        canvas.drawArc(oval, 15f, 150f, false, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawRipples(canvas: Canvas) {
        if (ripples.isEmpty()) return
        val now = System.nanoTime()
        val iterator = ripples.iterator()
        while (iterator.hasNext()) {
            val ripple = iterator.next()
            val age = (now - ripple.bornNanos) / 1_000_000_000f
            if (age > RIPPLE_SECONDS) {
                iterator.remove()
                continue
            }
            val progress = age / RIPPLE_SECONDS
            val radius = (12f + 84f * progress) * density
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (1.5f - progress) * density
            paint.color = Color.argb((76 * (1f - progress)).toInt(), 255, 255, 255)
            canvas.drawCircle(ripple.x, ripple.y, radius, paint)
            paint.strokeWidth = 0.8f * density
            paint.color = Color.argb((42 * (1f - progress)).toInt(), 255, 255, 255)
            canvas.drawCircle(ripple.x, ripple.y, radius * 0.72f, paint)
            paint.shader = RadialGradient(
                ripple.x,
                ripple.y,
                radius,
                intArrayOf(Color.argb((26 * (1f - progress)).toInt(), 255, 255, 255), Color.argb(0, 255, 255, 255)),
                null,
                Shader.TileMode.CLAMP,
            )
            paint.style = Paint.Style.FILL
            canvas.drawCircle(ripple.x, ripple.y, radius, paint)
            paint.shader = null
        }
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.shader = null
    }

    private fun motionEnabled(): Boolean {
        return Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }

    private fun startFrames() {
        if (running || !motionEnabled()) return
        running = true
        startNanos = System.nanoTime()
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun stopFrames() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private companion object {
        const val RIPPLE_SECONDS = 2.2f
    }
}
