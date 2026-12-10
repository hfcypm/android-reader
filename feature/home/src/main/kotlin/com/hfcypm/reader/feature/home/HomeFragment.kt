package com.hfcypm.reader.feature.home

import android.content.ContentResolver
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookFormats
import com.hfcypm.reader.core.ui.ext.launchAndRepeatOnStarted
import com.hfcypm.reader.core.ui.ext.showEmptyState
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {
    private val viewModel: HomeViewModel by viewModels()
    private lateinit var adapter: BookAdapter
    private lateinit var views: HomeViews
    private var importDialog: BottomSheetDialog? = null
    private var importDialogViews: ImportDialogViews? = null
    private var importDialogRoot: View? = null
    private var lastCategories: List<String> = emptyList()
    private var lastSelectedCategory: String? = null
    private var lastContinueBook: Book? = null

    private val openDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importBook(uri.toString(), queryDisplayName(uri))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        views = HomeViews(view)
        views.continueCard.isVisible = false
        adapter = BookAdapter(::showBookDetail, viewModel::toggleFavorite)
        views.bookList.adapter = adapter
        views.bookList.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)

        views.emptyBooksAction.setOnClickListener {
            if (viewModel.uiState.value.selectedCategory != "全部") viewModel.selectCategory("全部")
            else onImportEntryClicked()
        }
        views.importAction.setOnClickListener { onImportEntryClicked() }
        views.importTopButton.setOnClickListener { onImportEntryClicked() }
        views.importCard.setOnClickListener {
            if (viewModel.uiState.value.import.status == ImportStatus.IMPORTING) {
                viewModel.setImportDialogVisible(true)
            }
        }

        launchAndRepeatOnStarted {
            viewModel.uiState.collect { state ->
                adapter.submitList(state.books)
                if (state.categories != lastCategories || state.selectedCategory != lastSelectedCategory) {
                    lastCategories = state.categories
                    lastSelectedCategory = state.selectedCategory
                    renderCategories(state.categories, state.selectedCategory)
                }
                if (state.continueBook != lastContinueBook) {
                    lastContinueBook = state.continueBook
                    renderContinueCard(state.continueBook)
                }
                renderImportCard(state.import)
                renderImportDialog(state.import)
                views.bookCount.text = getString(DesignR.string.book_count, state.books.size)
                val filteredEmpty = state.selectedCategory != "全部"
                views.emptyBooksText.setText(if (filteredEmpty) DesignR.string.empty_category else DesignR.string.shelf_empty)
                views.emptyBooksAction.setText(if (filteredEmpty) DesignR.string.empty_show_all else DesignR.string.import_choose_file)
                views.emptyBooks.showEmptyState(!state.isLoading && state.books.isEmpty())
                views.booksLoading.isVisible = state.isLoading
                views.bookList.isVisible = state.books.isNotEmpty()
            }
        }
    }

    override fun onDestroyView() {
        // Destroying a view for a locale refresh must not discard an in-flight import.
        importDialog?.setOnDismissListener(null)
        importDialog?.dismiss()
        importDialog = null
        importDialogViews = null
        importDialogRoot = null
        lastCategories = emptyList()
        lastSelectedCategory = null
        lastContinueBook = null
        super.onDestroyView()
    }

    private fun onImportEntryClicked() {
        val import = viewModel.uiState.value.import
        if (import.status == ImportStatus.IMPORTING || import.status == ImportStatus.SUCCESS) {
            viewModel.setImportDialogVisible(true)
        } else {
            launchFilePicker()
        }
    }

    private fun launchFilePicker() {
        openDocument.launch(BookFormats.pickerMimeTypes)
    }

    private fun queryDisplayName(uri: Uri): String {
        if (uri.scheme == ContentResolver.SCHEME_FILE) return uri.lastPathSegment.orEmpty()
        val name = runCatching {
            requireContext().contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
        return name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment.orEmpty().ifBlank { getString(DesignR.string.unnamed_book) }
    }

    private fun renderCategories(categories: List<String>, selected: String) {
        views.categoryContainer.removeAllViews()
        categories.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_category, views.categoryContainer, false) as TextView
            chip.text = categoryLabel(requireContext(), category)
            chip.isSelected = category == selected
            chip.setOnClickListener { viewModel.selectCategory(category) }
            views.categoryContainer.addView(chip)
        }
    }

    private fun renderContinueCard(book: Book?) {
        views.continueCard.isVisible = book != null
        if (book == null) return
        views.continueTitle.text = book.title
        views.continueAuthor.text = if (book.isLocal) "${book.author} · ${book.format}" else book.author
        views.continueCover.background.mutate().setTint(book.coverColor.toInt())
        views.continueCoverTitle.text = book.title
        views.continueChapter.isVisible = book.progress > 0 && book.chapterCount > 0
        if (views.continueChapter.isVisible) {
            views.continueChapter.text = getString(
                DesignR.string.continue_chapter, (book.lastReadChapter + 1).coerceIn(1, book.chapterCount),
            )
        }
        views.continueReadAction.setText(if (book.progress > 0) DesignR.string.continue_reading else DesignR.string.book_start_reading)
        views.continueProgress.text = getString(DesignR.string.reading_progress, book.progress)
        views.continueProgressBar.progress = book.progress
        views.continueReadAction.setOnClickListener {
            startActivity(ReaderActivity.createIntent(requireContext(), book.id))
        }
        views.continueCover.setOnClickListener { showBookDetail(book) }
        views.continueCover.isClickable = true
        views.continueCover.isFocusable = true
        views.continueCover.contentDescription = getString(DesignR.string.continue_cover_description, book.title)
    }

    private fun importProgressMessage(message: String): String =
        if (resources.configuration.locales[0].language == "en") getString(DesignR.string.import_wait) else message

    private fun renderImportCard(import: HomeImportState) {
        when (import.status) {
            ImportStatus.IDLE -> {
                views.importCardTitle.setText(DesignR.string.import_local_book_title)
                views.importCardSubtitle.setText(DesignR.string.import_local_book_subtitle)
                views.importAction.setText(DesignR.string.import_choose_file)
                views.importProgressGroup.isVisible = false
            }
            ImportStatus.IMPORTING -> {
                views.importCardTitle.text = getString(DesignR.string.import_in_progress)
                views.importCardSubtitle.text = importProgressMessage(import.message)
                views.importAction.setText(DesignR.string.import_in_progress)
                views.importProgressGroup.isVisible = true
                views.importProgressBar.progress = import.progress
                views.importProgressText.text = getString(DesignR.string.import_progress_percent, import.progress)
            }
            ImportStatus.SUCCESS -> {
                views.importCardTitle.setText(DesignR.string.import_success)
                views.importCardSubtitle.text = import.importedBook?.title.orEmpty()
                views.importAction.setText(DesignR.string.book_detail)
                views.importProgressGroup.isVisible = true
                views.importProgressBar.progress = 100
                views.importProgressText.text = getString(DesignR.string.import_progress_percent, 100)
            }
            ImportStatus.ERROR -> {
                views.importCardTitle.setText(DesignR.string.import_failed)
                views.importCardSubtitle.text = import.errorMessage
                views.importAction.setText(DesignR.string.import_retry)
                views.importProgressGroup.isVisible = false
            }
        }
    }

    private fun renderImportDialog(import: HomeImportState) {
        if (!import.dialogVisible || import.status == ImportStatus.IDLE) {
            importDialog?.dismiss()
            return
        }
        val dialog = importDialog ?: createImportDialog().also { importDialog = it }
        val dialogViews = importDialogViews ?: ImportDialogViews(requireNotNull(importDialogRoot)).also { importDialogViews = it }
        if (!dialog.isShowing) dialog.show()

        when (import.status) {
            ImportStatus.IMPORTING -> {
                dialogViews.icon.setImageResource(DesignR.drawable.ic_file_text)
                dialogViews.title.setText(DesignR.string.import_in_progress)
                dialogViews.fileName.text = import.fileName
                dialogViews.status.text = importProgressMessage(import.message)
                dialogViews.progressGroup.isVisible = true
                dialogViews.progress.progress = import.progress
                dialogViews.percent.text = getString(DesignR.string.import_progress_percent, import.progress)
                dialogViews.bookPreview.isVisible = false
                dialogViews.secondary.isVisible = false
                setSingleDialogAction(dialogViews, true)
                dialogViews.primary.setText(DesignR.string.import_background)
                dialogViews.primary.setOnClickListener { viewModel.setImportDialogVisible(false) }
            }
            ImportStatus.SUCCESS -> {
                val book = import.importedBook ?: return
                dialogViews.icon.setImageResource(DesignR.drawable.ic_check)
                dialogViews.title.setText(DesignR.string.import_success)
                dialogViews.fileName.text = import.fileName
                dialogViews.status.setText(DesignR.string.import_open_detail)
                dialogViews.progressGroup.isVisible = false
                dialogViews.bookPreview.isVisible = true
                dialogViews.previewCover.background.setTint(book.coverColor.toInt())
                dialogViews.previewCoverTitle.text = book.title
                dialogViews.previewTitle.text = book.title
                dialogViews.previewAuthor.text = book.author
                dialogViews.previewMeta.text = getString(
                    DesignR.string.import_word_chapter,
                    formatWordCount(book.wordCount, requireContext()),
                    book.chapterCount,
                ).let { "${book.format} · $it" }
                dialogViews.secondary.isVisible = true
                setSingleDialogAction(dialogViews, false)
                dialogViews.secondary.setText(DesignR.string.import_skip)
                dialogViews.primary.setText(DesignR.string.import_add_and_read)
                dialogViews.secondary.setOnClickListener {
                    viewModel.discardImportedBook()
                }
                dialogViews.primary.setOnClickListener {
                    viewModel.addImportedBookToShelf { added ->
                        importDialog?.dismiss()
                        showBookDetail(added)
                    }
                }
            }
            ImportStatus.ERROR -> {
                dialogViews.icon.setImageResource(DesignR.drawable.ic_close)
                dialogViews.title.setText(DesignR.string.import_failed)
                dialogViews.fileName.text = import.fileName
                dialogViews.status.text = import.errorMessage
                dialogViews.progressGroup.isVisible = false
                dialogViews.bookPreview.isVisible = false
                dialogViews.secondary.isVisible = true
                setSingleDialogAction(dialogViews, false)
                dialogViews.secondary.setText(DesignR.string.close)
                dialogViews.primary.setText(DesignR.string.import_retry)
                dialogViews.secondary.setOnClickListener { viewModel.setImportDialogVisible(false) }
                dialogViews.primary.setOnClickListener {
                    viewModel.setImportDialogVisible(false)
                    launchFilePicker()
                }
            }
            ImportStatus.IDLE -> Unit
        }
    }

    private fun createImportDialog(): BottomSheetDialog {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = layoutInflater.inflate(R.layout.dialog_import, null)
        importDialogRoot = sheet
        dialog.setContentView(sheet)
        dialog.setOnDismissListener {
            if (viewModel.uiState.value.import.dialogVisible) {
                viewModel.setImportDialogVisible(false)
            }
            importDialog = null
            importDialogViews = null
            importDialogRoot = null
        }
        return dialog
    }

    private fun setSingleDialogAction(views: ImportDialogViews, single: Boolean) {
        val params = views.primary.layoutParams as LinearLayout.LayoutParams
        if (single) {
            params.width = 0
            params.weight = 1f
            params.marginStart = 0
        } else {
            params.width = 0
            params.weight = 1.5f
            params.marginStart = resources.displayMetrics.density.times(12).toInt()
        }
        views.primary.layoutParams = params
    }

    private fun showBookDetail(book: Book) {
        startActivity(BookDetailActivity.createIntent(requireContext(), book.id))
    }

    private class HomeViews(root: View) {
        val bookList: RecyclerView = root.findViewById(R.id.bookList)
        val categoryContainer: LinearLayout = root.findViewById(R.id.categoryContainer)
        val continueCard: View = root.findViewById(R.id.continueCard)
        val continueReadAction: TextView = root.findViewById(R.id.continueReadAction)
        val continueChapter: TextView = root.findViewById(R.id.continueChapter)
        val continueCover: View = root.findViewById(R.id.continueCover)
        val continueCoverTitle: TextView = root.findViewById(R.id.continueCoverTitle)
        val continueTitle: TextView = root.findViewById(R.id.continueTitle)
        val continueAuthor: TextView = root.findViewById(R.id.continueAuthor)
        val continueProgress: TextView = root.findViewById(R.id.continueProgress)
        val continueProgressBar: LinearProgressIndicator = root.findViewById(R.id.continueProgressBar)
        val importCard: View = root.findViewById(R.id.importCard)
        val importTopButton: ImageButton = root.findViewById(R.id.importTopButton)
        val importAction: TextView = root.findViewById(R.id.importAction)
        val importCardTitle: TextView = root.findViewById(R.id.importCardTitle)
        val importCardSubtitle: TextView = root.findViewById(R.id.importCardSubtitle)
        val importProgressGroup: View = root.findViewById(R.id.importProgressGroup)
        val importProgressBar: LinearProgressIndicator = root.findViewById(R.id.importProgressBar)
        val importProgressText: TextView = root.findViewById(R.id.importProgressText)
        val bookCount: TextView = root.findViewById(R.id.bookCount)
        val booksLoading: View = root.findViewById(R.id.booksLoading)
        val emptyBooks: View = root.findViewById(R.id.emptyBooks)
        val emptyBooksText: TextView = root.findViewById(R.id.emptyBooksText)
        val emptyBooksAction: TextView = root.findViewById(R.id.emptyBooksAction)
    }

    private class ImportDialogViews(root: View) {
        val icon: android.widget.ImageView = root.findViewById(R.id.importDialogIcon)
        val title: TextView = root.findViewById(R.id.importDialogTitle)
        val fileName: TextView = root.findViewById(R.id.importDialogFileName)
        val status: TextView = root.findViewById(R.id.importDialogStatus)
        val progressGroup: View = root.findViewById(R.id.importDialogProgressGroup)
        val progress: LinearProgressIndicator = root.findViewById(R.id.importDialogProgress)
        val percent: TextView = root.findViewById(R.id.importDialogPercent)
        val bookPreview: View = root.findViewById(R.id.importDialogBookPreview)
        val previewCover: View = root.findViewById(R.id.importPreviewCover)
        val previewCoverTitle: TextView = root.findViewById(R.id.importPreviewCoverTitle)
        val previewTitle: TextView = root.findViewById(R.id.importPreviewTitle)
        val previewAuthor: TextView = root.findViewById(R.id.importPreviewAuthor)
        val previewMeta: TextView = root.findViewById(R.id.importPreviewMeta)
        val secondary: TextView = root.findViewById(R.id.importDialogSecondary)
        val primary: TextView = root.findViewById(R.id.importDialogPrimary)
    }
}

class BookAdapter(
    private val onClick: (Book) -> Unit,
    private val onFavorite: (Book) -> Unit,
) : androidx.recyclerview.widget.ListAdapter<Book, BookAdapter.BookViewHolder>(Diff) {
    class BookViewHolder(root: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(root) {
        val favorite: ImageButton = root.findViewById(R.id.favorite)
        var boundBookId: String? = null
        var boundFavorite: Boolean = false
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = BookViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_book, parent, false),
    )

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = getItem(position)
        with(holder) {
            itemView.findViewById<View>(R.id.coverContainer).background.setTint(book.coverColor.toInt())
            itemView.findViewById<TextView>(R.id.coverTitle).text = book.title
            itemView.findViewById<TextView>(R.id.coverAuthor).text = book.author
            itemView.findViewById<TextView>(R.id.bookTitle).text = book.title
            val formatBadge = itemView.findViewById<TextView>(R.id.formatBadge)
            formatBadge.isVisible = book.isLocal
            formatBadge.text = book.format
            itemView.findViewById<TextView>(R.id.bookMeta).text = if (book.isLocal) {
                "${book.format} · ${itemView.context.getString(DesignR.string.book_words, formatWordCount(book.wordCount, itemView.context))}"
            } else {
                "★ ${book.rating}  ·  ${categoryLabel(itemView.context, book.category)}"
            }
            val changed = boundBookId == book.id && boundFavorite != book.isFavorite
            bindFavorite(favorite, book.isFavorite, animateChange = changed)
            boundBookId = book.id
            boundFavorite = book.isFavorite
            itemView.setOnClickListener { onClick(book) }
            favorite.setOnClickListener { onFavorite(book) }
        }
    }

    private object Diff : androidx.recyclerview.widget.DiffUtil.ItemCallback<Book>() {
        override fun areItemsTheSame(oldItem: Book, newItem: Book) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Book, newItem: Book) = oldItem == newItem
    }
}
