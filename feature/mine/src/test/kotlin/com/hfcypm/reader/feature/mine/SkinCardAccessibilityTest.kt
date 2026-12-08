package com.hfcypm.reader.feature.mine

import android.view.ContextThemeWrapper
import android.view.View
import androidx.core.view.ViewCompat
import com.hfcypm.reader.core.designsystem.R as DesignR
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
class SkinCardAccessibilityTest {
    @Test
    fun `theme card communicates name description and selection`() {
        val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), DesignR.style.Theme_Reader)
        val view = View(context)
        bindSkinCardAccessibility(view, "Ocean", "Cool blue", true)
        assertEquals("Ocean, Cool blue", view.contentDescription)
        assertTrue(view.isSelected)
        assertEquals(context.getString(DesignR.string.reader_choice_selected), ViewCompat.getStateDescription(view))
        bindSkinCardAccessibility(view, "Ocean", "Cool blue", false)
        assertFalse(view.isSelected)
        assertEquals(context.getString(DesignR.string.reader_choice_unselected), ViewCompat.getStateDescription(view))
    }
}
