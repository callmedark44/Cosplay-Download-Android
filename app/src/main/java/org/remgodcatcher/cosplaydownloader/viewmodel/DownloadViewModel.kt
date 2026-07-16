package org.remgodcatcher.cosplaydownloader.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.remgodcatcher.cosplaydownloader.data.download.DownloadManager
import org.remgodcatcher.cosplaydownloader.data.model.DownloadProgress
import org.remgodcatcher.cosplaydownloader.data.model.GalleryDetail
import org.remgodcatcher.cosplaydownloader.data.scraper.CosplayScraper

class DownloadViewModel : ViewModel() {

    private val _galleryDetail = MutableLiveData<GalleryDetail?>()
    val galleryDetail: LiveData<GalleryDetail?> = _galleryDetail

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _downloading = MutableLiveData(false)
    val downloading: LiveData<Boolean> = _downloading

    fun loadGalleryDetail(galleryUrl: String) {
        viewModelScope.launch {
            _loading.value = true
            try {
                val urls = withContext(Dispatchers.IO) {
                    CosplayScraper.extractImageUrls(galleryUrl)
                }
                val title = CosplayScraper.extractKeywordTitle(galleryUrl)
                _galleryDetail.value = GalleryDetail(galleryUrl, title, urls)
            } catch (e: Exception) {
                _galleryDetail.value = null
            } finally {
                _loading.value = false
            }
        }
    }

    fun downloadGallery(galleryUrl: String, title: String, imageUrls: List<String>) {
        _downloading.value = true
        viewModelScope.launch {
            DownloadManager.downloadGallery(galleryUrl, title, imageUrls)
            _downloading.value = false
        }
    }
}
