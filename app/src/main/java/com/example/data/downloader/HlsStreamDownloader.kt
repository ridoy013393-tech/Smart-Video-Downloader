package com.example.data.downloader

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import com.example.data.remote.CentralApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * High-speed HLS (.m3u8) Video Stream Downloader.
 *
 * Handles:
 *  - Master playlist -> auto-selects highest bandwidth video variant
 *  - Relative & absolute segment URLs
 *  - #EXT-X-MAP initialization segment (fMP4 HLS)
 *  - #EXT-X-KEY:METHOD=AES-128 decryption
 *  - Parallel segment fetching (up to 6 concurrent workers) with per-segment retry
 *  - Referer / Origin / Cookie / Chrome User-Agent forwarding (with clean-header fallback on 403)
 *  - Fast remux from MPEG-TS (.ts) to universally playable .mp4 via Android MediaMuxer when supported
 */
class HlsStreamDownloader(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    data class HlsProgress(
        val downloadedBytes: Long,
        val totalBytesEstimate: Long,
        val percent: Int,
        val speedBytesPerSec: Long,
        val remainingSeconds: Long,
        val isRemuxing: Boolean = false
    )

    private data class HlsKey(
        val keyBytes: ByteArray,
        val ivBytes: ByteArray?
    )

    private data class HlsSegment(
        val index: Int,
        val url: String,
        val sequenceNumber: Long,
        val key: HlsKey?
    )

    private data class MediaPlaylist(
        val initSegmentUrl: String?,
        val segments: List<HlsSegment>,
        val isFmp4: Boolean
    )

    suspend fun downloadHlsStream(
        playlistUrl: String,
        targetFile: File,
        originalPlatformUrl: String? = null,
        onProgress: (HlsProgress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "hls_${System.currentTimeMillis()}_${targetFile.name.hashCode()}")
        tempDir.mkdirs()

        try {
            val playlist = resolveMediaPlaylist(playlistUrl, originalPlatformUrl, depth = 0)
                ?: throw IOException("HLS ভিডিও প্লেলিস্ট পড়া যায়নি।")

            if (playlist.segments.isEmpty()) {
                throw IOException("ভিডিওর কোনো সেগমেন্ট পাওয়া যায়নি।")
            }

            val totalSegments = playlist.segments.size + (if (playlist.initSegmentUrl != null) 1 else 0)
            val completedCount = AtomicInteger(0)
            val totalDownloadedBytes = AtomicLong(0L)
            val startTime = System.currentTimeMillis()
            val lastEmitTime = AtomicLong(startTime)

            fun emitProgress(force: Boolean = false, isRemuxing: Boolean = false) {
                val now = System.currentTimeMillis()
                val prev = lastEmitTime.get()
                if (!force && now - prev < 350L) return
                lastEmitTime.set(now)

                val done = completedCount.get().coerceAtLeast(1)
                val bytes = totalDownloadedBytes.get()
                val elapsedSec = ((now - startTime) / 1000.0).coerceAtLeast(0.5)
                val speed = (bytes / elapsedSec).toLong()
                val estimatedTotal = if (done > 0) (bytes * totalSegments) / done else bytes
                val percent = ((done * 98) / totalSegments).coerceIn(1, 98)
                val remBytes = (estimatedTotal - bytes).coerceAtLeast(0L)
                val eta = if (speed > 0) remBytes / speed else 0L

                onProgress(
                    HlsProgress(
                        downloadedBytes = bytes,
                        totalBytesEstimate = estimatedTotal.coerceAtLeast(bytes),
                        percent = if (isRemuxing) 99 else percent,
                        speedBytesPerSec = speed,
                        remainingSeconds = eta,
                        isRemuxing = isRemuxing
                    )
                )
            }

            // 1. Download init segment if fMP4
            val initFile: File? = playlist.initSegmentUrl?.let { initUrl ->
                val f = File(tempDir, "init.mp4")
                val data = fetchBytesWithRetry(initUrl, originalPlatformUrl)
                f.writeBytes(data)
                totalDownloadedBytes.addAndGet(data.size.toLong())
                completedCount.incrementAndGet()
                emitProgress()
                f
            }

            // 2. Download all media segments concurrently (6 parallel workers)
            val semaphore = Semaphore(6)
            val segmentFiles = arrayOfNulls<File>(playlist.segments.size)

            coroutineScope {
                val jobs = playlist.segments.map { seg ->
                    async {
                        semaphore.withPermit {
                            if (!currentCoroutineContext().isActive) return@withPermit
                            val segFile = File(tempDir, String.format(Locale.ROOT, "seg_%06d.bin", seg.index))
                            val rawBytes = fetchBytesWithRetry(seg.url, originalPlatformUrl)
                            val finalBytes = if (seg.key != null) {
                                decryptAes128(rawBytes, seg.key, seg.sequenceNumber)
                            } else {
                                rawBytes
                            }
                            segFile.writeBytes(finalBytes)
                            segmentFiles[seg.index] = segFile
                            totalDownloadedBytes.addAndGet(finalBytes.size.toLong())
                            completedCount.incrementAndGet()
                            emitProgress()
                        }
                    }
                }
                jobs.awaitAll()
            }

            if (!currentCoroutineContext().isActive) {
                throw kotlinx.coroutines.CancellationException("HLS download cancelled")
            }

            // Verify every segment exists
            val missingIdx = segmentFiles.indexOfFirst { it == null || !it.exists() || it.length() == 0L }
            if (missingIdx != -1) {
                throw IOException("HLS সেগমেন্ট #$missingIdx অসম্পূর্ণ রয়ে গেছে। আবার চেষ্টা করুন।")
            }

            emitProgress(force = true, isRemuxing = true)

            // 3. Concatenate segments sequentially
            val combinedRaw = if (playlist.isFmp4) {
                targetFile
            } else {
                File(tempDir, "combined.ts")
            }
            if (combinedRaw.exists()) combinedRaw.delete()

            val copyBuf = ByteArray(256 * 1024)
            BufferedOutputStream(FileOutputStream(combinedRaw), 512 * 1024).use { out ->
                initFile?.inputStream()?.use { input ->
                    var r: Int
                    while (input.read(copyBuf).also { r = it } != -1) {
                        out.write(copyBuf, 0, r)
                    }
                }
                for (sf in segmentFiles) {
                    sf ?: continue
                    sf.inputStream().use { input ->
                        var r: Int
                        while (input.read(copyBuf).also { r = it } != -1) {
                            out.write(copyBuf, 0, r)
                        }
                    }
                }
                out.flush()
            }

            // 4. For MPEG-TS, attempt clean remux to MP4 so every Android gallery/player opens it!
            val finalOutput: File = if (playlist.isFmp4) {
                combinedRaw
            } else {
                val mp4Out = targetFile
                if (mp4Out.exists()) mp4Out.delete()
                val remuxed = remuxTsToMp4(combinedRaw, mp4Out)
                if (remuxed && mp4Out.exists() && mp4Out.length() > 1024L) {
                    mp4Out
                } else {
                    // Fallback: copy valid MPEG-TS stream directly (playable in Media3/ExoPlayer)
                    val tsTarget = File(targetFile.parentFile ?: context.filesDir, targetFile.nameWithoutExtension + ".ts")
                    if (tsTarget.exists()) tsTarget.delete()
                    combinedRaw.copyTo(tsTarget, overwrite = true)
                    tsTarget
                }
            }

            val finalBytes = finalOutput.length()
            onProgress(
                HlsProgress(
                    downloadedBytes = finalBytes,
                    totalBytesEstimate = finalBytes,
                    percent = 100,
                    speedBytesPerSec = 0L,
                    remainingSeconds = 0L,
                    isRemuxing = false
                )
            )
            finalOutput
        } finally {
            try {
                tempDir.deleteRecursively()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveMediaPlaylist(
        url: String,
        refererUrl: String?,
        depth: Int
    ): MediaPlaylist? {
        if (depth > 3) return null
        val text = String(fetchBytesWithRetry(url, refererUrl), Charsets.UTF_8)
        if (!text.trimStart().startsWith("#EXTM3U")) return null

        val baseUrl = url.toHttpUrlOrNull()
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        // Check if master playlist -> pick highest bandwidth variant
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF:", true) }) {
            var bestUrl: String? = null
            var bestScore = -1L
            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF:", true)) {
                    val bw = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE).find(line)
                        ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val h = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE).find(line)
                        ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val nextLine = lines.drop(i + 1).firstOrNull { !it.startsWith("#") }
                    val score = if (h > 0) h * 1_000_000L + bw else bw
                    if (!nextLine.isNullOrBlank() && score > bestScore) {
                        bestScore = score
                        bestUrl = baseUrl?.resolve(nextLine)?.toString() ?: nextLine
                    }
                }
                i++
            }
            return bestUrl?.let { resolveMediaPlaylist(it, refererUrl ?: url, depth + 1) }
        }

        // Media playlist parsing
        var initSegmentUrl: String? = null
        var currentKey: HlsKey? = null
        var mediaSequence = 0L
        val segments = mutableListOf<HlsSegment>()
        var isFmp4 = false
        val keyCache = mutableMapOf<String, ByteArray>()

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", true) -> {
                    mediaSequence = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXT-X-MAP:", true) -> {
                    val uriMatch = Regex("""URI="([^"]+)"""", RegexOption.IGNORE_CASE).find(line)
                    val raw = uriMatch?.groupValues?.getOrNull(1)
                    if (!raw.isNullOrBlank()) {
                        initSegmentUrl = baseUrl?.resolve(raw)?.toString() ?: raw
                        isFmp4 = true
                    }
                }
                line.startsWith("#EXT-X-KEY:", true) -> {
                    val method = Regex("""METHOD=([^,]+)""", RegexOption.IGNORE_CASE).find(line)
                        ?.groupValues?.getOrNull(1)?.trim()?.uppercase(Locale.ROOT)
                    if (method == "NONE" || method.isNullOrBlank()) {
                        currentKey = null
                    } else if (method == "AES-128") {
                        val keyUriRaw = Regex("""URI="([^"]+)"""", RegexOption.IGNORE_CASE).find(line)
                            ?.groupValues?.getOrNull(1)
                        val ivHex = Regex("""IV=0x([0-9a-fA-F]+)""", RegexOption.IGNORE_CASE).find(line)
                            ?.groupValues?.getOrNull(1)
                        if (!keyUriRaw.isNullOrBlank()) {
                            val keyUrl = baseUrl?.resolve(keyUriRaw)?.toString() ?: keyUriRaw
                            val keyBytes = keyCache.getOrPut(keyUrl) {
                                val bytes = fetchBytesWithRetry(keyUrl, refererUrl ?: url)
                                if (bytes.size != 16) {
                                    throw IOException("HLS এনক্রিপশন কী অবৈধ (${bytes.size} বাইট)।")
                                }
                                bytes
                            }
                            val ivBytes = ivHex?.let { hexToBytes(it) }
                            currentKey = HlsKey(keyBytes = keyBytes, ivBytes = ivBytes)
                        }
                    } else {
                        throw IOException("এই ভিডিওটি DRM/এনক্রিপ্টেড (${method}) হওয়ায় ডাউনলোড করা যাবে না।")
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    val segUrl = baseUrl?.resolve(line)?.toString() ?: line
                    if (segUrl.lowercase(Locale.ROOT).contains(".m4s")) isFmp4 = true
                    segments.add(
                        HlsSegment(
                            index = segments.size,
                            url = segUrl,
                            sequenceNumber = mediaSequence + segments.size,
                            key = currentKey
                        )
                    )
                }
            }
        }

        return MediaPlaylist(
            initSegmentUrl = initSegmentUrl,
            segments = segments,
            isFmp4 = isFmp4
        )
    }

    private fun fetchBytesWithRetry(url: String, refererUrl: String?): ByteArray {
        var lastError: Exception? = null
        var useClean = false
        for (attempt in 1..4) {
            if (Thread.currentThread().isInterrupted) {
                throw IOException("Download interrupted")
            }
            try {
                val headers = if (useClean) {
                    CentralApiConfig.getCleanHeaders()
                } else {
                    val map = CentralApiConfig.getPlatformHeaders(url, refererUrl).toMutableMap()
                    try {
                        val cookie = CookieManager.getInstance()?.getCookie(url)
                            ?: refererUrl?.let { CookieManager.getInstance()?.getCookie(it) }
                        if (!cookie.isNullOrBlank()) map["Cookie"] = cookie
                    } catch (_: Exception) {
                    }
                    map
                }

                val reqBuilder = Request.Builder().url(url)
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 403 || resp.code == 400) {
                        useClean = !useClean
                        throw IOException("HTTP ${resp.code}")
                    }
                    if (!resp.isSuccessful) {
                        throw IOException("HTTP ${resp.code}")
                    }
                    return resp.body?.bytes() ?: throw IOException("Empty response")
                }
            } catch (e: Exception) {
                lastError = e
                if (attempt < 4) {
                    try {
                        Thread.sleep(500L * attempt)
                    } catch (ie: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw ie
                    }
                }
            }
        }
        throw lastError ?: IOException("সেগমেন্ট ডাউনলোড ব্যর্থ হয়েছে: $url")
    }

    private fun decryptAes128(data: ByteArray, key: HlsKey, sequenceNumber: Long): ByteArray {
        val iv = key.ivBytes ?: ByteArray(16).also { buf ->
            var seq = sequenceNumber
            for (i in 15 downTo 8) {
                buf[i] = (seq and 0xFF).toByte()
                seq = seq ushr 8
            }
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.keyBytes, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val padded = hex.padStart(32, '0').takeLast(32)
        val out = ByteArray(16)
        for (i in 0 until 16) {
            out[i] = padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }

    private fun remuxTsToMp4(inputTs: File, outputMp4: File): Boolean {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        return try {
            extractor = MediaExtractor().apply { setDataSource(inputTs.absolutePath) }
            muxer = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackIndexMap = mutableMapOf<Int, Int>()
            val lastPtsByTrack = mutableMapOf<Int, Long>()
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    trackIndexMap[i] = muxer.addTrack(format)
                }
            }
            if (trackIndexMap.isEmpty()) return false

            muxer.start()
            val buffer = ByteBuffer.allocate(1024 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            while (true) {
                val trackIndex = extractor.sampleTrackIndex
                if (trackIndex < 0) break
                val dstTrack = trackIndexMap[trackIndex]
                if (dstTrack == null) {
                    extractor.advance()
                    continue
                }
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break
                val rawPts = extractor.sampleTime.coerceAtLeast(0L)
                val prevPts = lastPtsByTrack[dstTrack]
                val safePts = if (prevPts != null && rawPts <= prevPts) prevPts + 1L else rawPts
                lastPtsByTrack[dstTrack] = safePts
                bufferInfo.presentationTimeUs = safePts
                val sampleFlags = extractor.sampleFlags
                var codecFlags = 0
                if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    (sampleFlags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0
                ) {
                    codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_PARTIAL_FRAME
                }
                bufferInfo.flags = codecFlags
                muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                extractor.advance()
            }
            true
        } catch (_: Exception) {
            try { outputMp4.delete() } catch (_: Exception) {}
            false
        } finally {
            try { muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { extractor?.release() } catch (_: Exception) {}
        }
    }
}
