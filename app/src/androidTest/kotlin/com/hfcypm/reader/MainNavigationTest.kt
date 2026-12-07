package com.hfcypm.reader

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hfcypm.reader.core.designsystem.view.SpringBottomNavBar
import com.hfcypm.reader.core.model.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    @Test
    fun liquidGlassTabsSwitchAcrossBookshelfAndMine() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val bottomNav = activity.findViewById<SpringBottomNavBar>(R.id.bottomNav)
                bottomNav.selectTab(MainTab.BOOKSHELF, animate = false, dispatch = true)
                assertNotNull(activity.supportFragmentManager.findFragmentByTag(MainTab.BOOKSHELF.route))
                assertEquals(MainTab.BOOKSHELF, bottomNav.selectedKey)

                bottomNav.selectTab(MainTab.MINE, animate = false, dispatch = true)
                assertNotNull(activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route))
                assertEquals(MainTab.MINE, bottomNav.selectedKey)
            }
        }
    }
}
