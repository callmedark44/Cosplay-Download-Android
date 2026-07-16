package org.remgodcatcher.cosplaydownloader.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.remgodcatcher.cosplaydownloader.data.scraper.CosplayScraper
import org.json.JSONArray
import org.json.JSONTokener
import java.io.File
import java.util.Locale

object TagRepository {

    private var allTags: List<String> = emptyList()
    private var loaded = false

    val isLoaded: Boolean get() = loaded
    val tagCount: Int get() = allTags.size

    fun getMatching(prefix: String, max: Int = 20): List<String> {
        if (prefix.isBlank()) return emptyList()
        val q = prefix.lowercase(Locale.ROOT)
        return allTags.filter { it.lowercase(Locale.ROOT).contains(q) }.take(max)
    }

    suspend fun load(context: Context) {
        if (loaded) return

        // 1. Try internal storage cache
        val cacheFile = File(context.filesDir, "tags_cache.json")
        if (cacheFile.exists()) {
            try {
                val text = cacheFile.readText()
                val arr = JSONArray(JSONTokener(text))
                allTags = (0 until arr.length()).map { arr.getString(it) }
                loaded = true
                return
            } catch (_: Exception) {}
        }

        // 2. Try assets
        try {
            val text = context.assets.open("tags.json").bufferedReader().readText()
            val arr = JSONArray(JSONTokener(text))
            allTags = (0 until arr.length()).map { arr.getString(it) }
            loaded = true
            saveCache(context)
            return
        } catch (_: Exception) {}

        // 3. Scrape from site (first 20 pages initially)
        loadFromScraper(context)
    }

    private suspend fun loadFromScraper(context: Context) {
        val seen = mutableSetOf<String>()
        try {
            val pages = (1..20).toList()
            val results = coroutineScope {
                pages.map { page ->
                    async(Dispatchers.IO) { CosplayScraper.fetchTagsPage(page) }
                }.awaitAll()
            }
            for (tags in results) {
                seen.addAll(tags)
            }
        } catch (_: Exception) {}

        if (seen.isNotEmpty()) {
            allTags = seen.toList().sorted()
            loaded = true
            saveCache(context)
        }
    }

    suspend fun refreshAll(context: Context) {
        loaded = false
        allTags = emptyList()
        loadFromScraperFull(context)
    }

    private suspend fun loadFromScraperFull(context: Context) {
        val seen = mutableSetOf<String>()
        val totalPages = 1192
        val batchSize = 50

        for (start in 1..totalPages step batchSize) {
            val end = minOf(start + batchSize - 1, totalPages)
            try {
                val results = coroutineScope {
                    (start..end).map { page ->
                        async(Dispatchers.IO) { CosplayScraper.fetchTagsPage(page) }
                    }.awaitAll()
                }
                for (tags in results) {
                    seen.addAll(tags)
                }
            } catch (_: Exception) {}
        }

        allTags = seen.toList().sorted()
        loaded = true
        saveCache(context)
    }

    private fun saveCache(context: Context) {
        try {
            val arr = JSONArray(allTags)
            val cacheFile = File(context.filesDir, "tags_cache.json")
            cacheFile.writeText(arr.toString())
        } catch (_: Exception) {}
    }
}
