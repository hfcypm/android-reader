package com.hfcypm.reader.core.designsystem.view

import android.view.ContextThemeWrapper
import android.widget.LinearLayout
import com.hfcypm.reader.core.designsystem.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SegmentedTabsViewTest {
    @Test
    fun `selection dispatches only when the selected segment changes`() {
        val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_Reader)
        val tabs = SegmentedTabsView(context)
        val changes = mutableListOf<String>()
        tabs.setSegments(listOf(
            SegmentedTabsView.Segment("system", "System"),
            SegmentedTabsView.Segment("light", "Light"),
            SegmentedTabsView.Segment("dark", "Dark"),
        ), "system") { changes.add(it) }
        val row = tabs.getChildAt(1) as LinearLayout
        row.getChildAt(0).performClick()
        row.getChildAt(2).performClick()
        row.getChildAt(2).performClick()
        tabs.selectKey("light")
        row.getChildAt(1).performClick()
        assertEquals(listOf("dark"), changes)
    }
}
