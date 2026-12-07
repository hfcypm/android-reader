package com.hfcypm.reader

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.hfcypm.reader.core.model.MainTab
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    @Test
    fun switchToMine() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = R.id.tab_bookshelf
                assertNotNull(activity.supportFragmentManager.findFragmentByTag(MainTab.BOOKSHELF.route))
                activity.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = R.id.tab_mine
                assertNotNull(activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route))
            }
        }
    }
}
