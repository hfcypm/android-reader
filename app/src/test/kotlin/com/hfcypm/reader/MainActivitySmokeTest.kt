package com.hfcypm.reader

import android.widget.FrameLayout
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.hfcypm.reader.core.designsystem.R as DesignR
import org.junit.Assert.assertSame
import org.robolectric.Shadows.shadowOf
import android.widget.LinearLayout
import androidx.test.core.app.ActivityScenario
import com.hfcypm.reader.core.designsystem.view.LiquidGlassBackdropHost
import com.hfcypm.reader.core.designsystem.view.SpringBottomNavBar
import com.hfcypm.reader.core.designsystem.view.SkinDecorBackgroundView
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import com.hfcypm.reader.core.designsystem.theme.ReaderSkin
import com.hfcypm.reader.core.designsystem.theme.ReaderTheme
import com.hfcypm.reader.core.model.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = ReaderApplication::class)
class MainActivitySmokeTest {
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
    fun `changing language refreshes tabs without recreating the activity or fragments`() {
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var original: MainActivity
                lateinit var home: androidx.fragment.app.Fragment
                lateinit var mine: androidx.fragment.app.Fragment
                scenario.onActivity { activity ->
                    original = activity
                    val nav = activity.findViewById<SpringBottomNavBar>(R.id.bottomNav)
                    home = activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route)!!
                    nav.selectTab(MainTab.MINE, animate = false, dispatch = true)
                    mine = activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route)!!
                    activity.changeLanguage("en")
                }
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    assertSame(original, activity)
                    assertSame(home, activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route))
                    assertSame(mine, activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route))
                    assertTrue(mine.isVisible)
                    assertEquals("My reading room", activity.getString(DesignR.string.mine_title))
                    assertEquals(MainTab.MINE, activity.findViewById<SpringBottomNavBar>(R.id.bottomNav).selectedKey)
                    activity.changeLanguage("zh-CN")
                }
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    assertSame(original, activity)
                    assertEquals("我的书房", activity.getString(DesignR.string.mine_title))
                    assertSame(mine, activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route))
                }
            }
        } finally {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
    }

    @Test
    fun `holiday skins change in place and preserve tabs and fragment instances`() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.getSharedPreferences("reader_appearance", 0).edit().clear().commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var original: MainActivity
                lateinit var mine: androidx.fragment.app.Fragment
                lateinit var home: androidx.fragment.app.Fragment
                scenario.onActivity { activity ->
                    original = activity
                    home = activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route)!!
                    activity.findViewById<SpringBottomNavBar>(R.id.bottomNav)
                        .selectTab(MainTab.MINE, animate = false, dispatch = true)
                    mine = activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route)!!
                }
                listOf(ReaderSkin.SPRING_FESTIVAL, ReaderSkin.CHRISTMAS, ReaderSkin.OCEAN, ReaderSkin.CLASSIC).forEach { skin ->
                    scenario.onActivity { it.changeSkin(skin) }
                    shadowOf(Looper.getMainLooper()).idle()
                    scenario.onActivity { activity ->
                        assertSame(original, activity)
                        assertSame(home, activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route))
                        assertSame(mine, activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route))
                        assertTrue(mine.isVisible)
                        assertEquals(skin, ReaderAppearance.skin(activity))
                        assertEquals(skin, activity.findViewById<SkinDecorBackgroundView>(R.id.skinDecorMain).skin)
                        assertEquals(MainTab.MINE, activity.findViewById<SpringBottomNavBar>(R.id.bottomNav).selectedKey)
                        val expected = android.view.ContextThemeWrapper(activity, DesignR.style.Theme_Reader)
                        ReaderAppearance.applySkin(expected, skin)
                        assertEquals(ReaderTheme.resolveAttrColor(expected, DesignR.attr.readerBackgroundTop),
                            ReaderTheme.resolveAttrColor(activity, DesignR.attr.readerBackgroundTop))
                        assertEquals(ReaderTheme.resolveAttrColor(expected, com.google.android.material.R.attr.colorSurface),
                            ReaderTheme.resolveAttrColor(activity, com.google.android.material.R.attr.colorSurface))
                    }
                }
            }
        } finally {
            context.getSharedPreferences("reader_appearance", 0).edit().clear().commit()
        }
    }

    @Test
    fun `bookshelf empty action returns to home tab`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val nav = activity.findViewById<SpringBottomNavBar>(R.id.bottomNav)
                nav.selectTab(MainTab.BOOKSHELF, animate = false, dispatch = true)
                val shelf = activity.supportFragmentManager.findFragmentByTag(MainTab.BOOKSHELF.route)!!
                shelf.requireView().findViewById<android.view.View>(
                    com.hfcypm.reader.feature.bookshelf.R.id.bookshelfEmptyAction,
                ).performClick()
                assertEquals(MainTab.HOME, nav.selectedKey)
                assertTrue(activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route)!!.isVisible)
            }
        }
    }

}
