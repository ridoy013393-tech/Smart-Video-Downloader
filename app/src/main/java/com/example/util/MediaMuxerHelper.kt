package com.example.util

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.max

/**
 * Universal Native FFmpeg-Equivalent Media Muxer & Stream Merger with Detailed Diagnostic Logging
 *
 * Captures real-time stdout/stderr diagnostic logs during finalization to diagnose codec compatibility,
 * container stream mappings, PTS/DTS drift, buffer health, and track finalization statuses.
 */
object MediaMuxerHelper {

    private const val TAG = "MediaMuxerHelper"
    private const val DEFAULT_VIDEO_BUFFER = 2 * 1024 * 1024 // 2 MB
    private const val DEFAULT_AUDIO_BUFFER = 512 * 1024     // 512 KB
    private const val MAX_LOG_HISTORY = 500

    private val logHistory = ConcurrentLinkedQueue<String>()
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private fun setExtractorDataSourceSafely(extractor: MediaExtractor, file: File): Boolean {
        if (!file.exists() || file.length() < 32L) return false
        return try {
            FileInputStream(file).use { fis ->
                extractor.setDataSource(fis.fd, 0L, file.length())
            }
            true
        } catch (_: Exception) {
            try {
                extractor.setDataSource(file.absolutePath)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    data class CodecCompatibilityReport(
        val isCompatible: Boolean,
        val recommendedContainer: Int, // MediaMuxer.OutputFormat
        val videoCodecMime: String?,
        val audioCodecMime: String?,
        val diagnosticNotes: String
    )

    /**
     * Appends a stdout log message to the in-memory diagnostic buffer and Logcat.
     */
    fun logStdout(message: String) {
        val timestamp = dateFormat.format(Date())
        val formatted = "[$timestamp] [FFMPEG-MERGE:STDOUT] $message"
        Log.i(TAG, formatted)
        appendLog(formatted)
    }

    /**
     * Appends a stderr log message to the in-memory diagnostic buffer and Logcat.
     */
    fun logStderr(message: String) {
        val timestamp = dateFormat.format(Date())
        val formatted = "[$timestamp] [FFMPEG-MERGE:STDERR] $message"
        Log.e(TAG, formatted)
        appendLog(formatted)
    }

    private fun appendLog(logLine: String) {
        logHistory.add(logLine)
        while (logHistory.size > MAX_LOG_HISTORY) {
            logHistory.poll()
        }
    }

    /**
     * Retrieves the complete diagnostic log buffer as a formatted string.
     */
    fun getDiagnosticLogs(): String {
        return logHistory.joinToString("\n")
    }

    /**
     * Clears all diagnostic logs.
     */
    fun clearDiagnosticLogs() {
        logHistory.clear()
    }

    /**
     * Combines separate video and audio elementary streams into a unified MP4/WebM container.
     * Interleaves samples by presentation timestamp (PTS) and records full stdout/stderr traces.
     */
    fun muxVideoAndAudio(
        videoFile: File,
        audioFile: File,
        outputFile: File,
        onProgress: ((Float) -> Unit)? = null
    ): Boolean {
        logStdout("==================== FINALIZATION MERGE PIPELINE STARTED ====================")
        logStdout("Input #0 (Video Source): '${videoFile.absolutePath}' (Size: ${videoFile.length()} bytes)")
        logStdout("Input #1 (Audio Source): '${audioFile.absolutePath}' (Size: ${audioFile.length()} bytes)")
        logStdout("Target Output Container: '${outputFile.absolutePath}'")

        if (!videoFile.exists() || videoFile.length() <= 0) {
            logStderr("FATAL: Video source file does not exist or has 0 bytes.")
            return false
        }

        // If companion audio file is missing or 0 bytes, fallback directly to video file
        if (!audioFile.exists() || audioFile.length() <= 0) {
            logStderr("WARN: Companion audio stream is missing or empty. Bypassing muxer and retaining video.")
            return copyFileSafely(videoFile, outputFile)
        }

        var videoExtractor: MediaExtractor? = null
        var audioExtractor: MediaExtractor? = null
        var mediaMuxer: MediaMuxer? = null
        var tempTranscodedAudio: File? = null

        val tempOutputDir = outputFile.parentFile ?: videoFile.parentFile
        val tempOutputFile = File(tempOutputDir, "mux_tmp_${System.currentTimeMillis()}_${outputFile.name}")

        try {
            videoExtractor = MediaExtractor()
            if (!setExtractorDataSourceSafely(videoExtractor, videoFile)) {
                logStderr("Failed to set data source for video file: ${videoFile.name}")
                return copyFileSafely(videoFile, outputFile)
            }

            audioExtractor = MediaExtractor()
            if (!setExtractorDataSourceSafely(audioExtractor, audioFile)) {
                logStderr("Failed to set data source for audio file: ${audioFile.name}")
                return copyFileSafely(videoFile, outputFile)
            }

            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null

            // 1. Discover and probe video tracks
            val videoTrackCount = videoExtractor.trackCount
            logStdout("Probing Input #0 (Video): Found $videoTrackCount tracks.")
            for (i in 0 until videoTrackCount) {
                val format = videoExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: "unknown"
                val width = if (format.containsKey(MediaFormat.KEY_WIDTH)) format.getInteger(MediaFormat.KEY_WIDTH) else -1
                val height = if (format.containsKey(MediaFormat.KEY_HEIGHT)) format.getInteger(MediaFormat.KEY_HEIGHT) else -1
                val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) / 1000 else -1L

                logStdout("  Stream #0:$i: MIME=$mime, Resolution=${width}x$height, Duration=${duration}ms")

                if (mime.startsWith("video/") && videoTrackIndex < 0) {
                    videoTrackIndex = i
                    videoFormat = format
                }
            }

            // 2. Discover and probe audio tracks
            val audioTrackCount = audioExtractor.trackCount
            logStdout("Probing Input #1 (Audio): Found $audioTrackCount tracks.")
            for (i in 0 until audioTrackCount) {
                val format = audioExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: "unknown"
                val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else -1
                val channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else -1
                val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) / 1000 else -1L

                logStdout("  Stream #1:$i: MIME=$mime, SampleRate=${sampleRate}Hz, Channels=$channelCount, Duration=${duration}ms")

                if (mime.startsWith("audio/") && audioTrackIndex < 0) {
                    audioTrackIndex = i
                    audioFormat = format
                }
            }

            // Fallback check: If audio file lacks an audio track, check if video source itself has an embedded audio stream
            if (audioTrackIndex < 0 || audioFormat == null) {
                logStderr("WARN: No audio track found in Input #1. Checking Input #0 for existing audio streams...")
                for (i in 0 until videoTrackCount) {
                    val format = videoExtractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        logStdout("SUCCESS: Input #0 already contains self-sufficient audio track (MIME: $mime). Bypassing merge.")
                        videoExtractor.release()
                        audioExtractor.release()
                        return copyFileSafely(videoFile, outputFile)
                    }
                }
            }

            // Verify video track presence
            if (videoTrackIndex < 0 || videoFormat == null) {
                logStderr("FATAL: No compatible video stream found in Input #0. Cannot proceed with video muxing.")
                return copyFileSafely(videoFile, outputFile)
            }

            // If audio track is totally absent, output video directly
            if (audioTrackIndex < 0 || audioFormat == null) {
                logStderr("WARN: No audio track available in any input. Outputting video track directly.")
                return copyFileSafely(videoFile, outputFile)
            }

            val finalVideoFormat = videoFormat ?: return copyFileSafely(videoFile, outputFile)
            var finalAudioFormat = audioFormat ?: return copyFileSafely(videoFile, outputFile)

            var videoMime = finalVideoFormat.getString(MediaFormat.KEY_MIME) ?: ""
            var audioMime = finalAudioFormat.getString(MediaFormat.KEY_MIME) ?: ""

            val isMp4Video = videoMime.equals("video/avc", true) ||
                    videoMime.equals("video/hevc", true) ||
                    videoMime.equals("video/mp4v-es", true) ||
                    videoMime.contains("mp4") ||
                    videoMime.contains("avc")

            val isMp4Audio = audioMime.equals("audio/mp4a-latm", true) ||
                    audioMime.equals("audio/3gpp", true) ||
                    audioMime.equals("audio/amr-wb", true)

            // Auto-transcode incompatible audio codecs (like Opus or Vorbis) to AAC-LC if video is destined for MP4 container
            if (isMp4Video && !isMp4Audio && (audioMime.contains("opus") || audioMime.contains("vorbis"))) {
                logStdout("INFO: Video is MP4 container ($videoMime) but Audio is $audioMime. Transcoding audio to AAC-LC...")
                val transFile = File(tempOutputDir, "transcoded_aac_${System.currentTimeMillis()}.m4a")
                val transcodeSuccess = transcodeAudioToAac(audioFile, transFile)
                if (transcodeSuccess && transFile.exists() && transFile.length() > 0) {
                    tempTranscodedAudio = transFile
                    audioExtractor.release()
                    audioExtractor = MediaExtractor()
                    setExtractorDataSourceSafely(audioExtractor, transFile)
                    audioTrackIndex = -1
                    for (i in 0 until audioExtractor.trackCount) {
                        val f = audioExtractor.getTrackFormat(i)
                        val m = f.getString(MediaFormat.KEY_MIME) ?: ""
                        if (m.startsWith("audio/")) {
                            audioTrackIndex = i
                            finalAudioFormat = f
                            audioMime = m
                            break
                        }
                    }
                    logStdout("SUCCESS: Audio stream successfully transcoded to AAC ($audioMime). Ready for MP4 muxer.")
                } else {
                    logStderr("WARN: Audio transcoding failed. Will attempt stream muxing directly.")
                }
            }

            // 3. Codec & Container Compatibility Evaluation
            val compatibility = evaluateCodecCompatibility(videoMime, audioMime)
            logStdout("Codec Evaluation Result: Compatible=${compatibility.isCompatible}, Notes='${compatibility.diagnosticNotes}'")
            if (!compatibility.isCompatible) {
                logStderr("WARN: Codecs ($videoMime + $audioMime) are incompatible for container muxing. Falling back to raw video stream to avoid corrupt output.")
                return copyFileSafely(videoFile, outputFile)
            }

            videoExtractor.selectTrack(videoTrackIndex)
            audioExtractor.selectTrack(audioTrackIndex)

            // Instantiate native MediaMuxer
            mediaMuxer = MediaMuxer(tempOutputFile.absolutePath, compatibility.recommendedContainer)
            logStdout("MediaMuxer initialized with OutputFormat=${if (compatibility.recommendedContainer == MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM) "WEBM" else "MPEG_4"}")

            val muxerVideoTrack = mediaMuxer.addTrack(finalVideoFormat)
            val muxerAudioTrack = mediaMuxer.addTrack(finalAudioFormat)
            logStdout("Stream Mapping Established: Video Stream #0:$videoTrackIndex -> Output Track #$muxerVideoTrack, Audio Stream #1:$audioTrackIndex -> Output Track #$muxerAudioTrack")

            mediaMuxer.start()
            logStdout("MediaMuxer started successfully. Beginning PTS-interleaved sample pumping...")

            // Buffer sizing
            val maxVideoInput = try {
                finalVideoFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } catch (e: Exception) {
                DEFAULT_VIDEO_BUFFER
            }
            val maxAudioInput = try {
                finalAudioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } catch (e: Exception) {
                DEFAULT_AUDIO_BUFFER
            }

            val videoBufferCapacity = max(DEFAULT_VIDEO_BUFFER, maxVideoInput + 128 * 1024)
            val audioBufferCapacity = max(DEFAULT_AUDIO_BUFFER, maxAudioInput + 64 * 1024)

            val videoBuffer = ByteBuffer.allocateDirect(videoBufferCapacity)
            val audioBuffer = ByteBuffer.allocateDirect(audioBufferCapacity)

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()

            var hasMoreVideo = true
            var hasMoreAudio = true

            // Derive frame rate and nominal frame step to prevent 0-duration B-frame freezes
            val frameRate = if (finalVideoFormat.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                try { finalVideoFormat.getInteger(MediaFormat.KEY_FRAME_RATE).coerceIn(15, 120) } catch (_: Exception) { 30 }
            } else 30
            val nominalFrameDurationUs = 1_000_000L / frameRate
            val minFrameStepUs = max(500L, nominalFrameDurationUs / 4)

            val initialVideoTimeUs = videoExtractor.sampleTime.coerceAtLeast(0L)
            val initialAudioTimeUs = audioExtractor.sampleTime.coerceAtLeast(0L)

            var firstVideoPtsUs: Long = -1L
            var firstAudioPtsUs: Long = -1L
            var lastVideoPtsUs: Long = -1L
            var lastAudioPtsUs: Long = -1L

            var videoSamplesWritten = 0
            var audioSamplesWritten = 0
            var lastReportTime = System.currentTimeMillis()

            // 4. Interleaved Muxing Loop (Normalized Presentation Time Ordered)
            while (hasMoreVideo || hasMoreAudio) {
                val currentVideoSampleTime = if (hasMoreVideo) videoExtractor.sampleTime else -1L
                val currentAudioSampleTime = if (hasMoreAudio) audioExtractor.sampleTime else -1L

                if (currentVideoSampleTime < 0 && hasMoreVideo) hasMoreVideo = false
                if (currentAudioSampleTime < 0 && hasMoreAudio) hasMoreAudio = false

                if (!hasMoreVideo && !hasMoreAudio) break

                // Compare elapsed relative media time to ensure true chunked interleaving
                val normVideoTimeUs = if (hasMoreVideo) max(0L, currentVideoSampleTime - initialVideoTimeUs) else Long.MAX_VALUE
                val normAudioTimeUs = if (hasMoreAudio) max(0L, currentAudioSampleTime - initialAudioTimeUs) else Long.MAX_VALUE

                if (hasMoreVideo && (!hasMoreAudio || normVideoTimeUs <= normAudioTimeUs)) {
                    // Write video frame
                    videoBuffer.clear()
                    val sampleSize = videoExtractor.readSampleData(videoBuffer, 0)
                    if (sampleSize < 0) {
                        hasMoreVideo = false
                    } else {
                        val rawPts = videoExtractor.sampleTime
                        if (firstVideoPtsUs == -1L && rawPts >= 0) firstVideoPtsUs = rawPts
                        var pts = if (firstVideoPtsUs >= 0 && rawPts >= firstVideoPtsUs) rawPts - firstVideoPtsUs else max(0L, rawPts)
                        
                        // Guarantee strictly increasing, non-duplicate presentation timestamps
                        if (lastVideoPtsUs >= 0 && pts <= lastVideoPtsUs) {
                            pts = lastVideoPtsUs + minFrameStepUs
                        }
                        lastVideoPtsUs = pts

                        videoBufferInfo.offset = 0
                        videoBufferInfo.size = sampleSize
                        videoBufferInfo.presentationTimeUs = pts
                        videoBufferInfo.flags = if ((videoExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }

                        mediaMuxer.writeSampleData(muxerVideoTrack, videoBuffer, videoBufferInfo)
                        videoSamplesWritten++
                        videoExtractor.advance()
                    }
                } else if (hasMoreAudio) {
                    // Write audio frame
                    audioBuffer.clear()
                    val sampleSize = audioExtractor.readSampleData(audioBuffer, 0)
                    if (sampleSize < 0) {
                        hasMoreAudio = false
                    } else {
                        val rawPts = audioExtractor.sampleTime
                        if (firstAudioPtsUs == -1L && rawPts >= 0) firstAudioPtsUs = rawPts
                        var pts = if (firstAudioPtsUs >= 0 && rawPts >= firstAudioPtsUs) rawPts - firstAudioPtsUs else max(0L, rawPts)
                        
                        // Guarantee strictly increasing audio timestamps
                        if (lastAudioPtsUs >= 0 && pts <= lastAudioPtsUs) {
                            pts = lastAudioPtsUs + 500L
                        }
                        lastAudioPtsUs = pts

                        audioBufferInfo.offset = 0
                        audioBufferInfo.size = sampleSize
                        audioBufferInfo.presentationTimeUs = pts
                        audioBufferInfo.flags = if ((audioExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }

                        mediaMuxer.writeSampleData(muxerAudioTrack, audioBuffer, audioBufferInfo)
                        audioSamplesWritten++
                        audioExtractor.advance()
                    }
                }

                val now = System.currentTimeMillis()
                if (now - lastReportTime >= 1000) {
                    lastReportTime = now
                    logStdout("Muxing in progress: Video frames=$videoSamplesWritten (PTS: ${max(0L, lastVideoPtsUs) / 1000}ms), Audio frames=$audioSamplesWritten (PTS: ${max(0L, lastAudioPtsUs) / 1000}ms)")
                }
            }

            logStdout("Muxing loop completed. Total video frames written: $videoSamplesWritten, Total audio frames written: $audioSamplesWritten")
            onProgress?.invoke(1.0f)

            var stopSucceeded = false
            try {
                mediaMuxer.stop()
                stopSucceeded = true
                logStdout("MediaMuxer stopped cleanly and MOOV atom written.")
            } catch (e: Exception) {
                logStderr("ERROR during mediaMuxer.stop(): ${e.localizedMessage}")
            }

            // Replace output file atomically ONLY if muxer finalized cleanly (valid MOOV atom)
            if (stopSucceeded && tempOutputFile.exists() && tempOutputFile.length() > 0 &&
                videoSamplesWritten > 0 && audioSamplesWritten > 0
            ) {
                logStdout("Muxed file generated successfully (${tempOutputFile.length()} bytes). Moving to destination...")
                val replaced = replaceOutputFile(tempOutputFile, outputFile)
                if (replaced) {
                    logStdout("SUCCESS: Output container finalized at '${outputFile.absolutePath}' (${outputFile.length()} bytes).")
                    return true
                }
            }

            logStderr("WARN: Muxed temp output was incomplete or muxer stop failed. Falling back to raw video file.")
            return copyFileSafely(videoFile, outputFile)

        } catch (e: Exception) {
            logStderr("CRITICAL EXCEPTION during finalization merge: ${e.message}")
            e.stackTrace.take(8).forEach { logStderr("  at $it") }
            if (tempOutputFile.exists()) {
                tempOutputFile.delete()
            }
            logStderr("Attempting safe fallback by copying video source to destination.")
            return copyFileSafely(videoFile, outputFile)
        } finally {
            tempTranscodedAudio?.let {
                try { if (it.exists()) it.delete() } catch (ignored: Exception) {}
            }
            try { videoExtractor?.release() } catch (ignored: Exception) {}
            try { audioExtractor?.release() } catch (ignored: Exception) {}
            try { mediaMuxer?.release() } catch (ignored: Exception) {}
            if (tempOutputFile.exists()) {
                tempOutputFile.delete()
            }
            logStdout("==================== FINALIZATION MERGE PIPELINE FINISHED ====================")
        }
    }

    /**
     * Inspects codec MIME types and chooses the optimal container or logs incompatibility warnings.
     */
    private fun evaluateCodecCompatibility(videoMime: String, audioMime: String): CodecCompatibilityReport {
        val isMp4Video = videoMime.equals("video/avc", true) ||
                videoMime.equals("video/hevc", true) ||
                videoMime.equals("video/mp4v-es", true) ||
                videoMime.contains("mp4") ||
                videoMime.contains("avc")

        val isMp4Audio = audioMime.equals("audio/mp4a-latm", true) ||
                audioMime.equals("audio/3gpp", true) ||
                audioMime.equals("audio/amr-wb", true)

        val isWebmVideo = videoMime.equals("video/x-vnd.on2.vp8", true) ||
                videoMime.equals("video/x-vnd.on2.vp9", true) ||
                videoMime.equals("video/av01", true)

        val isWebmAudio = audioMime.equals("audio/opus", true) ||
                audioMime.equals("audio/vorbis", true)

        return when {
            isMp4Video && isMp4Audio -> CodecCompatibilityReport(
                isCompatible = true,
                recommendedContainer = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                videoCodecMime = videoMime,
                audioCodecMime = audioMime,
                diagnosticNotes = "Standard MP4 Container (H.264/H.265 Video + AAC Audio). Fully compatible."
            )
            isWebmVideo && isWebmAudio -> CodecCompatibilityReport(
                isCompatible = true,
                recommendedContainer = MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM,
                videoCodecMime = videoMime,
                audioCodecMime = audioMime,
                diagnosticNotes = "WebM Container (VP8/VP9/AV1 Video + Opus/Vorbis Audio). Fully compatible."
            )
            isMp4Video && !isMp4Audio -> CodecCompatibilityReport(
                isCompatible = false,
                recommendedContainer = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                videoCodecMime = videoMime,
                audioCodecMime = audioMime,
                diagnosticNotes = "Mixed codecs: Video is MP4 compatible ($videoMime), but Audio is ($audioMime). Attempting MP4 muxing."
            )
            else -> CodecCompatibilityReport(
                isCompatible = true,
                recommendedContainer = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                videoCodecMime = videoMime,
                audioCodecMime = audioMime,
                diagnosticNotes = "Standard MUXER_OUTPUT_MPEG_4 container selected."
            )
        }
    }

    /**
     * Transcodes an incompatible audio stream (such as Opus or Vorbis) into standard AAC-LC (M4A)
     * using Android's native hardware/software MediaCodec pipeline.
     */
    fun transcodeAudioToAac(inputFile: File, outputFile: File): Boolean {
        logStdout("Transcoding audio stream from ${inputFile.name} to AAC (${outputFile.name})...")
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        try {
            extractor = MediaExtractor()
            if (!setExtractorDataSourceSafely(extractor, inputFile)) {
                logStderr("Transcoding failed: cannot read input file ${inputFile.name}")
                return false
            }
            var audioTrack = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    inputFormat = f
                    break
                }
            }
            if (audioTrack < 0 || inputFormat == null) {
                logStderr("Transcoding failed: No audio track found in ${inputFile.name}")
                return false
            }
            extractor.selectTrack(audioTrack)
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return false

            decoder = MediaCodec.createDecoderByType(inputMime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val channelCount = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2

            val outputFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount)
            outputFormat.setInteger(MediaFormat.KEY_BIT_RATE, 128000)
            outputFormat.setInteger(MediaFormat.KEY_AAC_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            outputFormat.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(outputFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var muxerTrack = -1
            var muxerStarted = false

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false
            val timeoutUs = 5000L
            var idleIterations = 0
            val maxIdleIterations = 600

            fun drainEncoder() {
                while (true) {
                    val encOutIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    if (encOutIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val newFormat = encoder.outputFormat
                        muxerTrack = muxer.addTrack(newFormat)
                        muxer.start()
                        muxerStarted = true
                        idleIterations = 0
                    } else if (encOutIndex >= 0) {
                        val encOutBuf = encoder.getOutputBuffer(encOutIndex)
                        if (encOutBuf != null && bufferInfo.size > 0 && muxerStarted) {
                            encOutBuf.position(bufferInfo.offset)
                            encOutBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(muxerTrack, encOutBuf, bufferInfo)
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEOS = true
                        }
                        encoder.releaseOutputBuffer(encOutIndex, false)
                        idleIterations = 0
                    } else {
                        break
                    }
                }
            }

            while (!sawOutputEOS && idleIterations < maxIdleIterations) {
                var madeProgress = false

                // 1. Feed input data to decoder
                if (!sawInputEOS) {
                    val inputBufIndex = decoder.dequeueInputBuffer(timeoutUs)
                    if (inputBufIndex >= 0) {
                        val inputBuf = decoder.getInputBuffer(inputBufIndex)
                        if (inputBuf != null) {
                            val sampleSize = extractor.readSampleData(inputBuf, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inputBufIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEOS = true
                            } else {
                                val pts = extractor.sampleTime
                                decoder.queueInputBuffer(inputBufIndex, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                            madeProgress = true
                        }
                    }
                }

                // 2. Dequeue decoded PCM buffers from decoder and queue reliably to encoder
                val decOutIndex = decoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
                if (decOutIndex >= 0) {
                    madeProgress = true
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val pcmBuf = decoder.getOutputBuffer(decOutIndex)
                    val decSize = bufferInfo.size
                    val decOffset = bufferInfo.offset
                    val decPts = bufferInfo.presentationTimeUs

                    var queued = false
                    var attempts = 0
                    while (!queued && attempts < 100) {
                        val encInIndex = encoder.dequeueInputBuffer(timeoutUs)
                        if (encInIndex >= 0) {
                            val encInBuf = encoder.getInputBuffer(encInIndex)
                            if (encInBuf != null) {
                                encInBuf.clear()
                                if (pcmBuf != null && decSize > 0) {
                                    pcmBuf.position(decOffset)
                                    pcmBuf.limit(decOffset + decSize)
                                    encInBuf.put(pcmBuf)
                                }
                                val flags = if (isEos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                                encoder.queueInputBuffer(encInIndex, 0, if (pcmBuf != null && decSize > 0) decSize else 0, decPts, flags)
                            }
                            queued = true
                        } else {
                            drainEncoder()
                            attempts++
                        }
                    }
                    decoder.releaseOutputBuffer(decOutIndex, false)
                }

                // 3. Dequeue encoded AAC buffers from encoder
                drainEncoder()

                if (madeProgress) {
                    idleIterations = 0
                } else {
                    idleIterations++
                }
            }

            try { muxer.stop() } catch (e: Exception) {}
            logStdout("Transcoding completed: ${outputFile.name} created (${outputFile.length()} bytes)")
            return outputFile.exists() && outputFile.length() > 0
        } catch (e: Exception) {
            logStderr("Transcoding to AAC failed: ${e.message}")
            return false
        } finally {
            try { extractor?.release() } catch (e: Exception) {}
            try { decoder?.stop(); decoder?.release() } catch (e: Exception) {}
            try { encoder?.stop(); encoder?.release() } catch (e: Exception) {}
            try { muxer?.release() } catch (e: Exception) {}
        }
    }

    private fun replaceOutputFile(source: File, destination: File): Boolean {
        if (destination.exists()) {
            destination.delete()
        }
        if (source.renameTo(destination)) {
            return true
        }
        return copyFileSafely(source, destination).also {
            if (it && source.exists()) source.delete()
        }
    }

    /**
     * Extracts pure audio stream from a media file (stripping any video stream completely).
     * Guarantees an audio-only container (MPEG_4 for AAC/M4A or WebM for Opus/Vorbis).
     */
    fun extractAudioOnly(sourceFile: File, outputFile: File): Boolean {
        if (!sourceFile.exists() || sourceFile.length() <= 0) return false
        logStdout("Extracting audio-only stream from: ${sourceFile.name} -> ${outputFile.name}")

        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        val tempOutput = File(outputFile.parentFile ?: sourceFile.parentFile, "audio_extract_${System.currentTimeMillis()}_${outputFile.name}")

        try {
            extractor = MediaExtractor()
            if (!setExtractorDataSourceSafely(extractor, sourceFile)) {
                logStderr("Cannot extract audio: cannot read source file ${sourceFile.name}")
                return false
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }

            if (audioTrackIndex < 0 || audioFormat == null) {
                logStderr("Cannot extract audio: No audio track found in ${sourceFile.name}")
                return false
            }

            val audioMime = audioFormat.getString(MediaFormat.KEY_MIME) ?: ""
            val outputFormat = if (audioMime.contains("opus", ignoreCase = true) || audioMime.contains("vorbis", ignoreCase = true)) {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
            } else {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            }

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(tempOutput.absolutePath, outputFormat)
            val muxerAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val maxInputSize = try {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } catch (_: Exception) {
                DEFAULT_AUDIO_BUFFER
            }
            val bufferCapacity = max(DEFAULT_AUDIO_BUFFER, maxInputSize + 64 * 1024)
            val buffer = ByteBuffer.allocateDirect(bufferCapacity)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer.writeSampleData(muxerAudioTrack, buffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null

            extractor.release()
            extractor = null

            if (tempOutput.exists() && tempOutput.length() > 0) {
                return replaceOutputFile(tempOutput, outputFile)
            }
            return false
        } catch (e: Exception) {
            logStderr("Audio extraction failed: ${e.localizedMessage}")
            try { muxer?.release() } catch (_: Exception) {}
            try { extractor?.release() } catch (_: Exception) {}
            if (tempOutput.exists()) tempOutput.delete()
            return false
        }
    }

    private fun copyFileSafely(source: File, destination: File): Boolean {
        if (!source.exists() || source.length() <= 0) return false
        if (source.absolutePath == destination.absolutePath) return true

        return try {
            if (destination.exists()) destination.delete()
            destination.parentFile?.mkdirs()
            FileInputStream(source).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output, bufferSize = 1024 * 1024)
                }
            }
            destination.exists() && destination.length() > 0
        } catch (e: Exception) {
            logStderr("Failed to copy file safely: ${e.message}")
            false
        }
    }
}
