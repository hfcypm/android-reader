package com.hfcypm.reader.feature.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.ui.ext.launchAndRepeatOnStarted
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {
    private val viewModel: HomeViewModel by viewModels()
    private lateinit var adapter: BookAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val views = HomeViews(view)
        adapter = BookAdapter(::showBookDetail, viewModel::toggleFavorite)
        views.bookList.adapter = adapter
        views.bookList.setHasFixedSize(true)
        renderCategories(views, HomeUiState().categories)

        launchAndRepeatOnStarted {
            viewModel.uiState.collect { state ->
                adapter.submitList(state.books)
                renderCategories(views, state.categories, state.selectedCategory)
                renderContinueCard(views, state.continueBook)
            }
        }
    }

    private fun renderCategories(views: HomeViews, categories: List<String>, selected: String = "全部") {
        views.categoryContainer.removeAllViews()
        categories.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_category, views.categoryContainer, false) as TextView
            chip.text = category
            chip.isSelected = category == selected
            chip.setOnClickListener { viewModel.selectCategory(category) }
            views.categoryContainer.addView(chip)
        }
    }

    private fun renderContinueCard(views: HomeViews, book: Book?) {
        views.continueCard.isVisible = book != null
        if (book == null) return
        views.continueTitle.text = book.title
        views.continueAuthor.text = book.author
        views.continueProgress.text = getString(DesignR.string.reading_progress, book.progress)
        views.continueProgressBar.progress = book.progress
        views.continueCard.setOnClickListener { showBookDetail(book) }
    }

    private fun showBookDetail(book: Book) {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = layoutInflater.inflate(R.layout.sheet_book_detail, null)
        sheet.findViewById<TextView>(R.id.detailTitle).text = book.title
        sheet.findViewById<TextView>(R.id.detailAuthor).text = "${book.author} · ${book.category}"
        sheet.findViewById<TextView>(R.id.detailRating).text = "★ ${book.rating}"
        sheet.findViewById<TextView>(R.id.detailSummary).text = book.summary
        sheet.findViewById<TextView>(R.id.detailAction).setOnClickListener {
            dialog.dismiss()
            android.widget.Toast.makeText(requireContext(), DesignR.string.reading_soon, android.widget.Toast.LENGTH_SHORT).show()
        }
        dialog.setContentView(sheet)
        dialog.show()
    }

    private class HomeViews(root: View) {
        val bookList: RecyclerView = root.findViewById(R.id.bookList)
        val categoryContainer: LinearLayout = root.findViewById(R.id.categoryContainer)
        val continueCard: View = root.findViewById(R.id.continueCard)
        val continueTitle: TextView = root.findViewById(R.id.continueTitle)
        val continueAuthor: TextView = root.findViewById(R.id.continueAuthor)
        val continueProgress: TextView = root.findViewById(R.id.continueProgress)
        val continueProgressBar: LinearProgressIndicator = root.findViewById(R.id.continueProgressBar)
    }
}

class BookAdapter(
    private val onClick: (Book) -> Unit,
    private val onFavorite: (Book) -> Unit,
) : androidx.recyclerview.widget.ListAdapter<Book, BookAdapter.BookViewHolder>(Diff) {
    class BookViewHolder(root: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(root) {
        val favorite: ImageButton = root.findViewById(R.id.favorite)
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
            itemView.findViewById<TextView>(R.id.bookMeta).text = "★ ${book.rating}  ·  ${book.category}"
            favorite.setImageResource(if (book.isFavorite) R.drawable.ic_heart_filled else DesignR.drawable.ic_heart)
            favorite.contentDescription = itemView.context.getString(
                if (book.isFavorite) DesignR.string.favorite_remove else DesignR.string.favorite_add,
            )
            itemView.setOnClickListener { onClick(book) }
            favorite.setOnClickListener { onFavorite(book) }
        }
    }

    private object Diff : androidx.recyclerview.widget.DiffUtil.ItemCallback<Book>() {
        override fun areItemsTheSame(oldItem: Book, newItem: Book) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Book, newItem: Book) = oldItem == newItem
    }
}
