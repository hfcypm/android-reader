package com.hfcypm.reader.feature.mine

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.widget.RadioGroup
import androidx.appcompat.widget.AppCompatRadioButton
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import com.hfcypm.reader.core.designsystem.theme.ReaderTheme

/** A single-choice goal picker; selection is saved immediately, as in the original dialog. */
internal object DailyGoalSheet {
    private val minutes = listOf(15, 30, 45, 60, 90)

    fun create(context: Context, current: Int, onSelected: (Int) -> Unit): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        // The dialog theme is a wrapper: apply the same skin to its own view hierarchy.
        ReaderAppearance.applySkin(dialog.context)
        val content = LayoutInflater.from(dialog.context).inflate(R.layout.sheet_daily_goal, null)
        val group = content.findViewById<RadioGroup>(R.id.goalOptions)
        val density = dialog.context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + 0.5f).toInt()
        val accent = ReaderTheme.resolveAttrColor(dialog.context, DesignR.attr.readerAccent)
        val muted = ReaderTheme.resolveAttrColor(dialog.context, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val text = ReaderTheme.resolveAttrColor(dialog.context, com.google.android.material.R.attr.colorOnSurface)
        val tint = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(accent, muted),
        )
        minutes.forEachIndexed { index, value ->
            val option = AppCompatRadioButton(dialog.context).apply {
                id = View.generateViewId()
                tag = value
                setText(dialog.context.getString(DesignR.string.minutes_format, value))
                setTextColor(text)
                textSize = 15f
                minHeight = dp(52)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                compoundDrawablePadding = dp(12)
                buttonTintList = tint
                setBackgroundResource(R.drawable.bg_goal_option)
                isChecked = value == current
            }
            group.addView(option, RadioGroup.LayoutParams(
                RadioGroup.LayoutParams.MATCH_PARENT,
                RadioGroup.LayoutParams.WRAP_CONTENT,
            ).apply { if (index > 0) topMargin = dp(8) })
        }
        group.setOnCheckedChangeListener { _, checkedId ->
            val value = group.findViewById<View>(checkedId)?.tag as? Int ?: return@setOnCheckedChangeListener
            onSelected(value)
            dialog.dismiss()
        }
        content.findViewById<View>(R.id.goalSheetClose).setOnClickListener { dialog.dismiss() }
        content.findViewById<View>(R.id.goalSheetCancel).setOnClickListener { dialog.dismiss() }
        dialog.setContentView(content)
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
        }
        return dialog
    }
}
