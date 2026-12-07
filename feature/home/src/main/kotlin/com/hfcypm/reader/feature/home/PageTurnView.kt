package com.hfcypm.reader.feature.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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
import kotlin.math.min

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
    private var style: ReaderPageStyle? = null
    private var pageTheme = ReaderPageTheme.PAPER
    private var fontSize = 18
    private var pageMode = ReaderPageMode.SIMULATION
    private var currentPage = 0
    private var dragDirection = 0
    private var dragProgress = 0f
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var velocityTracker: VelocityTracker? = null
    private var animator: ValueAnimator? = null
    private val pageCurlRenderer = PageCurlRenderer(resources.displayMetrics.density)

    var onCenterTap: (() -> Unit)? = null
    var onPageChanged: ((Int) -> Unit)? = null
    var onRequestChapter: ((Int) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
    }

    fun setPages(newPages: List<ReaderPage>, startIndex: Int = 0) {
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
        if (dragDirection > 0) {
            val next = bitmapFor(currentPage + 1)
            if (next == null) {
                canvas.drawBitmap(current, 0f, 0f, null)
                return
            }
            when (pageMode) {
                ReaderPageMode.SIMULATION -> drawSimulationNext(canvas, current, next, dragProgress)
                ReaderPageMode.COVER -> drawCoverNext(canvas, current, next, dragProgress)
                ReaderPageMode.SLIDE -> drawSlideNext(canvas, current, next, dragProgress)
                ReaderPageMode.NONE, ReaderPageMode.SCROLL -> canvas.drawBitmap(current, 0f, 0f, null)
            }
        } else {
            val previous = bitmapFor(currentPage - 1)
            if (previous == null) {
                canvas.drawBitmap(current, 0f, 0f, null)
                return
            }
            when (pageMode) {
                ReaderPageMode.SIMULATION -> drawSimulationPrevious(canvas, current, previous, dragProgress)
                ReaderPageMode.COVER -> drawCoverPrevious(canvas, current, previous, dragProgress)
                ReaderPageMode.SLIDE -> drawSlidePrevious(canvas, current, previous, dragProgress)
                ReaderPageMode.NONE, ReaderPageMode.SCROLL -> canvas.drawBitmap(current, 0f, 0f, null)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (pages.isEmpty()) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            velocityTracker?.recycle()
            velocityTracker = VelocityTracker.obtain()
            downX = event.x
            downY = event.y
            downTime = event.eventTime
            dragging = false
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        velocityTracker?.addMovement(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (pageMode != ReaderPageMode.NONE && pageMode != ReaderPageMode.SCROLL && !isAnimating()) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (!dragging && abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.15f) {
                        val direction = if (dx < 0) 1 else -1
                        if (hasPage(currentPage + direction)) {
                            dragging = true
                            dragDirection = direction
                            dragProgress = 0f
                            parent?.requestDisallowInterceptTouchEvent(true)
                        }
                    }
                    if (dragging) {
                        val distance = if (dragDirection > 0) downX - event.x else event.x - downX
                        dragProgress = (distance / width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    velocityTracker?.computeCurrentVelocity(1000)
                    val velocityX = velocityTracker?.xVelocity ?: 0f
                    val fling = if (dragDirection > 0) velocityX < -minFlingVelocity else velocityX > minFlingVelocity
                    settle(dragProgress > 0.22f || fling)
                } else {
                    val travel = abs(event.x - downX) + abs(event.y - downY)
                    if (travel < touchSlop * 2 && event.eventTime - downTime < 350) {
                        when {
                            event.x < width * 0.30f -> navigate(-1)
                            event.x > width * 0.70f -> navigate(1)
                            else -> onCenterTap?.invoke()
                        }
                        performClick()
                    }
                }
                parent?.requestDisallowInterceptTouchEvent(false)
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) settle(false)
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun navigate(direction: Int) {
        if (isAnimating()) return
        if (!hasPage(currentPage + direction)) {
            onRequestChapter?.invoke(direction)
            return
        }
        if (pageMode == ReaderPageMode.NONE) {
            currentPage = (currentPage + direction).coerceIn(0, pages.lastIndex)
            onPageChanged?.invoke(currentPage)
            invalidate()
            return
        }
        animateTurn(direction, 0f, 1f) { completeTurn(direction) }
    }

    private fun settle(commit: Boolean) {
        val direction = dragDirection
        if (commit && hasPage(currentPage + direction)) {
            animateTurn(direction, dragProgress, 1f) { completeTurn(direction) }
        } else {
            animateTurn(direction, dragProgress, 0f) { resetDrag() }
        }
    }

    private fun animateTurn(direction: Int, from: Float, to: Float, onEnd: () -> Unit) {
        cancelAnimation()
        dragDirection = direction
        dragging = true
        val completing = to > from
        animator = ValueAnimator.ofFloat(from, to).apply {
            duration = if (completing) {
                (410 * abs(to - from)).toLong().coerceIn(190L, 430L)
            } else {
                (280 * abs(to - from)).toLong().coerceIn(150L, 300L)
            }
            interpolator = if (completing) {
                PathInterpolator(0.18f, 0f, 0.12f, 1f)
            } else {
                DecelerateInterpolator(1.35f)
            }
            addUpdateListener {
                dragProgress = it.animatedValue as Float
                postInvalidateOnAnimation()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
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

    private fun drawSimulationNext(canvas: Canvas, current: Bitmap, next: Bitmap, progress: Float) {
        pageCurlRenderer.draw(
            canvas = canvas,
            destination = next,
            turning = current,
            progress = progress,
            forward = true,
            theme = pageTheme,
        )
    }

    private fun drawSimulationPrevious(canvas: Canvas, current: Bitmap, previous: Bitmap, progress: Float) {
        pageCurlRenderer.draw(
            canvas = canvas,
            destination = previous,
            turning = current,
            progress = progress,
            forward = false,
            theme = pageTheme,
        )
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
}
