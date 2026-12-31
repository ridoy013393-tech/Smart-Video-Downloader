package com.example.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/**
 * Real, lossless on-device media processing powered by Android MediaExtractor + MediaMuxer:
 *  - Extract audio track from any video file into an `.m4a` audio file.
 *  - Trim any audio or video clip between [startMs] and [endMs].
 */
object AudioToolsHelper {

    private fun getOutputDirectory(): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dir = File(downloads, "SmartVideoDownloader")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF _-]"), "_")
            .trim()
            .take(48)
            .ifBlank { "media_clip" }
    }

    private fun configureExtractor(extractor: MediaExtractor, context: Context, track: MediaTrack) {
        val path = track.filePath
        if (!path.isNullOrBlank() && File(path).exists()) {
            extractor.setDataSource(path)
        } else {
            val uri: Uri = track.mediaUri
            extractor.setDataSource(context, uri, null)
        }
    }

    private fun copyFlags(sampleFlags: Int): Int {
        var flags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            (sampleFlags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0
        ) {
            flags = flags or MediaCodec.BUFFER_FLAG_PARTIAL_FRAME
        }
        return flags
    }

    /**
     * Losslessly extracts the audio track from a video file into an `.m4a` file saved in Downloads.
     */
    suspend fun extractAudioToM4a(
        context: Context,
        track: MediaTrack
    ): Result<File> = withContext(Dispatchers.IO) {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        val outFile = File(
            getOutputDirectory(),
            "${sanitizeFileName(track.title)}_audio_${System.currentTimeMillis() % 10000}.m4a"
        )
        return@withContext try {
            extractor = MediaExtractor()
            configureExtractor(extractor, context, track)

            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFormat == null) {
                return@withContext Result.failure(IllegalStateException("এই ভিডিওতে আলাদা অডিও ট্র্যাক পাওয়া যায়নি।"))
            }

            extractor.selectTrack(audioTrackIdx)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val dstTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val bufferSize = runCatching { audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }
                .getOrDefault(256 * 1024)
                .coerceAtLeast(128 * 1024)
            val buffer = ByteBuffer.allocate(bufferSize)
            val info = MediaCodec.BufferInfo()
            var lastPts = -1L

            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                val rawPts = extractor.sampleTime.coerceAtLeast(0L)
                val safePts = if (rawPts <= lastPts) lastPts + 1L else rawPts
                lastPts = safePts
                info.presentationTimeUs = safePts
                info.flags = copyFlags(extractor.sampleFlags)
                muxer.writeSampleData(dstTrack, buffer, info)
                extractor.advance()
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(outFile.absolutePath),
                arrayOf("audio/mp4"),
                null
            )
            Result.success(outFile)
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
        }
    }

    /**
     * Losslessly trims an audio or video file between [startMs] and [endMs] and saves to Downloads.
     */
    suspend fun trimMediaClip(
        context: Context,
        track: MediaTrack,
        startMs: Long,
        endMs: Long
    ): Result<File> = withContext(Dispatchers.IO) {
        val safeStartUs = (startMs.coerceAtLeast(0L)) * 1000L
        val safeEndUs = (endMs.coerceAtLeast(startMs + 500L)) * 1000L
        val isAudioOnly = track.mediaType == com.example.data.model.MediaType.AUDIO
        val ext = if (isAudioOnly) "m4a" else "mp4"
        val mimeOut = if (isAudioOnly) "audio/mp4" else "video/mp4"

        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        val outFile = File(
            getOutputDirectory(),
            "${sanitizeFileName(track.title)}_trim_${System.currentTimeMillis() % 10000}.$ext"
        )
        return@withContext try {
            extractor = MediaExtractor()
            configureExtractor(extractor, context, track)

            val trackMap = mutableMapOf<Int, Int>()
            var maxBufSize = 512 * 1024
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val keep = if (isAudioOnly) {
                    mime.startsWith("audio/")
                } else {
                    mime.startsWith("video/") || mime.startsWith("audio/")
                }
                if (keep) {
                    extractor.selectTrack(i)
                    trackMap[i] = muxer.addTrack(format)
                    val sz = runCatching { format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(0)
                    if (sz > maxBufSize) maxBufSize = sz
                }
            }
            if (trackMap.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("ট্রিম করার মতো উপযুক্ত মিডিয়া ট্র্যাক পাওয়া যায়নি।"))
            }

            muxer.start()
            if (safeStartUs > 0L) {
                extractor.seekTo(safeStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            val buffer = ByteBuffer.allocate(maxBufSize.coerceAtLeast(256 * 1024))
            val info = MediaCodec.BufferInfo()
            val lastPtsByTrack = mutableMapOf<Int, Long>()
            var basePtsUs: Long? = null

            while (true) {
                val srcTrack = extractor.sampleTrackIndex
                if (srcTrack < 0) break
                val dstTrack = trackMap[srcTrack]
                if (dstTrack == null) {
                    extractor.advance()
                    continue
                }
                val rawTimeUs = extractor.sampleTime
                if (rawTimeUs > safeEndUs) break
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                if (basePtsUs == null) basePtsUs = rawTimeUs.coerceAtLeast(0L)
                val relPts = (rawTimeUs - (basePtsUs ?: 0L)).coerceAtLeast(0L)
                val prev = lastPtsByTrack[dstTrack]
                val safePts = if (prev != null && relPts <= prev) prev + 1L else relPts
                lastPtsByTrack[dstTrack] = safePts
                info.presentationTimeUs = safePts
                info.flags = copyFlags(extractor.sampleFlags)
                muxer.writeSampleData(dstTrack, buffer, info)
                extractor.advance()
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(outFile.absolutePath),
                arrayOf(mimeOut),
                null
            )
            Result.success(outFile)
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
        }
    }
}
