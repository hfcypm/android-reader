package com.hfcypm.reader

import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import android.os.Bundle
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.os.LocaleListCompat
import androidx.core.view.doOnPreDraw
import androidx.core.widget.NestedScrollView
import com.hfcypm.reader.core.ui.navigation.LanguageChangeHost
import com.hfcypm.reader.core.ui.navigation.SkinChangeHost
import com.hfcypm.reader.core.designsystem.theme.ReaderSkin
import com.hfcypm.reader.core.designsystem.R as DesignR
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
class MainActivity : AppCompatActivity(), LanguageChangeHost, SkinChangeHost {
    private lateinit var views: MainViews
    private var selectedTab: MainTab = MainTab.HOME
    private var isSyncingNavigation = false
    private var handlingLanguageChange = false
    private var pendingLocaleRefresh = false
    private var pendingSkinRefresh = false
    private var appliedLocaleTags = ""
    private var localeOverlay: ImageView? = null
    private var localeSnapshot: Bitmap? = null

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReaderAppearance.applySkin(this)
        enableEdgeToEdge()
        appliedLocaleTags = resources.configuration.locales.toLanguageTags()
        installShell()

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
        showTab(selectedTab, animateNav = false)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (selectedTab != MainTab.HOME) showTab(MainTab.HOME) else finish()
            }
        })
    }

    private fun installShell() {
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
        setupNavigation()
        views.bottomNav?.selectTab(selectedTab, animate = false, dispatch = false)
        syncNavigationRail(selectedTab)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val tags = newConfig.locales.toLanguageTags()
        if (::views.isInitialized && !handlingLanguageChange && tags != appliedLocaleTags) {
            scheduleLocaleRefresh()
        }
        appliedLocaleTags = tags
    }

    override fun changeLanguage(languageTag: String) {
        val target = LocaleListCompat.forLanguageTags(languageTag)
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() == target.toLanguageTags()) return
        showLocaleSnapshot()
        handlingLanguageChange = true
        try {
            AppCompatDelegate.setApplicationLocales(target)
            syncLocaleResources(languageTag)
            appliedLocaleTags = resources.configuration.locales.toLanguageTags()
        } finally {
            handlingLanguageChange = false
        }
        scheduleLocaleRefresh()
    }

    // AppCompat persists the selection; update the live resources immediately as Android 13+
    // may deliver the platform configuration callback after setApplicationLocales returns.
    @Suppress("DEPRECATION")
    private fun syncLocaleResources(languageTag: String) {
        val locale = if (languageTag.isNotEmpty()) Locale.forLanguageTag(languageTag)
        else Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()
        Locale.setDefault(locale)
        listOf(resources, applicationContext.resources).distinct().forEach { res ->
            val configuration = Configuration(res.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
            res.updateConfiguration(configuration, res.displayMetrics)
        }
    }

    override fun changeSkin(skin: ReaderSkin) {
        if (ReaderAppearance.skin(this) == skin) return
        showLocaleSnapshot()
        ReaderAppearance.setSkin(this, skin)
        pendingSkinRefresh = true
        scheduleLocaleRefresh()
    }

    override fun onPostResume() {
        super.onPostResume()
        if (pendingLocaleRefresh || pendingSkinRefresh) scheduleLocaleRefresh()
    }

    override fun onDestroy() {
        clearLocaleSnapshot()
        super.onDestroy()
    }

    private fun scheduleLocaleRefresh() {
        pendingLocaleRefresh = true
        views.root.post {
            if (!pendingLocaleRefresh || isFinishing || isDestroyed || supportFragmentManager.isStateSaved) return@post
            pendingLocaleRefresh = false
            val refreshSkin = pendingSkinRefresh
            pendingSkinRefresh = false
            refreshLocalizedUi(refreshSkin)
            fadeLocaleSnapshot()
        }
    }

    private fun refreshLocalizedUi(refreshSkin: Boolean = false) {
        val manager = supportFragmentManager
        val fragments = MainTab.entries.mapNotNull { tab ->
            manager.findFragmentByTag(tab.route)?.takeUnless { it.isDetached }?.let { tab to it }
        }
        val scrollPositions = fragments.associate { (tab, fragment) ->
            tab to ((fragment.view as? NestedScrollView)?.scrollY ?: 0)
        }
        manager.beginTransaction().setReorderingAllowed(true).apply {
            fragments.forEach { (_, fragment) -> detach(fragment) }
        }.commitNow()
        if (refreshSkin) {
            // Reset the base first: some skins override attributes others do not.
            theme.applyStyle(DesignR.style.Theme_Reader, true)
            ReaderAppearance.applySkin(this)
            val overlay = localeOverlay
            (overlay?.parent as? ViewGroup)?.removeView(overlay)
            installShell()
            if (overlay != null) (views.root as FrameLayout).addView(overlay)
        }
        views.bottomNav?.refreshLocalizedLabels()
        views.navigationRail?.menu?.let { menu ->
            menu.findItem(R.id.tab_home)?.setTitle(DesignR.string.tab_home)
            menu.findItem(R.id.tab_bookshelf)?.setTitle(DesignR.string.tab_bookshelf)
            menu.findItem(R.id.tab_mine)?.setTitle(DesignR.string.tab_mine)
        }
        manager.beginTransaction().setReorderingAllowed(true).apply {
            fragments.forEach { (tab, fragment) ->
                attach(fragment)
                if (tab == selectedTab) show(fragment) else hide(fragment)
            }
        }.commitNow()
        fragments.forEach { (tab, fragment) ->
            if (fragment is BookshelfFragment) {
                fragment.onBookSelected = { bookId -> startActivity(BookDetailActivity.createIntent(this, bookId)) }
                fragment.onExploreHome = { showTab(MainTab.HOME) }
            }
            val y = scrollPositions[tab] ?: 0
            (fragment.view as? NestedScrollView)?.let { scroll ->
                if (y > 0) scroll.doOnPreDraw { scroll.scrollTo(0, y) }
            }
        }
    }

    private fun showLocaleSnapshot() {
        clearLocaleSnapshot()
        val root = views.root as? FrameLayout ?: return
        if (root.width <= 0 || root.height <= 0) return
        val bitmap = runCatching {
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
        }.getOrNull() ?: return
        localeSnapshot = bitmap
        localeOverlay = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            elevation = 32 * resources.displayMetrics.density
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }.also { root.addView(it) }
    }

    private fun fadeLocaleSnapshot() {
        val overlay = localeOverlay ?: return
        overlay.doOnPreDraw {
            overlay.animate().alpha(0f).setDuration(180).withEndAction {
                if (localeOverlay === overlay) clearLocaleSnapshot()
            }.start()
        }
    }

    private fun clearLocaleSnapshot() {
        localeOverlay?.let { overlay ->
            overlay.animate().cancel()
            (overlay.parent as? ViewGroup)?.removeView(overlay)
            overlay.setImageDrawable(null)
        }
        localeOverlay = null
        localeSnapshot?.recycle()
        localeSnapshot = null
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
            target.onExploreHome = { showTab(MainTab.HOME) }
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
            onExploreHome = { showTab(MainTab.HOME) }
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
