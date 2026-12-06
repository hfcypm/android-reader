package com.hfcypm.reader.feature.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.ui.ext.launchAndRepeatOnStarted
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.databinding.FragmentHomeBinding
import com.hfcypm.reader.databinding.ItemBookBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {
    private val viewModel: HomeViewModel by viewModels()
    private lateinit var adapter: BookAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentHomeBinding.bind(view)
        adapter = BookAdapter(::showBookDetail, viewModel::toggleFavorite)
        binding.bookList.adapter = adapter
        binding.bookList.setHasFixedSize(true)
        renderCategories(binding, HomeUiState().categories)

        launchAndRepeatOnStarted {
            viewModel.uiState.collect { state ->
                adapter.submitList(state.books)
                renderCategories(binding, state.categories, state.selectedCategory)
                renderContinueCard(binding, state.continueBook)
            }
        }
    }

    private fun renderCategories(binding: FragmentHomeBinding, categories: List<String>, selected: String = "全部") {
        binding.categoryContainer.removeAllViews()
        categories.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_category, binding.categoryContainer, false) as TextView
            chip.text = category
            chip.isSelected = category == selected
            chip.setOnClickListener { viewModel.selectCategory(category) }
            binding.categoryContainer.addView(chip)
        }
    }

    private fun renderContinueCard(binding: FragmentHomeBinding, book: Book?) {
        binding.continueCard.isVisible = book != null
        if (book == null) return
        binding.continueTitle.text = book.title
        binding.continueAuthor.text = book.author
        binding.continueProgress.text = getString(DesignR.string.reading_progress, book.progress)
        binding.continueProgressBar.progress = book.progress
        binding.continueCard.setOnClickListener { showBookDetail(book) }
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
}

class BookAdapter(
    private val onClick: (Book) -> Unit,
    private val onFavorite: (Book) -> Unit,
) : androidx.recyclerview.widget.ListAdapter<Book, BookAdapter.BookViewHolder>(Diff) {
    class BookViewHolder(private val binding: ItemBookBinding) : androidx.recyclerview.widget.RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int) = BookViewHolder(
        ItemBookBinding.inflate(LayoutInflater.from(parent.context), parent, false),
    )

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = getItem(position)
        with(holder.binding) {
            coverContainer.background.setTint(book.coverColor.toInt())
            coverTitle.text = book.title
            coverAuthor.text = book.author
            bookTitle.text = book.title
            bookMeta.text = "★ ${book.rating}  ·  ${book.category}"
            favorite.setImageResource(if (book.isFavorite) R.drawable.ic_heart_filled else DesignR.drawable.ic_heart)
            favorite.contentDescription = root.context.getString(
                if (book.isFavorite) DesignR.string.favorite_remove else DesignR.string.favorite_add,
            )
            root.setOnClickListener { onClick(book) }
            favorite.setOnClickListener { onFavorite(book) }
        }
    }

    private object Diff : androidx.recyclerview.widget.DiffUtil.ItemCallback<Book>() {
        override fun areItemsTheSame(oldItem: Book, newItem: Book) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Book, newItem: Book) = oldItem == newItem
    }
}
