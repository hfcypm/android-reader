package com.hfcypm.reader.feature.mine

import android.view.View
import androidx.core.view.ViewCompat
import com.hfcypm.reader.core.designsystem.R as DesignR

/** A skin preview is one control, with its name, description and selection announced together. */
internal fun bindSkinCardAccessibility(view: View, title: String, summary: String, selected: Boolean) {
    view.contentDescription = "$title, $summary"
    view.isSelected = selected
    ViewCompat.setScreenReaderFocusable(view, true)
    ViewCompat.setStateDescription(view, view.context.getString(
        if (selected) DesignR.string.reader_choice_selected else DesignR.string.reader_choice_unselected,
    ))
}
