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
import com.hfcypm.reader.databinding.ActivityMainBinding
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
    private lateinit var binding: ActivityMainBinding
    private var selectedTab: MainTab = MainTab.HOME

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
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
        binding.bottomNav?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.tab_home -> showTab(MainTab.HOME)
                R.id.tab_mine -> showTab(MainTab.MINE)
                else -> return@setOnItemSelectedListener false
            }
            true
        }
        binding.navigationRail?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.tab_home -> showTab(MainTab.HOME)
                R.id.tab_mine -> showTab(MainTab.MINE)
                else -> return@setOnItemSelectedListener false
            }
            true
        }
    }

    /** show/hide preserves each tab's view state and ViewModel across switches. */
    private fun showTab(tab: MainTab) {
        selectedTab = tab
        val target = supportFragmentManager.findFragmentByTag(tab.route)
            ?: when (tab) {
                MainTab.HOME -> HomeFragment()
                MainTab.MINE -> MineFragment()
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
        binding.bottomNav?.selectedItemId = tab.menuId
        binding.navigationRail?.selectedItemId = tab.menuId
    }

    private val MainTab.menuId: Int
        get() = if (this == MainTab.HOME) R.id.tab_home else R.id.tab_mine

    private companion object {
        const val KEY_TAB = "selected_tab"
    }
}
