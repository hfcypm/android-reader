package com.hfcypm.reader.feature.home

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import androidx.activity.viewModels
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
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
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.ReaderPageTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        views.previous.setOnClickListener { viewModel.previousChapter() }
        views.next.setOnClickListener { viewModel.nextChapter() }
        views.catalogButton.setOnClickListener { showChapters() }
        views.fontButton.setOnClickListener {
            views.fontPanel.isVisible = !views.fontPanel.isVisible
            views.themePanel.isVisible = false
        }
        views.themeButton.setOnClickListener {
            views.themePanel.isVisible = !views.themePanel.isVisible
            views.fontPanel.isVisible = false
        }
        views.fontSmaller.setOnClickListener { viewModel.changeFontSize(-1) }
        views.fontLarger.setOnClickListener { viewModel.changeFontSize(1) }
        views.themePaper.setOnClickListener { viewModel.setPageTheme(ReaderPageTheme.PAPER) }
        views.themeGreen.setOnClickListener { viewModel.setPageTheme(ReaderPageTheme.GREEN) }
        views.themeNight.setOnClickListener { viewModel.setPageTheme(ReaderPageTheme.NIGHT) }
        views.scroll.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val max = views.content.height - views.scroll.height
            val fraction = if (max <= 0) 1f else (scrollY.toFloat() / max).coerceIn(0f, 1f)
            viewModel.onScrollFraction(fraction)
        }
        views.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) views.progressText.text = getString(DesignR.string.reader_progress, progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                val state = viewModel.uiState.value
                if (state.chapters.isEmpty()) return
                val progress = seekBar?.progress ?: return
                val target = ((progress / 100f) * state.chapters.size).toInt()
                    .coerceIn(0, state.chapters.lastIndex)
                viewModel.selectChapter(target)
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderReader(state)
                }
            }
        }
    }

    override fun onStop() {
        viewModel.saveProgress()
        super.onStop()
    }

    override fun onDestroy() {
        chapterDialog?.dismiss()
        chapterDialog = null
        super.onDestroy()
    }

    private fun renderReader(state: ReaderUiState) {
        if (state.pageTheme != renderedTheme) {
            applyPageTheme(state.pageTheme)
            renderedTheme = state.pageTheme
        }
        if (state.fontSize != renderedFontSize) {
            views.body.textSize = state.fontSize.toFloat()
            views.fontSize.text = getString(DesignR.string.reader_font_size, state.fontSize)
            renderedFontSize = state.fontSize
        }
        views.themePaper.alpha = if (state.pageTheme == ReaderPageTheme.PAPER) 1f else 0.45f
        views.themeGreen.alpha = if (state.pageTheme == ReaderPageTheme.GREEN) 1f else 0.45f
        views.themeNight.alpha = if (state.pageTheme == ReaderPageTheme.NIGHT) 1f else 0.45f

        val book = state.book
        if (book != null) views.bookTitle.text = book.title
        val chapter = state.currentChapter
        if (chapter != null && (chapter != renderedChapter || state.currentChapterIndex != renderedChapterIndex)) {
            renderedChapter = chapter
            renderedChapterIndex = state.currentChapterIndex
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
            views.scroll.post { views.scroll.scrollTo(0, 0) }
        }
        val progress = book?.progress ?: state.overallProgress
        views.bottomProgress.progress = progress
        views.progressText.text = getString(DesignR.string.reader_progress, progress)
        if (!views.seekBar.isPressed) views.seekBar.progress = progress
        views.loading.isVisible = state.isLoading || state.error != null
        views.loadingIndicator.isVisible = state.isLoading
        views.loadingText.text = when {
            state.error != null -> state.error
            state.isLoading -> getString(DesignR.string.reader_loading)
            else -> ""
        }
        if (state.error != null) {
            views.chapterTitle.text = getString(DesignR.string.reader_error)
            views.body.text = state.error
        }
        if (pendingChapter >= 0 && state.chapters.isNotEmpty()) {
            val target = pendingChapter
            pendingChapter = -1
            viewModel.selectChapter(target)
        }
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
        val muted = if (theme == ReaderPageTheme.NIGHT) Color.rgb(163, 173, 162) else Color.rgb(121, 128, 120)
        val accent = if (theme == ReaderPageTheme.NIGHT) getColor(DesignR.color.reader_gold) else getColor(DesignR.color.reader_green)
        views.root.setBackgroundColor(background)
        views.topBar.setBackgroundColor(background)
        views.bottomPanel.setBackgroundColor(background)
        views.bookTitle.setTextColor(text)
        views.chapterTitle.setTextColor(text)
        views.body.setTextColor(text)
        views.currentChapter.setTextColor(muted)
        views.chapterMeta.setTextColor(muted)
        views.chapterKicker.setTextColor(accent)
        views.progressText.setTextColor(accent)
        views.chapterIndex.setTextColor(muted)
        views.endMark.setTextColor(muted)
        views.previous.setTextColor(accent)
        ViewCompat.setBackgroundTintList(views.next, ColorStateList.valueOf(accent))
        views.bottomProgress.setIndicatorColor(accent)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = theme != ReaderPageTheme.NIGHT
        controller.isAppearanceLightNavigationBars = theme != ReaderPageTheme.NIGHT
    }

    private fun toggleControls() {
        controlsVisible = !controlsVisible
        listOf(views.topBar, views.bottomPanel).forEach { view ->
            view.animate().cancel()
            if (controlsVisible) {
                view.isVisible = true
                view.alpha = 0f
                view.animate().alpha(1f).setDuration(180).start()
            } else {
                view.animate().alpha(0f).setDuration(160).withEndAction { view.isVisible = false }.start()
            }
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
            viewModel.selectChapter(chapter.index)
            dialog.dismiss()
        }.also { it.submitList(state.chapters) }
        recycler.scrollToPosition(state.currentChapterIndex)
        sheet.findViewById<android.widget.ImageButton>(R.id.chapterSheetClose).setOnClickListener { dialog.dismiss() }
        dialog.setContentView(sheet)
        dialog.show()
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_BOOK_ID = "reader_book_id"
        const val EXTRA_CHAPTER_INDEX = "reader_chapter_index"

        fun createIntent(context: Context, bookId: String, chapterIndex: Int = -1) =
            Intent(context, ReaderActivity::class.java)
                .putExtra(EXTRA_BOOK_ID, bookId)
                .putExtra(EXTRA_CHAPTER_INDEX, chapterIndex)
    }

    private class ReaderViews(root: android.view.View) {
        val root: android.view.View = root.findViewById(R.id.readerRoot)
        val scroll: NestedScrollView = root.findViewById(R.id.readerScroll)
        val content: android.view.View = root.findViewById(R.id.readerContentContainer)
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
        val seekBar: SeekBar = root.findViewById(R.id.readerSeekBar)
        val progressText: TextView = root.findViewById(R.id.readerProgressText)
        val catalogButton: android.view.View = root.findViewById(R.id.readerCatalogButton)
        val fontButton: android.view.View = root.findViewById(R.id.readerFontButton)
        val themeButton: android.view.View = root.findViewById(R.id.readerThemeButton)
        val fontPanel: android.view.View = root.findViewById(R.id.readerFontPanel)
        val themePanel: android.view.View = root.findViewById(R.id.readerThemePanel)
        val fontSmaller: TextView = root.findViewById(R.id.readerFontSmaller)
        val fontLarger: TextView = root.findViewById(R.id.readerFontLarger)
        val fontSize: TextView = root.findViewById(R.id.readerFontSize)
        val themePaper: android.view.View = root.findViewById(R.id.readerThemePaper)
        val themeGreen: android.view.View = root.findViewById(R.id.readerThemeGreen)
        val themeNight: android.view.View = root.findViewById(R.id.readerThemeNight)
        val loading: android.view.View = root.findViewById(R.id.readerLoading)
        val loadingIndicator: android.view.View = root.findViewById(R.id.readerLoadingIndicator)
        val loadingText: TextView = root.findViewById(R.id.readerLoadingText)
    }
}
