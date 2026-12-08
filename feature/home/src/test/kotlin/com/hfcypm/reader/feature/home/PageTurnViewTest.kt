package com.hfcypm.reader.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PageTurnViewTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `center tap asks the reader to toggle immersive chrome`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage()))
        var centerTaps = 0
        pager.onCenterTap = { centerTaps++ }

        pager.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 540f, 1100f, 0))
        pager.onTouchEvent(MotionEvent.obtain(0, 80, MotionEvent.ACTION_UP, 540f, 1100f, 0))

        assertEquals(1, centerTaps)
    }

    @Test
    fun `cover swipes from the middle turn pages in both directions`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage(), samplePage().copy(pageInChapter = 1)))
        pager.setPageMode(com.hfcypm.reader.core.model.ReaderPageMode.COVER)
        var changes = 0
        var centerTaps = 0
        pager.onPageChanged = { changes++ }
        pager.onCenterTap = { centerTaps++ }

        swipe(pager, 540f, 200f, 0L)
        assertEquals(1, pager.currentPageIndex())
        swipe(pager, 540f, 900f, 2000L)
        assertEquals(0, pager.currentPageIndex())
        assertEquals(2, changes)
        assertEquals(0, centerTaps)
    }

    @Test
    fun `cover swipe at a chapter boundary requests the adjacent chapter`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage()))
        pager.setPageMode(com.hfcypm.reader.core.model.ReaderPageMode.COVER)
        val requests = mutableListOf<Int>()
        pager.canRequestChapter = { it > 0 }
        pager.onRequestChapter = { requests.add(it) }

        swipe(pager, 540f, 200f, 0L)
        swipe(pager, 540f, 900f, 2000L)
        assertEquals(listOf(1), requests)
        assertEquals(0, pager.currentPageIndex())
    }

    private fun swipe(pager: PageTurnView, fromX: Float, toX: Float, time: Long) {
        pager.onTouchEvent(MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, fromX, 1100f, 0))
        pager.onTouchEvent(MotionEvent.obtain(time, time + 100, MotionEvent.ACTION_MOVE, toX, 1100f, 0))
        pager.onTouchEvent(MotionEvent.obtain(time, time + 120, MotionEvent.ACTION_UP, toX, 1100f, 0))
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
    }

    @Test
    fun `pages are retained and clamped when supplied`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage(), samplePage().copy(pageInChapter = 1), samplePage().copy(pageInChapter = 2)), 9)

        assertEquals(3, pager.pageCount())
        assertEquals(2, pager.currentPageIndex())
    }


    @Test
    fun `simulation drag renders the curved sheet in both directions`() {
        val pages = listOf(samplePage(), samplePage().copy(body = "下一页", pageInChapter = 1))
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(pages)
        pager.setPageMode(com.hfcypm.reader.core.model.ReaderPageMode.SIMULATION)

        pager.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 1000f, 1100f, 0))
        pager.onTouchEvent(MotionEvent.obtain(0, 16, MotionEvent.ACTION_MOVE, 620f, 1100f, 0))
        val nextFrame = Bitmap.createBitmap(1080, 2200, Bitmap.Config.ARGB_8888)
        pager.draw(Canvas(nextFrame))
        nextFrame.recycle()

        // Start on the right-hand page to exercise the mirrored reverse-turn texture.
        pager.setPages(pages, startIndex = 1)
        pager.onTouchEvent(MotionEvent.obtain(0, 500, MotionEvent.ACTION_DOWN, 80f, 1100f, 0))
        pager.onTouchEvent(MotionEvent.obtain(0, 516, MotionEvent.ACTION_MOVE, 460f, 1100f, 0))
        val previousFrame = Bitmap.createBitmap(1080, 2200, Bitmap.Config.ARGB_8888)
        pager.draw(Canvas(previousFrame))
        previousFrame.recycle()
    }

    @Test
    fun `release thresholds accept distance flings and reject shallow or vertical drags`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage(), samplePage().copy(pageInChapter = 1)))

        assertTrue(pager.shouldCompleteTurn(direction = 1, deltaX = -300f, deltaY = 80f, velocityX = 0f))
        assertFalse(pager.shouldCompleteTurn(direction = 1, deltaX = -160f, deltaY = 20f, velocityX = 0f))
        assertFalse(pager.shouldCompleteTurn(direction = 1, deltaX = -260f, deltaY = 700f, velocityX = 0f))
        assertTrue(pager.shouldCompleteTurn(direction = 1, deltaX = -90f, deltaY = 10f, velocityX = -1800f))
        assertTrue(pager.shouldCompleteTurn(direction = -1, deltaX = 90f, deltaY = 10f, velocityX = 1800f))
        assertFalse(pager.shouldCompleteTurn(direction = 1, deltaX = 300f, deltaY = 0f, velocityX = 0f))
    }

    @Test
    fun `edge drags stop at book boundaries without exposing a blank page`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage()))
        pager.setPageMode(com.hfcypm.reader.core.model.ReaderPageMode.SIMULATION)

        pager.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 1000f, 1200f, 0))
        pager.onTouchEvent(MotionEvent.obtain(0, 16, MotionEvent.ACTION_MOVE, 350f, 1250f, 0))
        val lastPage = Bitmap.createBitmap(1080, 2200, Bitmap.Config.ARGB_8888)
        pager.draw(Canvas(lastPage))
        lastPage.recycle()
        assertEquals(0, pager.currentPageIndex())
        assertEquals(1, pager.pageCount())

        pager.onTouchEvent(MotionEvent.obtain(0, 100, MotionEvent.ACTION_DOWN, 80f, 1200f, 0))
        pager.onTouchEvent(MotionEvent.obtain(0, 116, MotionEvent.ACTION_MOVE, 730f, 1250f, 0))
        val firstPage = Bitmap.createBitmap(1080, 2200, Bitmap.Config.ARGB_8888)
        pager.draw(Canvas(firstPage))
        firstPage.recycle()
        assertEquals(0, pager.currentPageIndex())
    }

    @Test
    fun `page curl renderer accepts the full animation range`() {
        val renderer = PageCurlRenderer(context.resources.displayMetrics.density)
        val destination = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
        val turning = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888))
        Canvas(destination).drawColor(0xFFF3EBDD.toInt())
        Canvas(turning).drawColor(0xFFE4D8C2.toInt())

        listOf(0.04f, 0.28f, 0.55f, 0.86f).forEach { progress ->
            renderer.draw(canvas, destination, turning, progress, forward = true, theme = com.hfcypm.reader.core.model.ReaderPageTheme.PAPER)
            renderer.draw(canvas, destination, turning, progress, forward = false, theme = com.hfcypm.reader.core.model.ReaderPageTheme.NIGHT)
        }
        renderer.clear()
        destination.recycle()
        turning.recycle()
    }

    private fun samplePage() = ReaderPage(
        chapterIndex = 0,
        chapterTitle = "第一章",
        body = "正文",
        isFirstPage = true,
        pageInChapter = 0,
        pageCount = 1,
    )
}
