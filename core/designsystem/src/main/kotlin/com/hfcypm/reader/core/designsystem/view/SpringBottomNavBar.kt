package com.hfcypm.reader.core.designsystem.view

import android.content.Context
import android.util.AttributeSet
import com.hfcypm.reader.core.designsystem.R
import com.hfcypm.reader.core.model.MainTab

/**
 * Root navigation for 阅见, adapted from the reference app's liquid-glass tab bar:
 * a spring-driven droplet, live backdrop refraction and touch-drag scrubbing.
 */
class SpringBottomNavBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LiquidGlassTabBar<MainTab>(context, attrs, defStyleAttr) {

    private var onTabSelectedListener: ((MainTab) -> Unit)? = null

    init {
        setItems(
            newItems = listOf(
                Item(MainTab.HOME, R.drawable.ic_nav_home, labelRes = R.string.tab_home),
                Item(MainTab.BOOKSHELF, R.drawable.ic_bookshelf, labelRes = R.string.tab_bookshelf),
                Item(MainTab.MINE, R.drawable.ic_nav_mine, labelRes = R.string.tab_mine),
            ),
            selectedKey = MainTab.HOME,
        )
        setOnItemSelectedListener { item ->
            onTabSelectedListener?.invoke(item.key)
        }
    }

    fun setOnTabSelectedListener(listener: (MainTab) -> Unit) {
        onTabSelectedListener = listener
    }

    fun selectTab(tab: MainTab, animate: Boolean = true, dispatch: Boolean = false) {
        selectKey(tab, animate = animate, dispatch = dispatch)
    }
}
