package org.remgodcatcher.cosplaydownloader.data.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.remgodcatcher.cosplaydownloader.data.db.AppDatabase
import org.remgodcatcher.cosplaydownloader.data.db.DownloadedUrl
import org.remgodcatcher.cosplaydownloader.data.hash.ImageHasher
import org.remgodcatcher.cosplaydownloader.data.model.DownloadProgress
import org.remgodcatcher.cosplaydownloader.data.model.DownloadStatus
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.FileReader
import java.io.FileWriter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONArray
import org.json.JSONObject

object DownloadManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _downloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadProgress>> = _downloads.asStateFlow()

    private val _downloadedUrlsFlow = MutableStateFlow<Map<String, Int>>(emptyMap())
    val downloadedUrls: StateFlow<Map<String, Int>> = _downloadedUrlsFlow.asStateFlow()

    private val folderCounter = AtomicInteger(1)
    private val mutex = Mutex()
    private var context: Context? = null
    private var baseDir: File? = null
    private var phashFile: File? = null
    private var downloadedUrlFile: File? = null
    private var db: AppDatabase? = null
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val _imageHashes = mutableMapOf<String, String>()
    private val _downloadedUrls = ConcurrentHashMap<String, Int>()

    private val isAtLeastR: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    private val downloadThrottle = Semaphore(10)
    private val galleryThrottle = Semaphore(3)

    fun init(context: Context) {
        this.context = context
        db = AppDatabase.getInstance(context)

        if (!isAtLeastR) {
            baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val cosplayDir = File(baseDir, "cosplay")
            cosplayDir.mkdirs()
            val existing = cosplayDir.listFiles()
                ?.filter { it.name.all { c -> c.isDigit() } }
                ?.mapNotNull { it.name.toIntOrNull() }
            if (!existing.isNullOrEmpty()) folderCounter.set(existing.max() + 1)
        } else {
            val projection = arrayOf(MediaStore.Downloads.RELATIVE_PATH)
            val cursor = context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                arrayOf("Download/cosplay/%"),
                null
            )
            cursor?.use {
                val nums = mutableListOf<Int>()
                while (it.moveToNext()) {
                    val path = it.getString(0) ?: continue
                    path.trimEnd('/').split('/').lastOrNull()?.toIntOrNull()?.let { n -> nums.add(n) }
                }
                if (nums.isNotEmpty()) folderCounter.set(nums.max() + 1)
            }
        }

        val dir = if (!isAtLeastR) {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "cosplay")
        } else {
            context.filesDir
        }
        phashFile = File(dir, "phashes.json")
        downloadedUrlFile = File(dir, "downloaded.json")
        loadPhashes()
        loadDownloadedUrls()

        scope.launch {
            loadExistingData()
            cleanupAndRenumberFolders()
        }
    }

    private suspend fun cleanupAndRenumberFolders() {
        if (!isAtLeastR) {
            val cosplayDir = File(baseDir, "cosplay")
            if (!cosplayDir.exists()) return

            val folders = cosplayDir.listFiles()
                ?.filter { it.isDirectory && it.name.all { c -> c.isDigit() } }
                ?.sortedBy { it.name.toInt() }
                ?: return

            val oldToNew = mutableMapOf<Int, Int>()
            var newNum = 1
            for (folder in folders) {
                val oldNum = folder.name.toInt()
                folder.listFiles()?.filter { it.isFile && it.name.endsWith(".tmp") }?.forEach { tmp ->
                    val finalName = tmp.name.removeSuffix(".tmp")
                    tmp.renameTo(File(tmp.parent, finalName))
                }
                val files = folder.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: emptyList()
                val hasImages = files.any { it.length() > 0L }
                if (!hasImages) {
                    folder.deleteRecursively()
                    val keysToRemove = _downloadedUrls.filter { it.value == oldNum }.keys
                    for (key in keysToRemove) _downloadedUrls.remove(key)
                } else {
                    if (oldNum != newNum) {
                        val newDir = File(cosplayDir, newNum.toString())
                        folder.renameTo(newDir)
                        oldToNew[oldNum] = newNum
                    } else {
                        oldToNew[oldNum] = newNum
                    }
                    newNum++
                }
            }

            if (oldToNew.any { it.key != it.value }) {
                for ((url, oldFolder) in _downloadedUrls.toList()) {
                    val newFolder = oldToNew[oldFolder]
                    if (newFolder != null && newFolder != oldFolder) {
                        _downloadedUrls[url] = newFolder
                    }
                }
                _downloadedUrlsFlow.value = _downloadedUrls.toMap()
                saveDownloadedUrls()
            }

            val remaining = cosplayDir.listFiles()
                ?.filter { it.isDirectory && it.name.all { c -> c.isDigit() } }
                ?.mapNotNull { it.name.toIntOrNull() }
            if (!remaining.isNullOrEmpty()) folderCounter.set(remaining.max() + 1)
            else folderCounter.set(1)
        }
    }

    private fun loadPhashes() {
        val file = phashFile ?: return
        if (!file.exists()) return
        try {
            val text = StringBuilder()
            BufferedReader(FileReader(file)).use { reader ->
                var line: String? = reader.readLine()
                while (line != null) { text.append(line); line = reader.readLine() }
            }
            val json = JSONObject(text.toString())
            for (key in json.keys()) _imageHashes[key] = json.getString(key)
        } catch (_: Exception) {}
    }

    private fun savePhashes() {
        val file = phashFile ?: return
        try {
            val json = JSONObject(_imageHashes.toMap())
            FileWriter(file).use { it.write(json.toString(2)) }
        } catch (_: Exception) {}
    }

    private fun loadDownloadedUrls() {
        val file = downloadedUrlFile ?: return
        if (!file.exists()) return
        try {
            val text = StringBuilder()
            BufferedReader(FileReader(file)).use { reader ->
                var line: String? = reader.readLine()
                while (line != null) { text.append(line); line = reader.readLine() }
            }
            val json = JSONObject(text.toString())
            for (key in json.keys()) _downloadedUrls[key] = json.getInt(key)
            _downloadedUrlsFlow.value = _downloadedUrls.toMap()
        } catch (_: Exception) {}
    }

    private fun saveDownloadedUrls() {
        val file = downloadedUrlFile ?: return
        try {
            val json = JSONObject(_downloadedUrls.toMap())
            FileWriter(file).use { it.write(json.toString(2)) }
        } catch (_: Exception) {}
    }

    private suspend fun loadExistingData() {
        db?.let { database ->
            val urls = database.downloadedUrlDao().getAll()
            for (url in urls) _downloadedUrls.putIfAbsent(url, 0)
            _downloadedUrlsFlow.value = _downloadedUrls.toMap()
        }
    }

    fun isDownloaded(url: String): Boolean = _downloadedUrls.containsKey(url)

    fun getDownloadFolder(url: String): Int? = _downloadedUrls[url]

    suspend fun downloadGallery(
        galleryUrl: String,
        title: String,
        imageUrls: List<String>,
        keyword: String? = null
    ) {
        val galleryId = galleryUrl.hashCode().toString()
        if (activeJobs.containsKey(galleryId)) return

        val progress = DownloadProgress(
            galleryId = galleryId,
            title = title,
            total = imageUrls.size,
            status = DownloadStatus.DOWNLOADING
        )
        _downloads.value = _downloads.value + (galleryId to progress)

        val job = scope.async {
            galleryThrottle.acquire()
            try {
                val folderNum = folderCounter.getAndIncrement()
                val subPath = if (keyword != null) "cosplay/$keyword/$folderNum" else "cosplay/$folderNum"

                if (!isAtLeastR) {
                    downloadToFile(galleryId, subPath, imageUrls, progress, galleryUrl, folderNum)
                } else {
                    downloadToMediaStore(galleryId, subPath, imageUrls, progress, galleryUrl, folderNum)
                }
            } catch (e: Exception) {
                _downloads.value = _downloads.value.toMutableMap().also {
                    it[galleryId] = it[galleryId]?.copy(status = DownloadStatus.ERROR) ?: progress
                }
            } finally {
                galleryThrottle.release()
            }
        }

        activeJobs[galleryId] = job
        job.invokeOnCompletion { activeJobs.remove(galleryId) }
        context?.startService(Intent(context, DownloadService::class.java))
    }

    private suspend fun downloadToFile(
        galleryId: String, subPath: String, imageUrls: List<String>,
        progress: DownloadProgress, galleryUrl: String, folderNum: Int
    ) {
        val destDir = File(baseDir, subPath)
        destDir.mkdirs()

        val tempFiles = mutableListOf<File>()
        val fileMutex = Mutex()

        coroutineScope {
            imageUrls.mapIndexed { idx, imgUrl ->
                async(Dispatchers.IO) {
                    downloadThrottle.acquire()
                    try {
                        if (!activeJobs.containsKey(galleryId)) return@async
                        val file = downloadImageFile(imgUrl, destDir, idx + 1)
                        if (file != null) {
                            fileMutex.withLock {
                                tempFiles.add(file)
                                updateCompleted(galleryId, progress, tempFiles.size)
                            }
                        }
                    } finally {
                        downloadThrottle.release()
                    }
                }
            }
        }

        if (!activeJobs.containsKey(galleryId)) {
            destDir.deleteRecursively()
            updateStatus(galleryId, progress, DownloadStatus.CANCELLED, tempFiles.size)
            return
        }

        val skipped = deduplicateFiles(tempFiles)
        finishDownload(galleryUrl, galleryId, progress, folderNum, tempFiles.size - skipped, skipped)
    }

    private suspend fun downloadToMediaStore(
        galleryId: String, subPath: String, imageUrls: List<String>,
        progress: DownloadProgress, galleryUrl: String, folderNum: Int
    ) {
        val ctx = context ?: return
        val relPath = "Download/$subPath/"
        val savedUris = mutableListOf<Pair<Uri, String>>()
        val urisMutex = Mutex()

        coroutineScope {
            imageUrls.mapIndexed { idx, imgUrl ->
                async(Dispatchers.IO) {
                    downloadThrottle.acquire()
                    try {
                        if (!activeJobs.containsKey(galleryId)) return@async

                        val filename = imgUrl.substringAfterLast('/').substringBefore('?')
                            .let { if (it.isBlank() || '.' !in it) "image_%04d.jpg".format(idx + 1) else it }
                        val mime = if (filename.endsWith(".webp")) "image/webp" else "image/jpeg"

                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, filename)
                            put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                            put(MediaStore.Downloads.MIME_TYPE, mime)
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }

                        var downloadOk = false
                        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            val req = Request.Builder().url(imgUrl.replace(" ", "%20"))
                                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:147.0) Gecko/20100101 Firefox/147.0")
                                .addHeader("Referer", "https://hentai-cosplay-xxx.com/")
                                .build()
                            try {
                                val resp = client.newCall(req).execute()
                                if (resp.isSuccessful) {
                                    ctx.contentResolver.openOutputStream(uri)?.use { output ->
                                        resp.body?.byteStream()?.use { input -> input.copyTo(output) }
                                    }
                                    val pending = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                                    ctx.contentResolver.update(uri, pending, null, null)
                                    urisMutex.withLock { savedUris.add(uri to imgUrl) }
                                    downloadOk = true
                                } else {
                                    ctx.contentResolver.delete(uri, null, null)
                                }
                            } catch (_: Exception) {
                                ctx.contentResolver.delete(uri, null, null)
                            }
                        }
                        if (downloadOk) {
                            urisMutex.withLock { updateCompleted(galleryId, progress, savedUris.size) }
                        }
                    } finally {
                        downloadThrottle.release()
                    }
                }
            }
        }

        if (!activeJobs.containsKey(galleryId)) {
            deleteMediaStoreFolder(ctx, relPath)
            updateStatus(galleryId, progress, DownloadStatus.CANCELLED, savedUris.size)
            return
        }

        val skipped = deduplicateUris(ctx, savedUris)
        finishDownload(galleryUrl, galleryId, progress, folderNum, savedUris.size - skipped, skipped)
    }

    private suspend fun deduplicateFiles(files: List<File>): Int {
        var skipped = 0
        for (file in files) {
            if (file.length() == 0L) { file.delete(); skipped++; continue }
            val hash = ImageHasher.phash(file.absolutePath)
            if (hash != null) {
                mutex.withLock {
                    if (_imageHashes.containsKey(hash)) {
                        file.delete(); skipped++
                    } else {
                        _imageHashes[hash] = file.absolutePath
                        savePhashes()
                    }
                }
            }
        }
        return skipped
    }

    private suspend fun deduplicateUris(ctx: Context, uris: List<Pair<Uri, String>>): Int {
        var skipped = 0
        for ((uri, _) in uris) {
            val hash = ImageHasher.phash(ctx, uri)
            if (hash != null) {
                mutex.withLock {
                    if (_imageHashes.containsKey(hash)) {
                        ctx.contentResolver.delete(uri, null, null); skipped++
                    } else {
                        _imageHashes[hash] = uri.toString()
                        savePhashes()
                    }
                }
            } else {
                ctx.contentResolver.delete(uri, null, null); skipped++
            }
        }
        return skipped
    }

    private fun deleteMediaStoreFolder(ctx: Context, relPath: String) {
        ctx.contentResolver.delete(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
            arrayOf("$relPath%")
        )
    }

    private suspend fun downloadImageFile(imgUrl: String, destDir: File, index: Int): File? {
        val filename = imgUrl.substringAfterLast('/').substringBefore('?')
            .let { if (it.isBlank() || '.' !in it) "image_%04d.jpg".format(index) else it }
        val tempFile = File(destDir, "$filename.tmp")
        val urlsToTry = if (imgUrl.startsWith("https://"))
            listOf(imgUrl, imgUrl.replace("https://", "http://"))
        else listOf(imgUrl)

        for (attempt in 1..3) {
            for (url in urlsToTry) {
                try {
                    val req = Request.Builder().url(url.replace(" ", "%20"))
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:147.0) Gecko/20100101 Firefox/147.0")
                        .addHeader("Referer", "https://hentai-cosplay-xxx.com/")
                        .build()
                    val resp = client.newCall(req).execute()
                    if (!resp.isSuccessful) continue
                    resp.body?.byteStream()?.use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (tempFile.length() == 0L) { tempFile.delete(); return null }
                    val finalFile = File(destDir, filename)
                    tempFile.renameTo(finalFile)
                    return finalFile
                } catch (_: Exception) {
                    tempFile.delete()
                }
            }
            if (attempt < 3) delay(2000L)
        }
        return null
    }

    private suspend fun finishDownload(
        galleryUrl: String, galleryId: String, progress: DownloadProgress,
        folderNum: Int, finalCount: Int, duplicatesSkipped: Int = 0
    ) {
        _downloadedUrls[galleryUrl] = folderNum
        _downloadedUrlsFlow.value = _downloadedUrls.toMap()
        saveDownloadedUrls()
        db?.downloadedUrlDao()?.insert(DownloadedUrl(galleryUrl))
        _downloads.value = _downloads.value.toMutableMap().also {
            it[galleryId] = it[galleryId]?.copy(
                status = DownloadStatus.COMPLETED,
                completed = finalCount,
                folderNum = folderNum,
                duplicatesSkipped = duplicatesSkipped
            ) ?: progress
        }
        delay(3000L)
        dismissDownload(galleryId)
    }

    private fun updateCompleted(galleryId: String, progress: DownloadProgress, completed: Int) {
        _downloads.value = _downloads.value.toMutableMap().also {
            it[galleryId] = it[galleryId]?.copy(completed = completed) ?: progress
        }
    }

    private fun updateStatus(
        galleryId: String, progress: DownloadProgress,
        status: DownloadStatus, completed: Int
    ) {
        _downloads.value = _downloads.value.toMutableMap().also {
            it[galleryId] = it[galleryId]?.copy(status = status, completed = completed) ?: progress
        }
    }

    fun cancelDownload(galleryId: String) {
        activeJobs.remove(galleryId)?.cancel()
        _downloads.value = _downloads.value.toMutableMap().also {
            it[galleryId] = it[galleryId]?.copy(status = DownloadStatus.CANCELLED) ?: return
        }
    }

    fun dismissDownload(galleryId: String) {
        _downloads.value = _downloads.value.toMutableMap().also { it.remove(galleryId) }
    }

    fun clearPhashes() {
        _imageHashes.clear()
        phashFile?.delete()
    }

    fun clearDownloadedUrls() {
        _downloadedUrls.clear()
        _downloadedUrlsFlow.value = emptyMap()
        downloadedUrlFile?.delete()
        scope.launch {
            db?.downloadedUrlDao()?.let { dao ->
                for (url in dao.getAll()) dao.delete(url)
            }
        }
    }
}
