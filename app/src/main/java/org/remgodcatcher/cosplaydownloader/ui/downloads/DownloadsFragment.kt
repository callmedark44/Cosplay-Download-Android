package org.remgodcatcher.cosplaydownloader.ui.downloads

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.remgodcatcher.cosplaydownloader.data.download.DownloadManager
import org.remgodcatcher.cosplaydownloader.data.model.DownloadStatus
import org.remgodcatcher.cosplaydownloader.databinding.FragmentDownloadsBinding

class DownloadsFragment : Fragment() {

    private var _binding: FragmentDownloadsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: DownloadAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = DownloadAdapter(::onCancel)
        binding.downloadRecyclerView.adapter = adapter

        var devMode = false
        binding.devToggle.setOnClickListener {
            devMode = !devMode
            binding.devPanel.visibility = if (devMode) View.VISIBLE else View.GONE
            binding.devToggle.setTextColor(
                if (devMode) Color.parseColor("#FF6200EE") else Color.parseColor("#8A000000")
            )
        }

        binding.clearHashesButton.setOnClickListener {
            DownloadManager.clearPhashes()
            Toast.makeText(context, "Hashes cleared", Toast.LENGTH_SHORT).show()
        }

        binding.clearSavedButton.setOnClickListener {
            DownloadManager.clearDownloadedUrls()
            Toast.makeText(context, "Saved galleries cleared", Toast.LENGTH_SHORT).show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DownloadManager.downloads.collectLatest { downloads ->
                    val lm = binding.downloadRecyclerView.layoutManager as LinearLayoutManager
                    val anchorPos = lm.findFirstVisibleItemPosition()
                    val anchorId = if (anchorPos >= 0 && anchorPos < adapter.currentList.size)
                        adapter.currentList[anchorPos].galleryId else null

                    val sorted = downloads.values.sortedByDescending {
                        when (it.status) {
                            DownloadStatus.DOWNLOADING -> 3
                            DownloadStatus.QUEUED -> 2
                            DownloadStatus.COMPLETED -> 1
                            else -> 0
                        }
                    }

                    adapter.submitList(sorted) {
                        if (anchorId != null) {
                            val newPos = sorted.indexOfFirst { it.galleryId == anchorId }
                            if (newPos >= 0) lm.scrollToPosition(newPos)
                        }
                    }
                    binding.emptyText.visibility = if (downloads.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun onCancel(galleryId: String) {
        DownloadManager.cancelDownload(galleryId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
