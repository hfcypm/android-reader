package com.hfcypm.reader.feature.home

import android.view.ContextThemeWrapper
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.ReaderPageTheme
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
class ReadingFeedbackTest {
    private val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), DesignR.style.Theme_Reader)

    @Test
    fun `favorite state and accessibility follow data rather than clicks`() {
        val button = ImageButton(context)
        bindFavorite(button, false)
        assertFalse(button.isSelected)
        assertEquals(context.getString(DesignR.string.favorite_add), button.contentDescription)
        assertEquals(context.getString(DesignR.string.favorite_state_off), ViewCompat.getStateDescription(button))
        bindFavorite(button, true, animateChange = true)
        assertTrue(button.isSelected)
        assertEquals(context.getString(DesignR.string.favorite_remove), button.contentDescription)
        assertEquals(context.getString(DesignR.string.favorite_state_on), ViewCompat.getStateDescription(button))
        bindFavorite(button, false)
        assertFalse(button.isSelected)
    }

    @Test
    fun `only selected reading theme displays a check and accessible state`() {
        val choices = ReaderPageTheme.entries.associateWith { TextView(context) }
        for (theme in ReaderPageTheme.entries) {
            bindReaderThemeChoices(choices, theme)
            choices.forEach { (choice, view) ->
                assertEquals(choice == theme, view.isSelected)
                assertEquals(if (choice == theme) "✓" else "", view.text.toString())
                assertEquals(context.getString(
                    if (choice == theme) DesignR.string.reader_choice_selected else DesignR.string.reader_choice_unselected,
                ), ViewCompat.getStateDescription(view))
            }
        }
    }
}
