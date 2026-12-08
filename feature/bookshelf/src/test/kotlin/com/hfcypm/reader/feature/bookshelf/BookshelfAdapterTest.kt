package com.hfcypm.reader.feature.bookshelf

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.testing.testBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookshelfAdapterTest {
    @Test
    fun `reading percentage chapter and editing control remain distinct at large font sizes`() {
        for (fontScale in listOf(1f, 1.5f)) {
            val app = RuntimeEnvironment.getApplication()
            val config = Configuration(app.resources.configuration).apply { this.fontScale = fontScale }
            val context = ContextThemeWrapper(app.createConfigurationContext(config), DesignR.style.Theme_Reader)
            val parent = FrameLayout(context)
            val book = testBook().copy(title = "A long book title that can wrap", progress = 42, chapterCount = 10, lastReadChapter = 2)
            var removed = false
            val adapter = BookshelfAdapter({}, { removed = true })
            adapter.submitList(listOf(book))
            adapter.setEditing(true)
            val holder = adapter.onCreateViewHolder(parent, 0)
            adapter.onBindViewHolder(holder, 0)
            val item = holder.itemView
            val density = context.resources.displayMetrics.density
            item.measure(View.MeasureSpec.makeMeasureSpec((160 * density).toInt(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            item.layout(0, 0, item.measuredWidth, item.measuredHeight)
            val coverContent = item.findViewById<LinearLayout>(R.id.bookshelfCoverContent)
            val coverTitle = item.findViewById<TextView>(R.id.bookshelfCoverTitle)
            val chapter = item.findViewById<TextView>(R.id.bookshelfChapter)
            val percent = item.findViewById<TextView>(R.id.bookshelfProgressText)
            assertTrue(holder.deleteButton.bottom <= coverContent.top + coverTitle.top)
            assertEquals(context.getString(DesignR.string.reader_progress, 42), percent.text.toString())
            assertEquals(context.getString(DesignR.string.bookshelf_chapter_progress, 3, 10), chapter.text.toString())
            assertEquals(View.VISIBLE, holder.deleteButton.visibility)
            holder.deleteButton.performClick()
            assertTrue(removed)
            adapter.submitList(listOf(book.copy(progress = 0)))
            adapter.onBindViewHolder(holder, 0)
            assertEquals(context.getString(DesignR.string.bookshelf_not_started), chapter.text.toString())
            assertEquals(context.getString(DesignR.string.reader_progress, 0), percent.text.toString())
            adapter.submitList(listOf(book.copy(progress = 42, chapterCount = 0)))
            adapter.onBindViewHolder(holder, 0)
            assertEquals(context.getString(DesignR.string.bookshelf_chapter_unknown), chapter.text.toString())
        }
    }
}
