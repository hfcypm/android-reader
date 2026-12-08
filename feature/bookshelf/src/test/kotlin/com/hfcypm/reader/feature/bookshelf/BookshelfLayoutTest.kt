package com.hfcypm.reader.feature.bookshelf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import android.graphics.Rect
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookshelfLayoutTest {
    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun `phone keeps delete and undo above floating navigation and system bars`() {
        val resources = RuntimeEnvironment.getApplication().resources
        val density = resources.displayMetrics.density
        val base = resources.getDimensionPixelSize(R.dimen.bookshelf_bottom_clearance)
        val inset = (24 * density).toInt()
        assertEquals(2, BOOKSHELF_COLUMNS)
        assertEquals((84 * density).toInt(), base)
        assertEquals(base + inset, bookshelfBottomClearance(base, inset, resources.getBoolean(R.bool.bookshelf_add_system_bottom_inset)))
        // The floating bar is 60dp high with a 12dp bottom margin; leave a 12dp gap.
        assertTrue(kotlin.math.abs(base - (72 * density).toInt() - (12 * density).toInt()) <= 1)
    }

    @Test
    @Config(qualifiers = "sw600dp-w800dp-h1000dp")
    fun `tablet rail does not add a second system inset`() {
        val resources = RuntimeEnvironment.getApplication().resources
        val base = resources.getDimensionPixelSize(R.dimen.bookshelf_bottom_clearance)
        assertEquals((16 * resources.displayMetrics.density).toInt(), base)
        assertEquals(base, bookshelfBottomClearance(base, 40, resources.getBoolean(R.bool.bookshelf_add_system_bottom_inset)))
    }
    @Test
    fun `delete target requires center inside and ignores stale empty rectangles`() {
        val zone = Rect(20, 200, 300, 270)
        assertFalse(isBookOverDeleteZone(Rect(), zone))
        assertFalse(isBookOverDeleteZone(Rect(30, 100, 130, 210), zone))
        assertTrue(isBookOverDeleteZone(Rect(30, 180, 130, 280), zone))
    }

}
