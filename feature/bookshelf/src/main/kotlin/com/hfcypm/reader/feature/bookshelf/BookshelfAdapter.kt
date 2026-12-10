package com.hfcypm.reader.feature.bookshelf

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.hfcypm.reader.core.designsystem.R as DesignR
import com.hfcypm.reader.core.model.Book

class BookshelfAdapter(
    private val onBookClick: (Book) -> Unit,
    private val onDeleteClick: (Book) -> Unit,
) : RecyclerView.Adapter<BookshelfAdapter.BookViewHolder>() {
    private val books = mutableListOf<Book>()
    private var editing = false

    init {
        setHasStableIds(true)
    }

    fun submitList(next: List<Book>) {
        val old = books.toList()
        val diff = DiffUtil.calculateDiff(
            object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = next.size
                override fun areItemsTheSame(oldPosition: Int, newPosition: Int) =
                    old[oldPosition].id == next[newPosition].id

                override fun areContentsTheSame(oldPosition: Int, newPosition: Int) =
                    old[oldPosition] == next[newPosition]
            },
        )
        books.clear()
        books.addAll(next)
        diff.dispatchUpdatesTo(this)
    }

    fun moveItem(from: Int, to: Int): Boolean {
        if (from !in books.indices || to !in books.indices) return false
        val book = books.removeAt(from)
        books.add(to, book)
        notifyItemMoved(from, to)
        return true
    }

    fun setEditing(value: Boolean) {
        if (editing == value) return
        editing = value
        notifyItemRangeChanged(0, books.size, PAYLOAD_EDIT_MODE)
    }

    fun bookAt(position: Int): Book? = books.getOrNull(position)
    fun bookById(id: String): Book? = books.firstOrNull { it.id == id }
    fun currentIds(): List<String> = books.map { it.id }

    override fun getItemId(position: Int): Long = books[position].id.hashCode().toLong()
    override fun getItemCount() = books.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = BookViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_bookshelf_book, parent, false),
    )

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        holder.bind(books[position], editing, onBookClick, onDeleteClick)
    }

    override fun onBindViewHolder(holder: BookViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_EDIT_MODE)) {
            holder.deleteButton.isVisible = editing
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    class BookViewHolder(root: View) : RecyclerView.ViewHolder(root) {
        private val cover: View = root.findViewById(R.id.bookshelfCover)
        private val coverTitle: TextView = root.findViewById(R.id.bookshelfCoverTitle)
        private val coverAuthor: TextView = root.findViewById(R.id.bookshelfCoverAuthor)
        private val format: TextView = root.findViewById(R.id.bookshelfFormat)
        private val title: TextView = root.findViewById(R.id.bookshelfTitle)
        private val author: TextView = root.findViewById(R.id.bookshelfAuthor)
        private val chapter: TextView = root.findViewById(R.id.bookshelfChapter)
        private val progress: LinearProgressIndicator = root.findViewById(R.id.bookshelfProgress)
        private val progressText: TextView = root.findViewById(R.id.bookshelfProgressText)
        val deleteButton: ImageButton = root.findViewById(R.id.bookshelfDelete)

        fun bind(
            book: Book,
            editing: Boolean,
            onClick: (Book) -> Unit,
            onDelete: (Book) -> Unit,
        ) {
            cover.background.mutate().setTint(book.coverColor.toInt())
            coverTitle.text = book.title
            coverAuthor.text = book.author
            format.text = book.format
            title.text = book.title
            author.text = book.author
            val percent = book.progress.coerceIn(0, 100)
            progress.progress = percent
            progressText.text = itemView.context.getString(DesignR.string.reader_progress, percent)
            chapter.text = when {
                percent == 0 -> itemView.context.getString(DesignR.string.bookshelf_not_started)
                book.chapterCount > 0 -> itemView.context.getString(
                    DesignR.string.bookshelf_chapter_progress,
                    (book.lastReadChapter + 1).coerceIn(1, book.chapterCount), book.chapterCount,
                )
                else -> itemView.context.getString(DesignR.string.bookshelf_chapter_unknown)
            }
            deleteButton.isVisible = editing
            deleteButton.contentDescription = itemView.context.getString(DesignR.string.bookshelf_remove_named, book.title)
            deleteButton.setOnClickListener { onDelete(book) }
            itemView.setOnClickListener { onClick(book) }
        }
    }

    private companion object {
        const val PAYLOAD_EDIT_MODE = "edit_mode"
    }
}
