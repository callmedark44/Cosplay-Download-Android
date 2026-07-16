package org.remgodcatcher.cosplaydownloader.ui.browse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import coil.ImageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.remgodcatcher.cosplaydownloader.data.download.DownloadManager
import org.remgodcatcher.cosplaydownloader.data.model.DownloadStatus
import org.remgodcatcher.cosplaydownloader.data.model.Gallery
import org.remgodcatcher.cosplaydownloader.data.scraper.CosplayScraper
import org.remgodcatcher.cosplaydownloader.databinding.FragmentBrowseBinding
import org.remgodcatcher.cosplaydownloader.ui.detail.GalleryDetailActivity
import org.remgodcatcher.cosplaydownloader.viewmodel.BrowseViewModel

class BrowseFragment : Fragment() {

    private var _binding: FragmentBrowseBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BrowseViewModel by viewModels()
    private lateinit var adapter: GalleryAdapter
    private lateinit var suggestionAdapter: TagSuggestionAdapter
    private var currentKeyword = ""
    private var currentPage = 1
    private var totalPages = 1
    private var searchJob: Job? = null
    private var pendingDownload: (() -> Unit)? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) pendingDownload?.let { it() }
        pendingDownload = null
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBrowseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = GalleryAdapter(
            onClick = ::onGalleryClick,
            isSelected = viewModel::isSelected,
            onToggleSelection = { viewModel.toggleSelection(it); updateDownloadButton() }
        )
        binding.galleryRecyclerView.adapter = adapter
        (binding.galleryRecyclerView.layoutManager as? GridLayoutManager)?.spanSizeLookup =
            object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int {
                    return if (adapter.getItemViewType(position) == GalleryAdapter.TYPE_HEADER) 2 else 1
                }
            }

        suggestionAdapter = TagSuggestionAdapter { tag ->
            binding.searchEditText.setText(tag)
            binding.searchEditText.setSelection(tag.length)
            binding.suggestionRecyclerView.visibility = View.GONE
            hideSuggestions()
            currentKeyword = tag
            currentPage = 1
            viewModel.search(tag)
        }
        binding.suggestionRecyclerView.adapter = suggestionAdapter
        binding.suggestionRecyclerView.layoutManager = LinearLayoutManager(requireContext())

        viewModel.loadTags(this)

        binding.searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString()?.trim() ?: ""
                if (text.isEmpty()) {
                    searchJob?.cancel()
                    binding.paginationLayout.visibility = View.GONE
                    binding.suggestionRecyclerView.visibility = View.GONE
                    return
                }
                if (text.length >= 2) {
                    searchJob?.cancel()
                    searchJob = lifecycleScope.launch {
                        delay(150)
                        viewModel.updateTagSuggestions(text)
                    }
                } else {
                    binding.suggestionRecyclerView.visibility = View.GONE
                }
            }
        })

        viewModel.tagSuggestions.observe(viewLifecycleOwner) { suggestions ->
            val has = suggestions.isNotEmpty()
            binding.suggestionRecyclerView.visibility = if (has) View.VISIBLE else View.GONE
            if (has) suggestionAdapter.update(suggestions)
        }

        binding.searchEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideSuggestions()
                val query = binding.searchEditText.text?.toString()?.trim() ?: ""
                if (query.isNotBlank()) {
                    currentKeyword = query
                    currentPage = 1
                    viewModel.search(currentKeyword)
                } else if (currentKeyword.isNotEmpty()) {
                    currentKeyword = ""
                    viewModel.loadPopular()
                }
                true
            } else false
        }

        binding.searchEditText.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) hideSuggestions()
        }

        binding.suggestionRecyclerView.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) hideSuggestions()
        }

        binding.root.setOnClickListener { hideSuggestions() }

        binding.prevPageButton.setOnClickListener {
            if (currentPage > 1) {
                currentPage--
                viewModel.search(currentKeyword, currentPage)
            }
        }

        binding.nextPageButton.setOnClickListener {
            currentPage++
            viewModel.search(currentKeyword, currentPage)
        }

        val jumpPage = {
            val text = binding.pageJumpEditText.text?.toString()?.trim() ?: ""
            val page = text.toIntOrNull()
            if (page != null && page in 1..totalPages) {
                currentPage = page
                binding.pageJumpEditText.text?.clear()
                viewModel.search(currentKeyword, currentPage)
            } else {
                binding.pageJumpEditText.error = "1-$totalPages"
            }
        }

        binding.pageJumpButton.setOnClickListener { jumpPage() }
        binding.pageJumpEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) { jumpPage(); true } else false
        }

        viewModel.galleries.observe(viewLifecycleOwner) { galleries ->
            adapter.submitList(galleries)
            adapter.refreshSelections()
            preloadThumbnails()
            if (currentKeyword.isNotEmpty()) {
                val hasResults = galleries.isNotEmpty()
                binding.galleryRecyclerView.visibility = if (hasResults) View.VISIBLE else View.GONE
                binding.emptyText.visibility = if (hasResults) View.GONE else View.VISIBLE
            } else {
                binding.galleryRecyclerView.visibility = View.VISIBLE
                binding.emptyText.visibility = View.GONE
            }
        }

        viewModel.pagination.observe(viewLifecycleOwner) { pagination ->
            totalPages = pagination.totalPages
            binding.pageInfoText.text = "$currentPage / $totalPages"
            binding.prevPageButton.isEnabled = currentPage > 1
            binding.nextPageButton.isEnabled = currentPage < totalPages
            binding.paginationLayout.visibility =
                if (totalPages > 1 && currentKeyword.isNotEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            if (error != null) {
                binding.progressBar.visibility = View.GONE
            }
        }

        lifecycleScope.launch {
            DownloadManager.downloadedUrls.collectLatest { map ->
                adapter.updateDownloaded(map)
            }
        }

        lifecycleScope.launch {
            DownloadManager.downloads.collectLatest {
                if (_binding != null) updateDownloadButton()
            }
        }

        binding.downloadSelectedButton.setOnClickListener { downloadSelected() }
        updateDownloadButton()
    }

    private fun hideSuggestions() {
        binding.suggestionRecyclerView.visibility = View.GONE
    }

    private fun preloadThumbnails() {
        val loader = ImageLoader(requireContext())
        for (i in 0 until adapter.itemCount) {
            adapter.peekGallery(i)?.let { gallery ->
                if (gallery.thumbnail.isNotBlank()) {
                    val request = ImageRequest.Builder(requireContext())
                        .data(gallery.thumbnail)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .size(360)
                        .build()
                    loader.enqueue(request)
                }
            }
        }
    }

    private fun updateDownloadButton() {
        val count = viewModel.selectedCount
        if (count > 0) {
            val hasActive = DownloadManager.downloads.value.values.any {
                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
            }
            binding.downloadSelectedButton.text = "Download Selected ($count)"
            binding.downloadSelectedButton.visibility = View.VISIBLE
            binding.downloadSelectedButton.isEnabled = !hasActive
        } else {
            binding.downloadSelectedButton.visibility = View.GONE
        }
    }

    private fun downloadSelected() {
        val selected = viewModel.getSelectedGalleries()
        if (selected.isEmpty()) return

        if (Build.VERSION.SDK_INT >= 33 &&
            requireContext().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownload = { downloadSelected() }
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        binding.downloadSelectedButton.isEnabled = false
        binding.downloadSelectedButton.text = "Starting..."

        lifecycleScope.launch {
            val scrapeThrottle = Semaphore(4)
            val toDownload = selected.filter { !DownloadManager.isDownloaded(it.url) }
            coroutineScope {
                toDownload.map { gallery ->
                    async(Dispatchers.IO) {
                        scrapeThrottle.withPermit {
                            try {
                                val imageUrls = CosplayScraper.extractImageUrls(gallery.url)
                                if (imageUrls.isNotEmpty()) {
                                    DownloadManager.downloadGallery(gallery.url, gallery.title, imageUrls)
                                }
                            } catch (_: Exception) { }
                        }
                    }
                }
            }
            viewModel.clearSelection()
            if (isAdded && _binding != null) {
                adapter.refreshSelections()
                Toast.makeText(
                    requireContext(),
                    "Downloading ${toDownload.size} gallery(s)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun onGalleryClick(gallery: Gallery) {
        lifecycleScope.launch {
            try {
                val exists = withContext(Dispatchers.IO) {
                    CosplayScraper.checkGalleryExists(gallery.url)
                }
                if (!exists) {
                    Toast.makeText(context, "Gallery not found", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val intent = Intent(requireContext(), GalleryDetailActivity::class.java).apply {
                    putExtra("gallery_url", gallery.url)
                    putExtra("gallery_title", gallery.title)
                }
                startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, "Error loading gallery", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
