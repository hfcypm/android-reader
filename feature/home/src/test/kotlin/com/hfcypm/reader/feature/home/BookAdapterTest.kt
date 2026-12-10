package com.hfcypm.reader.feature.home

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.testing.testBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookAdapterTest {
    @Test
    fun `favorite is outside the cover and independently clickable at larger font sizes`() {
        for (fontScale in listOf(1f, 1.5f)) {
            val application = RuntimeEnvironment.getApplication()
            val configuration = Configuration(application.resources.configuration).apply { this.fontScale = fontScale }
            val context = ContextThemeWrapper(application.createConfigurationContext(configuration), DesignR.style.Theme_Reader)
            val parent = FrameLayout(context)
            val book = testBook().copy(
                title = "A very long book title that needs truncation",
                author = "An exceptionally long author name",
                isFavorite = true,
                localPath = "/private/book.epub",
                format = "EPUB",
            )
            var opened: Book? = null
            var favorited: Book? = null
            val adapter = BookAdapter({ opened = it }, { favorited = it })
            adapter.submitList(listOf(book))
            val holder = adapter.onCreateViewHolder(parent, 0)
            adapter.onBindViewHolder(holder, 0)
            val item = holder.itemView
            val density = context.resources.displayMetrics.density
            item.measure(
                View.MeasureSpec.makeMeasureSpec((148 * density).toInt(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            item.layout(0, 0, item.measuredWidth, item.measuredHeight)
            val cover = item.findViewById<FrameLayout>(R.id.coverContainer)
            val favorite = item.findViewById<ImageButton>(R.id.favorite)
            val title = item.findViewById<TextView>(R.id.coverTitle)
            val author = item.findViewById<TextView>(R.id.coverAuthor)
            val meta = item.findViewById<TextView>(R.id.bookMeta)
            val row = item.findViewById<LinearLayout>(R.id.bookInfoRow)
            val textColumn = item.findViewById<LinearLayout>(R.id.bookInfoText)

            assertEquals(row, favorite.parent)
            assertTrue(cover.bottom <= row.top)
            assertEquals((48 * density).toInt(), favorite.width)
            assertEquals((48 * density).toInt(), favorite.height)
            assertTrue(favorite.left >= 0 && favorite.right <= row.width)
            assertTrue(favorite.top >= 0 && favorite.bottom <= row.height)
            assertTrue(row.bottom <= item.height)
            assertTrue(title.bottom <= author.top)
            assertTrue(meta.bottom <= textColumn.height)
            assertTrue(favorite.isSelected)
            assertEquals(context.getString(DesignR.string.favorite_remove), favorite.contentDescription)
            assertNotNull(favorite.drawable)
            favorite.performClick()
            assertEquals(book, favorited)
            assertEquals(null, opened)
            item.performClick()
            assertEquals(book, opened)

            // Recycled cards must not retain a previous book's selected state.
            val unselected = book.copy(isFavorite = false)
            val anotherAdapter = BookAdapter({}, {})
            anotherAdapter.submitList(listOf(unselected))
            anotherAdapter.onBindViewHolder(holder, 0)
            assertFalse(favorite.isSelected)
            assertEquals(context.getString(DesignR.string.favorite_add), favorite.contentDescription)
        }
    }

    @Test
    fun `recommendations list can grow to fit card content`() {
        val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), DesignR.style.Theme_Reader)
        val root = LayoutInflater.from(context).inflate(R.layout.fragment_home, FrameLayout(context), false)
        val list = root.findViewById<RecyclerView>(R.id.bookList)
        assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, list.layoutParams.height)
    }
}
