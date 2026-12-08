package com.hfcypm.reader.feature.home

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.slider.Slider
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.ReaderPageMode
import com.hfcypm.reader.core.model.ReaderPageTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@AndroidEntryPoint
class ReaderActivity : AppCompatActivity() {
    private val viewModel: ReaderViewModel by viewModels()
    private lateinit var views: ReaderViews
    private var controlsVisible = true
    private var pendingChapter = -1
    private var chapterDialog: BottomSheetDialog? = null
    private var renderedChapterIndex = -1
    private var renderedChapter: BookChapter? = null
    private var renderedFontSize = -1
    private var renderedTheme: ReaderPageTheme? = null
    private var renderedPageMode: ReaderPageMode? = null
    private var paginatedChapterIndex = -1
    private var paginatedFontSize = -1
    private var paginatedTheme: ReaderPageTheme? = null
    private var paginatedWidth = 0
    private var paginatedHeight = 0
    private var hasPaginated = false
    private var hasRestoredInitialBook = false
    private var hasUserNavigated = false
    private var pendingStartPosition: StartPosition? = null
    private var latestScrollFraction = 0f
    private var seekingProgress = false
    private val chromeHandler = Handler(Looper.getMainLooper())
    private val hideChrome = Runnable { if (controlsVisible) setControlsVisible(false) }

    private enum class StartPosition { FIRST, LAST, PRESERVE, RESTORE, LATEST }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReaderAppearance.applySkin(this)
        enableEdgeToEdge()
        setContentView(R.layout.activity_reader)
        views = ReaderViews(findViewById(android.R.id.content))
        pendingChapter = intent.getIntExtra(EXTRA_CHAPTER_INDEX, -1)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            views.topBar.updatePadding(top = bars.top)
            views.bottomPanel.updatePadding(bottom = bars.bottom + 18.dp)
            views.content.updatePadding(top = bars.top + 104.dp)
            views.bottomProgress.translationY = -bars.bottom.toFloat()
            insets
        }

        views.back.setOnClickListener { finish() }
        views.content.setOnClickListener { toggleControls() }
        views.scroll.setOnClickListener { toggleControls() }
        views.previous.setOnClickListener { openSiblingChapter(-1) }
        views.next.setOnClickListener { openSiblingChapter(1) }
        views.catalogButton.setOnClickListener { showChapters() }
        views.fontButton.setOnClickListener {
            views.fontPanel.isVisible = !views.fontPanel.isVisible
            views.themePanel.isVisible = false
            views.pageModePanel.isVisible = false
            updatePanelActions()
        }
        views.themeButton.setOnClickListener {
            views.themePanel.isVisible = !views.themePanel.isVisible
            views.fontPanel.isVisible = false
            views.pageModePanel.isVisible = false
            updatePanelActions()
        }
        views.pageModeButton.setOnClickListener {
            views.pageModePanel.isVisible = !views.pageModePanel.isVisible
            views.fontPanel.isVisible = false
            views.themePanel.isVisible = false
            updatePanelActions()
        }
        views.fontSmaller.setOnClickListener { viewModel.changeFontSize(-1) }
        views.fontLarger.setOnClickListener { viewModel.changeFontSize(1) }
        views.themePaper.setOnClickListener { viewModel.setPageTheme(ReaderPageTheme.PAPER) }
        views.themeGreen.setOnClickListener { viewModel.setPageTheme(ReaderPageTheme.GREEN) }
        views.themeNight.setOnClickListener { viewModel.setPageTheme(ReaderPageTheme.NIGHT) }
        views.modeSimulation.setOnClickListener { selectPageMode(ReaderPageMode.SIMULATION) }
        views.modeCover.setOnClickListener { selectPageMode(ReaderPageMode.COVER) }
        views.modeSlide.setOnClickListener { selectPageMode(ReaderPageMode.SLIDE) }
        views.modeScroll.setOnClickListener { selectPageMode(ReaderPageMode.SCROLL) }
        views.modeNone.setOnClickListener { selectPageMode(ReaderPageMode.NONE) }
        views.scroll.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val max = views.content.height - views.scroll.height
            val fraction = if (max <= 0) 1f else (scrollY.toFloat() / max).coerceIn(0f, 1f)
            latestScrollFraction = fraction
            if (views.scroll.isPressed) hasUserNavigated = true
            viewModel.onScrollFraction(fraction)
        }
        views.pager.onCenterTap = { toggleControls() }
        views.pager.onPageChanged = { page ->
            hasUserNavigated = true
            val pageCount = views.pager.pageCount()
            val fraction = if (pageCount <= 1) 0f else page / (pageCount - 1f)
            latestScrollFraction = fraction
            viewModel.onPageFraction(viewModel.uiState.value.currentChapterIndex, fraction)
        }
        views.pager.canRequestChapter = { direction ->
            val state = viewModel.uiState.value
            state.currentChapterIndex + direction in state.chapters.indices
        }
        views.pager.onRequestChapter = { direction ->
            hasUserNavigated = true
            pendingStartPosition = if (direction < 0) StartPosition.LAST else StartPosition.FIRST
            if (direction > 0) viewModel.nextChapter() else viewModel.previousChapter()
        }
        // Match the paginated column on tablets instead of stretching lines edge to edge.
        views.scroll.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val padding = maxOf(32.dp, (right - left - 640.dp) / 2)
            if (views.content.paddingLeft != padding || views.content.paddingRight != padding) {
                views.content.updatePadding(left = padding, right = padding)
            }
        }
        views.pager.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (renderedPageMode != null && renderedPageMode != ReaderPageMode.SCROLL) {
                val state = viewModel.uiState.value
                if (state.currentChapter != null && (views.pager.width != paginatedWidth || views.pager.height != paginatedHeight)) {
                    pendingStartPosition = StartPosition.PRESERVE
                    rebuildPages(state)
                }
            }
        }
        views.seekBar.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                views.progressText.text = getString(
                    DesignR.string.reader_progress,
                    value.roundToInt(),
                )
            }
        }
        views.seekBar.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                seekingProgress = true
                cancelScheduledChromeHide()
            }

            override fun onStopTrackingTouch(slider: Slider) {
                seekingProgress = false
                val state = viewModel.uiState.value
                if (state.chapters.isEmpty()) return
                val target = ((slider.value / 100f) * state.chapters.size).toInt()
                    .coerceIn(0, state.chapters.lastIndex)
                pendingStartPosition = StartPosition.FIRST
                viewModel.selectChapter(target)
                scheduleChromeHide()
            }
        })
        views.fontSizeSlider.addOnChangeListener { _, value, _ ->
            val target = value.roundToInt()
            val current = viewModel.uiState.value.fontSize
            if (target != current) viewModel.changeFontSize(target - current)
        }
        scheduleChromeHide()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> renderReader(state) }
            }
        }
    }

    override fun onStop() {
        cancelScheduledChromeHide()
        viewModel.saveProgress()
        super.onStop()
    }

    override fun onDestroy() {
        chapterDialog?.dismiss()
        chapterDialog = null
        super.onDestroy()
    }

    private fun renderReader(state: ReaderUiState) {
        views.themePaper.isSelected = state.pageTheme == ReaderPageTheme.PAPER
        views.themeGreen.isSelected = state.pageTheme == ReaderPageTheme.GREEN
        views.themeNight.isSelected = state.pageTheme == ReaderPageTheme.NIGHT
        if (state.pageTheme != renderedTheme) {
            applyPageTheme(state.pageTheme)
            renderedTheme = state.pageTheme
            if (state.pageMode != ReaderPageMode.SCROLL) pendingStartPosition = StartPosition.PRESERVE
        }
        if (state.fontSize != renderedFontSize) {
            views.body.textSize = state.fontSize.toFloat()
            views.fontSize.text = getString(DesignR.string.reader_font_size, state.fontSize)
            if (views.fontSizeSlider.value.roundToInt() != state.fontSize) {
                views.fontSizeSlider.value = state.fontSize.toFloat()
            }
            renderedFontSize = state.fontSize
            if (state.pageMode != ReaderPageMode.SCROLL) pendingStartPosition = StartPosition.PRESERVE
        }
        views.themePaper.alpha = if (state.pageTheme == ReaderPageTheme.PAPER) 1f else 0.45f
        views.themeGreen.alpha = if (state.pageTheme == ReaderPageTheme.GREEN) 1f else 0.45f
        views.themeNight.alpha = if (state.pageTheme == ReaderPageTheme.NIGHT) 1f else 0.45f

        if (state.pageMode != renderedPageMode) {
            renderedPageMode = state.pageMode
            views.scroll.isVisible = state.pageMode == ReaderPageMode.SCROLL
            views.pager.isVisible = state.pageMode != ReaderPageMode.SCROLL
            views.pager.setPageMode(state.pageMode)
            updatePageModeButtons(state.pageMode)
            if (state.pageMode == ReaderPageMode.SCROLL) {
                views.scroll.post { scrollToFraction(latestScrollFraction) }
            } else if (pendingStartPosition != StartPosition.LATEST) {
                pendingStartPosition = StartPosition.PRESERVE
            }
        }

        val book = state.book
        if (book != null) {
            views.bookTitle.text = book.title
            if (!hasRestoredInitialBook && !hasUserNavigated && state.pageMode != ReaderPageMode.SCROLL) {
                hasRestoredInitialBook = true
                pendingStartPosition = StartPosition.RESTORE
                paginatedChapterIndex = -1
            }
        }
        val chapter = state.currentChapter
        val chapterChanged = chapter != null &&
            (chapter != renderedChapter || state.currentChapterIndex != renderedChapterIndex)
        if (chapter != null && chapterChanged) {
            renderedChapter = chapter
            renderedChapterIndex = state.currentChapterIndex
            if (pendingStartPosition == null) pendingStartPosition = StartPosition.FIRST
            views.chapterKicker.text = getString(DesignR.string.reader_chapter_kicker, chapter.index + 1)
            views.chapterTitle.text = chapter.title
            views.chapterMeta.text = getString(
                DesignR.string.reader_chapter_index,
                state.currentChapterIndex + 1,
                state.chapters.size,
            ) + " · " + getString(
                DesignR.string.book_words,
                formatPlainCount(chapter.content.count { !it.isWhitespace() }),
            )
            views.body.text = chapter.content.ifBlank { getString(DesignR.string.reader_no_content) }
            views.endMark.setText(
                if (state.currentChapterIndex == state.chapters.lastIndex) DesignR.string.reader_end
                else DesignR.string.reader_chapter_finished,
            )
            views.previous.isEnabled = state.currentChapterIndex > 0
            views.next.isEnabled = state.currentChapterIndex < state.chapters.lastIndex
            views.previous.alpha = if (views.previous.isEnabled) 1f else 0.4f
            views.next.alpha = if (views.next.isEnabled) 1f else 0.4f
            views.currentChapter.text = chapter.title
            views.chapterIndex.text = getString(
                DesignR.string.reader_chapter_index,
                state.currentChapterIndex + 1,
                state.chapters.size,
            )
            if (state.pageMode == ReaderPageMode.SCROLL) {
                latestScrollFraction = 0f
                viewModel.onScrollFraction(0f)
                views.scroll.post { views.scroll.scrollTo(0, 0) }
            }
        }
        if (state.pageMode != ReaderPageMode.SCROLL && chapter != null) {
            val needsPagination = chapterChanged ||
                paginatedChapterIndex != state.currentChapterIndex ||
                paginatedFontSize != state.fontSize ||
                paginatedTheme != state.pageTheme ||
                paginatedWidth != views.pager.width ||
                paginatedHeight != views.pager.height
            if (needsPagination) rebuildPages(state)
        }

        val progress = book?.progress ?: state.overallProgress
        views.bottomProgress.progress = progress
        views.progressText.text = getString(DesignR.string.reader_progress, progress)
        if (!seekingProgress) views.seekBar.value = progress.toFloat().coerceIn(0f, 100f)
        views.loading.isVisible = state.isLoading || state.error != null
        views.loadingIndicator.isVisible = state.isLoading
        views.loadingText.text = when {
            state.error != null -> state.error
            state.isLoading -> getString(DesignR.string.reader_loading)
            else -> ""
        }
        if (state.error != null) {
            views.scroll.isVisible = true
            views.pager.isVisible = false
            views.chapterTitle.text = getString(DesignR.string.reader_error)
            views.body.text = state.error
        }
        if (pendingChapter >= 0 && state.chapters.isNotEmpty()) {
            val target = pendingChapter
            pendingChapter = -1
            pendingStartPosition = StartPosition.FIRST
            viewModel.selectChapter(target)
        }
    }

    private fun rebuildPages(state: ReaderUiState) {
        val chapter = state.currentChapter ?: return
        if (views.pager.width <= 0 || views.pager.height <= 0) return
        val style = ReaderPageStyle(
            resources = resources,
            width = views.pager.width,
            height = views.pager.height,
            fontSizeSp = state.fontSize,
            pageTheme = state.pageTheme,
        )
        val pages = ReaderPaginator.paginate(
            chapterIndex = state.currentChapterIndex,
            chapterTitle = chapter.title,
            content = chapter.content.ifBlank { getString(DesignR.string.reader_no_content) },
            style = style,
        )
        val oldPageCount = views.pager.pageCount()
        val oldPageIndex = views.pager.currentPageIndex()
        val book = state.book
        val chapterFraction = if (book != null && state.chapters.isNotEmpty()) {
            (book.progress / 100f * state.chapters.size - state.currentChapterIndex).coerceIn(0f, 1f)
        } else {
            latestScrollFraction
        }
        val start = when (pendingStartPosition ?: if (hasPaginated) StartPosition.PRESERVE else StartPosition.RESTORE) {
            StartPosition.FIRST -> 0
            StartPosition.LAST -> pages.lastIndex
            StartPosition.PRESERVE -> {
                if (paginatedChapterIndex == state.currentChapterIndex && oldPageCount > 1 && pages.size > 1) {
                    (oldPageIndex / (oldPageCount - 1f) * (pages.size - 1)).roundToInt()
                } else {
                    (chapterFraction * (pages.size - 1)).roundToInt()
                }
            }
            StartPosition.RESTORE -> (chapterFraction * (pages.size - 1)).roundToInt()
            StartPosition.LATEST -> (latestScrollFraction * (pages.size - 1)).roundToInt()
        }.coerceIn(0, pages.lastIndex)
        pendingStartPosition = null
        views.pager.setPageMode(state.pageMode)
        views.pager.setPageTheme(state.pageTheme)
        views.pager.setFontSize(state.fontSize)
        views.pager.setPages(pages, start)
        paginatedChapterIndex = state.currentChapterIndex
        paginatedFontSize = state.fontSize
        paginatedTheme = state.pageTheme
        paginatedWidth = views.pager.width
        paginatedHeight = views.pager.height
        hasPaginated = true
        latestScrollFraction = if (pages.size <= 1) 0f else start / (pages.size - 1f)
        viewModel.onPageFraction(state.currentChapterIndex, latestScrollFraction)
    }

    private fun selectPageMode(mode: ReaderPageMode) {
        if (viewModel.uiState.value.pageMode == mode) {
            views.pageModePanel.isVisible = false
            updatePanelActions()
            return
        }
        val wasScroll = viewModel.uiState.value.pageMode == ReaderPageMode.SCROLL
        if (mode == ReaderPageMode.SCROLL) {
            latestScrollFraction = if (views.pager.pageCount() <= 1) 0f
            else views.pager.currentPageIndex() / (views.pager.pageCount() - 1f)
        } else if (wasScroll) {
            latestScrollFraction = currentScrollFraction()
        }
        pendingStartPosition = if (wasScroll) StartPosition.LATEST else StartPosition.PRESERVE
        viewModel.setPageMode(mode)
        views.pageModePanel.isVisible = false
        updatePanelActions()
    }

    private fun updatePageModeButtons(mode: ReaderPageMode) {
        val state = viewModel.uiState.value
        val text = when (state.pageTheme) {
            ReaderPageTheme.PAPER -> getColor(DesignR.color.reader_page_text_paper)
            ReaderPageTheme.GREEN -> getColor(DesignR.color.reader_page_text_green)
            ReaderPageTheme.NIGHT -> getColor(DesignR.color.reader_page_text_night)
        }
        val muted = if (state.pageTheme == ReaderPageTheme.NIGHT) Color.rgb(151, 160, 150)
        else Color.rgb(133, 138, 131)
        val accent = state.pageTheme.accentFor(text)
        val selectedFill = ColorUtils.setAlphaComponent(accent, if (state.pageTheme == ReaderPageTheme.NIGHT) 42 else 24)
        val idleFill = if (state.pageTheme == ReaderPageTheme.NIGHT) {
            Color.argb(12, 255, 255, 255)
        } else {
            Color.argb(8, 0, 0, 0)
        }
        views.pageModeButtons.forEach { (buttonMode, button) ->
            val selected = buttonMode == mode
            button.isSelected = selected
            button.setTextColor(if (selected) accent else muted)
            button.setTypeface(null, if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            button.alpha = if (selected) 1f else 0.78f
            ViewCompat.setBackgroundTintList(
                button,
                ColorStateList.valueOf(if (selected) selectedFill else idleFill),
            )
        }
    }

    private fun ReaderPageTheme.accentFor(@Suppress("UNUSED_PARAMETER") text: Int): Int = when (this) {
        ReaderPageTheme.NIGHT -> getColor(DesignR.color.reader_gold)
        else -> Color.rgb(63, 93, 73)
    }

    private fun openSiblingChapter(direction: Int) {
        pendingStartPosition = StartPosition.FIRST
        if (direction > 0) viewModel.nextChapter() else viewModel.previousChapter()
    }

    private fun currentScrollFraction(): Float {
        val max = views.content.height - views.scroll.height
        return if (max <= 0) 1f else (views.scroll.scrollY.toFloat() / max).coerceIn(0f, 1f)
    }

    private fun scrollToFraction(fraction: Float) {
        val max = views.content.height - views.scroll.height
        if (max > 0) views.scroll.scrollTo(0, (max * fraction.coerceIn(0f, 1f)).roundToInt())
    }

    private fun applyPageTheme(theme: ReaderPageTheme) {
        val background = getColor(
            when (theme) {
                ReaderPageTheme.PAPER -> DesignR.color.reader_page_paper
                ReaderPageTheme.GREEN -> DesignR.color.reader_page_green
                ReaderPageTheme.NIGHT -> DesignR.color.reader_page_night
            },
        )
        val text = when (theme) {
            ReaderPageTheme.PAPER -> getColor(DesignR.color.reader_page_text_paper)
            ReaderPageTheme.GREEN -> getColor(DesignR.color.reader_page_text_green)
            ReaderPageTheme.NIGHT -> getColor(DesignR.color.reader_page_text_night)
        }
        val muted = if (theme == ReaderPageTheme.NIGHT) Color.rgb(151, 160, 150)
        else Color.rgb(133, 138, 131)
        val accent = if (theme == ReaderPageTheme.NIGHT) getColor(DesignR.color.reader_gold) else Color.rgb(63, 93, 73)
        val chrome = when (theme) {
            ReaderPageTheme.PAPER -> Color.argb(242, 250, 249, 246)
            ReaderPageTheme.GREEN -> Color.argb(242, 238, 233, 221)
            ReaderPageTheme.NIGHT -> Color.argb(235, 27, 30, 27)
        }
        val chromeTint = ColorStateList.valueOf(chrome)
        views.root.setBackgroundColor(background)
        ViewCompat.setBackgroundTintList(views.topBar, chromeTint)
        ViewCompat.setBackgroundTintList(views.bottomPanel, chromeTint)
        views.back.imageTintList = ColorStateList.valueOf(text)
        views.bookTitle.setTextColor(text)
        views.chapterTitle.setTextColor(text)
        views.body.setTextColor(text)
        views.currentChapter.setTextColor(muted)
        views.chapterMeta.setTextColor(muted)
        views.chapterKicker.setTextColor(muted)
        views.progressText.setTextColor(muted)
        views.chapterIndex.setTextColor(muted)
        views.endMark.setTextColor(muted)
        views.previous.setTextColor(accent)
        ViewCompat.setBackgroundTintList(views.next, ColorStateList.valueOf(accent))
        views.next.setTextColor(if (theme == ReaderPageTheme.NIGHT) Color.rgb(28, 30, 26) else Color.WHITE)
        views.bottomProgress.setIndicatorColor(accent)
        views.bottomProgress.alpha = 0.45f
        val sliderAccent = ColorStateList.valueOf(accent)
        val sliderHalo = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 32))
        val sliderTrack = ColorStateList.valueOf(
            if (theme == ReaderPageTheme.NIGHT) Color.argb(26, 255, 255, 255)
            else Color.argb(16, 0, 0, 0),
        )
        listOf(views.seekBar, views.fontSizeSlider).forEach { slider ->
            slider.trackActiveTintList = sliderAccent
            slider.trackInactiveTintList = sliderTrack
            slider.thumbTintList = sliderAccent
            slider.haloTintList = sliderHalo
        }
        val controlFill = ColorStateList.valueOf(
            if (theme == ReaderPageTheme.NIGHT) Color.argb(18, 255, 255, 255)
            else Color.argb(10, 0, 0, 0),
        )
        listOf(views.previous, views.fontSmaller, views.fontLarger).forEach { control ->
            ViewCompat.setBackgroundTintList(control, controlFill)
        }
        views.actionGroups.forEach { group ->
            for (index in 0 until group.childCount) {
                when (val child = group.getChildAt(index)) {
                    is TextView -> child.setTextColor(muted)
                    is ImageView -> child.imageTintList = ColorStateList.valueOf(muted)
                }
            }
        }
        (views.themePanel as android.view.ViewGroup).let { panel ->
            for (index in 0 until panel.childCount) {
                val option = panel.getChildAt(index) as? android.view.ViewGroup ?: continue
                val swatch = option.getChildAt(0)
                (option.getChildAt(1) as? TextView)?.apply {
                    setTextColor(if (swatch.isSelected) accent else muted)
                    setTypeface(null, if (swatch.isSelected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                }
            }
        }
        views.fontSize.setTextColor(text)
        views.fontSmaller.setTextColor(accent)
        views.fontLarger.setTextColor(accent)
        views.pager.setPageTheme(theme)
        updatePanelActions()
        updatePageModeButtons(viewModel.uiState.value.pageMode)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = theme != ReaderPageTheme.NIGHT
        controller.isAppearanceLightNavigationBars = theme != ReaderPageTheme.NIGHT
    }

    /** Keep settings visible while the reader is choosing an option. */
    private fun updatePanelActions() {
        val theme = viewModel.uiState.value.pageTheme
        val activeColor = if (theme == ReaderPageTheme.NIGHT) getColor(DesignR.color.reader_gold)
            else Color.rgb(63, 93, 73)
        val idleColor = if (theme == ReaderPageTheme.NIGHT) Color.rgb(151, 160, 150)
            else Color.rgb(133, 138, 131)
        val active = mapOf(
            views.fontButton to views.fontPanel.isVisible,
            views.themeButton to views.themePanel.isVisible,
            views.pageModeButton to views.pageModePanel.isVisible,
        )
        views.actionGroups.forEach { group ->
            val selected = active[group] == true
            group.isSelected = selected
            val fill = if (selected) ColorUtils.setAlphaComponent(activeColor, 32) else Color.TRANSPARENT
            ViewCompat.setBackgroundTintList(group, ColorStateList.valueOf(fill))
            for (index in 0 until group.childCount) {
                when (val child = group.getChildAt(index)) {
                    is TextView -> child.setTextColor(if (selected) activeColor else idleColor)
                    is ImageView -> child.imageTintList = ColorStateList.valueOf(if (selected) activeColor else idleColor)
                }
            }
        }
        if (active.values.any { it }) cancelScheduledChromeHide() else scheduleChromeHide()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (controlsVisible) scheduleChromeHide()
    }

    private fun toggleControls() {
        setControlsVisible(!controlsVisible)
    }

    private fun setControlsVisible(visible: Boolean) {
        controlsVisible = visible
        if (!visible) {
            views.fontPanel.isVisible = false
            views.themePanel.isVisible = false
            views.pageModePanel.isVisible = false
            updatePanelActions()
            cancelScheduledChromeHide()
        } else {
            scheduleChromeHide()
        }
        animateChrome(views.topBar, visible, -views.topBar.height.toFloat())
        animateChrome(views.bottomPanel, visible, views.bottomPanel.height.toFloat())
        animateChrome(views.bottomProgress, visible, views.bottomProgress.height.toFloat())
    }

    private fun scheduleChromeHide() {
        if (!controlsVisible || views.fontPanel.isVisible || views.themePanel.isVisible || views.pageModePanel.isVisible) return
        chromeHandler.removeCallbacks(hideChrome)
        chromeHandler.postDelayed(hideChrome, CHROME_AUTO_HIDE_MS)
    }

    private fun cancelScheduledChromeHide() {
        chromeHandler.removeCallbacks(hideChrome)
    }

    private fun animateChrome(view: android.view.View, show: Boolean, hiddenTranslation: Float) {
        view.animate().cancel()
        if (show) {
            view.isVisible = true
            view.alpha = 0f
            view.translationY = hiddenTranslation
            view.animate().alpha(1f).translationY(0f).setDuration(240)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        } else {
            view.animate().alpha(0f).translationY(hiddenTranslation).setDuration(200)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .withEndAction { view.isVisible = false }.start()
        }
    }

    private fun showChapters() {
        val state = viewModel.uiState.value
        if (state.chapters.isEmpty()) return
        val dialog = chapterDialog ?: BottomSheetDialog(this).also { chapterDialog = it }
        val sheet = layoutInflater.inflate(R.layout.sheet_chapters, null)
        sheet.findViewById<TextView>(R.id.chapterSheetCount).text =
            getString(DesignR.string.book_view_all_chapters, state.chapters.size)
        val recycler = sheet.findViewById<RecyclerView>(R.id.chapterList)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = ChapterAdapter(state.currentChapterIndex) { chapter ->
            pendingStartPosition = StartPosition.FIRST
            viewModel.selectChapter(chapter.index)
            dialog.dismiss()
        }.also { adapter ->
            adapter.submitList(state.chapters) {
                val position = state.chapters.indexOfFirst { it.index == state.currentChapterIndex }
                if (position >= 0) recycler.scrollToPosition(position)
            }
        }
        sheet.findViewById<android.widget.ImageButton>(R.id.chapterSheetClose).setOnClickListener { dialog.dismiss() }
        dialog.setContentView(sheet)
        dialog.show()
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_BOOK_ID = "reader_book_id"
        const val EXTRA_CHAPTER_INDEX = "reader_chapter_index"
        private const val CHROME_AUTO_HIDE_MS = 4200L

        fun createIntent(context: Context, bookId: String, chapterIndex: Int = -1) =
            Intent(context, ReaderActivity::class.java)
                .putExtra(EXTRA_BOOK_ID, bookId)
                .putExtra(EXTRA_CHAPTER_INDEX, chapterIndex)
    }

    private class ReaderViews(root: android.view.View) {
        val root: android.view.View = root.findViewById(R.id.readerRoot)
        val scroll: NestedScrollView = root.findViewById(R.id.readerScroll)
        val content: android.view.View = root.findViewById(R.id.readerContentContainer)
        val pager: PageTurnView = root.findViewById(R.id.readerPager)
        val topBar: android.view.View = root.findViewById(R.id.readerTopBar)
        val bottomPanel: android.view.View = root.findViewById(R.id.readerBottomPanel)
        val bottomProgress: com.google.android.material.progressindicator.LinearProgressIndicator = root.findViewById(R.id.readerBottomProgress)
        val back: android.widget.ImageButton = root.findViewById(R.id.readerBack)
        val bookTitle: TextView = root.findViewById(R.id.readerBookTitle)
        val currentChapter: TextView = root.findViewById(R.id.readerCurrentChapter)
        val chapterIndex: TextView = root.findViewById(R.id.readerChapterIndex)
        val chapterKicker: TextView = root.findViewById(R.id.readerChapterKicker)
        val chapterTitle: TextView = root.findViewById(R.id.readerChapterTitle)
        val chapterMeta: TextView = root.findViewById(R.id.readerChapterMeta)
        val body: TextView = root.findViewById(R.id.readerBody)
        val endMark: TextView = root.findViewById(R.id.readerEndMark)
        val previous: TextView = root.findViewById(R.id.readerPrevious)
        val next: TextView = root.findViewById(R.id.readerNext)
        val seekBar: Slider = root.findViewById(R.id.readerSeekBar)
        val progressText: TextView = root.findViewById(R.id.readerProgressText)
        val catalogButton: android.view.View = root.findViewById(R.id.readerCatalogButton)
        val fontButton: android.view.View = root.findViewById(R.id.readerFontButton)
        val themeButton: android.view.View = root.findViewById(R.id.readerThemeButton)
        val pageModeButton: android.view.View = root.findViewById(R.id.readerPageModeButton)
        val fontPanel: android.view.View = root.findViewById(R.id.readerFontPanel)
        val themePanel: android.view.View = root.findViewById(R.id.readerThemePanel)
        val pageModePanel: android.view.View = root.findViewById(R.id.readerPageModePanel)
        val fontSmaller: TextView = root.findViewById(R.id.readerFontSmaller)
        val fontLarger: TextView = root.findViewById(R.id.readerFontLarger)
        val fontSize: TextView = root.findViewById(R.id.readerFontSize)
        val themePaper: android.view.View = root.findViewById(R.id.readerThemePaper)
        val themeGreen: android.view.View = root.findViewById(R.id.readerThemeGreen)
        val themeNight: android.view.View = root.findViewById(R.id.readerThemeNight)
        val modeSimulation: TextView = root.findViewById(R.id.readerModeSimulation)
        val modeCover: TextView = root.findViewById(R.id.readerModeCover)
        val modeSlide: TextView = root.findViewById(R.id.readerModeSlide)
        val modeScroll: TextView = root.findViewById(R.id.readerModeScroll)
        val modeNone: TextView = root.findViewById(R.id.readerModeNone)
        val loading: android.view.View = root.findViewById(R.id.readerLoading)
        val loadingIndicator: android.view.View = root.findViewById(R.id.readerLoadingIndicator)
        val loadingText: TextView = root.findViewById(R.id.readerLoadingText)

        val fontSizeSlider: Slider = root.findViewById(R.id.readerFontSizeSlider)
        val pageModeButtons: Map<ReaderPageMode, TextView> = mapOf(
            ReaderPageMode.SIMULATION to modeSimulation,
            ReaderPageMode.COVER to modeCover,
            ReaderPageMode.SLIDE to modeSlide,
            ReaderPageMode.SCROLL to modeScroll,
            ReaderPageMode.NONE to modeNone,
        )
        val actionGroups: List<android.view.ViewGroup> = listOf(
            catalogButton as android.view.ViewGroup,
            fontButton as android.view.ViewGroup,
            themeButton as android.view.ViewGroup,
            pageModeButton as android.view.ViewGroup,
        )
    }
}
