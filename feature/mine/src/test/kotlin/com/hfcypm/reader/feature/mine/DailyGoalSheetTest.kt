package com.hfcypm.reader.feature.mine

import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import com.hfcypm.reader.core.designsystem.theme.ReaderSkin
import com.hfcypm.reader.core.designsystem.theme.ReaderTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyGoalSheetTest {
    @After
    fun clearSkin() {
        RuntimeEnvironment.getApplication().getSharedPreferences("reader_appearance", 0).edit().clear().commit()
    }

    @Test
    fun `selection is shown and selecting another option saves and dismisses`() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(DesignR.style.Theme_Reader)
        val activity = controller.setup().get()
        ReaderAppearance.setSkin(activity, ReaderSkin.OCEAN)
        ReaderAppearance.applySkin(activity)
        val selected = mutableListOf<Int>()
        val dialog = DailyGoalSheet.create(activity, 30) { selected.add(it) }
        dialog.show()

        val group = dialog.findViewById<RadioGroup>(R.id.goalOptions)!!
        assertEquals(5, group.childCount)
        assertTrue((group.getChildAt(1) as RadioButton).isChecked)
        assertEquals(ReaderTheme.resolveAttrColor(activity, DesignR.attr.readerAccent),
            ReaderTheme.resolveAttrColor(dialog.context, DesignR.attr.readerAccent))
        group.getChildAt(3).performClick()
        assertEquals(listOf(60), selected)
        assertFalse(dialog.isShowing)
        controller.pause().stop().destroy()
    }

    @Test
    fun `cancel dismisses without changing the goal`() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(DesignR.style.Theme_Reader)
        val activity = controller.setup().get()
        val selected = mutableListOf<Int>()
        val dialog = DailyGoalSheet.create(activity, 45) { selected.add(it) }
        dialog.show()
        dialog.findViewById<android.view.View>(R.id.goalSheetCancel)!!.performClick()
        assertTrue(selected.isEmpty())
        assertFalse(dialog.isShowing)
        controller.pause().stop().destroy()
    }
}
