package com.hfcypm.reader

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.hfcypm.reader.core.domain.repository.SettingsRepository
import com.hfcypm.reader.core.model.MainTab
import com.hfcypm.reader.core.model.ThemeMode
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigationrail.NavigationRailView
import com.hfcypm.reader.feature.bookshelf.BookshelfFragment
import com.hfcypm.reader.feature.home.BookDetailActivity
import com.hfcypm.reader.feature.home.HomeFragment
import com.hfcypm.reader.feature.mine.MineFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.lifecycle.lifecycleScope
import androidx.appcompat.app.AppCompatDelegate

/** App shell owns navigation; feature modules remain unaware of each other. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var views: MainViews
    private var selectedTab: MainTab = MainTab.HOME
    private var isSyncingNavigation = false

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        views = MainViews(layoutInflater.inflate(R.layout.activity_main, null))
        setContentView(views.root)
        ViewCompat.setOnApplyWindowInsetsListener(views.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            insets
        }

        lifecycleScope.launch {
            settingsRepository.settings.map { it.themeMode }.distinctUntilChanged().collect { mode ->
                AppCompatDelegate.setDefaultNightMode(
                    when (mode) {
                        ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                        ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                    },
                )
            }
        }

        selectedTab = savedInstanceState?.getString(KEY_TAB)
            ?.let(MainTab::valueOf) ?: MainTab.HOME
        setupNavigation()
        showTab(selectedTab)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (selectedTab != MainTab.HOME) showTab(MainTab.HOME) else finish()
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TAB, selectedTab.name)
    }

    private fun setupNavigation() {
        views.bottomNav?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.tab_home -> showTab(MainTab.HOME)
                R.id.tab_bookshelf -> showTab(MainTab.BOOKSHELF)
                R.id.tab_mine -> showTab(MainTab.MINE)
                else -> return@setOnItemSelectedListener false
            }
            true
        }
        views.navigationRail?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.tab_home -> showTab(MainTab.HOME)
                R.id.tab_bookshelf -> showTab(MainTab.BOOKSHELF)
                R.id.tab_mine -> showTab(MainTab.MINE)
                else -> return@setOnItemSelectedListener false
            }
            true
        }
    }

    /** show/hide preserves each tab's view state and ViewModel across switches. */
    private fun showTab(tab: MainTab) {
        // Setting selectedItemId invokes the selection listener; ignore that programmatic callback.
        if (isSyncingNavigation) return
        selectedTab = tab
        val target = supportFragmentManager.findFragmentByTag(tab.route)
            ?: when (tab) {
                MainTab.HOME -> HomeFragment()
                MainTab.BOOKSHELF -> BookshelfFragment()
                MainTab.MINE -> MineFragment()
            }
        if (target is BookshelfFragment) {
            target.onBookSelected = { bookId ->
                startActivity(BookDetailActivity.createIntent(this, bookId))
            }
        }
        supportFragmentManager.beginTransaction().apply {
            MainTab.entries.forEach { entry ->
                supportFragmentManager.findFragmentByTag(entry.route)?.let {
                    if (entry == tab) show(it) else hide(it)
                }
            }
            if (target.isAdded) show(target) else add(R.id.fragmentContainer, target, tab.route)
            setReorderingAllowed(true)
            commitNowAllowingStateLoss()
        }
        isSyncingNavigation = true
        try {
            views.bottomNav?.selectedItemId = tab.menuId
            views.navigationRail?.selectedItemId = tab.menuId
        } finally {
            isSyncingNavigation = false
        }
    }

    private val MainTab.menuId: Int
        get() = when (this) {
            MainTab.HOME -> R.id.tab_home
            MainTab.BOOKSHELF -> R.id.tab_bookshelf
            MainTab.MINE -> R.id.tab_mine
        }

    private companion object {
        const val KEY_TAB = "selected_tab"
    }
}

private class MainViews(root: android.view.View) {
    val root: android.view.View = root
    val bottomNav: BottomNavigationView? = root.findViewById(R.id.bottomNav)
    val navigationRail: NavigationRailView? = root.findViewById(R.id.navigationRail)
}
