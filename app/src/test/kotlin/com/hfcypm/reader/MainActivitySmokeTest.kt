package com.hfcypm.reader

import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.hfcypm.reader.core.model.MainTab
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
    fun `shell renders home and switches to mine`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<FrameLayout>(R.id.fragmentContainer))
                val home = activity.supportFragmentManager.findFragmentByTag(MainTab.HOME.route)
                assertNotNull(home)
                assertTrue(home!!.isVisible)

                activity.findViewById<BottomNavigationView>(R.id.bottomNav)
                    .selectedItemId = R.id.tab_mine
                val bookshelfTag = MainTab.BOOKSHELF.route
                activity.findViewById<BottomNavigationView>(R.id.bottomNav)
                    .selectedItemId = R.id.tab_bookshelf
                assertNotNull(activity.supportFragmentManager.findFragmentByTag(bookshelfTag))
                assertTrue(activity.supportFragmentManager.findFragmentByTag(bookshelfTag)!!.isVisible)

                activity.findViewById<BottomNavigationView>(R.id.bottomNav)
                    .selectedItemId = R.id.tab_mine
                assertNotNull(activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route))
                assertTrue(activity.supportFragmentManager.findFragmentByTag(MainTab.MINE.route)!!.isVisible)
            }
        }
    }
}
