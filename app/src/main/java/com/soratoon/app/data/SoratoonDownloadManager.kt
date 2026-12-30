package com.soratoon.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lagradost.cloudstream3.USER_AGENT
import com.soratoon.app.ui.StreamOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.URL
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
data class DownloadItem(
    val id: String,
    val title: String,
    val qualityLabel: String,
    val quality: Int = 0,
    val url: String,
    val posterUrl: String? = null,
    val filePath: String,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object SoratoonDownloadManager {

    private const val DIRECT_THREADS = 4
    private const val HLS_THREADS = 12
    private const val MIN_PARALLEL_SIZE = 2L * 1024L * 1024L // 2 MB

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private lateinit var appContext: Context
    private lateinit var metaFile: File
    private lateinit var downloadDir: File

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    private val okHttp: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .dns(CloudflareDns)
            .connectionPool(ConnectionPool(24, 2, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        metaFile = File(appContext.filesDir, "soratoon_downloads.json")
        val baseExt = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appContext.filesDir
        downloadDir = File(baseExt, "SORATOON").apply { mkdirs() }
        loadSavedDownloads()
    }

    private fun loadSavedDownloads() {
        if (!metaFile.exists()) return
        runCatching {
            val loaded = json.decodeFromString<List<DownloadItem>>(metaFile.readText())
            _downloads.value = loaded.map { item ->
                if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED) {
                    item.copy(status = DownloadStatus.FAILED, speedBytesPerSec = 0L, error = "Interrupted")
                } else {
                    item
                }
            }
            persist()
        }
    }

    @Synchronized
    private fun persist() {
        if (!::metaFile.isInitialized) return
        runCatching {
            metaFile.writeText(json.encodeToString(_downloads.value))
        }
    }

    private fun updateItem(id: String, transform: (DownloadItem) -> DownloadItem) {
        _downloads.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    fun enqueueDownload(
        title: String,
        stream: StreamOption,
        posterUrl: String? = null
    ): DownloadItem {
        val id = UUID.randomUUID().toString()
        val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(60).ifBlank { "video" }
        val isHls = isHlsUrl(stream.url)
        val ext = if (isHls) "ts" else "mp4"
        val fileName = "${safeName}_${stream.quality}p_${id.take(6)}.$ext"
        val fallbackFile = File(downloadDir, fileName)

        val item = DownloadItem(
            id = id,
            title = title,
            qualityLabel = if (stream.quality > 0) "${stream.quality}p" else stream.label,
            quality = stream.quality,
            url = stream.url,
            posterUrl = posterUrl,
            filePath = fallbackFile.absolutePath,
            status = DownloadStatus.QUEUED
        )

        _downloads.value = listOf(item) + _downloads.value
        persist()

        if (::appContext.isInitialized) {
            DownloadForegroundService.start(appContext)
        }

        val job = scope.launch {
            runDownload(item, stream, fileName, fallbackFile)
        }
        activeJobs[id] = job
        return item
    }

    fun cancelDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null) {
            deleteTargetPath(item.filePath)
            updateItem(id) {
                it.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0L)
            }
            persist()
        }
    }

    fun cancelAllDownloads() {
        val activeIds = _downloads.value
            .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
            .map { it.id }
        activeIds.forEach { cancelDownload(it) }
    }

    private fun isMpdUrl(url: String): Boolean {
        return url.substringBefore('?').endsWith(".mpd", ignoreCase = true)
    }

    private fun resolveMpdBaseUrl(stream: StreamOption): String? {
        if (!isMpdUrl(stream.url)) return null
        return runCatching {
            val req = buildRequest(stream.url, stream)
            val xml = okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return null
            if (xml.contains("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed", ignoreCase = true)) {
                return null // Widevine DRM protected
            }
            val baseMatches = Regex("""<BaseURL[^>]*>([^<]+)</BaseURL>""", RegexOption.IGNORE_CASE)
                .findAll(xml)
                .map { it.groupValues[1].trim() }
                .filter { it.isNotBlank() && !it.endsWith(".mpd", ignoreCase = true) }
                .toList()
            val candidate = baseMatches.firstOrNull { it.contains(".mp4", ignoreCase = true) || it.startsWith("http") }
                ?: baseMatches.firstOrNull()
                ?: return null
            java.net.URI(stream.url).resolve(candidate).toString()
        }.getOrNull()
    }

    fun probeFileSizeBytes(stream: StreamOption): Long {
        if (isHlsUrl(stream.url)) return -1L
        val targetUrl = if (isMpdUrl(stream.url)) resolveMpdBaseUrl(stream) ?: return -1L else stream.url
        val client = okHttp.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        // 1. Try fast HEAD first
        val headSize = runCatching {
            val req = buildRequest(targetUrl, stream).newBuilder().head().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.header("Content-Length")?.toLongOrNull() ?: -1L else -1L
            }
        }.getOrDefault(-1L)
        if (headSize > 0L) return headSize

        // 2. Fallback: GET Range bytes=0-0 (MovieBox/aoneroom CDNs often block HEAD or omit Content-Length)
        return runCatching {
            val req = buildRequest(targetUrl, stream, "bytes=0-0")
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use -1L
                val cr = resp.header("Content-Range") // e.g. "bytes 0-0/123456789"
                val fromRange = cr?.substringAfter('/', "")?.trim()?.toLongOrNull()
                fromRange ?: resp.header("Content-Length")?.toLongOrNull() ?: -1L
            }
        }.getOrDefault(-1L)
    }

    fun deleteDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null) {
            deleteTargetPath(item.filePath)
        }
        _downloads.value = _downloads.value.filterNot { it.id == id }
        persist()
    }

    private fun deleteTargetPath(path: String) {
        runCatching {
            if (path.startsWith("content://") && ::appContext.isInitialized) {
                appContext.contentResolver.delete(Uri.parse(path), null, null)
            } else {
                File(path).delete()
            }
        }
    }

    private fun buildRequest(url: String, stream: StreamOption, rangeHeader: String? = null): Request {
        val builder = Request.Builder().url(url)
        builder.header("User-Agent", USER_AGENT)
        var hasOrigin = false
        if (!stream.referer.isNullOrBlank()) {
            builder.header("Referer", stream.referer)
        }
        stream.headers.forEach { (k, v) ->
            if (!k.equals("Range", ignoreCase = true) && v.isNotBlank()) {
                if (k.equals("Origin", ignoreCase = true)) hasOrigin = true
                builder.header(k, v)
            }
        }
        if (!hasOrigin && !stream.referer.isNullOrBlank()) {
            runCatching {
                val u = java.net.URI(stream.referer)
                if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) {
                    builder.header("Origin", "${u.scheme}://${u.host}")
                }
            }
        }
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader)
        }
        return builder.build()
    }

    private fun isHlsUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains("m3u8")
    }

    private fun createPendingGalleryUri(fileName: String, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !::appContext.isInitialized) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SORATOON")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            appContext.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull()
    }

    private fun finalizePendingGalleryUri(uri: Uri) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !::appContext.isInitialized) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            appContext.contentResolver.update(uri, values, null, null)
        }
    }

    private fun deletePendingGalleryUri(uri: Uri?) {
        if (uri == null || !::appContext.isInitialized) return
        runCatching { appContext.contentResolver.delete(uri, null, null) }
    }

    private suspend fun runDownload(
        item: DownloadItem,
        rawStream: StreamOption,
        fileName: String,
        fallbackFile: File
    ) {
        updateItem(item.id) { it.copy(status = DownloadStatus.DOWNLOADING, error = null) }
        val stream = if (isMpdUrl(rawStream.url)) {
            val resolved = resolveMpdBaseUrl(rawStream)
                ?: throw IllegalStateException("Protected/segmented DASH stream cannot be downloaded")
            rawStream.copy(url = resolved, isDash = false)
        } else {
            rawStream
        }
        val isHls = isHlsUrl(stream.url)
        val mimeType = if (isHls) "video/mp2ts" else "video/mp4"

        // On Android 10+, stream directly into MediaStore pending URI (0-second finalization!)
        var pendingUri: Uri? = createPendingGalleryUri(fileName, mimeType)
        if (pendingUri != null) {
            updateItem(item.id) { it.copy(filePath = pendingUri.toString()) }
        }

        try {
            val finalSize: Long
            val finalPath: String

            if (pendingUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = appContext.contentResolver
                if (isHls) {
                    finalSize = resolver.openOutputStream(pendingUri)?.use { os ->
                        downloadHlsDirectToStream(item.id, stream, os)
                    } ?: error("Unable to open Gallery stream")
                } else {
                    // Download to local app file first so multi-threaded writes never deadlock MediaStore FUSE
                    fallbackFile.parentFile?.mkdirs()
                    finalSize = RandomAccessFile(fallbackFile, "rw").use { raf ->
                        raf.channel.use { channel ->
                            downloadDirectToChannel(item.id, stream, channel)
                        }
                    }
                    updateItem(item.id) { it.copy(speedBytesPerSec = -1L) } // "Saving..."
                    resolver.openOutputStream(pendingUri)?.use { os ->
                        FileInputStream(fallbackFile).use { fis ->
                            val buf = ByteArray(256 * 1024)
                            while (true) {
                                val r = fis.read(buf)
                                if (r == -1) break
                                os.write(buf, 0, r)
                            }
                            os.flush()
                        }
                    } ?: error("Unable to open Gallery stream")
                    runCatching { fallbackFile.delete() }
                }
                finalizePendingGalleryUri(pendingUri)
                finalPath = pendingUri.toString()
            } else {
                // Legacy Android 7-9: download to Movies/SORATOON directly and scan
                @Suppress("DEPRECATION")
                val targetFile = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "SORATOON"
                    ).apply { mkdirs() }.let { File(it, fileName) }
                } else {
                    fallbackFile.apply { parentFile?.mkdirs() }
                }

                if (isHls) {
                    finalSize = FileOutputStream(targetFile).use { fos ->
                        downloadHlsDirectToStream(item.id, stream, fos)
                    }
                } else {
                    finalSize = RandomAccessFile(targetFile, "rw").use { raf ->
                        raf.channel.use { channel ->
                            downloadDirectToChannel(item.id, stream, channel)
                        }
                    }
                }

                if (::appContext.isInitialized) {
                    MediaScannerConnection.scanFile(
                        appContext,
                        arrayOf(targetFile.absolutePath),
                        arrayOf(mimeType),
                        null
                    )
                }
                finalPath = targetFile.absolutePath
            }

            updateItem(item.id) {
                it.copy(
                    filePath = finalPath,
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = finalSize,
                    totalBytes = finalSize,
                    speedBytesPerSec = 0L
                )
            }
            persist()
        } catch (ce: CancellationException) {
            deletePendingGalleryUri(pendingUri)
            runCatching { fallbackFile.delete() }
            throw ce
        } catch (t: Throwable) {
            deletePendingGalleryUri(pendingUri)
            runCatching { fallbackFile.delete() }
            updateItem(item.id) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    speedBytesPerSec = 0L,
                    error = t.message ?: "Download failed"
                )
            }
            persist()
        } finally {
            activeJobs.remove(item.id)
        }
    }

    private suspend fun downloadDirectToChannel(
        id: String,
        stream: StreamOption,
        channel: FileChannel
    ): Long {
        var totalSize = -1L
        var supportsRanges = false
        runCatching {
            val headReq = buildRequest(stream.url, stream).newBuilder().head().build()
            okHttp.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    totalSize = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    supportsRanges = resp.header("Accept-Ranges").equals("bytes", ignoreCase = true)
                }
            }
        }

        if (supportsRanges && totalSize >= MIN_PARALLEL_SIZE) {
            val parallelOk = runCatching {
                downloadParallelRangesToChannel(id, stream, channel, totalSize)
                true
            }.getOrElse { err ->
                if (err is CancellationException) throw err
                false
            }
            if (parallelOk) return totalSize
            // Reset channel and fall back to single-stream download if CDN throttled parallel range requests
            channel.truncate(0L)
        }
        return downloadSingleStreamToChannel(id, stream, channel, totalSize)
    }

    private suspend fun downloadParallelRangesToChannel(
        id: String,
        stream: StreamOption,
        channel: FileChannel,
        totalSize: Long
    ) = coroutineScope {
        val downloaded = AtomicLong(0L)
        val lastBytes = AtomicLong(0L)
        val lastTime = AtomicLong(System.currentTimeMillis())

        val chunkSize = totalSize / DIRECT_THREADS
        val jobs = (0 until DIRECT_THREADS).map { partIndex ->
            val start = partIndex * chunkSize
            val end = if (partIndex == DIRECT_THREADS - 1) totalSize - 1 else (start + chunkSize - 1)
            async(Dispatchers.IO) {
                var offset = start
                var attempts = 0
                while (offset <= end && isActive) {
                    try {
                        val req = buildRequest(stream.url, stream, "bytes=$offset-$end")
                        okHttp.newCall(req).execute().use { resp ->
                            if (resp.code != 206) {
                                error("HTTP ${resp.code} on range part $partIndex")
                            }
                            val body = resp.body ?: error("Empty body")
                            body.byteStream().use { input ->
                                val buffer = ByteArray(128 * 1024)
                                while (offset <= end && isActive) {
                                    val maxToRead = minOf(buffer.size.toLong(), end - offset + 1L).toInt()
                                    val read = input.read(buffer, 0, maxToRead)
                                    if (read == -1) break
                                    if (read == 0) continue
                                    val bb = ByteBuffer.wrap(buffer, 0, read)
                                    while (bb.hasRemaining()) {
                                        val written = channel.write(bb, offset)
                                        if (written <= 0) error("Zero bytes written to disk")
                                        offset += written
                                    }
                                    val totalNow = downloaded.addAndGet(read.toLong())
                                    maybeReportProgress(id, totalNow, totalSize, lastBytes, lastTime)
                                    attempts = 0
                                }
                            }
                        }
                        if (offset <= end) {
                            attempts++
                            if (attempts >= 4) error("Incomplete range part $partIndex")
                            delay(800L * attempts)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        attempts++
                        if (attempts >= 4) throw t
                        delay(800L * attempts)
                    }
                }
            }
        }
        jobs.awaitAll()
    }

    private fun downloadSingleStreamToChannel(
        id: String,
        stream: StreamOption,
        channel: FileChannel,
        knownTotal: Long
    ): Long {
        var offset = 0L
        var attempts = 0
        var total = knownTotal
        val lastBytes = AtomicLong(0L)
        val lastTime = AtomicLong(System.currentTimeMillis())

        while (true) {
            try {
                val range = if (offset > 0L) "bytes=$offset-" else null
                val req = buildRequest(stream.url, stream, range)
                okHttp.newCall(req).execute().use { resp ->
                    if (offset > 0L && resp.code == 200) {
                        offset = 0L
                        channel.truncate(0L)
                    } else if (!resp.isSuccessful && resp.code != 206) {
                        error("HTTP ${resp.code}")
                    }
                    val body = resp.body ?: error("Empty body")
                    if (offset == 0L) {
                        total = body.contentLength().takeIf { it > 0 } ?: total
                    }
                    body.byteStream().use { input ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read == 0) continue
                            val bb = ByteBuffer.wrap(buffer, 0, read)
                            while (bb.hasRemaining()) {
                                val written = channel.write(bb, offset)
                                if (written <= 0) error("Zero bytes written")
                                offset += written
                            }
                            maybeReportProgress(id, offset, total.coerceAtLeast(0L), lastBytes, lastTime)
                            attempts = 0
                        }
                    }
                }
                return offset
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                attempts++
                if (attempts >= 4) throw t
                Thread.sleep(1000L * attempts)
            }
        }
    }

    private data class HlsSegment(
        val url: String,
        val keyUrl: String? = null,
        val ivHex: String? = null,
        val seq: Int = 0
    )

    private suspend fun downloadHlsDirectToStream(
        id: String,
        stream: StreamOption,
        outputStream: OutputStream
    ): Long = coroutineScope {
        val playlistUrl = resolveMediaPlaylistUrl(stream.url, stream)
        val playlistText = fetchText(playlistUrl, stream)
        val segments = parseMediaPlaylist(playlistUrl, playlistText)
        if (segments.isEmpty()) error("No HLS segments found")

        val semaphore = Semaphore(HLS_THREADS)
        val windowSemaphore = Semaphore(HLS_THREADS * 2)
        val completedCount = AtomicLong(0L)
        val totalBytes = AtomicLong(0L)
        val lastBytes = AtomicLong(0L)
        val lastTime = AtomicLong(System.currentTimeMillis())
        val keyCache = ConcurrentHashMap<String, ByteArray>()
        val readyBuffers = ConcurrentHashMap<Int, ByteArray>()

        // Writer coroutine writes segments in exact order directly to MediaStore OutputStream
        val writerJob = async(Dispatchers.IO) {
            val bos = BufferedOutputStream(outputStream, 256 * 1024)
            var nextIdx = 0
            while (nextIdx < segments.size && isActive) {
                val bytes = readyBuffers.remove(nextIdx)
                if (bytes != null) {
                    bos.write(bytes)
                    windowSemaphore.release()
                    nextIdx++
                } else {
                    delay(10L)
                }
            }
            bos.flush()
        }

        // Acquire window permits strictly in segment order BEFORE launching each fetch so writerJob never deadlocks
        val fetchJobs = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()
        for (idx in segments.indices) {
            windowSemaphore.acquire()
            val seg = segments[idx]
            fetchJobs += async(Dispatchers.IO) {
                try {
                    semaphore.withPermit {
                        val rawBytes = fetchBytes(seg.url, stream)
                        val finalBytes = if (seg.keyUrl != null) {
                            val keyBytes = keyCache[seg.keyUrl] ?: fetchBytes(seg.keyUrl, stream).also {
                                keyCache.putIfAbsent(seg.keyUrl, it)
                            }
                            decryptAes128(rawBytes, keyBytes, seg.ivHex, seg.seq)
                        } else {
                            rawBytes
                        }
                        readyBuffers[idx] = finalBytes
                        val bytesNow = totalBytes.addAndGet(finalBytes.size.toLong())
                        val doneCount = completedCount.incrementAndGet()
                        val estimatedTotal = ((bytesNow.toDouble() / doneCount.toDouble()) * segments.size).toLong()
                        maybeReportProgress(id, bytesNow, estimatedTotal, lastBytes, lastTime)
                    }
                } catch (t: Throwable) {
                    windowSemaphore.release()
                    throw t
                }
            }
        }

        fetchJobs.awaitAll()
        writerJob.await()
        totalBytes.get()
    }

    private fun resolveMediaPlaylistUrl(masterUrl: String, stream: StreamOption): String {
        val text = fetchText(masterUrl, stream)
        if (!text.contains("#EXT-X-STREAM-INF")) return masterUrl

        var bestUrl: String? = null
        var bestScore = -1L
        val lines = text.lines()
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                val resH = Regex("RESOLUTION=\\d+x(\\d+)").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val nextUrl = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }?.trim()
                if (nextUrl != null) {
                    val targetHeight = stream.quality
                    val score = if (targetHeight > 0 && resH == targetHeight) {
                        Long.MAX_VALUE / 2 + bw
                    } else {
                        bw + resH * 1000L
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestUrl = resolveUrl(masterUrl, nextUrl)
                    }
                }
            }
        }
        return bestUrl ?: masterUrl
    }

    private fun parseMediaPlaylist(baseUrl: String, text: String): List<HlsSegment> {
        val segments = mutableListOf<HlsSegment>()
        var currentKeyUrl: String? = null
        var currentIv: String? = null
        var mediaSeq = 0

        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSeq = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                    if (uri != null) {
                        segments.add(HlsSegment(url = resolveUrl(baseUrl, uri), seq = mediaSeq))
                    }
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    val method = Regex("METHOD=([^,]+)").find(line)?.groupValues?.getOrNull(1)
                    if (method.equals("AES-128", ignoreCase = true)) {
                        val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                        currentKeyUrl = uri?.let { resolveUrl(baseUrl, it) }
                        currentIv = Regex("IV=0x([0-9a-fA-F]+)").find(line)?.groupValues?.getOrNull(1)
                    } else if (method.equals("NONE", ignoreCase = true)) {
                        currentKeyUrl = null
                        currentIv = null
                    }
                }
                !line.startsWith("#") -> {
                    segments.add(
                        HlsSegment(
                            url = resolveUrl(baseUrl, line),
                            keyUrl = currentKeyUrl,
                            ivHex = currentIv,
                            seq = mediaSeq + segments.size
                        )
                    )
                }
            }
        }
        return segments
    }

    private fun decryptAes128(data: ByteArray, key: ByteArray, ivHex: String?, seq: Int): ByteArray {
        val iv = ByteArray(16)
        if (!ivHex.isNullOrBlank()) {
            val padded = ivHex.padStart(32, '0').takeLast(32)
            for (i in 0 until 16) {
                iv[i] = padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } else {
            iv[12] = ((seq ushr 24) and 0xFF).toByte()
            iv[13] = ((seq ushr 16) and 0xFF).toByte()
            iv[14] = ((seq ushr 8) and 0xFF).toByte()
            iv[15] = (seq and 0xFF).toByte()
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private fun resolveUrl(base: String, relative: String): String {
        return runCatching { URL(URL(base), relative).toString() }.getOrDefault(relative)
    }

    private fun fetchText(url: String, stream: StreamOption): String {
        okHttp.newCall(buildRequest(url, stream)).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $url")
            return resp.body?.string().orEmpty()
        }
    }

    private fun fetchBytes(url: String, stream: StreamOption): ByteArray {
        var lastErr: Throwable? = null
        repeat(3) {
            try {
                okHttp.newCall(buildRequest(url, stream)).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code} fetching segment")
                    return resp.body?.bytes() ?: ByteArray(0)
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Segment fetch failed")
    }

    private fun maybeReportProgress(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long,
        lastBytes: AtomicLong,
        lastTime: AtomicLong
    ) {
        val now = System.currentTimeMillis()
        val prevTime = lastTime.get()
        val dt = now - prevTime
        if (dt >= 350L && lastTime.compareAndSet(prevTime, now)) {
            val prevBytes = lastBytes.getAndSet(downloadedBytes)
            val speed = ((downloadedBytes - prevBytes) * 1000L / dt.coerceAtLeast(1L)).coerceAtLeast(0L)
            updateItem(id) {
                it.copy(
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes.coerceAtLeast(downloadedBytes),
                    speedBytesPerSec = speed
                )
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec < 0L) return "Saving..."
        if (bytesPerSec == 0L) return "0 KB/s"
        val kb = bytesPerSec / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) String.format("%.1f MB/s", mb) else String.format("%.0f KB/s", kb)
    }
}
