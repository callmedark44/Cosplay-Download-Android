package org.remgodcatcher.cosplaydownloader.data.scraper

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.remgodcatcher.cosplaydownloader.data.model.Gallery
import org.remgodcatcher.cosplaydownloader.data.model.GalleryListItem
import org.remgodcatcher.cosplaydownloader.data.model.Pagination
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object CosplayScraper {

    private const val BASE_URL = "https://hentai-cosplay-xxx.com"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val headers = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:147.0) Gecko/20100101 Firefox/147.0",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$BASE_URL/"
    )

    private val lastPageCache = mutableMapOf<String, Int>()

    suspend fun fetchPage(url: String): Document? {
        return withContext(Dispatchers.IO) {
            var attempts = 0
            while (attempts < 5) {
                attempts++
                try {
                    val req = Request.Builder().url(url).apply {
                        headers.forEach { (k, v) -> addHeader(k, v) }
                    }.build()
                    val resp = client.newCall(req).execute()
                    if (resp.code == 404) return@withContext null
                    if (!resp.isSuccessful) {
                        Thread.sleep(1000)
                        continue
                    }
                    val html = resp.body?.string() ?: return@withContext null
                    if (isNotFound(html)) return@withContext null
                    return@withContext Jsoup.parse(html, url)
                } catch (_: Exception) {
                    if (attempts >= 5) return@withContext null
                    Thread.sleep(1000)
                }
            }
            null
        }
    }

    private fun isNotFound(html: String): Boolean {
        val lower = html.lowercase()
        return notFoundPatterns.any { it in lower }
    }

    suspend fun searchGalleries(keyword: String, page: Int = 1): Pair<List<Gallery>, Pagination> {
        val enc = URLEncoder.encode(keyword, "UTF-8")
        val searchUrl = if (page == 1) "$BASE_URL/search/keyword/$enc/"
            else "$BASE_URL/search/keyword/$enc/page/$page/"
        val doc = fetchPage(searchUrl) ?: return emptyList<Gallery>() to Pagination()
        val pagination = extractPagination(doc)
        val cacheKey = keyword.lowercase()
        if (page == 1 && pagination.lastPageNum > 1) {
            lastPageCache[cacheKey] = pagination.lastPageNum
        } else if (cacheKey in lastPageCache) {
            pagination.totalPages = lastPageCache[cacheKey]!!
        }
        return extractGalleries(doc) to pagination
    }

    suspend fun getPopularGalleries(): List<Gallery> {
        val doc = fetchPage(BASE_URL) ?: return emptyList()
        return extractGalleries(doc)
    }

    suspend fun getHomepageSections(): List<Pair<String, List<Gallery>>> {
        val doc = fetchPage(BASE_URL) ?: return emptyList()
        return parseHomepageSections(doc)
    }

    fun parseHomepageSections(doc: Document): List<Pair<String, List<Gallery>>> {
        val sections = mutableListOf<Pair<String, List<Gallery>>>()
        val titleDivs = doc.select("div#post_list_title")
        val listDivs = doc.select("div#display_area_image")
        for (i in 0 until minOf(titleDivs.size, listDivs.size)) {
            val title = titleDivs[i].ownText().trim()
            if (title.isEmpty()) continue
            val galleries = extractGalleriesFromList(listDivs[i].selectFirst("ul#image-list"))
            if (galleries.isNotEmpty()) sections.add(title to galleries)
        }
        return sections
    }

    private fun extractGalleriesFromList(imageList: org.jsoup.nodes.Element?): List<Gallery> {
        val galleries = mutableListOf<Gallery>()
        if (imageList == null) return galleries
        for (item in imageList.select("li")) {
            val gDiv = item.selectFirst("div.image-list-item") ?: continue
            val imgDiv = gDiv.selectFirst("div.image-list-item-image") ?: continue
            val link = imgDiv.selectFirst("a") ?: continue
            var href = link.attr("href")
            if (href.startsWith("/")) href = "$BASE_URL$href"
            val titleP = gDiv.selectFirst("p.image-list-item-title")
            val title = titleP?.text()?.trim() ?: href.trimEnd('/').substringAfterLast('/')
            val img = imgDiv.selectFirst("img")
            var thumb = img?.attr("src") ?: img?.attr("data-src") ?: img?.attr("data-lazy-src") ?: img?.attr("data-lazy") ?: ""
            when {
                thumb.startsWith("//") -> thumb = "https:$thumb"
                thumb.startsWith("/") -> thumb = "$BASE_URL$thumb"
            }
            if (href.contains("/image/")) galleries.add(Gallery(href, title, thumb))
        }
        return galleries
    }

    fun extractGalleries(doc: Document): List<Gallery> {
        val galleries = mutableListOf<Gallery>()
        val area = doc.selectFirst("div#display_area_image") ?: return galleries
        val imageList = area.selectFirst("ul#image-list") ?: return galleries
        for (item in imageList.select("li")) {
            val gDiv = item.selectFirst("div.image-list-item") ?: continue
            val imgDiv = gDiv.selectFirst("div.image-list-item-image") ?: continue
            val link = imgDiv.selectFirst("a") ?: continue
            var href = link.attr("href")
            if (href.startsWith("/")) href = "$BASE_URL$href"
            val titleP = gDiv.selectFirst("p.image-list-item-title")
            val title = titleP?.text()?.trim() ?: href.trimEnd('/').substringAfterLast('/')
            val img = imgDiv.selectFirst("img")
            var thumb = img?.attr("src") ?: img?.attr("data-src") ?: img?.attr("data-lazy-src") ?: img?.attr("data-lazy") ?: ""
            when {
                thumb.startsWith("//") -> thumb = "https:$thumb"
                thumb.startsWith("/") -> thumb = "$BASE_URL$thumb"
            }
            if (href.contains("/image/")) galleries.add(Gallery(href, title, thumb))
        }
        return galleries
    }

    fun extractPagination(doc: Document): Pagination {
        val nav = doc.selectFirst("div.wp-pagenavi") ?: return Pagination()
        val curr = nav.selectFirst("span.current")?.text()?.toIntOrNull() ?: 1
        var maxReg = 0
        for (a in nav.select("a")) {
            val t = a.text().trim()
            if (t.all { it.isDigit() }) maxReg = maxOf(maxReg, t.toIntOrNull() ?: 0)
        }
        val hasNext = nav.selectFirst("a.nextpostslink")?.attr("href")?.isNotBlank() == true
        val lastLink = nav.selectFirst("a.last")
        val lastPage = lastLink?.attr("href")?.let {
            Regex("/page/(\\d+)/").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: 0
        val total = if (lastPage > 1) lastPage else maxOf(maxReg, curr)
        return Pagination(curr, total, hasNext, lastPage)
    }

    private fun resolveUrl(url: String): String {
        return when {
            url.startsWith("//") -> "https:$url"
            url.startsWith("/") -> "$BASE_URL$url"
            else -> url
        }
    }

    suspend fun extractImageUrls(galleryUrl: String): List<String> {
        val doc = fetchPage(galleryUrl) ?: return emptyList()
        val urls = mutableListOf<String>()
        val videoExt = listOf(".mp4", ".webm", ".avi", ".mov", ".mkv", ".wmv", ".flv", ".m4v")
        for (overlay in doc.select("div.icon-overlay")) {
            val href = overlay.selectFirst("a[href]")?.attr("href") ?: continue
            val resolved = resolveUrl(href)
            if (resolved.contains("hentai-cosplay-xxx.com/upload/") && videoExt.none { resolved.contains(it, true) } && "p=160x200" !in resolved) {
                val clean = resolved.replace(" ", "%20")
                if (clean !in urls) urls.add(clean)
            }
        }
        if (urls.isEmpty()) {
            for (a in doc.select("a[data-modal-gallery-image-item]")) {
                val href = a.attr("href")
                val resolved = resolveUrl(href)
                if (resolved.contains("hentai-cosplay-xxx.com/upload/") && videoExt.none { resolved.contains(it, true) }) {
                    val clean = resolved.replace(" ", "%20")
                    if (clean !in urls) urls.add(clean)
                }
            }
        }
        return urls
    }

    fun extractGalleryId(url: String): String = url.trimEnd('/').substringAfterLast('/').ifEmpty { url.hashCode().toString() }

    suspend fun checkGalleryExists(url: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder().url(url).apply {
                    headers.forEach { (k, v) -> addHeader(k, v) }
                }.build()
                val resp = client.newCall(req).execute()
                resp.code != 404
            } catch (_: Exception) {
                true
            }
        }
    }

    fun extractKeywordTitle(url: String): String =
        extractGalleryId(url).replace('-', ' ').replace('_', ' ')
            .replaceFirstChar { it.uppercase() }

    suspend fun fetchTagsPage(page: Int): List<String> {
        val url = if (page == 1) "$BASE_URL/tag/" else "$BASE_URL/tag/page/$page/"
        val doc = fetchPage(url) ?: return emptyList()
        val tags = mutableListOf<String>()
        for (a in doc.select("a[href^=/search/tag/]")) {
            val text = a.text().trim()
            val name = text.replace(Regex("\\s*\\(\\d+\\)\\s*$"), "").trim()
            if (name.isNotEmpty()) tags.add(name)
        }
        return tags.distinct()
    }

    private val notFoundPatterns = listOf(
        "404 not found", "page not found", "no posts found",
        "nothing found", "sorry, no posts matched", "no results found",
        "not found</title>", "<title>404", "error 404",
        "no data found matching the criteria"
    )
}
