package org.remgodcatcher.cosplaydownloader.ui.downloads

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import org.remgodcatcher.cosplaydownloader.data.model.DownloadProgress
import org.remgodcatcher.cosplaydownloader.data.model.DownloadStatus
import org.remgodcatcher.cosplaydownloader.databinding.ItemDownloadBinding

class DownloadAdapter(
    private val onCancel: (String) -> Unit
) : ListAdapter<DownloadProgress, DownloadAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDownloadBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemDownloadBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(progress: DownloadProgress) {
            binding.titleTextView.text = progress.title
            val statusText = when (progress.status) {
                DownloadStatus.QUEUED -> "Queued"
                DownloadStatus.DOWNLOADING -> "Downloading..."
                DownloadStatus.COMPLETED -> {
                    val base = "Completed (${progress.completed}/${progress.total})"
                    if (progress.duplicatesSkipped > 0) "$base, ${progress.duplicatesSkipped} duplicates deleted"
                    else base
                }
                DownloadStatus.CANCELLED -> "Cancelled"
                DownloadStatus.ERROR -> "Error"
                DownloadStatus.NOT_FOUND -> "Not found"
                DownloadStatus.EMPTY -> "No images"
            }
            binding.statusTextView.text = statusText

            if (progress.total > 0 && progress.status == DownloadStatus.DOWNLOADING) {
                binding.progressIndicator.max = progress.total
                binding.progressIndicator.progress = progress.completed
                binding.progressTextView.text = "${progress.completed}/${progress.total}"
                binding.progressIndicator.visibility = ViewGroup.VISIBLE
                binding.progressTextView.visibility = ViewGroup.VISIBLE
            } else {
                binding.progressIndicator.visibility = ViewGroup.GONE
                binding.progressTextView.visibility = ViewGroup.GONE
            }

            binding.cancelButton.visibility = if (progress.status == DownloadStatus.DOWNLOADING)
                ViewGroup.VISIBLE else ViewGroup.GONE
            binding.cancelButton.setOnClickListener {
                onCancel(progress.galleryId)
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<DownloadProgress>() {
        override fun areItemsTheSame(old: DownloadProgress, new: DownloadProgress) = old.galleryId == new.galleryId
        override fun areContentsTheSame(old: DownloadProgress, new: DownloadProgress) = old == new
    }
}
