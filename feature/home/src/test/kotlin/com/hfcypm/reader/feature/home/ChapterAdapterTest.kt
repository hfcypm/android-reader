package com.hfcypm.reader.feature.home

import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChapterAdapterTest {
    @Test
    fun `recycled chapter rows show the current chapter and keep navigation working`() {
        val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), DesignR.style.Theme_Reader)
        val parent = FrameLayout(context)
        var selected: BookChapter? = null
        val adapter = ChapterAdapter(1) { selected = it }
        val chapters = listOf(BookChapter(0, "First", "one"), BookChapter(1, "Second", "two"))
        adapter.submitList(chapters)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        // ListAdapter's initial submission is synchronous.
        val holder = adapter.onCreateViewHolder(parent, 0)
        adapter.onBindViewHolder(holder, 1)
        assertTrue(holder.itemView.isSelected)
        assertEquals(android.view.View.VISIBLE, holder.current.visibility)
        holder.itemView.performClick()
        assertEquals(chapters[1], selected)
        adapter.onBindViewHolder(holder, 0)
        assertFalse(holder.itemView.isSelected)
        assertEquals(android.view.View.GONE, holder.current.visibility)
    }
}
