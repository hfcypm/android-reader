package com.hfcypm.reader.feature.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.util.LruCache
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import com.hfcypm.reader.core.model.ReaderPageMode
import com.hfcypm.reader.core.model.ReaderPageTheme
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class PageTurnView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private val pages = mutableListOf<ReaderPage>()
    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val minFlingVelocity = ViewConfiguration.get(context).scaledMinimumFlingVelocity
    private val bitmapCache = object : LruCache<Int, Bitmap>(3) {
        override fun entryRemoved(evicted: Boolean, key: Int, oldValue: Bitmap, newValue: Bitmap?) {
            if (evicted || newValue == null) oldValue.recycle()
        }
    }
    private val backdropCache = object : LruCache<Int, Bitmap>(2) {
        override fun entryRemoved(evicted: Boolean, key: Int, oldValue: Bitmap, newValue: Bitmap?) {
            if (evicted || newValue == null) oldValue.recycle()
        }
    }
    private var style: ReaderPageStyle? = null
    private var pageTheme = ReaderPageTheme.PAPER
    private var fontSize = 18
    private var pageMode = ReaderPageMode.SIMULATION
    private var currentPage = 0
    private var dragDirection = 0
    private var dragProgress = 0f
    private var dragging = false
    private var boundaryDrag = false
    private var gestureCandidate = false
    private var gestureRejected = false
    private var gestureEdge = 0
    private var activePointerId = -1
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var cornerAnchorX = 0f
    private var cornerAnchorY = 0f
    private var cornerX = 0f
    private var cornerY = 0f
    private var trackingCorner = false
    private var animationCorner = false
    private var animationCornerStartX = 0f
    private var animationCornerStartY = 0f
    private var animationCornerEndX = 0f
    private var animationCornerEndY = 0f
    private var velocityTracker: VelocityTracker? = null
    private var animator: ValueAnimator? = null
    private val pageCurlRenderer = PageCurlRenderer(resources.displayMetrics.density)

    var onCenterTap: (() -> Unit)? = null
    var onPageChanged: ((Int) -> Unit)? = null
    var onRequestChapter: ((Int) -> Unit)? = null
    var canRequestChapter: ((Int) -> Boolean)? = null

    init {
        isClickable = true
        isFocusable = true
    }

    fun setPages(newPages: List<ReaderPage>, startIndex: Int = 0) {
        cancelAnimation()
        pages.clear()
        pages.addAll(newPages)
        currentPage = startIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
        clearBitmaps()
        invalidate()
    }

    fun setPageMode(mode: ReaderPageMode) {
        if (pageMode == mode) return
        cancelAnimation()
        pageMode = mode
        invalidate()
    }

    fun setPageTheme(theme: ReaderPageTheme) {
        if (pageTheme == theme) return
        pageTheme = theme
        rebuildStyle()
    }

    fun setFontSize(size: Int) {
        if (fontSize == size) return
        fontSize = size
        rebuildStyle()
    }

    fun currentPageIndex() = currentPage
    fun pageCount() = pages.size

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildStyle()
    }

    override fun onDetachedFromWindow() {
        cancelAnimation()
        clearBitmaps()
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val current = bitmapFor(currentPage) ?: return
        if (!dragging || dragDirection == 0 || dragProgress <= 0f || pageMode == ReaderPageMode.NONE) {
            canvas.drawBitmap(current, 0f, 0f, null)
            return
        }
        val targetIndex = currentPage + dragDirection
        if (!hasPage(targetIndex)) {
            canvas.drawBitmap(current, 0f, 0f, null)
            drawBoundaryDamping(canvas)
            return
        }
        val target = bitmapFor(targetIndex) ?: return
        when (pageMode) {
            ReaderPageMode.SIMULATION -> if (dragDirection > 0) {
                drawSimulationNext(canvas, current, target, dragProgress)
            } else {
                drawSimulationPrevious(canvas, current, target, dragProgress)
            }
            ReaderPageMode.COVER -> if (dragDirection > 0) {
                drawCoverNext(canvas, current, target, dragProgress)
            } else {
                drawCoverPrevious(canvas, current, target, dragProgress)
            }
            ReaderPageMode.SLIDE -> if (dragDirection > 0) {
                drawSlideNext(canvas, current, target, dragProgress)
            } else {
                drawSlidePrevious(canvas, current, target, dragProgress)
            }
            ReaderPageMode.NONE, ReaderPageMode.SCROLL -> canvas.drawBitmap(current, 0f, 0f, null)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (pages.isEmpty()) return false
        if (isAnimating()) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()
                activePointerId = event.getPointerId(0)
                downX = event.x
                downY = event.y
                downTime = event.eventTime
                dragging = false
                dragDirection = 0
                dragProgress = 0f
                boundaryDrag = false
                gestureRejected = false
                gestureEdge = when {
                    downX <= width * EDGE_GESTURE_FRACTION -> -1
                    downX >= width * (1f - EDGE_GESTURE_FRACTION) -> 1
                    else -> 0
                }
                gestureCandidate = (pageMode == ReaderPageMode.COVER || gestureEdge != 0) &&
                    pageMode != ReaderPageMode.NONE &&
                    pageMode != ReaderPageMode.SCROLL
                cornerAnchorX = downX
                cornerAnchorY = downY
                cornerX = downX
                cornerY = downY
                trackingCorner = false
                // Let buttons above the pager keep receiving their own touches. Interception is
                // only blocked once a horizontal page-turn gesture has actually been recognized.
                parent?.requestDisallowInterceptTouchEvent(false)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.findPointerIndex(activePointerId) < 0) return true
                val dx = event.x - downX
                val dy = event.y - downY
                if (!dragging && gestureCandidate && !gestureRejected && !isAnimating()) {
                    val horizontalIntent = abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.15f
                    val edgeDirection = if (dx < 0f) 1 else -1
                    when {
                        horizontalIntent && (pageMode == ReaderPageMode.COVER || gestureEdge == edgeDirection) -> beginDrag(edgeDirection)
                        horizontalIntent -> gestureRejected = true
                        abs(dy) > touchSlop * 1.4f && abs(dy) > abs(dx) -> gestureRejected = true
                    }
                }
                if (dragging) {
                    updateDraggedCorner(event.x, event.y)
                    invalidate()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    val nextIndex = if (event.actionIndex == 0) 1 else 0
                    if (nextIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(nextIndex)
                        downX = event.getX(nextIndex)
                        downY = event.getY(nextIndex)
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    updateDraggedCorner(event.x, event.y)
                    velocityTracker?.computeCurrentVelocity(1000)
                    val velocityX = velocityTracker?.xVelocity ?: 0f
                    val commit = shouldCompleteTurn(
                        direction = dragDirection,
                        deltaX = event.x - downX,
                        deltaY = event.y - downY,
                        velocityX = velocityX,
                    )
                    settle(commit, abs(velocityX))
                } else {
                    val travel = abs(event.x - downX) + abs(event.y - downY)
                    if (!gestureRejected && travel < touchSlop * 2 && event.eventTime - downTime < 350) {
                        when {
                            event.x < width * 0.30f -> navigate(-1)
                            event.x > width * 0.70f -> navigate(1)
                            else -> onCenterTap?.invoke()
                        }
                        performClick()
                    }
                }
                finishTouch()
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) settle(false, 0f)
                finishTouch()
            }
        }
        velocityTracker?.addMovement(event)
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    /**
     * Distance and angle are both release criteria. A short, fast, mostly-horizontal fling also
     * completes the turn, while a long diagonal drag is allowed once it is far enough around.
     */
    internal fun shouldCompleteTurn(
        direction: Int,
        deltaX: Float,
        deltaY: Float,
        velocityX: Float,
    ): Boolean {
        if (direction == 0) return false
        val forwardDistance = -direction * deltaX
        if (forwardDistance <= 0f) return false
        val horizontal = forwardDistance / width.coerceAtLeast(1)
        val travel = hypot(deltaX, deltaY) / width.coerceAtLeast(1)
        val angleFromHorizontal = Math.toDegrees(
            atan2(abs(deltaY), abs(deltaX).coerceAtLeast(0.001f)).toDouble(),
        ).toFloat()
        val directedVelocity = -direction * velocityX
        val fling = directedVelocity >= max(minFlingVelocity.toFloat(), width * 0.5f)
        val distanceAndAngle = horizontal >= 0.23f && angleFromHorizontal <= 58f
        val decisiveDiagonal = travel >= 0.42f && angleFromHorizontal <= 66f
        return fling || distanceAndAngle || decisiveDiagonal
    }

    private fun beginDrag(direction: Int) {
        dragging = true
        dragDirection = direction
        boundaryDrag = !hasPage(currentPage + direction)
        dragProgress = 0f
        trackingCorner = true
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    private fun updateDraggedCorner(x: Float, y: Float) {
        val fingerX = x.coerceIn(0f, width.toFloat())
        val fingerY = y.coerceIn(0f, height.toFloat())
        val signedDistance = if (dragDirection > 0) cornerAnchorX - fingerX else fingerX - cornerAnchorX
        val rawProgress = signedDistance / width.coerceAtLeast(1)
        dragProgress = if (boundaryDrag) {
            (rawProgress * 0.18f).coerceIn(0f, MAX_BOUNDARY_PROGRESS)
        } else {
            rawProgress.coerceIn(0f, 1f)
        }
        if (pageMode == ReaderPageMode.SIMULATION && !boundaryDrag) {
            // A restrained response keeps the paper attached to the gesture without making the
            // curl sweep across the whole screen on a small drag.
            cornerX = cornerAnchorX + (fingerX - cornerAnchorX) * CURL_FOLLOW_X
            cornerY = cornerAnchorY + (fingerY - cornerAnchorY) * CURL_FOLLOW_Y
        } else {
            cornerX = fingerX
            cornerY = fingerY
        }
    }

    private fun finishTouch() {
        gestureCandidate = false
        gestureRejected = false
        gestureEdge = 0
        activePointerId = -1
        parent?.requestDisallowInterceptTouchEvent(false)
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun navigate(direction: Int) {
        if (isAnimating()) return
        if (!hasPage(currentPage + direction)) {
            val canRequest = canRequestChapter?.invoke(direction) ?: true
            if (canRequest) onRequestChapter?.invoke(direction)
            return
        }
        if (pageMode == ReaderPageMode.NONE) {
            currentPage = (currentPage + direction).coerceIn(0, pages.lastIndex)
            onPageChanged?.invoke(currentPage)
            invalidate()
            return
        }
        dragDirection = direction
        animateTurn(direction, 0f, 1f, releaseVelocity = 0f) { completeTurn(direction) }
    }

    private fun settle(commit: Boolean, releaseVelocity: Float) {
        val direction = dragDirection
        if (commit && !boundaryDrag && hasPage(currentPage + direction)) {
            val targetX = if (direction > 0) -width.toFloat() else width * 2f
            animateTurn(
                direction = direction,
                from = dragProgress,
                to = 1f,
                releaseVelocity = releaseVelocity,
                cornerEndX = targetX,
                cornerEndY = cornerAnchorY,
            ) { completeTurn(direction) }
        } else {
            val requestChapter = commit && boundaryDrag && pageMode == ReaderPageMode.COVER
            animateTurn(
                direction = direction,
                from = dragProgress,
                to = 0f,
                releaseVelocity = releaseVelocity,
                cornerEndX = cornerAnchorX,
                cornerEndY = cornerAnchorY,
            ) {
                resetDrag()
                if (requestChapter && (canRequestChapter?.invoke(direction) ?: true)) {
                    onRequestChapter?.invoke(direction)
                }
            }
        }
    }

    private fun animateTurn(
        direction: Int,
        from: Float,
        to: Float,
        releaseVelocity: Float,
        cornerEndX: Float? = null,
        cornerEndY: Float? = null,
        onEnd: () -> Unit,
    ) {
        cancelAnimation()
        dragDirection = direction
        dragging = true
        dragProgress = from
        val completing = to > from
        if (cornerEndX != null && cornerEndY != null) {
            animationCorner = true
            animationCornerStartX = cornerX
            animationCornerStartY = cornerY
            animationCornerEndX = cornerEndX
            animationCornerEndY = cornerEndY
            trackingCorner = true
        } else {
            animationCorner = false
            trackingCorner = false
        }
        val travel = abs(to - from).coerceAtLeast(0.05f)
        val pageWidth = width.coerceAtLeast(1)
        val velocityAsFraction = releaseVelocity / pageWidth
        val adaptiveDuration = if (releaseVelocity > 1f) {
            (travel / velocityAsFraction.coerceAtLeast(0.45f) * 1000f).toLong()
        } else {
            0L
        }
        animator = ValueAnimator.ofFloat(from, to).apply {
            duration = if (adaptiveDuration > 0L) {
                adaptiveDuration.coerceIn(if (completing) 190L else 155L, if (completing) 460L else 330L)
            } else if (completing) {
                (420 * travel).toLong().coerceIn(210L, 460L)
            } else {
                (300 * travel).toLong().coerceIn(170L, 330L)
            }
            interpolator = if (completing) {
                PathInterpolator(0.18f, 0f, 0.12f, 1f)
            } else {
                DecelerateInterpolator(1.35f)
            }
            addUpdateListener {
                val fraction = it.animatedFraction
                dragProgress = it.animatedValue as Float
                if (animationCorner) {
                    cornerX = animationCornerStartX + (animationCornerEndX - animationCornerStartX) * fraction
                    cornerY = animationCornerStartY + (animationCornerEndY - animationCornerStartY) * fraction
                }
                postInvalidateOnAnimation()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    animator = null
                    onEnd()
                }
            })
            start()
        }
    }

    private fun completeTurn(direction: Int) {
        currentPage = (currentPage + direction).coerceIn(0, pages.lastIndex)
        resetDrag()
        onPageChanged?.invoke(currentPage)
    }

    private fun resetDrag() {
        dragging = false
        dragDirection = 0
        dragProgress = 0f
        boundaryDrag = false
        trackingCorner = false
        animationCorner = false
        invalidate()
    }

    private fun isAnimating() = animator?.isRunning == true

    private fun cancelAnimation() {
        animator?.removeAllListeners()
        animator?.cancel()
        animator = null
        resetDrag()
    }

    private fun hasPage(index: Int) = index in pages.indices

    private fun rebuildStyle() {
        if (width <= 0 || height <= 0) return
        style = ReaderPageStyle(resources, width, height, fontSize, pageTheme)
        clearBitmaps()
        invalidate()
    }

    private fun clearBitmaps() {
        pageCurlRenderer.clear()
        bitmapCache.evictAll()
        backdropCache.evictAll()
    }

    private fun bitmapFor(index: Int): Bitmap? {
        if (index !in pages.indices || width <= 0 || height <= 0) return null
        bitmapCache.get(index)?.let { return it }
        val pageStyle = style ?: ReaderPageStyle(resources, width, height, fontSize, pageTheme).also { style = it }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        ReaderPageRenderer.drawPage(Canvas(bitmap), pages[index], pageStyle)
        bitmapCache.put(index, bitmap)
        return bitmap
    }

    private fun backdropFor(index: Int): Bitmap? {
        if (index !in pages.indices) return null
        backdropCache.get(index)?.let { return it }
        val source = bitmapFor(index) ?: return null
        val smallWidth = (width / BACKDROP_DOWNSCALE).coerceAtLeast(1)
        val smallHeight = (height / BACKDROP_DOWNSCALE).coerceAtLeast(1)
        val downscaled = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val pixels = IntArray(smallWidth * smallHeight)
        downscaled.getPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        if (downscaled !== source) downscaled.recycle()
        val softened = boxBlur(pixels, smallWidth, smallHeight, BACKDROP_BLUR_RADIUS)
        val backdrop = Bitmap.createBitmap(smallWidth, smallHeight, Bitmap.Config.ARGB_8888)
        backdrop.setPixels(softened, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        backdropCache.put(index, backdrop)
        return backdrop
    }

    private fun backdropBlurAmount(): Float {
        val progress = dragProgress.coerceIn(0f, 1f)
        return (BACKDROP_BLUR_OPACITY * sin(PI.toFloat() * progress)).coerceIn(0f, 1f)
    }

    private fun drawSimulationNext(canvas: Canvas, current: Bitmap, next: Bitmap, progress: Float) {
        val backdrop = backdropFor(currentPage + 1)
        val blur = backdropBlurAmount()
        if (trackingCorner) {
            pageCurlRenderer.drawCorner(
                canvas = canvas,
                destination = next,
                turning = current,
                anchorX = cornerAnchorX,
                anchorY = cornerAnchorY,
                cornerX = cornerX,
                cornerY = cornerY,
                theme = pageTheme,
                destinationBackdrop = backdrop,
                backdropBlur = blur,
            )
        } else {
            pageCurlRenderer.draw(
                canvas = canvas,
                destination = next,
                turning = current,
                progress = progress,
                forward = true,
                theme = pageTheme,
                destinationBackdrop = backdrop,
                backdropBlur = blur,
            )
        }
    }

    private fun drawSimulationPrevious(canvas: Canvas, current: Bitmap, previous: Bitmap, progress: Float) {
        val backdrop = backdropFor(currentPage - 1)
        val blur = backdropBlurAmount()
        if (trackingCorner) {
            pageCurlRenderer.drawCorner(
                canvas = canvas,
                destination = previous,
                turning = current,
                anchorX = cornerAnchorX,
                anchorY = cornerAnchorY,
                cornerX = cornerX,
                cornerY = cornerY,
                theme = pageTheme,
                destinationBackdrop = backdrop,
                backdropBlur = blur,
            )
        } else {
            pageCurlRenderer.draw(
                canvas = canvas,
                destination = previous,
                turning = current,
                progress = progress,
                forward = false,
                theme = pageTheme,
                destinationBackdrop = backdrop,
                backdropBlur = blur,
            )
        }
    }

    private fun drawBoundaryDamping(canvas: Canvas) {
        if (dragProgress <= 0f || width <= 0) return
        val fromRight = dragDirection > 0
        val reach = width * 0.10f
        val edge = if (fromRight) width.toFloat() else 0f
        val start = if (fromRight) edge - reach else edge
        val end = if (fromRight) edge else edge + reach
        val alpha = (44 * (dragProgress / MAX_BOUNDARY_PROGRESS).coerceIn(0f, 1f)).toInt()
        val colors = if (fromRight) {
            intArrayOf(0x00000000, (alpha shl 24))
        } else {
            intArrayOf((alpha shl 24), 0x00000000)
        }
        val paint = Paint().apply {
            shader = LinearGradient(start, 0f, end, 0f, colors, null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(start, 0f, end, height.toFloat(), paint)
    }

    private fun drawCoverNext(canvas: Canvas, current: Bitmap, next: Bitmap, progress: Float) {
        canvas.drawBitmap(current, 0f, 0f, null)
        val offset = width * (1f - progress)
        drawCoverShadow(canvas, offset, true)
        canvas.save()
        canvas.translate(offset, 0f)
        canvas.drawBitmap(next, 0f, 0f, null)
        canvas.restore()
    }

    private fun drawCoverPrevious(canvas: Canvas, current: Bitmap, previous: Bitmap, progress: Float) {
        canvas.drawBitmap(current, 0f, 0f, null)
        val offset = -width * (1f - progress)
        drawCoverShadow(canvas, offset + width, false)
        canvas.save()
        canvas.translate(offset, 0f)
        canvas.drawBitmap(previous, 0f, 0f, null)
        canvas.restore()
    }

    private fun drawSlideNext(canvas: Canvas, current: Bitmap, next: Bitmap, progress: Float) {
        val offset = width * progress
        canvas.save()
        canvas.translate(-offset, 0f)
        canvas.drawBitmap(current, 0f, 0f, null)
        canvas.restore()
        canvas.save()
        canvas.translate(width - offset, 0f)
        canvas.drawBitmap(next, 0f, 0f, null)
        canvas.restore()
    }

    private fun drawSlidePrevious(canvas: Canvas, current: Bitmap, previous: Bitmap, progress: Float) {
        val offset = width * progress
        canvas.save()
        canvas.translate(offset, 0f)
        canvas.drawBitmap(current, 0f, 0f, null)
        canvas.restore()
        canvas.save()
        canvas.translate(-width + offset, 0f)
        canvas.drawBitmap(previous, 0f, 0f, null)
        canvas.restore()
    }

    private fun drawCoverShadow(canvas: Canvas, edge: Float, fromRight: Boolean) {
        val shadowWidth = 28 * density
        val start = if (fromRight) edge - shadowWidth else edge
        val end = if (fromRight) edge else edge + shadowWidth
        if (end <= 0f || start >= width) return
        val colors = if (fromRight) intArrayOf(0x00000000, 0x55000000) else intArrayOf(0x55000000, 0x00000000)
        val paint = Paint().apply {
            shader = LinearGradient(start, 0f, end, 0f, colors, null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(start.coerceAtLeast(0f), 0f, end.coerceAtMost(width.toFloat()), height.toFloat(), paint)
    }

    private companion object {
        const val EDGE_GESTURE_FRACTION = 0.30f
        const val MAX_BOUNDARY_PROGRESS = 0.085f
        const val CURL_FOLLOW_X = 0.78f
        const val CURL_FOLLOW_Y = 0.64f
        const val BACKDROP_DOWNSCALE = 3
        const val BACKDROP_BLUR_RADIUS = 2
        const val BACKDROP_BLUR_OPACITY = 0.42f

        /** A small two-pass box blur used on a 1/3-size bitmap; cheap enough to cache per page. */
        fun boxBlur(source: IntArray, width: Int, height: Int, radius: Int): IntArray {
            if (radius <= 0 || width <= 0 || height <= 0) return source
            val horizontal = IntArray(source.size)
            val result = IntArray(source.size)
            val kernel = radius * 2 + 1
            for (y in 0 until height) {
                var alpha = 0
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -radius..radius) {
                    val color = source[y * width + offset.coerceIn(0, width - 1)]
                    alpha += Color.alpha(color)
                    red += Color.red(color)
                    green += Color.green(color)
                    blue += Color.blue(color)
                }
                for (x in 0 until width) {
                    horizontal[y * width + x] = Color.argb(
                        alpha / kernel,
                        red / kernel,
                        green / kernel,
                        blue / kernel,
                    )
                    val outgoing = source[y * width + (x - radius).coerceIn(0, width - 1)]
                    val incoming = source[y * width + (x + radius + 1).coerceIn(0, width - 1)]
                    alpha += Color.alpha(incoming) - Color.alpha(outgoing)
                    red += Color.red(incoming) - Color.red(outgoing)
                    green += Color.green(incoming) - Color.green(outgoing)
                    blue += Color.blue(incoming) - Color.blue(outgoing)
                }
            }
            for (x in 0 until width) {
                var alpha = 0
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -radius..radius) {
                    val color = horizontal[offset.coerceIn(0, height - 1) * width + x]
                    alpha += Color.alpha(color)
                    red += Color.red(color)
                    green += Color.green(color)
                    blue += Color.blue(color)
                }
                for (y in 0 until height) {
                    result[y * width + x] = Color.argb(
                        alpha / kernel,
                        red / kernel,
                        green / kernel,
                        blue / kernel,
                    )
                    val outgoing = horizontal[(y - radius).coerceIn(0, height - 1) * width + x]
                    val incoming = horizontal[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                    alpha += Color.alpha(incoming) - Color.alpha(outgoing)
                    red += Color.red(incoming) - Color.red(outgoing)
                    green += Color.green(incoming) - Color.green(outgoing)
                    blue += Color.blue(incoming) - Color.blue(outgoing)
                }
            }
            return result
        }
    }
}