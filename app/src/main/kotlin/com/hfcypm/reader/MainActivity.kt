package com.hfcypm.reader

import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.view.updateLayoutParams
import com.hfcypm.reader.core.designsystem.view.SkinDecorBackgroundView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.hfcypm.reader.core.designsystem.view.LiquidGlassBackdropHost
import com.hfcypm.reader.core.designsystem.view.SpringBottomNavBar
import com.hfcypm.reader.core.domain.repository.SettingsRepository
import com.hfcypm.reader.core.model.MainTab
import com.hfcypm.reader.core.model.ThemeMode
import com.hfcypm.reader.feature.bookshelf.BookshelfFragment
import com.hfcypm.reader.feature.home.BookDetailActivity
import com.hfcypm.reader.feature.home.HomeFragment
import com.hfcypm.reader.feature.mine.MineFragment
import com.google.android.material.navigationrail.NavigationRailView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App shell owns navigation; feature modules remain unaware of each other. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var views: MainViews
    private var selectedTab: MainTab = MainTab.HOME
    private var isSyncingNavigation = false

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReaderAppearance.applySkin(this)
        enableEdgeToEdge()
        views = MainViews(layoutInflater.inflate(R.layout.activity_main, null))
        setContentView(views.root)
        views.skinDecor?.skin = ReaderAppearance.skin(this)
        ViewCompat.setOnApplyWindowInsetsListener(views.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val bottomNav = views.bottomNav
            if (bottomNav != null) {
                view.updatePadding(left = bars.left, right = bars.right)
                views.fragmentContainer.updatePadding(top = bars.top)
                bottomNav.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    bottomMargin = bars.bottom + (12 * resources.displayMetrics.density + 0.5f).toInt()
                }
            } else {
                view.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            }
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
            ?.let { saved -> MainTab.entries.firstOrNull { it.name == saved } }
            ?: MainTab.HOME
        setupNavigation()
        showTab(selectedTab, animateNav = false)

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
        views.backdropHost?.bindTabBar(views.bottomNav)
        views.bottomNav?.setOnTabSelectedListener { tab ->
            showTab(tab, animateNav = true)
        }
        views.navigationRail?.setOnItemSelectedListener { item ->
            if (isSyncingNavigation) return@setOnItemSelectedListener true
            val target = when (item.itemId) {
                R.id.tab_home -> MainTab.HOME
                R.id.tab_bookshelf -> MainTab.BOOKSHELF
                R.id.tab_mine -> MainTab.MINE
                else -> return@setOnItemSelectedListener false
            }
            showTab(target, animateNav = true)
            true
        }
    }

    /**
     * Mirrors the reference shell's lazy show/hide strategy: every tab is added once, then kept
     * alive so scroll position, fragment views and ViewModels survive switches.
     */
    private fun showTab(tab: MainTab, animateNav: Boolean = true) {
        selectedTab = tab
        views.bottomNav?.setCollapsed(false, animate = animateNav)
        // Programmatic synchronization must never feed back into the user-selection callback.
        views.bottomNav?.selectTab(tab, animate = animateNav, dispatch = false)
        syncNavigationRail(tab)

        val fm = supportFragmentManager
        val target = fm.findFragmentByTag(tab.route)
        if (target is BookshelfFragment) {
            target.onBookSelected = { bookId ->
                startActivity(BookDetailActivity.createIntent(this, bookId))
            }
        }
        fm.beginTransaction().apply {
            setReorderingAllowed(true)
            MainTab.entries.forEach { candidate ->
                val fragment = fm.findFragmentByTag(candidate.route)
                if (fragment != null && candidate != tab && !fragment.isHidden) {
                    hide(fragment)
                }
            }
            val destination = target ?: createTabFragment(tab)
            if (destination.isAdded) show(destination) else add(R.id.fragmentContainer, destination, tab.route)
            commitNowAllowingStateLoss()
        }
    }

    private fun createTabFragment(tab: MainTab) = when (tab) {
        MainTab.HOME -> HomeFragment()
        MainTab.BOOKSHELF -> BookshelfFragment().apply {
            onBookSelected = { bookId ->
                startActivity(BookDetailActivity.createIntent(this@MainActivity, bookId))
            }
        }
        MainTab.MINE -> MineFragment()
    }

    private fun syncNavigationRail(tab: MainTab) {
        val rail = views.navigationRail ?: return
        isSyncingNavigation = true
        try {
            rail.menu.findItem(tab.menuId)?.isChecked = true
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
    val fragmentContainer: android.view.View = root.findViewById(R.id.fragmentContainer)
    val skinDecor: SkinDecorBackgroundView? = root.findViewById(R.id.skinDecorMain)
    val backdropHost: LiquidGlassBackdropHost? = root.findViewById(R.id.layoutAppRoot)
    val bottomNav: SpringBottomNavBar? = root.findViewById(R.id.bottomNav)
    val navigationRail: NavigationRailView? = root.findViewById(R.id.navigationRail)
}
