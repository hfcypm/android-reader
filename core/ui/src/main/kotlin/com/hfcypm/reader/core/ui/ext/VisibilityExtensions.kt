package com.hfcypm.reader.core.ui.ext

import android.animation.ValueAnimator
import android.view.View
import androidx.core.view.isVisible

/** Animate only a transition into an empty state, and honor the system animation scale. */
fun View.showEmptyState(show: Boolean) {
    if (isVisible == show) return
    animate().cancel()
    if (!show) {
        isVisible = false
        alpha = 1f
        translationY = 0f
        return
    }
    isVisible = true
    if (!ValueAnimator.areAnimatorsEnabled()) {
        alpha = 1f
        translationY = 0f
        return
    }
    alpha = 0f
    translationY = 8f * resources.displayMetrics.density
    animate().alpha(1f).translationY(0f).setDuration(200).start()
}
