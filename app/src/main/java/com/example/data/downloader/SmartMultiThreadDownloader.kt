package com.example.data.downloader

import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.example.data.local.UserSettings
import com.example.data.remote.CentralApiConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Turbo High-Speed Windowed Chunk Downloader Engine (up to 16 parallel TCP sockets)
 *
 * Engineered specifically for huge files & long YouTube videos (40 min, 1 hr, 2+ hr, multi-GB):
 * 1. Windowed HTTP Range Chunking (~9.5 MB for YouTube googlevideo.com, 8–16 MB for other CDNs)
 *    bypasses YouTube's single-request ~10 MB burst-throttle limit so every chunk runs at full speed.
 * 2. Up to 16 concurrent HTTP/1.1 TCP sockets pulling dynamically from a shared chunk queue.
 * 3. Crash-safe persistent chunk bitmap (<file>.chunks) so interrupted, paused, or URL-expired
 *    multi-GB downloads resume from the exact unfinished chunks with ZERO lost progress.
 * 4. Dedicated UrlExpiredException detection (HTTP 403/410) so the repository refreshes signed
 *    YouTube URLs mid-download seamlessly.
 * 5. Automatic 429/5xx exponential backoff per chunk, free disk-space verification, and bounded
 *    staging buffers (256–512 KB per socket) to keep RAM usage low on all Android devices.
 */
class SmartMultiThreadDownloader(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val userSettings: UserSettings
) {

    class UrlExpiredException(message: String, val httpCode: Int = 403) : IOException(message)

    class RangeNotSupportedException(message: String) : IOException(message)

    class InsufficientStorageException(message: String) : IOException(message)

    // Dedicated HTTP/1.1 client so every parallel worker uses an independent TCP socket
    // with zero callTimeout cap for 1–2+ hour downloads.
    private val multiSocketClient: OkHttpClient by lazy {
        val turboDispatcher = Dispatcher().apply {
            maxRequests = 160
            maxRequestsPerHost = 48
        }
        okHttpClient.newBuilder()
            .dispatcher(turboDispatcher)
            .connectionPool(ConnectionPool(96, 5, TimeUnit.MINUTES))
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS) // Unlimited total duration for multi-GB files
            .retryOnConnectionFailure(true)
            .build()
    }

    data class ProbeResult(
        val totalLength: Long,
        val supportsRange: Boolean,
        val effectiveUrl: String,
        val preferCleanHeaders: Boolean = false
    )

    data class DownloadMetrics(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
        val percent: Int,
        val remainingSeconds: Long
    )

    private fun isYouTubeStreamUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("googlevideo.com") || lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    private fun extractClenFromUrl(url: String): Long {
        return try {
            Uri.parse(url).getQueryParameter("clen")?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun chunkStateFile(targetFile: File): File {
        return File(targetFile.parentFile ?: context.cacheDir, "${targetFile.name}.chunks")
    }

    fun clearChunkState(targetFile: File) {
        try {
            val state = chunkStateFile(targetFile)
            if (state.exists()) state.delete()
        } catch (_: Exception) {}
    }

    fun hasEnoughDiskSpace(targetDir: File, requiredBytes: Long, alreadyAllocatedBytes: Long = 0L): Boolean {
        val additionalNeeded = (requiredBytes - alreadyAllocatedBytes).coerceAtLeast(0L)
        if (additionalNeeded <= 0L) return true
        return try {
            if (!targetDir.exists()) targetDir.mkdirs()
            val stat = StatFs(targetDir.absolutePath)
            val available = stat.availableBytes
            available > additionalNeeded + DISK_SAFETY_MARGIN_BYTES
        } catch (_: Exception) {
            true
        }
    }

    /**
     * Probes the server with Range: bytes=0-0 (with clen & 0-1023 fallback)
     * to determine Range capabilities, Content-Length, and final redirected CDN URL.
     */
    fun probeServer(url: String, originalPlatformUrl: String? = null): ProbeResult {
        val platformHeaders = CentralApiConfig.getPlatformHeaders(url, originalPlatformUrl)

        fun executeProbe(headers: Map<String, String>, rangeHeader: String): okhttp3.Response {
            val req = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
                .header("Range", rangeHeader)
            headers.forEach { (k, v) -> req.header(k, v) }
            return okHttpClient.newCall(req.build()).execute()
        }

        return try {
            var usedClean = false
            var response = executeProbe(platformHeaders, "bytes=0-0")

            if (response.code == 403 || response.code == 400) {
                response.close()
                usedClean = true
                response = executeProbe(CentralApiConfig.getCleanHeaders(), "bytes=0-0")

                if (response.code == 403 || response.code == 400) {
                    response.close()
                    response = executeProbe(
                        mapOf(
                            "User-Agent" to "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36",
                            "Accept" to "*/*"
                        ),
                        "bytes=0-0"
                    )
                }
            }

            var code = response.code
            val acceptRanges = response.header("Accept-Ranges")
            var contentRange = response.header("Content-Range")
            var contentLength = response.header("Content-Length")?.toLongOrNull() ?: 0L
            var finalEffectiveUrl = response.request.url.toString()

            var total = 0L
            var rangeSupported = false

            if (code == 206) {
                rangeSupported = true
                if (contentRange != null) {
                    val parts = contentRange.split("/")
                    if (parts.size == 2) {
                        total = parts[1].trim().toLongOrNull() ?: 0L
                    }
                }
                if (total <= 0L && contentLength > 1L) {
                    total = contentLength
                }
            } else if (code == 200) {
                rangeSupported = acceptRanges?.contains("bytes", ignoreCase = true) == true
                total = contentLength
            }
            response.close()

            // Fallback for YouTube signed URLs that omit Content-Length on 0-0 probe
            if (total <= 0L) {
                val clen = extractClenFromUrl(finalEffectiveUrl).takeIf { it > 0L } ?: extractClenFromUrl(url)
                if (clen > 0L) {
                    total = clen
                    if (isYouTubeStreamUrl(finalEffectiveUrl) || isYouTubeStreamUrl(url)) {
                        rangeSupported = true
                    }
                }
            }

            // Secondary probe with bytes=0-1023 if total is still unknown
            if (total <= 0L && code != 403 && code != 404 && code != 410) {
                try {
                    val activeHeaders = if (usedClean) CentralApiConfig.getCleanHeaders() else platformHeaders
                    val retryResp = executeProbe(activeHeaders, "bytes=0-1023")
                    code = retryResp.code
                    contentRange = retryResp.header("Content-Range")
                    contentLength = retryResp.header("Content-Length")?.toLongOrNull() ?: 0L
                    finalEffectiveUrl = retryResp.request.url.toString()
                    if (code == 206) {
                        rangeSupported = true
                        if (contentRange != null) {
                            val parts = contentRange.split("/")
                            if (parts.size == 2) {
                                total = parts[1].trim().toLongOrNull() ?: 0L
                            }
                        }
                    } else if (code == 200 && contentLength > 0L) {
                        total = contentLength
                    }
                    retryResp.close()
                } catch (_: Exception) {}
            }

            ProbeResult(
                totalLength = total,
                supportsRange = rangeSupported,
                effectiveUrl = finalEffectiveUrl,
                preferCleanHeaders = usedClean
            )
        } catch (_: Exception) {
            val clen = extractClenFromUrl(url)
            ProbeResult(
                totalLength = clen,
                supportsRange = clen > 0L && isYouTubeStreamUrl(url),
                effectiveUrl = url,
                preferCleanHeaders = false
            )
        }
    }

    /**
     * Scales concurrent HTTP/1.1 TCP sockets smartly:
     * - YouTube googlevideo.com: capped at 6–8 sockets to avoid per-IP RST/429 throttling
     * - Standard CDNs / direct files: up to 16 parallel sockets
     */
    fun calculateOptimalThreads(sizeBytes: Long, url: String = ""): Int {
        if (!userSettings.downloadAcceleration.value) return 1
        val isYt = url.isNotBlank() && isYouTubeStreamUrl(url)
        val rawThreads = when {
            sizeBytes >= 200 * 1024 * 1024L -> 16 // >= 200 MB
            sizeBytes >= 50 * 1024 * 1024L -> 12  // 50–200 MB
            sizeBytes >= 20 * 1024 * 1024L -> 8   // 20–50 MB
            sizeBytes >= 6 * 1024 * 1024L -> 6    // 6–20 MB
            sizeBytes >= 1 * 1024 * 1024L -> 4    // 1–6 MB
            sizeBytes >= 256 * 1024L -> 2         // 256KB–1MB
            else -> 1
        }
        return if (isYt) min(rawThreads, 8) else rawThreads
    }

    /**
     * Picks the optimal Range window per request.
     * YouTube throttles single Range requests over ~10 MB, so we keep googlevideo chunks at ~9.5 MB.
     */
    private fun calculateChunkSize(url: String, totalBytes: Long, numThreads: Int): Long {
        if (isYouTubeStreamUrl(url)) {
            return YOUTUBE_SAFE_CHUNK_BYTES
        }
        return when {
            totalBytes >= 500 * 1024 * 1024L -> 16L * 1024L * 1024L
            totalBytes >= 50 * 1024 * 1024L -> 8L * 1024L * 1024L
            else -> max(512L * 1024L, ceil(totalBytes.toDouble() / numThreads.toDouble()).toLong())
        }
    }

    /**
     * Persistent, tiny bitmap tracking completed chunks so interrupted multi-GB downloads
     * resume instantaneously without re-downloading finished data.
     */
    private class ChunkBitmap(
        private val stateFile: File,
        val totalBytes: Long,
        val chunkSize: Long,
        val chunkCount: Int,
        private val completed: BooleanArray
    ) {
        private var lastSaveMs = 0L

        @Synchronized
        fun isDone(index: Int): Boolean = index in completed.indices && completed[index]

        @Synchronized
        fun markDone(index: Int, forceFlush: Boolean = false) {
            if (index !in completed.indices || completed[index]) return
            completed[index] = true
            val now = System.currentTimeMillis()
            if (forceFlush || now - lastSaveMs >= 800L) {
                lastSaveMs = now
                saveInternal()
            }
        }

        @Synchronized
        fun getCompletedBytes(): Long {
            var sum = 0L
            for (i in 0 until chunkCount) {
                if (completed[i]) {
                    val start = i * chunkSize
                    val end = min(totalBytes - 1L, start + chunkSize - 1L)
                    sum += (end - start + 1L)
                }
            }
            return sum
        }

        @Synchronized
        fun getContiguousCompletedBytes(): Long {
            var sum = 0L
            for (i in 0 until chunkCount) {
                if (!completed[i]) break
                val start = i * chunkSize
                val end = min(totalBytes - 1L, start + chunkSize - 1L)
                sum += (end - start + 1L)
            }
            return sum
        }

        @Synchronized
        fun allDone(): Boolean = completed.all { it }

        @Synchronized
        fun save() {
            saveInternal()
        }

        private fun saveInternal() {
            try {
                stateFile.parentFile?.mkdirs()
                DataOutputStream(FileOutputStream(stateFile)).use { out ->
                    out.writeInt(STATE_MAGIC)
                    out.writeLong(totalBytes)
                    out.writeLong(chunkSize)
                    out.writeInt(chunkCount)
                    for (done in completed) {
                        out.writeByte(if (done) 1 else 0)
                    }
                    out.flush()
                }
            } catch (_: Exception) {}
        }

        companion object {
            private const val STATE_MAGIC = 0x5344434B // "SDCK"

            fun loadOrCreate(stateFile: File, targetFile: File, totalBytes: Long, chunkSize: Long): ChunkBitmap {
                val count = ceil(totalBytes.toDouble() / chunkSize.toDouble()).toInt().coerceAtLeast(1)
                if (stateFile.exists() && targetFile.exists() && targetFile.length() >= totalBytes) {
                    try {
                        DataInputStream(FileInputStream(stateFile)).use { input ->
                            val magic = input.readInt()
                            val savedTotal = input.readLong()
                            val savedChunkSize = input.readLong()
                            val savedCount = input.readInt()
                            if (magic == STATE_MAGIC && savedTotal == totalBytes && savedChunkSize == chunkSize && savedCount == count) {
                                val arr = BooleanArray(count) { input.readByte().toInt() == 1 }
                                return ChunkBitmap(stateFile, totalBytes, chunkSize, count, arr)
                            }
                        }
                    } catch (_: Exception) {}
                }
                return ChunkBitmap(stateFile, totalBytes, chunkSize, count, BooleanArray(count))
            }
        }
    }

    /**
     * Returns the verified contiguous byte count from any existing chunk bitmap (for safe fallback).
     */
    fun getVerifiedCompletedBytes(targetFile: File, totalBytes: Long): Long {
        val state = chunkStateFile(targetFile)
        if (!state.exists() || totalBytes <= 0L) return 0L
        return try {
            DataInputStream(FileInputStream(state)).use { input ->
                val magic = input.readInt()
                val savedTotal = input.readLong()
                val savedChunkSize = input.readLong()
                val savedCount = input.readInt()
                if (magic != 0x5344434B || savedTotal != totalBytes || savedChunkSize <= 0L || savedCount <= 0) return 0L
                var sum = 0L
                for (i in 0 until savedCount) {
                    if (input.readByte().toInt() != 1) break
                    val start = i * savedChunkSize
                    val end = min(savedTotal - 1L, start + savedChunkSize - 1L)
                    sum += (end - start + 1L)
                }
                sum
            }
        } catch (_: Exception) {
            0L
        }
    }

    /**
     * Returns total completed bytes across ALL finished chunks (including out-of-order chunks)
     * so UI/notifications report accurate progress instead of pre-allocated file length.
     */
    fun getAnyCompletedBytes(targetFile: File, totalBytes: Long): Long {
        val state = chunkStateFile(targetFile)
        if (!state.exists() || totalBytes <= 0L) return 0L
        return try {
            DataInputStream(FileInputStream(state)).use { input ->
                val magic = input.readInt()
                val savedTotal = input.readLong()
                val savedChunkSize = input.readLong()
                val savedCount = input.readInt()
                if (magic != 0x5344434B || savedTotal != totalBytes || savedChunkSize <= 0L || savedCount <= 0) return 0L
                var sum = 0L
                for (i in 0 until savedCount) {
                    if (input.readByte().toInt() == 1) {
                        val start = i * savedChunkSize
                        val end = min(savedTotal - 1L, start + savedChunkSize - 1L)
                        sum += (end - start + 1L)
                    }
                }
                sum
            }
        } catch (_: Exception) {
            0L
        }
    }

    /**
     * Performs a high-speed multi-threaded windowed Range download (up to 16 sockets).
     * Automatically skips previously completed chunks recorded in <targetFile>.chunks.
     */
    suspend fun downloadParallel(
        url: String,
        targetFile: File,
        totalBytes: Long,
        startOffset: Long = 0L,
        originalPlatformUrl: String? = null,
        preferCleanHeaders: Boolean = false,
        onProgress: (DownloadMetrics) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (totalBytes <= 0L) {
            downloadContinuousStream(
                url = url,
                targetFile = targetFile,
                initialOffset = startOffset,
                totalBytes = 0L,
                supportsRange = false,
                originalPlatformUrl = originalPlatformUrl,
                preferCleanHeaders = preferCleanHeaders,
                onProgress = onProgress
            )
            return@withContext
        }

        val parentDir = targetFile.parentFile ?: context.cacheDir
        val alreadyAllocated = if (targetFile.exists()) targetFile.length() else 0L
        if (!hasEnoughDiskSpace(parentDir, totalBytes, alreadyAllocated)) {
            throw InsufficientStorageException("ফোনের স্টোরেজে পর্যাপ্ত জায়গা নেই (প্রয়োজন প্রায় ${totalBytes / (1024 * 1024)} MB)।")
        }

        val numThreads = calculateOptimalThreads(totalBytes, url)
        if (numThreads <= 1) {
            downloadContinuousStream(
                url = url,
                targetFile = targetFile,
                initialOffset = startOffset,
                totalBytes = totalBytes,
                supportsRange = true,
                originalPlatformUrl = originalPlatformUrl,
                preferCleanHeaders = preferCleanHeaders,
                onProgress = onProgress
            )
            return@withContext
        }

        val chunkSize = calculateChunkSize(url, totalBytes, numThreads)
        val stateFile = chunkStateFile(targetFile)
        val bitmap = ChunkBitmap.loadOrCreate(stateFile, targetFile, totalBytes, chunkSize)

        // Pre-allocate destination file once on fresh start to eliminate extent fragmentation
        if (!targetFile.exists() || targetFile.length() < totalBytes) {
            try {
                RandomAccessFile(targetFile, "rw").use { raf ->
                    if (raf.length() < totalBytes) raf.setLength(totalBytes)
                }
            } catch (e: IOException) {
                throw InsufficientStorageException("স্টোরেজে ফাইল তৈরি করা যায়নি: ${e.localizedMessage ?: "জায়গা কম"}")
            }
        }

        val pendingChunkIndices = ArrayList<Int>(bitmap.chunkCount)
        for (i in 0 until bitmap.chunkCount) {
            if (!bitmap.isDone(i)) pendingChunkIndices.add(i)
        }

        val baseCompletedBytes = bitmap.getCompletedBytes()
        if (pendingChunkIndices.isEmpty()) {
            clearChunkState(targetFile)
            onProgress(
                DownloadMetrics(
                    downloadedBytes = totalBytes,
                    totalBytes = totalBytes,
                    speedBytesPerSec = 0L,
                    percent = 100,
                    remainingSeconds = 0L
                )
            )
            return@withContext
        }

        val inFlightBytes = AtomicLong(0L)
        val speedCalculator = RollingSpeedCalculator()
        val lastUiTime = AtomicLong(System.currentTimeMillis())

        val reportProgress: (Int) -> Unit = { bytesDelta ->
            val inFlight = inFlightBytes.addAndGet(bytesDelta.toLong())
            speedCalculator.addBytes(bytesDelta.toLong())

            val now = System.currentTimeMillis()
            val prev = lastUiTime.get()
            if (now - prev >= 200 && lastUiTime.compareAndSet(prev, now)) {
                val currentTotal = (baseCompletedBytes + inFlight).coerceAtMost(totalBytes)
                val speed = speedCalculator.getCurrentSpeedBytesPerSec()
                val percent = ((currentTotal * 100L) / totalBytes).toInt().coerceIn(0, 100)
                val eta = if (speed > 0 && totalBytes > currentTotal) {
                    (totalBytes - currentTotal) / speed
                } else 0L

                onProgress(
                    DownloadMetrics(
                        downloadedBytes = currentTotal,
                        totalBytes = totalBytes,
                        speedBytesPerSec = speed,
                        percent = percent,
                        remainingSeconds = eta
                    )
                )
            }
        }

        val stagingBufferSize = if (numThreads > 8) 256 * 1024 else 512 * 1024
        val queueCursor = AtomicInteger(0)
        val fatalError = AtomicReference<Throwable?>(null)
        val firstTransientError = AtomicReference<Throwable?>(null)
        val failedChunkIndices = java.util.Collections.synchronizedList(mutableListOf<Int>())
        val effectiveWorkers = min(numThreads, pendingChunkIndices.size)

        try {
            // Pass 1: high-speed parallel chunking
            coroutineScope {
                val jobs = (0 until effectiveWorkers).map {
                    launch(Dispatchers.IO) {
                        val stagingBuffer = ByteArray(stagingBufferSize)
                        while (isActive && fatalError.get() == null) {
                            val queuePos = queueCursor.getAndIncrement()
                            if (queuePos >= pendingChunkIndices.size) break
                            val chunkIdx = pendingChunkIndices[queuePos]
                            val chunkStart = chunkIdx * chunkSize
                            val chunkEnd = min(totalBytes - 1L, chunkStart + chunkSize - 1L)

                            try {
                                downloadWindowedChunkWithRetry(
                                    url = url,
                                    targetFile = targetFile,
                                    chunkIndex = chunkIdx,
                                    chunkStart = chunkStart,
                                    chunkEnd = chunkEnd,
                                    stagingBuffer = stagingBuffer,
                                    originalPlatformUrl = originalPlatformUrl,
                                    preferCleanHeaders = preferCleanHeaders,
                                    onBytesReceived = reportProgress
                                )
                                bitmap.markDone(chunkIdx)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: UrlExpiredException) {
                                fatalError.compareAndSet(null, e)
                                break
                            } catch (e: RangeNotSupportedException) {
                                fatalError.compareAndSet(null, e)
                                break
                            } catch (e: InsufficientStorageException) {
                                fatalError.compareAndSet(null, e)
                                break
                            } catch (e: Throwable) {
                                // Keep other workers running; recover this chunk in Pass 2
                                firstTransientError.compareAndSet(null, e)
                                failedChunkIndices.add(chunkIdx)
                            }
                        }
                    }
                }
                jobs.joinAll()
            }

            // Pass 2: calm low-concurrency recovery pass for any transient failed chunks
            if (fatalError.get() == null && failedChunkIndices.isNotEmpty()) {
                delay(1200L)
                val retryList = failedChunkIndices.distinct().filter { !bitmap.isDone(it) }
                val retryCursor = AtomicInteger(0)
                val retryWorkers = min(2, retryList.size)
                coroutineScope {
                    val jobs = (0 until retryWorkers).map {
                        launch(Dispatchers.IO) {
                            val stagingBuffer = ByteArray(256 * 1024)
                            while (isActive && fatalError.get() == null) {
                                val pos = retryCursor.getAndIncrement()
                                if (pos >= retryList.size) break
                                val chunkIdx = retryList[pos]
                                val chunkStart = chunkIdx * chunkSize
                                val chunkEnd = min(totalBytes - 1L, chunkStart + chunkSize - 1L)
                                try {
                                    downloadWindowedChunkWithRetry(
                                        url = url,
                                        targetFile = targetFile,
                                        chunkIndex = chunkIdx,
                                        chunkStart = chunkStart,
                                        chunkEnd = chunkEnd,
                                        stagingBuffer = stagingBuffer,
                                        originalPlatformUrl = originalPlatformUrl,
                                        preferCleanHeaders = preferCleanHeaders,
                                        onBytesReceived = reportProgress
                                    )
                                    bitmap.markDone(chunkIdx, forceFlush = true)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Throwable) {
                                    fatalError.compareAndSet(null, e)
                                    break
                                }
                            }
                        }
                    }
                    jobs.joinAll()
                }
            }
        } finally {
            bitmap.save()
        }

        fatalError.get()?.let { err ->
            throw err
        }

        if (!bitmap.allDone()) {
            throw firstTransientError.get()
                ?: IOException("Download stopped before all chunks completed (${bitmap.getCompletedBytes()} / $totalBytes bytes).")
        }

        clearChunkState(targetFile)

        onProgress(
            DownloadMetrics(
                downloadedBytes = totalBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                percent = 100,
                remainingSeconds = 0L
            )
        )
    }

    /**
     * Downloads a single windowed chunk (e.g. 9.5 MB) with up to 6 retries, exponential backoff,
     * and exact byte verification so partial/zero-filled holes can never occur.
     */
    private suspend fun downloadWindowedChunkWithRetry(
        url: String,
        targetFile: File,
        chunkIndex: Int,
        chunkStart: Long,
        chunkEnd: Long,
        stagingBuffer: ByteArray,
        originalPlatformUrl: String?,
        preferCleanHeaders: Boolean,
        onBytesReceived: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val maxRetries = 8
        var retryCount = 0
        var useClean = preferCleanHeaders
        var useMobileUa = false
        var currentOffset = chunkStart

        while (currentOffset <= chunkEnd && isActive) {
            try {
                val headers = when {
                    useMobileUa -> mapOf(
                        "User-Agent" to "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36",
                        "Accept" to "*/*"
                    )
                    useClean -> CentralApiConfig.getCleanHeaders()
                    else -> CentralApiConfig.getPlatformHeaders(url, originalPlatformUrl)
                }

                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=$currentOffset-$chunkEnd")
                    .header("Accept-Encoding", "identity")
                    .header("Accept", "*/*")
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                multiSocketClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val code = resp.code

                    if (code == 403 || code == 400 || code == 410) {
                        when {
                            code != 410 && !useClean -> {
                                useClean = true
                                return@use
                            }
                            code != 410 && !useMobileUa -> {
                                useMobileUa = true
                                return@use
                            }
                            else -> {
                                throw UrlExpiredException("Signed media URL expired or forbidden (HTTP $code) on chunk #$chunkIndex", code)
                            }
                        }
                    }

                    // Server ignored Range header for a non-zero offset -> cannot safely write parallel chunks
                    if (currentOffset > 0L && code == 200) {
                        throw RangeNotSupportedException("Server ignored Range header (returned HTTP 200 for offset $currentOffset)")
                    }

                    if (code == 416) {
                        throw RangeNotSupportedException("HTTP 416 Range Not Satisfiable at offset $currentOffset")
                    }

                    if (code != 206 && code != 200) {
                        retryCount++
                        if (retryCount >= maxRetries) {
                            throw IOException("Chunk #$chunkIndex failed with HTTP $code after $retryCount retries")
                        }
                        val backoffMs = if (code == 429) 1200L * retryCount else 400L * retryCount
                        delay(backoffMs.coerceAtMost(6000L))
                        return@use
                    }

                    val body = resp.body ?: throw IOException("Empty body on chunk #$chunkIndex")
                    body.byteStream().use { stream ->
                        RandomAccessFile(targetFile, "rw").use { raf ->
                            raf.seek(currentOffset)
                            var stagedBytes = 0
                            var remaining = chunkEnd - currentOffset + 1L

                            while (isActive && remaining > 0L) {
                                val maxReadable = min(
                                    (stagingBuffer.size - stagedBytes).toLong(),
                                    remaining
                                ).toInt().coerceAtLeast(0)

                                val readNow = if (maxReadable > 0) {
                                    stream.read(stagingBuffer, stagedBytes, min(SOCKET_READ_BYTES, maxReadable))
                                } else {
                                    0
                                }
                                val hitEof = readNow == -1
                                if (readNow > 0) {
                                    stagedBytes += readNow
                                    remaining -= readNow
                                    retryCount = 0
                                }

                                val shouldFlush = stagedBytes >= stagingBuffer.size || hitEof || remaining == 0L
                                if (shouldFlush && stagedBytes > 0) {
                                    raf.write(stagingBuffer, 0, stagedBytes)
                                    currentOffset += stagedBytes
                                    onBytesReceived(stagedBytes)
                                    stagedBytes = 0
                                }

                                if (hitEof && remaining > 0L) {
                                    throw IOException("Early EOF on chunk #$chunkIndex ($remaining bytes left)")
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UrlExpiredException) {
                throw e
            } catch (e: RangeNotSupportedException) {
                throw e
            } catch (e: Exception) {
                retryCount++
                if (retryCount >= maxRetries) {
                    throw e
                }
                delay((450L * retryCount).coerceAtMost(4500L))
            }
        }
    }

    /**
     * Continuous Single-Stream Download for non-Range servers or small files.
     * Uses staged 512 KB–1 MB flash writes and 128 KB reads with unlimited call duration.
     */
    suspend fun downloadContinuousStream(
        url: String,
        targetFile: File,
        initialOffset: Long = 0L,
        totalBytes: Long = 0L,
        supportsRange: Boolean = false,
        originalPlatformUrl: String? = null,
        preferCleanHeaders: Boolean = false,
        onProgress: (DownloadMetrics) -> Unit
    ) = withContext(Dispatchers.IO) {
        val headers = if (preferCleanHeaders) {
            CentralApiConfig.getCleanHeaders()
        } else {
            CentralApiConfig.getPlatformHeaders(url, originalPlatformUrl)
        }
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept-Encoding", "identity")
            .header("Accept", "*/*")
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }

        var useOffset = initialOffset
        if (useOffset > 0 && supportsRange) {
            requestBuilder.header("Range", "bytes=$useOffset-")
        } else {
            useOffset = 0L
        }

        var currentResponse = multiSocketClient.newCall(requestBuilder.build()).execute()
        if (useOffset > 0 && currentResponse.code == 416) {
            currentResponse.close()
            useOffset = 0L
            val freshBuilder = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
            headers.forEach { (k, v) -> freshBuilder.header(k, v) }
            currentResponse = multiSocketClient.newCall(freshBuilder.build()).execute()
        }

        if (currentResponse.code == 403 || currentResponse.code == 400) {
            currentResponse.close()
            val cleanBuilder = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
            CentralApiConfig.getCleanHeaders().forEach { (k, v) -> cleanBuilder.header(k, v) }
            if (useOffset > 0 && supportsRange) {
                cleanBuilder.header("Range", "bytes=$useOffset-")
            }
            currentResponse = multiSocketClient.newCall(cleanBuilder.build()).execute()

            if (currentResponse.code == 403 || currentResponse.code == 400) {
                currentResponse.close()
                val mobileBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "*/*")
                if (useOffset > 0 && supportsRange) {
                    mobileBuilder.header("Range", "bytes=$useOffset-")
                }
                currentResponse = multiSocketClient.newCall(mobileBuilder.build()).execute()
            }
        }
        val response = currentResponse
        val code = response.code

        val finalTotal: Long
        var currentDownloaded = useOffset

        response.use { resp ->
            if (code == 403 || code == 410) {
                throw UrlExpiredException("Stream link expired or forbidden (HTTP $code)", code)
            }
            if (!resp.isSuccessful && code != 206) {
                throw IllegalStateException("Server returned HTTP $code for stream download")
            }

            val body = resp.body ?: throw IllegalStateException("Empty response body")
            val contentLength = body.contentLength()
            finalTotal = when {
                code == 206 && contentLength > 0 -> useOffset + contentLength
                contentLength > 0 -> contentLength
                totalBytes > 0 -> totalBytes
                else -> 0L
            }

            val parentDir = targetFile.parentFile ?: context.cacheDir
            val alreadyAllocated = if (targetFile.exists()) targetFile.length() else 0L
            if (finalTotal > 0L && !hasEnoughDiskSpace(parentDir, finalTotal - useOffset, alreadyAllocated - useOffset)) {
                throw InsufficientStorageException("ফোনের স্টোরেজে পর্যাপ্ত জায়গা নেই।")
            }

            val writeBatchSize = max(512 * 1024, (userSettings.bufferSizeKb.value * 1024).coerceAtMost(1024 * 1024))
            body.byteStream().use { inputStream ->
                RandomAccessFile(targetFile, "rw").use { randomAccessFile ->
                    if (useOffset > 0 && code == 206) {
                        randomAccessFile.seek(useOffset)
                    } else {
                        currentDownloaded = 0L
                        randomAccessFile.setLength(0)
                    }

                    val stagingBuffer = ByteArray(writeBatchSize)
                    var stagedBytes = 0

                    val speedCalculator = RollingSpeedCalculator()
                    var lastUiTime = System.currentTimeMillis()
                    while (true) {
                        if (!isActive) {
                            throw CancellationException("Continuous download cancelled")
                        }

                        val readNow = inputStream.read(
                            stagingBuffer,
                            stagedBytes,
                            min(SOCKET_READ_BYTES, stagingBuffer.size - stagedBytes)
                        )

                        if (readNow == -1) {
                            if (stagedBytes > 0) {
                                randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                                stagedBytes = 0
                            }
                            break
                        }

                        if (readNow > 0) {
                            stagedBytes += readNow
                            currentDownloaded += readNow
                            speedCalculator.addBytes(readNow.toLong())

                            if (stagedBytes >= writeBatchSize) {
                                randomAccessFile.write(stagingBuffer, 0, stagedBytes)
                                stagedBytes = 0
                            }

                            val now = System.currentTimeMillis()
                            if (now - lastUiTime >= 200) {
                                lastUiTime = now
                                val speed = speedCalculator.getCurrentSpeedBytesPerSec()
                                val percent = if (finalTotal > 0) ((currentDownloaded * 100L) / finalTotal).toInt().coerceIn(0, 100) else 0
                                val eta = if (speed > 0 && finalTotal > currentDownloaded) {
                                    (finalTotal - currentDownloaded) / speed
                                } else 0L

                                onProgress(
                                    DownloadMetrics(
                                        downloadedBytes = currentDownloaded,
                                        totalBytes = finalTotal,
                                        speedBytesPerSec = speed,
                                        percent = percent,
                                        remainingSeconds = eta
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (finalTotal > 0L && currentDownloaded < finalTotal) {
            throw IOException("Stream ended early ($currentDownloaded / $finalTotal bytes)")
        }

        clearChunkState(targetFile)

        onProgress(
            DownloadMetrics(
                downloadedBytes = currentDownloaded,
                totalBytes = if (finalTotal > 0) finalTotal else currentDownloaded,
                speedBytesPerSec = 0L,
                percent = 100,
                remainingSeconds = 0L
            )
        )
    }

    /**
     * Thread-safe rolling bandwidth calculator over a 1.5-second window for smooth, accurate ETA.
     */
    private class RollingSpeedCalculator {
        private val windowMs = 1500L
        private val samples = ArrayDeque<Pair<Long, Long>>() // (timestamp, bytes)

        @Synchronized
        fun addBytes(bytes: Long) {
            val now = System.currentTimeMillis()
            samples.addLast(now to bytes)
            prune(now)
        }

        @Synchronized
        fun getCurrentSpeedBytesPerSec(): Long {
            val now = System.currentTimeMillis()
            prune(now)
            if (samples.isEmpty()) return 0L
            val total = samples.sumOf { it.second }
            val elapsed = (now - samples.first().first).coerceAtLeast(200L)
            return (total * 1000L) / elapsed
        }

        private fun prune(now: Long) {
            val cutoff = now - windowMs
            while (samples.isNotEmpty() && samples.first().first < cutoff) {
                samples.removeFirst()
            }
        }
    }

    companion object {
        // Safely below YouTube googlevideo.com's ~10 MB single-range burst-throttle limit
        private const val YOUTUBE_SAFE_CHUNK_BYTES = 9_500_000L
        private const val SOCKET_READ_BYTES = 128 * 1024 // 128 KB per read call
        private const val DISK_SAFETY_MARGIN_BYTES = 32L * 1024L * 1024L // 32 MB free headroom
    }
}
