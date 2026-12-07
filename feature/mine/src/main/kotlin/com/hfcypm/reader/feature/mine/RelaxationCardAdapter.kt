package com.hfcypm.reader.feature.mine

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

internal data class RelaxationCard(
    val id: String,
    val title: String,
    val description: String,
)

internal class RelaxationCardAdapter(
    context: android.content.Context,
) : ListAdapter<RelaxationCard, RelaxationCardAdapter.CardViewHolder>(DiffCallback) {
    private val inflater = LayoutInflater.from(context)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        return CardViewHolder(inflater.inflate(R.layout.item_relax_card, parent, false))
    }

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    internal class CardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.relaxCardTitle)
        private val description: TextView = itemView.findViewById(R.id.relaxCardDescription)

        fun bind(card: RelaxationCard) {
            title.text = card.title
            description.text = card.description
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<RelaxationCard>() {
        override fun areItemsTheSame(oldItem: RelaxationCard, newItem: RelaxationCard): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: RelaxationCard, newItem: RelaxationCard): Boolean {
            return oldItem == newItem
        }
    }
}
