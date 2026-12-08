package com.hfcypm.reader

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.hfcypm.reader.core.designsystem.view.LiquidGlassBackdropHost
import com.hfcypm.reader.core.designsystem.view.SpringBottomNavBar
import com.hfcypm.reader.core.model.MainTab
import com.hfcypm.reader.feature.mine.RelaxationActivity
import com.hfcypm.reader.feature.mine.R as MineR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ReaderApplication::class)
class MainActivitySmokeTest {
    @Before
    fun disableMotion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test
    fun `liquid glass shell switches every root tab without losing tab state`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<FrameLayout>(R.id.fragmentContainer))
                assertNotNull(activity.findViewById<LiquidGlassBackdropHost>(R.id.layoutAppRoot))
                val home = activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route)
                assertNotNull(home)
                assertTrue(home!!.isVisible)

                val bottomNav = activity.findViewById<SpringBottomNavBar>(R.id.bottomNav)
                val tabsRow = bottomNav.getChildAt(0) as LinearLayout
                assertEquals(MainTab.TABS_CONFIG.size, tabsRow.childCount)
                assertEquals(MainTab.HOME, bottomNav.selectedKey)

                bottomNav.selectTab(MainTab.MINE, animate = false, dispatch = true)
                val mine = activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route)
                assertNotNull(mine)
                assertTrue(mine!!.isVisible)
                assertFalse(home.isVisible)
                assertEquals(MainTab.MINE, bottomNav.selectedKey)

                bottomNav.selectTab(MainTab.BOOKSHELF, animate = false, dispatch = true)
                val bookshelf = activity.supportFragmentManager.findFragmentByTag(MainTab.BOOKSHELF.route)
                assertNotNull(bookshelf)
                assertTrue(bookshelf!!.isVisible)
                assertFalse(mine.isVisible)
                assertEquals(MainTab.BOOKSHELF, bottomNav.selectedKey)

                bottomNav.selectTab(MainTab.HOME, animate = false, dispatch = true)
                assertTrue(home.isVisible)
                assertFalse(bookshelf.isVisible)
                assertEquals(MainTab.HOME, bottomNav.selectedKey)
            }
        }
    }

    @Test
    fun `relaxation entry opens the card list`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val bottomNav = activity.findViewById<SpringBottomNavBar>(R.id.bottomNav)
                bottomNav.selectTab(MainTab.MINE, animate = false, dispatch = true)
                val mine = activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route)
                val entry = mine?.view?.findViewById<View>(MineR.id.relaxationSetting)
                assertNotNull(entry)
                entry!!.performClick()

                val started: Intent? = Shadows.shadowOf(activity).nextStartedActivity
                assertEquals(RelaxationActivity::class.java.name, started?.component?.className)
            }
        }
    }
}
