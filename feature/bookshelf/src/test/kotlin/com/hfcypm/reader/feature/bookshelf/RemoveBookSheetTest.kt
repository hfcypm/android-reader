package com.hfcypm.reader.feature.bookshelf

import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.hfcypm.reader.core.designsystem.R as DesignR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemoveBookSheetTest {
    @Test
    fun `cancel keeps the book and confirm removes only once`() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(DesignR.style.Theme_Reader)
        val activity = controller.setup().get()
        var removals = 0
        val cancelled = RemoveBookSheet.create(activity, "A book") { removals++ }
        cancelled.show()
        assertTrue(cancelled.findViewById<TextView>(R.id.removeBookMessage)!!.text.contains("A book"))
        cancelled.findViewById<View>(R.id.removeBookCancel)!!.performClick()
        assertEquals(0, removals)
        assertFalse(cancelled.isShowing)

        val confirmed = RemoveBookSheet.create(activity, "A book") { removals++ }
        confirmed.show()
        val button = confirmed.findViewById<View>(R.id.removeBookConfirm)!!
        button.performClick()
        button.performClick()
        assertEquals(1, removals)
        assertFalse(confirmed.isShowing)
        controller.pause().stop().destroy()
    }
}
