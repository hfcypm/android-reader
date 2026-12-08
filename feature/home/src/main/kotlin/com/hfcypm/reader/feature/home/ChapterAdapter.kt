package com.hfcypm.reader.feature.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hfcypm.reader.core.model.BookChapter
import java.util.Locale

class ChapterAdapter(
    private val currentIndex: Int,
    private val onClick: (BookChapter) -> Unit,
) : ListAdapter<BookChapter, ChapterAdapter.ChapterViewHolder>(Diff) {
    class ChapterViewHolder(root: View) : RecyclerView.ViewHolder(root) {
        val number: TextView = root.findViewById(R.id.chapterNumber)
        val title: TextView = root.findViewById(R.id.chapterTitle)
        val wordCount: TextView = root.findViewById(R.id.chapterWordCount)
        val current: TextView = root.findViewById(R.id.chapterCurrent)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ChapterViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_chapter, parent, false),
    )

    override fun onBindViewHolder(holder: ChapterViewHolder, position: Int) {
        val chapter = getItem(position)
        holder.number.text = String.format(Locale.US, "%02d", chapter.index + 1)
        holder.title.text = chapter.title
        holder.wordCount.text = holder.itemView.context.getString(
            com.hfcypm.reader.core.designsystem.R.string.book_words,
            formatPlainCount(BookTextUtilsCounter.count(chapter.content)),
        )
        val isCurrent = chapter.index == currentIndex
        holder.current.isVisible = isCurrent
        holder.itemView.isSelected = isCurrent
        holder.title.setTypeface(null, if (isCurrent) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        holder.itemView.setOnClickListener { onClick(chapter) }
    }

    private object Diff : DiffUtil.ItemCallback<BookChapter>() {
        override fun areItemsTheSame(oldItem: BookChapter, newItem: BookChapter) = oldItem.index == newItem.index
        override fun areContentsTheSame(oldItem: BookChapter, newItem: BookChapter) = oldItem == newItem
    }
}

private object BookTextUtilsCounter {
    fun count(text: String): Int = text.count { !it.isWhitespace() }
}
