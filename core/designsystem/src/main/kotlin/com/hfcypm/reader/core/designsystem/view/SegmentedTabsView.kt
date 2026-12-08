package com.hfcypm.reader.core.designsystem.view

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.hfcypm.reader.core.designsystem.R
import com.hfcypm.reader.core.designsystem.theme.ReaderTheme

class SegmentedTabsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    data class Segment<T>(
        val key: T,
        val label: String,
    )

    private val pillIndicator = View(context)
    private val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private var selectedIndex: Int = 0
    private var pillSpring: SpringAnimation? = null
    private var segmentKeys: List<Any?> = emptyList()

    init {
        setBackgroundResource(R.drawable.bg_segmented_track)
        val pad = dp(3)
        setPadding(pad, pad, pad, pad)

        pillIndicator.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(999).toFloat()
            setColor(ReaderTheme.resolveAttrColor(context, R.attr.readerCard))
        }
        addView(pillIndicator, LayoutParams(0, LayoutParams.MATCH_PARENT))
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun <T> setSegments(
        segments: List<Segment<T>>,
        selectedKey: T,
        onSelected: (T) -> Unit,
    ) {
        row.removeAllViews()
        segmentKeys = segments.map { it.key }
        selectedIndex = segments.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
        segments.forEachIndexed { idx, seg ->
            val tv = TextView(context).apply {
                text = seg.label
                gravity = Gravity.CENTER
                textSize = 13f
                minHeight = dp(32)
                setPadding(dp(8), dp(6), dp(8), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (idx == selectedIndex) return@setOnClickListener
                    selectIndex(idx, animate = true)
                    onSelected(seg.key)
                }
            }
            row.addView(tv)
        }
        updateTabStyles()
        post { positionIndicator(animate = false) }
    }

    fun <T> selectKey(key: T, animate: Boolean = false) {
        val index = segmentKeys.indexOfFirst { it == key }
        if (index < 0 || index == selectedIndex) return
        selectIndex(index, animate = animate)
    }

    fun selectIndex(index: Int, animate: Boolean = true) {
        if (index < 0 || index >= row.childCount || index == selectedIndex) return
        selectedIndex = index
        updateTabStyles()
        positionIndicator(animate)
    }

    private fun updateTabStyles() {
        val activeColor = ReaderTheme.resolveAttrColor(context, R.attr.readerAccent)
        val inactiveColor = ReaderTheme.resolveAttrColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant)
        for (i in 0 until row.childCount) {
            val tv = row.getChildAt(i) as? TextView ?: continue
            val active = i == selectedIndex
            tv.setTextColor(if (active) activeColor else inactiveColor)
            tv.paint.isFakeBoldText = active
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        syncIndicatorBounds(animate = false)
    }

    private fun syncIndicatorBounds(animate: Boolean) {
        val targetView = row.getChildAt(selectedIndex) ?: return
        val segWidth = targetView.width
        val segHeight = row.height
        if (segWidth <= 0 || segHeight <= 0) return

        if (pillIndicator.width != segWidth || pillIndicator.height != segHeight) {
            val lp = pillIndicator.layoutParams as LayoutParams
            lp.width = segWidth
            lp.height = segHeight
            pillIndicator.layoutParams = lp
            pillIndicator.measure(
                MeasureSpec.makeMeasureSpec(segWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(segHeight, MeasureSpec.EXACTLY),
            )
            pillIndicator.layout(
                paddingLeft,
                paddingTop,
                paddingLeft + segWidth,
                paddingTop + segHeight,
            )
        }
        val targetX = targetView.left.toFloat()
        pillSpring?.cancel()
        if (!animate) {
            pillIndicator.translationX = targetX
        } else {
            pillSpring = SpringAnimation(pillIndicator, SpringAnimation.TRANSLATION_X, targetX).apply {
                spring = SpringForce(targetX).apply {
                    stiffness = 460f
                    dampingRatio = 0.78f
                }
                start()
            }
        }
    }

    private fun positionIndicator(animate: Boolean) {
        if (row.width <= 0 || (row.getChildAt(selectedIndex)?.width ?: 0) <= 0) {
            requestLayout()
            return
        }
        syncIndicatorBounds(animate = animate)
    }
}

