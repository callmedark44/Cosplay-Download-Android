package org.remgodcatcher.cosplaydownloader.data.model

sealed class GalleryListItem {
    data class Header(val title: String) : GalleryListItem()
    data class Item(val gallery: Gallery) : GalleryListItem()
}

data class Gallery(
    val url: String,
    val title: String,
    val thumbnail: String = ""
)

data class GalleryDetail(
    val url: String,
    val title: String,
    val imageUrls: List<String> = emptyList()
)

data class Pagination(
    val currentPage: Int = 1,
    var totalPages: Int = 1,
    val hasNext: Boolean = false,
    val lastPageNum: Int = 0
)

data class DownloadProgress(
    val galleryId: String,
    val title: String,
    val total: Int,
    var completed: Int = 0,
    var status: DownloadStatus = DownloadStatus.QUEUED,
    var folderNum: Int = 0,
    var duplicatesSkipped: Int = 0
)

enum class DownloadStatus {
    QUEUED, DOWNLOADING, COMPLETED, CANCELLED, ERROR, NOT_FOUND, EMPTY
}
