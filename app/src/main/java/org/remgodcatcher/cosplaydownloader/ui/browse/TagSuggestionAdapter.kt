package org.remgodcatcher.cosplaydownloader.ui.browse

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TagSuggestionAdapter(
    private var items: List<String> = emptyList(),
    private val onClick: (String) -> Unit
) : RecyclerView.Adapter<TagSuggestionAdapter.ViewHolder>() {

    fun update(list: List<String>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_1, parent, false)
        return ViewHolder(v, onClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount() = items.size

    class ViewHolder(itemView: View, onClick: (String) -> Unit) : RecyclerView.ViewHolder(itemView) {
        private val tv = itemView as TextView
        private var tag = ""

        init {
            itemView.setOnClickListener { onClick(tag) }
        }

        fun bind(text: String) {
            tag = text
            tv.text = text
        }
    }
}
