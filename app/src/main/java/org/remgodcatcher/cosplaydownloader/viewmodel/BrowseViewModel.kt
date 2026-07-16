package org.remgodcatcher.cosplaydownloader.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.remgodcatcher.cosplaydownloader.data.TagRepository
import org.remgodcatcher.cosplaydownloader.data.model.Gallery
import org.remgodcatcher.cosplaydownloader.data.model.GalleryListItem
import org.remgodcatcher.cosplaydownloader.data.model.Pagination
import org.remgodcatcher.cosplaydownloader.data.scraper.CosplayScraper

class BrowseViewModel : ViewModel() {

    private val _galleries = MutableLiveData<List<GalleryListItem>>()
    val galleries: LiveData<List<GalleryListItem>> = _galleries

    private val _pagination = MutableLiveData<Pagination>()
    val pagination: LiveData<Pagination> = _pagination

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>(null)
    val error: LiveData<String?> = _error

    private val _tagSuggestions = MutableLiveData<List<String>>()
    val tagSuggestions: LiveData<List<String>> = _tagSuggestions

    private val _tagsLoading = MutableLiveData(false)
    val tagsLoading: LiveData<Boolean> = _tagsLoading

    fun loadTags(androidContext: androidx.lifecycle.LifecycleOwner) {
        if (TagRepository.isLoaded) return
        _tagsLoading.value = true
        viewModelScope.launch {
            TagRepository.load(
                (androidContext as androidx.fragment.app.Fragment).requireContext()
            )
            _tagsLoading.value = false
        }
    }

    fun updateTagSuggestions(prefix: String) {
        _tagSuggestions.value = TagRepository.getMatching(prefix)
    }

    private val _selectedGalleries = mutableMapOf<String, Gallery>()

    fun toggleSelection(gallery: Gallery) {
        if (gallery.url in _selectedGalleries) _selectedGalleries.remove(gallery.url)
        else _selectedGalleries[gallery.url] = gallery
    }

    fun isSelected(url: String): Boolean = url in _selectedGalleries

    fun getSelectedGalleries(): List<Gallery> = _selectedGalleries.values.toList()

    fun clearSelection() { _selectedGalleries.clear() }

    val selectedCount: Int get() = _selectedGalleries.size

    init {
        loadPopular()
    }

    fun loadPopular() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                val sections = CosplayScraper.getHomepageSections()
                val items = mutableListOf<GalleryListItem>()
                for ((title, galleries) in sections) {
                    items.add(GalleryListItem.Header(title))
                    galleries.forEach { items.add(GalleryListItem.Item(it)) }
                }
                _galleries.value = items
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load galleries"
            } finally {
                _loading.value = false
            }
        }
    }

    fun search(keyword: String, page: Int = 1) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                val (results, pagination) = CosplayScraper.searchGalleries(keyword, page)
                _galleries.value = results.map { GalleryListItem.Item(it) }
                _pagination.value = pagination
            } catch (e: Exception) {
                _error.value = e.message ?: "Search failed"
            } finally {
                _loading.value = false
            }
        }
    }
}
