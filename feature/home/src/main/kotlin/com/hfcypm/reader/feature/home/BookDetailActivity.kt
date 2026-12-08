package com.hfcypm.reader.feature.home

import android.content.Context
import android.content.Intent
import com.hfcypm.reader.core.designsystem.theme.ReaderAppearance
import android.os.Bundle
import androidx.activity.viewModels
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale

@AndroidEntryPoint
class BookDetailActivity : AppCompatActivity() {
    private val viewModel: BookDetailViewModel by viewModels()
    private lateinit var views: DetailViews
    private var summaryExpanded = false
    private var chapterDialog: BottomSheetDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReaderAppearance.applySkin(this)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        setContentView(R.layout.activity_book_detail)
        views = DetailViews(findViewById(android.R.id.content))
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            views.hero.updatePadding(top = bars.top)
            views.actionBar.updatePadding(bottom = bars.bottom + 16.dp)
            insets
        }

        views.back.setOnClickListener { finish() }
        views.share.setOnClickListener { shareCurrentBook() }
        views.favoriteTop.setOnClickListener { viewModel.toggleFavorite() }
        views.favorite.setOnClickListener { viewModel.toggleFavorite() }
        views.readAction.setOnClickListener { openReader(-1) }
        views.expand.setOnClickListener {
            summaryExpanded = !summaryExpanded
            renderSummary(viewModel.uiState.value.book)
        }
        views.allChapters.setOnClickListener { showChapters() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    views.loading.isVisible = state.isLoading
                    val book = state.book
                    if (book != null) {
                        renderBook(book, state.chapters)
                    } else if (!state.isLoading) {
                        Toast.makeText(this@BookDetailActivity, DesignR.string.book_detail_load_failed, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    state.message?.let { message ->
                        val text = when (message) {
                            "已加入书架" -> getString(DesignR.string.book_added)
                            "已移出书架" -> getString(DesignR.string.book_removed)
                            else -> message
                        }
                        Snackbar.make(views.root, text, Snackbar.LENGTH_SHORT).show()
                        viewModel.consumeMessage()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        chapterDialog?.dismiss()
        chapterDialog = null
        super.onDestroy()
    }

    private fun renderBook(book: Book, chapters: List<BookChapter>) {
        views.cover.background.setTint(book.coverColor.toInt())
        views.coverTitle.text = book.title
        views.coverAuthor.text = book.author
        views.formatBadge.text = book.format
        views.title.text = book.title
        views.author.text = book.author
        views.category.text = categoryLabel(this, book.category)
        views.source.setText(if (book.isLocal) DesignR.string.book_local_source else DesignR.string.book_curated_source)
        views.wordCount.text = formatWordCount(book.wordCount, this)
        views.chapterCount.text = book.chapterCount.takeIf { it > 0 }?.toString() ?: chapters.size.toString()
        views.progress.text = getString(DesignR.string.reader_progress, book.progress)
        renderSummary(book)
        views.localHint.isVisible = book.isLocal
        views.favorite.setImageResource(if (book.isFavorite) R.drawable.ic_heart_filled else DesignR.drawable.ic_heart)
        views.favoriteTop.setImageResource(if (book.isFavorite) R.drawable.ic_heart_filled else DesignR.drawable.ic_heart)
        views.favorite.contentDescription = getString(
            if (book.isFavorite) DesignR.string.favorite_remove else DesignR.string.favorite_add,
        )
        views.shelfAction.setText(
            if (book.isInBookshelf) DesignR.string.book_in_shelf else DesignR.string.book_add_to_shelf,
        )
        views.shelfAction.setOnClickListener {
            if (book.isInBookshelf) viewModel.removeFromBookshelf() else viewModel.addToBookshelf()
        }
        views.readAction.setText(
            if (book.progress > 0) DesignR.string.book_continue_reading else DesignR.string.book_start_reading,
        )
        views.allChapters.text = if (chapters.isNotEmpty()) {
            getString(DesignR.string.book_view_all_chapters, chapters.size)
        } else {
            getString(DesignR.string.book_no_chapters)
        }
        renderChapterPreview(chapters)
        renderBookInfo(book)
    }

    private fun renderSummary(book: Book?) {
        if (book == null) return
        views.summary.text = book.summary.ifBlank { getString(DesignR.string.book_no_chapters) }
        views.summary.maxLines = if (summaryExpanded) Int.MAX_VALUE else 4
        views.expand.setText(if (summaryExpanded) DesignR.string.book_collapse else DesignR.string.book_expand)
        views.expand.isVisible = book.summary.length > 90
    }

    private fun renderChapterPreview(chapters: List<BookChapter>) {
        views.chapterPreview.removeAllViews()
        chapters.take(3).forEach { chapter ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_chapter, views.chapterPreview, false)
            row.findViewById<TextView>(R.id.chapterNumber).text = String.format(Locale.US, "%02d", chapter.index + 1)
            row.findViewById<TextView>(R.id.chapterTitle).text = chapter.title
            row.findViewById<TextView>(R.id.chapterWordCount).text = getString(
                DesignR.string.book_words,
                formatPlainCount(chapter.content.count { !it.isWhitespace() }),
            )
            row.findViewById<TextView>(R.id.chapterCurrent).isVisible = false
            row.setOnClickListener { openReader(chapter.index) }
            views.chapterPreview.addView(row)
        }
    }

    private fun renderBookInfo(book: Book) {
        views.infoContainer.removeAllViews()
        addInfoRow(getString(DesignR.string.book_author), book.author)
        addInfoRow(getString(DesignR.string.book_format), book.format)
        addInfoRow(
            getString(DesignR.string.book_source),
            getString(if (book.isLocal) DesignR.string.book_local_source else DesignR.string.book_curated_source),
        )
    }

    private fun addInfoRow(label: String, value: String) {
        val row = LayoutInflater.from(this).inflate(R.layout.item_info_row, views.infoContainer, false)
        row.findViewById<TextView>(R.id.infoLabel).text = label
        row.findViewById<TextView>(R.id.infoValue).text = value
        views.infoContainer.addView(row)
        if (views.infoContainer.childCount < 3) {
            val divider = android.view.View(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
                setBackgroundColor(getColor(DesignR.color.reader_line))
            }
            views.infoContainer.addView(divider)
        }
    }

    private fun showChapters() {
        val state = viewModel.uiState.value
        if (state.chapters.isEmpty()) {
            Snackbar.make(views.root, DesignR.string.book_no_chapters, Snackbar.LENGTH_SHORT).show()
            return
        }
        val dialog = chapterDialog ?: BottomSheetDialog(this).also { chapterDialog = it }
        val sheet = layoutInflater.inflate(R.layout.sheet_chapters, null)
        sheet.findViewById<TextView>(R.id.chapterSheetCount).text =
            getString(DesignR.string.book_view_all_chapters, state.chapters.size)
        val recycler = sheet.findViewById<RecyclerView>(R.id.chapterList)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = ChapterAdapter(state.book?.lastReadChapter ?: 0) { chapter ->
            dialog.dismiss()
            openReader(chapter.index)
        }.also { it.submitList(state.chapters) }
        sheet.findViewById<android.widget.ImageButton>(R.id.chapterSheetClose).setOnClickListener { dialog.dismiss() }
        dialog.setContentView(sheet)
        dialog.show()
    }

    private fun openReader(chapterIndex: Int) {
        val book = viewModel.uiState.value.book ?: return
        startActivity(ReaderActivity.createIntent(this, book.id, chapterIndex))
    }

    private fun shareCurrentBook() {
        val book = viewModel.uiState.value.book ?: return
        val text = getString(DesignR.string.book_share_text, book.title, book.author, book.format)
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                getString(DesignR.string.book_share_chooser),
            ),
        )
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_BOOK_ID = "book_id"
        fun createIntent(context: Context, bookId: String) = Intent(context, BookDetailActivity::class.java)
            .putExtra(EXTRA_BOOK_ID, bookId)
    }

    private class DetailViews(root: android.view.View) {
        val root: android.view.View = root
        val hero: android.view.View = root.findViewById(R.id.detailHero)
        val actionBar: android.view.View = root.findViewById(R.id.detailActionBar)
        val back: android.widget.ImageButton = root.findViewById(R.id.detailBack)
        val share: android.widget.ImageButton = root.findViewById(R.id.detailShare)
        val favoriteTop: android.widget.ImageButton = root.findViewById(R.id.detailFavoriteTop)
        val favorite: android.widget.ImageButton = root.findViewById(R.id.detailFavorite)
        val cover: android.view.View = root.findViewById(R.id.detailCover)
        val coverTitle: TextView = root.findViewById(R.id.detailCoverTitle)
        val coverAuthor: TextView = root.findViewById(R.id.detailCoverAuthor)
        val formatBadge: TextView = root.findViewById(R.id.detailFormatBadge)
        val title: TextView = root.findViewById(R.id.detailTitle)
        val author: TextView = root.findViewById(R.id.detailAuthor)
        val category: TextView = root.findViewById(R.id.detailCategory)
        val source: TextView = root.findViewById(R.id.detailSource)
        val wordCount: TextView = root.findViewById(R.id.detailWordCount)
        val chapterCount: TextView = root.findViewById(R.id.detailChapterCount)
        val progress: TextView = root.findViewById(R.id.detailProgress)
        val summary: TextView = root.findViewById(R.id.detailSummary)
        val expand: TextView = root.findViewById(R.id.detailExpand)
        val allChapters: TextView = root.findViewById(R.id.detailAllChapters)
        val chapterPreview: LinearLayout = root.findViewById(R.id.chapterPreviewContainer)
        val infoContainer: LinearLayout = root.findViewById(R.id.detailInfoContainer)
        val localHint: TextView = root.findViewById(R.id.detailLocalHint)
        val shelfAction: TextView = root.findViewById(R.id.detailShelfAction)
        val readAction: TextView = root.findViewById(R.id.detailReadAction)
        val loading: android.view.View = root.findViewById(R.id.detailLoading)
    }
}
