package com.hfcypm.reader.core.designsystem.theme

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt

/** Small theme bridge used by custom views without depending on app resources. */
object ReaderTheme {
    fun isDarkTheme(context: Context): Boolean {
        val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightFlags == Configuration.UI_MODE_NIGHT_YES
    }

    @ColorInt
    fun resolveAttrColor(context: Context, @AttrRes attrRes: Int): Int {
        val typedValue = TypedValue()
        if (!context.theme.resolveAttribute(attrRes, typedValue, true)) return 0
        return if (typedValue.resourceId != 0) {
            context.getColor(typedValue.resourceId)
        } else {
            typedValue.data
        }
    }
}