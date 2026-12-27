package com.example.data.downloader

import android.content.Context
import com.example.data.local.UserSettings
import com.example.data.remote.CentralApiConfig
import kotlinx.coroutines.*
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

/**
 * Turbo High-Performance Smart Multi-Thread Downloader Engine
 *
 * Maximizes download speed on mobile & Wi-Fi networks by:
 * 1. Dedicated parallel HTTP/1.1 TCP sockets (2 to 8 concurrent streams) via expanded
 *    OkHttp Dispatcher (32 requests/host) to bypass HTTP/2 single-socket multiplexing
 *    and per-connection CDN bandwidth throttling.
 * 2. True Dynamic Work-Stealing: When any thread finishes its byte range early, it splits
 *    the largest remaining unfinished segment in half, keeping all sockets saturated until
 *    the final chunk.
 * 3. High-Throughput Buffered Flash I/O: Stages socket reads into 256KB-512KB memory blocks
 *    before writing to RandomAccessFile, reducing storage syscalls by ~50x.
 * 4. Pre-allocated file sizing on fresh starts to avoid filesystem lock contention.
 * 5. Smart 403/400 header fallback (Platform -> Clean -> Mobile UA) during both probe & transfer.
 */
class SmartMultiThreadDownloader(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val userSettings: UserSettings
) {

    // Dedicated HTTP/1.1 client so each parallel range thread opens an independent TCP socket
    // instead of sharing a single multiplexed HTTP/2 connection that CDNs can bandwidth-cap.
    private val multiSocketClient: OkHttpClient by lazy {
        val turboDispatcher = Dispatcher().apply {
            maxRequests = 128
            maxRequestsPerHost = 32
        }
        okHttpClient.newBuilder()
            .dispatcher(turboDispatcher)
            .connectionPool(ConnectionPool(64, 5, TimeUnit.MINUTES))
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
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

    /**
     * Probes the server with Range: bytes=0-0 (and clean header fallback on 403/400)
     * to determine Range capabilities, Content-Length, and final redirected CDN URL.
     */
    fun probeServer(url: String, originalPlatformUrl: String? = null): ProbeResult {
        val platformHeaders = CentralApiConfig.getPlatformHeaders(url, originalPlatformUrl)

        fun executeProbe(headers: Map<String, String>): okhttp3.Response {
            val req = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
                .header("Range", "bytes=0-0")
            headers.forEach { (k, v) -> req.header(k, v) }
            return okHttpClient.newCall(req.build()).execute()
        }

        return try {
            var usedClean = false
            var response = executeProbe(platformHeaders)

            if (response.code == 403 || response.code == 400) {
                response.close()
                usedClean = true
                response = executeProbe(CentralApiConfig.getCleanHeaders())

                if (response.code == 403 || response.code == 400) {
                    response.close()
                    response = executeProbe(
                        mapOf(
                            "User-Agent" to "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36",
                            "Accept" to "*/*"
                        )
                    )
                }
            }

            val code = response.code
            val acceptRanges = response.header("Accept-Ranges")
            val contentRange = response.header("Content-Range")
            val contentLength = response.header("Content-Length")?.toLongOrNull() ?: 0L
            val finalEffectiveUrl = response.request.url.toString()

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
            ProbeResult(
                totalLength = total,
                supportsRange = rangeSupported,
                effectiveUrl = finalEffectiveUrl,
                preferCleanHeaders = usedClean
            )
        } catch (_: Exception) {
            ProbeResult(
                totalLength = 0L,
                supportsRange = false,
                effectiveUrl = url,
                preferCleanHeaders = false
            )
        }
    }

    /**
     * Scales concurrent TCP sockets aggressively based on file size (up to 8 parallel sockets)
     * when Turbo Download Acceleration is enabled.
     */
    fun calculateOptimalThreads(sizeBytes: Long): Int {
        if (!userSettings.downloadAcceleration.value) return 1
        return when {
            sizeBytes >= 20 * 1024 * 1024L -> 8 // >= 20 MB -> 8 parallel sockets
            sizeBytes >= 6 * 1024 * 1024L -> 6  // 6-20 MB -> 6 parallel sockets
            sizeBytes >= 1 * 1024 * 1024L -> 4  // 1-6 MB  -> 4 parallel sockets
            sizeBytes >= 256 * 1024L -> 2       // 256KB-1MB -> 2 parallel sockets
            else -> 1
        }
    }

    /**
     * Race-free segment tracker supporting atomic work-stealing between fast & slow sockets.
     */
    private class DownloadSegment(
        val segmentId: Int,
        startByte: Long,
        initialEndByte: Long
    ) {
        @Volatile
        var nextWriteOffset: Long = startByte
            private set

        @Volatile
        var endByte: Long = initialEndByte
            private set

        val isCompleted = AtomicBoolean(false)

        @Synchronized
        fun getSnapshotStartAndEnd(): Pair<Long, Long> = nextWriteOffset to endByte

        @Synchronized
        fun getRemainingBytes(): Long = max(0L, endByte - nextWriteOffset + 1L)

        /**
         * Atomically reserves up to [wantedBytes] from the current offset before disk write.
         * Guarantees stolen tail bytes can never be overwritten by the original thread.
         */
        @Synchronized
        fun claimWriteRange(wantedBytes: Int): Pair<Long, Int> {
            val avail = endByte - nextWriteOffset + 1L
            if (avail <= 0L) return nextWriteOffset to 0
            val toWrite = min(wantedBytes.toLong(), avail).toInt()
            val writeStart = nextWriteOffset
            nextWriteOffset += toWrite
            return writeStart to toWrite
        }

        /**
         * Splits the remaining tail of this segment in half if >= 1 MB remains.
         */
        @Synchronized
        fun tryStealHalf(newSegmentId: Int): DownloadSegment? {
            if (isCompleted.get()) return null
            val avail = endByte - nextWriteOffset + 1L
            if (avail < 1024L * 1024L) return null // Keep at least 1MB to justify new socket
            val stealStart = nextWriteOffset + (avail / 2L)
            val stolenEnd = endByte
            if (stealStart > stolenEnd) return null
            endByte = stealStart - 1L
            return DownloadSegment(newSegmentId, stealStart, stolenEnd)
        }
    }

    /**
     * Performs a high-speed multi-threaded accelerated download with dynamic work-stealing.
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
        val remainingBytes = totalBytes - startOffset
        if (remainingBytes <= 0) return@withContext

        val numThreads = calculateOptimalThreads(remainingBytes)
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

        // Pre-allocate destination file once to eliminate filesystem extent locking across threads
        if (startOffset == 0L && totalBytes > 0L) {
            try {
                RandomAccessFile(targetFile, "rw").use { it.setLength(totalBytes) }
            } catch (_: Exception) {
                // Non-fatal if filesystem doesn't support pre-allocation
            }
        }

        val globalDownloadedBytes = AtomicLong(startOffset)
        val speedCalculator = RollingSpeedCalculator()
        val lastUiTime = AtomicLong(System.currentTimeMillis())

        val progressCallback: (Int) -> Unit = { bytesDelta ->
            val currentTotal = globalDownloadedBytes.addAndGet(bytesDelta.toLong())
            speedCalculator.addBytes(bytesDelta.toLong())

            val now = System.currentTimeMillis()
            val prev = lastUiTime.get()
            if (now - prev >= 200 && lastUiTime.compareAndSet(prev, now)) {
                val speed = speedCalculator.getCurrentSpeedBytesPerSec()
                val percent = if (totalBytes > 0) ((currentTotal * 100) / totalBytes).toInt().coerceIn(0, 100) else 0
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

        // Divide un-downloaded portion into initial segments
        val partSize = remainingBytes / numThreads
        val activeSegments = CopyOnWriteArrayList<DownloadSegment>()
        val nextSegmentId = AtomicInteger(numThreads)

        for (i in 0 until numThreads) {
            val segStart = startOffset + (i * partSize)
            val segEnd = if (i == numThreads - 1) totalBytes - 1 else startOffset + ((i + 1) * partSize) - 1
            activeSegments.add(DownloadSegment(i, segStart, segEnd))
        }

        val writeBatchSize = (userSettings.bufferSizeKb.value * 1024).coerceIn(256 * 1024, 512 * 1024)

        coroutineScope {
            val jobs = activeSegments.indices.map { workerIndex ->
                launch(Dispatchers.IO) {
                    var currentSegment: DownloadSegment? = activeSegments[workerIndex]
                    while (currentSegment != null && isActive) {
                        try {
                            downloadSingleSegmentWithRetry(
                                url = url,
                                targetFile = targetFile,
                                segment = currentSegment,
                                writeBatchSize = writeBatchSize,
                                originalPlatformUrl = originalPlatformUrl,
                                preferCleanHeaders = preferCleanHeaders,
                                onBytesReceived = progressCallback
                            )
                        } finally {
                            currentSegment.isCompleted.set(true)
                        }

                        // Dynamic Work-Stealing: Find the segment with the largest remaining bytes and split it
                        var stolen: DownloadSegment? = null
                        val donor = activeSegments
                            .filter { !it.isCompleted.get() }
                            .maxByOrNull { it.getRemainingBytes() }

                        if (donor != null && donor.getRemainingBytes() >= 1024L * 1024L) {
                            stolen = donor.tryStealHalf(nextSegmentId.getAndIncrement())
                            if (stolen != null) {
                                activeSegments.add(stolen)
                            }
                        }
                        currentSegment = stolen
                    }
                }
            }
            jobs.joinAll()
        }

        // Final 100% progress update
        val finalDownloaded = globalDownloadedBytes.get().coerceAtLeast(totalBytes)
        onProgress(
            DownloadMetrics(
                downloadedBytes = finalDownloaded,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                percent = 100,
                remainingSeconds = 0L
            )
        )
    }

    /**
     * Downloads a single segment using staged 256KB-512KB flash writes and per-socket auto-retry.
     */
    private suspend fun downloadSingleSegmentWithRetry(
        url: String,
        targetFile: File,
        segment: DownloadSegment,
        writeBatchSize: Int,
        originalPlatformUrl: String?,
        preferCleanHeaders: Boolean,
        onBytesReceived: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val maxRetries = 3
        var retryCount = 0
        var useClean = preferCleanHeaders

        while (segment.getRemainingBytes() > 0 && isActive) {
            val (currentStart, endByte) = segment.getSnapshotStartAndEnd()
            if (currentStart > endByte) break

            try {
                val headers = if (useClean) {
                    CentralApiConfig.getCleanHeaders()
                } else {
                    CentralApiConfig.getPlatformHeaders(url, originalPlatformUrl)
                }

                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=$currentStart-$endByte")
                    .header("Accept-Encoding", "identity")
                    .header("Accept", "*/*")
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                val response = multiSocketClient.newCall(reqBuilder.build()).execute()
                response.use { resp ->
                    val code = resp.code

                    if ((code == 403 || code == 400) && !useClean) {
                        useClean = true
                        return@use
                    }

                    // Server ignored Range header for a non-zero segment; abort parallel mode to prevent file corruption
                    if (currentStart > 0L && code == 200) {
                        throw IllegalStateException("HTTP 416 Server ignored Range header for segment starting at $currentStart")
                    }

                    if (code != 206 && code != 200) {
                        if (code == 403 || code == 416 || code == 401 || code == 429) {
                            throw IllegalStateException("Range part failed with HTTP $code")
                        }
                        retryCount++
                        if (retryCount >= maxRetries) {
                            throw IllegalStateException("Range part failed with HTTP $code after $retryCount retries")
                        }
                        delay(250L * retryCount)
                        return@use
                    }

                    val body = resp.body ?: throw IllegalStateException("Empty body on range part")
                    body.byteStream().use { stream ->
                        RandomAccessFile(targetFile, "rw").use { raf ->
                            val stagingBuffer = ByteArray(writeBatchSize)
                            var stagedBytes = 0
                            var segmentFullyDone = false

                            while (isActive && !segmentFullyDone) {
                                val remaining = segment.getRemainingBytes()
                                if (remaining <= 0L) {
                                    segmentFullyDone = true
                                    break
                                }

                                val maxReadable = min(
                                    (stagingBuffer.size - stagedBytes).toLong(),
                                    remaining
                                ).toInt().coerceAtLeast(0)

                                val readNow = if (maxReadable > 0) {
                                    stream.read(stagingBuffer, stagedBytes, min(65536, maxReadable))
                                } else {
                                    0
                                }
                                val hitEof = readNow == -1
                                if (readNow > 0) {
                                    stagedBytes += readNow
                                    retryCount = 0
                                }

                                val shouldFlush = stagedBytes >= writeBatchSize ||
                                    hitEof ||
                                    stagedBytes >= segment.getRemainingBytes()

                                if (shouldFlush && stagedBytes > 0) {
                                    val (writeStart, toWrite) = segment.claimWriteRange(stagedBytes)
                                    if (toWrite <= 0) {
                                        // Tail was stolen by another faster worker
                                        segmentFullyDone = true
                                    } else {
                                        raf.seek(writeStart)
                                        raf.write(stagingBuffer, 0, toWrite)
                                        onBytesReceived(toWrite)
                                        if (toWrite < stagedBytes) {
                                            segmentFullyDone = true
                                        }
                                    }
                                    stagedBytes = 0
                                }

                                if (hitEof && !segmentFullyDone) {
                                    if (segment.getRemainingBytes() > 0L) {
                                        throw java.io.IOException("Unexpected EOF in segment ${segment.segmentId}, ${segment.getRemainingBytes()} bytes remaining")
                                    }
                                    segmentFullyDone = true
                                }
                            }
                        }
                    }
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.message?.contains("HTTP 403") == true ||
                    e.message?.contains("HTTP 416") == true ||
                    e.message?.contains("HTTP 429") == true
                ) {
                    throw e
                }
                retryCount++
                if (retryCount >= maxRetries) {
                    throw e
                }
                delay(300L * retryCount)
            }
        }
    }

    /**
     * Continuous Single-Stream Download for non-Range servers or small files.
     * Uses staged 256KB-512KB flash writes to avoid slow small-write syscalls.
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

        var currentResponse = okHttpClient.newCall(requestBuilder.build()).execute()
        if (useOffset > 0 && currentResponse.code == 416) {
            currentResponse.close()
            useOffset = 0L
            val freshBuilder = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Accept", "*/*")
            headers.forEach { (k, v) -> freshBuilder.header(k, v) }
            currentResponse = okHttpClient.newCall(freshBuilder.build()).execute()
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
            currentResponse = okHttpClient.newCall(cleanBuilder.build()).execute()

            if (currentResponse.code == 403 || currentResponse.code == 400) {
                currentResponse.close()
                val mobileBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "*/*")
                if (useOffset > 0 && supportsRange) {
                    mobileBuilder.header("Range", "bytes=$useOffset-")
                }
                currentResponse = okHttpClient.newCall(mobileBuilder.build()).execute()
            }
        }
        val response = currentResponse
        val code = response.code

        val finalTotal: Long
        var currentDownloaded = useOffset

        response.use { resp ->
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

            val writeBatchSize = (userSettings.bufferSizeKb.value * 1024).coerceIn(256 * 1024, 512 * 1024)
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
                    min(65536, stagingBuffer.size - stagedBytes)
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
                        val percent = if (finalTotal > 0) ((currentDownloaded * 100) / finalTotal).toInt().coerceIn(0, 100) else 0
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
}
