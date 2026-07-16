package org.remgodcatcher.cosplaydownloader.ui.browse

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import org.remgodcatcher.cosplaydownloader.R
import org.remgodcatcher.cosplaydownloader.data.model.Gallery
import org.remgodcatcher.cosplaydownloader.data.model.GalleryListItem
import org.remgodcatcher.cosplaydownloader.databinding.ItemGalleryBinding

class GalleryAdapter(
    private val onClick: (Gallery) -> Unit,
    private val isSelected: (String) -> Boolean = { false },
    private val onToggleSelection: (Gallery) -> Unit = {}
) : ListAdapter<GalleryListItem, RecyclerView.ViewHolder>(DiffCallback()) {

    companion object {
        const val TYPE_HEADER = 0
        const val TYPE_ITEM = 1
    }

    var downloadedMap: Map<String, Int> = emptyMap()

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is GalleryListItem.Header -> TYPE_HEADER
            is GalleryListItem.Item -> TYPE_ITEM
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            TYPE_HEADER -> {
                val textView = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_section_header, parent, false) as TextView
                HeaderViewHolder(textView)
            }
            else -> {
                val binding = ItemGalleryBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                )
                ItemViewHolder(binding)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is GalleryListItem.Header -> (holder as HeaderViewHolder).bind(item.title)
            is GalleryListItem.Item -> (holder as ItemViewHolder).bind(item.gallery)
        }
    }

    fun updateDownloaded(map: Map<String, Int>) {
        downloadedMap = map
        for (i in 0 until itemCount) {
            if (getItemViewType(i) == TYPE_ITEM) {
                notifyItemChanged(i)
            }
        }
    }

    fun peekGallery(position: Int): Gallery? {
        val item = getItem(position)
        return if (item is GalleryListItem.Item) item.gallery else null
    }

    fun refreshSelections() {
        for (i in 0 until itemCount) {
            if (getItemViewType(i) == TYPE_ITEM) {
                notifyItemChanged(i)
            }
        }
    }

    class HeaderViewHolder(private val textView: TextView) : RecyclerView.ViewHolder(textView) {
        fun bind(title: String) {
            textView.text = title
        }
    }

    inner class ItemViewHolder(
        private val binding: ItemGalleryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(gallery: Gallery) {
            binding.titleTextView.text = gallery.title
            binding.thumbnailImageView.load(gallery.thumbnail) {
                crossfade(true)
            }

            val folderNum = downloadedMap[gallery.url]
            binding.savedBadge.visibility = if (folderNum != null) View.VISIBLE else View.GONE

            val isSel = isSelected(gallery.url)
            binding.selectCheckBox.visibility = View.VISIBLE
            binding.selectCheckBox.isChecked = isSel
            binding.root.isActivated = isSel

            binding.root.setOnClickListener { onClick(gallery) }
            binding.selectCheckBox.setOnClickListener {
                onToggleSelection(gallery)
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<GalleryListItem>() {
        override fun areItemsTheSame(old: GalleryListItem, new: GalleryListItem): Boolean {
            return when {
                old is GalleryListItem.Header && new is GalleryListItem.Header ->
                    old.title == new.title
                old is GalleryListItem.Item && new is GalleryListItem.Item ->
                    old.gallery.url == new.gallery.url
                else -> false
            }
        }

        override fun areContentsTheSame(old: GalleryListItem, new: GalleryListItem): Boolean {
            return old == new
        }
    }
}
