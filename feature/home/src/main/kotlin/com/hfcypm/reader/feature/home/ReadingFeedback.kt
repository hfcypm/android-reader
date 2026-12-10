package com.hfcypm.reader.feature.home

import android.animation.ValueAnimator
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.ReaderPageTheme

/** Bind the repository state; never announce success or animate on an initial/recycled bind. */
internal fun bindFavorite(button: ImageButton, selected: Boolean, animateChange: Boolean = false) {
    button.animate().cancel()
    button.scaleX = 1f
    button.scaleY = 1f
    button.setImageResource(if (selected) R.drawable.ic_heart_filled else DesignR.drawable.ic_heart)
    button.isSelected = selected
    button.contentDescription = button.context.getString(
        if (selected) DesignR.string.favorite_remove else DesignR.string.favorite_add,
    )
    ViewCompat.setStateDescription(button, button.context.getString(
        if (selected) DesignR.string.favorite_state_on else DesignR.string.favorite_state_off,
    ))
    if (animateChange && button.isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()) {
        button.scaleX = 0.84f
        button.scaleY = 0.84f
        button.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
    }
}

/** Text and accessibility state distinguish the current theme without relying on colour alone. */
internal fun bindReaderThemeChoices(choices: Map<ReaderPageTheme, TextView>, selected: ReaderPageTheme) {
    choices.forEach { (theme, view) ->
        val active = theme == selected
        view.isSelected = active
        view.text = if (active) "✓" else ""
        view.alpha = if (active) 1f else 0.65f
        ViewCompat.setStateDescription(view, view.context.getString(
            if (active) DesignR.string.reader_choice_selected else DesignR.string.reader_choice_unselected,
        ))
    }
}
