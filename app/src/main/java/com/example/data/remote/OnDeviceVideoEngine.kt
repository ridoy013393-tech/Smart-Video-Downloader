package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import com.yausername.youtubedl_android.YoutubeDL.UpdateStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.log10
import kotlin.math.pow

sealed class OnDeviceEngineState {
    object Idle : OnDeviceEngineState()
    object Initializing : OnDeviceEngineState()
    data class Ready(
        val version: String,
        val hasFfmpeg: Boolean,
        val hasAria2c: Boolean
    ) : OnDeviceEngineState()
    object Updating : OnDeviceEngineState()
    data class Error(val message: String) : OnDeviceEngineState()
}

data class YtDlpProgress(
    val percent: Int,
    val speedBytesPerSec: Long,
    val etaSeconds: Long,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val isMerging: Boolean,
    val rawLine: String
)

data class YtDlpDownloadResult(
    val success: Boolean,
    val outputFile: File? = null,
    val errorMessage: String? = null
)

/**
 * 100% On-Device Video Extraction, High-Speed Download & 4K FFmpeg Merge Engine.
 *
 * Runs yt-dlp + FFmpeg + aria2c directly inside the Android device using the phone's own IP.
 * Zero external servers required. Supports 32-bit (armeabi-v7a) and 64-bit (arm64-v8a) phones,
 * plus x86/x86_64 devices, from 144p all the way up to 1080p Full HD, 1440p 2K, and 2160p 4K/8K.
 */
object OnDeviceVideoEngine {

    private const val TAG = "OnDeviceVideoEngine"

    private val initMutex = Mutex()
    private val updateMutex = Mutex()

    @Volatile
    private var isInitialized = false

    @Volatile
    private var ffmpegReady = false

    @Volatile
    private var aria2cReady = false

    @Volatile
    private var currentVersion: String = ""

    private val _engineState = MutableStateFlow<OnDeviceEngineState>(OnDeviceEngineState.Idle)
    val engineState: StateFlow<OnDeviceEngineState> = _engineState.asStateFlow()

    private val sizeSpeedRegex = Regex(
        """\[download\]\s+(\d+(?:\.\d+)?)%\s+of\s+~?\s*(\d+(?:\.\d+)?)\s*([KMGTP]?i?B)(?:\s+at\s+(\d+(?:\.\d+)?)\s*([KMGTP]?i?B)/s)?(?:\s+ETA\s+(\d+):(\d+)(?::(\d+))?)?""",
        RegexOption.IGNORE_CASE
    )
    private val simplePercentRegex = Regex("""\[download\]\s+(\d+(?:\.\d+)?)%""")
    private val mergingRegex = Regex("""\[(Merger|ffmpeg|ExtractAudio|Fixup|VideoConvertor)\]""", RegexOption.IGNORE_CASE)

    private fun resolveInstalledVersion(appContext: Context): String {
        return try {
            val v1 = YoutubeDL.getInstance().versionName(appContext)?.trim().orEmpty()
            if (v1.isNotBlank() && !v1.equals("null", ignoreCase = true)) return v1
            val v2 = YoutubeDL.getInstance().version(appContext)?.trim().orEmpty()
            if (v2.isNotBlank() && !v2.equals("null", ignoreCase = true)) v2 else ""
        } catch (_: Throwable) {
            ""
        }
    }

    /**
     * Thread-safe, lazy initialization of embedded Python/yt-dlp, FFmpeg, and aria2c binaries.
     * Safe to call from Application.onCreate() on Dispatchers.IO without blocking startup animations.
     */
    suspend fun ensureInitialized(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (isInitialized) return@withContext true

        initMutex.withLock {
            if (isInitialized) return@withContext true
            _engineState.value = OnDeviceEngineState.Initializing
            val appContext = context.applicationContext

            try {
                YoutubeDL.getInstance().init(appContext)
                isInitialized = true

                try {
                    FFmpeg.getInstance().init(appContext)
                    ffmpegReady = true
                } catch (e: Throwable) {
                    Log.w(TAG, "FFmpeg init failed (will use native MediaMuxer fallback): ${e.message}")
                    ffmpegReady = false
                }

                try {
                    Aria2c.getInstance().init(appContext)
                    aria2cReady = true
                } catch (e: Throwable) {
                    Log.w(TAG, "Aria2c init failed (will use built-in multi-socket engine): ${e.message}")
                    aria2cReady = false
                }

                currentVersion = resolveInstalledVersion(appContext)

                _engineState.value = OnDeviceEngineState.Ready(
                    version = currentVersion,
                    hasFfmpeg = ffmpegReady,
                    hasAria2c = aria2cReady
                )
                Log.i(TAG, "On-device engine ready (yt-dlp='${currentVersion.ifBlank { "built-in" }}', ffmpeg=$ffmpegReady, aria2c=$aria2cReady)")
                true
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to initialize on-device yt-dlp engine", e)
                _engineState.value = OnDeviceEngineState.Error(e.localizedMessage ?: "Engine initialization failed")
                false
            }
        }
    }

    /**
     * Updates the embedded yt-dlp binary directly from official releases so platform changes
     * never break downloads. Falls back gracefully if GitHub API is unreachable or rate-limited.
     */
    suspend fun updateEngine(context: Context): Result<String> = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            val appContext = context.applicationContext
            if (!com.example.util.NetworkHelper.isNetworkAvailable(appContext)) {
                return@withContext Result.failure(IllegalStateException("No internet connection. Built-in engine stays active."))
            }
            if (!ensureInitialized(appContext)) {
                return@withContext Result.failure(IllegalStateException("Video engine could not be initialized."))
            }

            _engineState.value = OnDeviceEngineState.Updating
            var lastError: Throwable? = null
            val channels = listOf(UpdateChannel.STABLE, UpdateChannel.NIGHTLY)

            for (channel in channels) {
                try {
                    val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, channel)
                    val refreshed = resolveInstalledVersion(appContext)
                    if (refreshed.isNotBlank()) currentVersion = refreshed
                    _engineState.value = OnDeviceEngineState.Ready(
                        version = currentVersion,
                        hasFfmpeg = ffmpegReady,
                        hasAria2c = aria2cReady
                    )
                    val verLabel = if (currentVersion.isNotBlank()) " (v$currentVersion)" else ""
                    val msg = when (status) {
                        UpdateStatus.DONE -> "Engine updated successfully$verLabel"
                        UpdateStatus.ALREADY_UP_TO_DATE -> "Engine is already up to date$verLabel"
                        else -> "Engine is ready$verLabel"
                    }
                    return@withContext Result.success(msg)
                } catch (e: Throwable) {
                    lastError = e
                    Log.w(TAG, "yt-dlp update failed on $channel: ${e.message} / ${e.cause?.message}")
                }
            }

            _engineState.value = OnDeviceEngineState.Ready(
                version = currentVersion,
                hasFfmpeg = ffmpegReady,
                hasAria2c = aria2cReady
            )
            val detail = lastError?.cause?.message?.takeIf { it.isNotBlank() }
                ?: lastError?.message?.takeIf { it.isNotBlank() && !it.equals("failed to update youtube-dl", true) }
            val friendly = if (detail != null) {
                "Could not update right now ($detail). Built-in engine is still active."
            } else {
                "GitHub update unavailable right now. Built-in engine is active and ready."
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    /**
     * Immediately kills an active yt-dlp / aria2c / ffmpeg download process by ID.
     */
    fun cancelProcess(processId: String) {
        if (!isInitialized) return
        try {
            YoutubeDL.getInstance().destroyProcessById(processId)
        } catch (e: Throwable) {
            Log.w(TAG, "Could not destroy process $processId: ${e.message}")
        }
    }

    /**
     * Extracts full video metadata and all available qualities (144p -> 1080p -> 2K -> 4K -> 8K + Audio)
     * directly on the phone using the user's own IP address (no external server).
     *
     * Uses strict timeouts, IPv4 preference, and automatic process cleanup so the resolution picker
     * can never hang indefinitely on slow mobile networks or YouTube JS challenges.
     */
    suspend fun extractMetadata(
        context: Context,
        url: String,
        refererUrl: String? = null,
        cookieHeader: String? = null
    ): VideoMetadata? = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!isSafeHttpUrl(cleanUrl)) return@withContext null

        val ready = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
            ensureInitialized(context)
        } ?: false
        if (!ready) return@withContext null

        val lowerUrl = cleanUrl.lowercase(Locale.ROOT)
        val isYouTube = lowerUrl.contains("youtube.com") || lowerUrl.contains("youtu.be")

        // Stage 1: Full-quality extraction (supports 1080p, 1440p 2K, 2160p 4K, 4320p 8K + 60fps)
        val stage1 = runMetadataExtractionAttempt(
            url = cleanUrl,
            refererUrl = refererUrl,
            cookieHeader = cookieHeader,
            timeoutMs = if (isYouTube) 18_000L else 16_000L,
            extraArgs = emptyList()
        )
        if (stage1 != null && stage1.availableFormats.isNotEmpty()) {
            return@withContext stage1
        }

        // Stage 2 (YouTube fast fallback): Skip JS solver overhead using mobile/TV API clients (~2–5s)
        if (isYouTube) {
            val stage2 = runMetadataExtractionAttempt(
                url = cleanUrl,
                refererUrl = refererUrl,
                cookieHeader = cookieHeader,
                timeoutMs = 12_000L,
                extraArgs = listOf("--extractor-args", "youtube:player_client=android_vr,android,ios,mweb")
            )
            if (stage2 != null && stage2.availableFormats.isNotEmpty()) {
                return@withContext stage2
            }
        }

        null
    }

    private suspend fun runMetadataExtractionAttempt(
        url: String,
        refererUrl: String?,
        cookieHeader: String?,
        timeoutMs: Long,
        extraArgs: List<String>
    ): VideoMetadata? {
        val processId = "meta_${System.nanoTime()}"
        return try {
            kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                val request = YoutubeDLRequest(url).apply {
                    addOption("--dump-single-json")
                    addOption("--skip-download")
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addOption("--no-check-certificates")
                    addOption("--no-check-formats")
                    addOption("--geo-bypass")
                    addOption("--force-ipv4")
                    addOption("--retries", "2")
                    addOption("--socket-timeout", "10")
                    addOption("--user-agent", CentralApiConfig.USER_AGENT)
                    if (!refererUrl.isNullOrBlank() && isSafeHttpUrl(refererUrl)) {
                        addOption("--referer", refererUrl)
                    }
                    if (!cookieHeader.isNullOrBlank()) {
                        addOption("--add-header", "Cookie:$cookieHeader")
                    }
                    var i = 0
                    while (i < extraArgs.size) {
                        if (i + 1 < extraArgs.size) {
                            addOption(extraArgs[i], extraArgs[i + 1])
                            i += 2
                        } else {
                            addOption(extraArgs[i])
                            i += 1
                        }
                    }
                }

                val response = YoutubeDL.getInstance().execute(request, processId = processId)
                val jsonOutput = response.out.trim()
                if (jsonOutput.isBlank()) return@withTimeoutOrNull null

                val jsonLine = jsonOutput.lineSequence().lastOrNull { it.trimStart().startsWith("{") } ?: jsonOutput
                parseYtDlpJson(url, jsonLine)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            cancelProcess(processId)
            throw e
        } catch (e: Throwable) {
            Log.w(TAG, "On-device extraction attempt failed for $url: ${e.message}")
            null
        } finally {
            cancelProcess(processId)
        }
    }

    /**
     * High-speed on-device download using yt-dlp + aria2c (16 parallel connections) + FFmpeg lossless merge.
     * Supports any quality from 144p up to 1080p, 1440p 2K, 2160p 4K, and 4320p 8K on phone's own IP.
     */
    suspend fun downloadWithYtDlp(
        context: Context,
        url: String,
        targetFile: File,
        qualityLabel: String,
        isAudioOnly: Boolean,
        processId: String,
        useAria2c: Boolean = true,
        onProgress: (YtDlpProgress) -> Unit
    ): YtDlpDownloadResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!isSafeHttpUrl(cleanUrl)) {
            return@withContext YtDlpDownloadResult(false, errorMessage = "Invalid video URL.")
        }
        if (!ensureInitialized(context)) {
            return@withContext YtDlpDownloadResult(false, errorMessage = "On-device engine not ready.")
        }

        val parentDir = targetFile.parentFile ?: context.cacheDir
        if (!parentDir.exists()) parentDir.mkdirs()

        val baseName = targetFile.nameWithoutExtension.ifBlank { "video_${System.currentTimeMillis()}" }
        // Clean stale partial outputs for deterministic fresh run
        val outputTemplate = File(parentDir, "${baseName}_ytdlp.%(ext)s").absolutePath
        parentDir.listFiles { file ->
            file.name.startsWith("${baseName}_ytdlp.") &&
                !file.name.endsWith(".part") &&
                !file.name.endsWith(".ytdl")
        }?.forEach { try { it.delete() } catch (_: Exception) {} }

        val targetHeight = parseTargetHeight(qualityLabel)
        val allowAria = useAria2c && aria2cReady && !UniversalVideoExtractor.isHlsUrl(cleanUrl)

        val request = YoutubeDLRequest(cleanUrl).apply {
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--no-warnings")
            addOption("--no-check-certificates")
            addOption("--geo-bypass")
            addOption("--force-ipv4")
            addOption("--newline")
            addOption("--retries", "10")
            addOption("--fragment-retries", "10")
            addOption("--concurrent-fragments", "8")
            addOption("--buffer-size", "16K")
            addOption("--socket-timeout", "30")
            addOption("--user-agent", CentralApiConfig.USER_AGENT)
            addOption("-o", outputTemplate)

            if (isAudioOnly) {
                addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
                if (ffmpegReady) {
                    addOption("-x")
                    addOption("--audio-format", "m4a")
                    addOption("--audio-quality", "0")
                }
            } else {
                val selector = if (targetHeight > 0) {
                    "bestvideo[height<=$targetHeight][ext=mp4]+bestaudio[ext=m4a]/" +
                        "bestvideo[height<=$targetHeight]+bestaudio/" +
                        "best[height<=$targetHeight][ext=mp4]/" +
                        "best[height<=$targetHeight]/best"
                } else {
                    "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best[ext=mp4]/best"
                }
                addOption("-f", selector)
                if (ffmpegReady) {
                    addOption("--merge-output-format", "mp4")
                }
            }

            if (allowAria) {
                addOption("--downloader", "aria2c")
                addOption(
                    "--downloader-args",
                    "aria2c:-x 16 -s 16 -k 1M --file-allocation=none --max-tries=10 --retry-wait=2"
                )
            }
        }

        try {
            var lastPercent = 0
            YoutubeDL.getInstance().execute(request, processId = processId) { progress, etaInSeconds, line ->
                val safeLine = line.orEmpty()
                val parsed = parseProgressLine(safeLine, progress, etaInSeconds, lastPercent)
                lastPercent = maxOf(lastPercent, parsed.percent)
                onProgress(parsed)
            }

            // Locate the finalized output file produced by yt-dlp / FFmpeg
            val candidates = parentDir.listFiles { file ->
                file.isFile &&
                    file.name.startsWith("${baseName}_ytdlp.") &&
                    !file.name.endsWith(".part") &&
                    !file.name.endsWith(".ytdl") &&
                    !file.name.endsWith(".temp") &&
                    file.length() > 0L
            }?.sortedByDescending { it.lastModified() }.orEmpty()

            val produced = candidates.firstOrNull()
            if (produced != null && produced.exists() && produced.length() > 0L) {
                val finalExt = produced.extension.ifBlank { if (isAudioOnly) "m4a" else "mp4" }
                val finalFile = if (targetFile.extension.equals(finalExt, ignoreCase = true)) {
                    targetFile
                } else {
                    File(parentDir, "${targetFile.nameWithoutExtension}.$finalExt")
                }
                if (produced.absolutePath != finalFile.absolutePath) {
                    if (finalFile.exists()) finalFile.delete()
                    val moved = produced.renameTo(finalFile)
                    if (!moved) {
                        produced.copyTo(finalFile, overwrite = true)
                        produced.delete()
                    }
                }
                return@withContext YtDlpDownloadResult(success = true, outputFile = finalFile)
            }

            // Retry once without aria2c if aria2c didn't emit a complete file
            if (allowAria) {
                return@withContext downloadWithYtDlp(
                    context = context,
                    url = url,
                    targetFile = targetFile,
                    qualityLabel = qualityLabel,
                    isAudioOnly = isAudioOnly,
                    processId = "${processId}_std",
                    useAria2c = false,
                    onProgress = onProgress
                )
            }

            YtDlpDownloadResult(false, errorMessage = "Downloaded file could not be finalized.")
        } catch (e: InterruptedException) {
            throw kotlinx.coroutines.CancellationException("On-device download cancelled", e)
        } catch (e: Throwable) {
            val msg = e.message.orEmpty()
            if (msg.contains("destroy", ignoreCase = true) || msg.contains("interrupt", ignoreCase = true)) {
                throw kotlinx.coroutines.CancellationException("On-device download stopped", e)
            }
            // Automatically retry once without aria2c when a host blocks aria2c range requests
            if (allowAria) {
                Log.w(TAG, "aria2c download failed ($msg); retrying with native yt-dlp downloader...")
                return@withContext downloadWithYtDlp(
                    context = context,
                    url = url,
                    targetFile = targetFile,
                    qualityLabel = qualityLabel,
                    isAudioOnly = isAudioOnly,
                    processId = "${processId}_fallback",
                    useAria2c = false,
                    onProgress = onProgress
                )
            }
            Log.e(TAG, "On-device yt-dlp download failed: $msg")
            YtDlpDownloadResult(false, errorMessage = msg.ifBlank { "On-device download failed." })
        }
    }

    /**
     * Lossless FFmpeg stream merger for 1080p, 1440p 2K, 2160p 4K/8K, VP9, AV1, HEVC, and Opus/AAC.
     * Falls back cleanly to false if FFmpeg binary is unavailable so MediaMuxerHelper can run.
     */
    suspend fun muxWithFfmpeg(
        context: Context,
        videoFile: File,
        audioFile: File,
        outputFile: File
    ): File? = withContext(Dispatchers.IO) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
        if (!audioFile.exists() || audioFile.length() <= 0L) return@withContext null
        if (!ensureInitialized(context) || !ffmpegReady) return@withContext null

        val nativeDir = context.applicationInfo.nativeLibraryDir
        val ffmpegBin = File(nativeDir, "libffmpeg.so")
        if (!ffmpegBin.exists()) return@withContext null

        val parentDir = outputFile.parentFile ?: context.cacheDir
        val mp4Output = if (outputFile.extension.equals("mp4", ignoreCase = true)) {
            outputFile
        } else {
            File(parentDir, "${outputFile.nameWithoutExtension}.mp4")
        }
        val tempOut = File(parentDir, "ffmux_${System.currentTimeMillis()}.mp4")
        val ffmpegLibDir = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
        val pythonLibDir = File(context.noBackupFilesDir, "youtubedl-android/packages/python/usr/lib")

        val ldPath = buildString {
            append(nativeDir)
            if (ffmpegLibDir.exists()) {
                append(':').append(ffmpegLibDir.absolutePath)
            }
            if (pythonLibDir.exists()) {
                append(':').append(pythonLibDir.absolutePath)
            }
        }

        // Attempt 1: Pure zero-loss stream copy (-c copy) — finishes in 1–3 seconds even for 4K!
        val copyCmd = listOf(
            ffmpegBin.absolutePath,
            "-y",
            "-i", videoFile.absolutePath,
            "-i", audioFile.absolutePath,
            "-map", "0:v:0",
            "-map", "1:a:0",
            "-c", "copy",
            "-movflags", "+faststart",
            tempOut.absolutePath
        )

        if (runFfmpegCommand(copyCmd, ldPath, tempOut, mp4Output)) {
            return@withContext mp4Output
        }

        // Attempt 2: Keep 4K video untouched (-c:v copy) and convert Opus/Vorbis audio to universal AAC
        val aacCmd = listOf(
            ffmpegBin.absolutePath,
            "-y",
            "-i", videoFile.absolutePath,
            "-i", audioFile.absolutePath,
            "-map", "0:v:0",
            "-map", "1:a:0",
            "-c:v", "copy",
            "-c:a", "aac",
            "-b:a", "192k",
            "-movflags", "+faststart",
            tempOut.absolutePath
        )

        if (runFfmpegCommand(aacCmd, ldPath, tempOut, mp4Output)) {
            return@withContext mp4Output
        }

        // Attempt 3: Universal MKV container copy (handles AV1/VP9 + Opus 4K/8K effortlessly)
        val mkvOutput = File(parentDir, "${outputFile.nameWithoutExtension}.mkv")
        val mkvTemp = File(parentDir, "ffmux_${System.currentTimeMillis()}.mkv")
        val mkvCmd = listOf(
            ffmpegBin.absolutePath,
            "-y",
            "-i", videoFile.absolutePath,
            "-i", audioFile.absolutePath,
            "-map", "0:v:0",
            "-map", "1:a:0",
            "-c", "copy",
            mkvTemp.absolutePath
        )

        if (runFfmpegCommand(mkvCmd, ldPath, mkvTemp, mkvOutput)) {
            return@withContext mkvOutput
        }

        null
    }

    private fun runFfmpegCommand(
        command: List<String>,
        ldLibraryPath: String,
        tempOut: File,
        targetOut: File
    ): Boolean {
        return try {
            if (tempOut.exists()) tempOut.delete()
            val pb = ProcessBuilder(command).redirectErrorStream(true)
            pb.environment()["LD_LIBRARY_PATH"] = ldLibraryPath
            val process = pb.start()
            // Drain output so process never deadlocks on full pipe buffer
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                while (reader.readLine() != null) {
                    // discard verbose ffmpeg frame logs
                }
            }
            val finished = process.waitFor(10, TimeUnit.MINUTES)
            if (!finished) {
                process.destroyForcibly()
                if (tempOut.exists()) tempOut.delete()
                return false
            }
            if (process.exitValue() == 0 && tempOut.exists() && tempOut.length() > 1024L) {
                if (targetOut.exists()) targetOut.delete()
                val moved = tempOut.renameTo(targetOut)
                if (!moved) {
                    tempOut.copyTo(targetOut, overwrite = true)
                    tempOut.delete()
                }
                true
            } else {
                if (tempOut.exists()) tempOut.delete()
                false
            }
        } catch (e: Throwable) {
            Log.w(TAG, "FFmpeg merge attempt failed: ${e.message}")
            if (tempOut.exists()) tempOut.delete()
            false
        }
    }

    private fun parseYtDlpJson(originalUrl: String, rawJson: String): VideoMetadata? {
        val root = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            return null
        }

        val title = root.optString("title", "").takeIf { it.isNotBlank() && it != "null" }
            ?: "Video_${System.currentTimeMillis() % 10000}"
        val thumbnail = root.optString("thumbnail", "").takeIf { it.startsWith("http") }
        val durationSec = root.optLong("duration", 0L)
        val durationStr = if (durationSec > 0L) formatDuration(durationSec) else root.optString("duration_string", "").takeIf { it.isNotBlank() && it != "null" }
        val author = root.optString("uploader", root.optString("channel", root.optString("creator", "")))
            .takeIf { it.isNotBlank() && it != "null" }
        val platform = root.optString("extractor_key", root.optString("extractor", "Web"))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

        val formatsArr = root.optJSONArray("formats") ?: JSONArray()

        data class RawAudio(
            val url: String,
            val ext: String,
            val abr: Double,
            val sizeBytes: Long,
            val isM4a: Boolean,
            val isOpusOrWebm: Boolean
        )

        data class RawVideo(
            val url: String,
            val ext: String,
            val height: Int,
            val fps: Int,
            val vcodec: String,
            val acodec: String,
            val tbr: Double,
            val sizeBytes: Long,
            val hasEmbeddedAudio: Boolean,
            val isHls: Boolean,
            val protocol: String
        )

        val audios = mutableListOf<RawAudio>()
        val videos = mutableListOf<RawVideo>()

        for (i in 0 until formatsArr.length()) {
            val f = formatsArr.optJSONObject(i) ?: continue
            val fUrl = f.optString("url", "")
            if (!fUrl.startsWith("http")) continue

            val ext = f.optString("ext", "mp4").lowercase(Locale.ROOT)
            val vcodec = f.optString("vcodec", "none").lowercase(Locale.ROOT)
            val acodec = f.optString("acodec", "none").lowercase(Locale.ROOT)
            val protocol = f.optString("protocol", "").lowercase(Locale.ROOT)

            // Skip thumbnails / storyboards
            if (ext == "mhtml" || vcodec == "images" || protocol.contains("storyboard")) continue

            val height = f.optInt("height", 0)
            val fps = f.optDouble("fps", 0.0).toInt()
            val tbr = f.optDouble("tbr", 0.0)
            val abr = f.optDouble("abr", tbr)
            val sizeBytes = f.optLong("filesize", 0L).takeIf { it > 0L }
                ?: f.optLong("filesize_approx", 0L)

            val isVideoNone = vcodec == "none" || vcodec.isBlank()
            val isAudioNone = acodec == "none" || acodec.isBlank()

            if (isVideoNone && !isAudioNone) {
                val isM4a = ext in listOf("m4a", "mp4", "aac") || acodec.contains("mp4a") || acodec.contains("aac")
                val isOpus = ext in listOf("webm", "opus", "ogg") || acodec.contains("opus") || acodec.contains("vorbis")
                audios.add(RawAudio(fUrl, ext, abr, sizeBytes, isM4a, isOpus))
            } else if (!isVideoNone && height > 0) {
                val isHls = protocol.contains("m3u8") || UniversalVideoExtractor.isHlsUrl(fUrl)
                videos.add(
                    RawVideo(
                        url = fUrl,
                        ext = ext,
                        height = height,
                        fps = fps,
                        vcodec = vcodec,
                        acodec = acodec,
                        tbr = tbr,
                        sizeBytes = sizeBytes,
                        hasEmbeddedAudio = !isAudioNone,
                        isHls = isHls,
                        protocol = protocol
                    )
                )
            }
        }

        // Single-format fallback (some sites place direct URL at root)
        val rootUrl = root.optString("url", "")
        if (videos.isEmpty() && audios.isEmpty() && rootUrl.startsWith("http")) {
            val rootExt = root.optString("ext", "mp4").lowercase(Locale.ROOT)
            val rootHeight = root.optInt("height", 0)
            val rootSize = root.optLong("filesize", 0L).takeIf { it > 0L } ?: root.optLong("filesize_approx", 0L)
            val single = MediaQualityOption(
                quality = if (rootHeight > 0) buildQualityLabel(rootHeight, root.optDouble("fps", 0.0).toInt()) else "Original HD",
                downloadUrl = rootUrl,
                format = rootExt,
                fileSize = if (rootSize > 0L) formatBytes(rootSize) else null,
                mediaType = MediaType.VIDEO,
                hasAudio = true,
                note = "On-device (Phone IP)"
            )
            return VideoMetadata(
                originalUrl = originalUrl,
                title = title,
                thumbnailUrl = thumbnail,
                duration = durationStr,
                sourcePlatform = platform,
                author = author,
                availableFormats = listOf(single),
                rawJson = ""
            )
        }

        val bestM4a = audios.filter { it.isM4a }.maxByOrNull { it.abr }
        val bestOpus = audios.filter { it.isOpusOrWebm }.maxByOrNull { it.abr }
        val bestAnyAudio = audios.maxByOrNull { it.abr }

        // Group video streams by standard height bucket & 60fps flag so users see crisp 4K/2K/1080p/720p/480p/360p options
        val pickedVideos = videos
            .groupBy { v ->
                val bucket = bucketHeight(v.height)
                val highFps = v.fps >= 50
                Pair(bucket, highFps)
            }
            .values
            .mapNotNull { group ->
                group.sortedWith(
                    compareByDescending<RawVideo> { it.hasEmbeddedAudio && it.height >= 720 }
                        .thenByDescending { !it.isHls }
                        .thenByDescending { it.vcodec.startsWith("avc") || it.vcodec.contains("h264") }
                        .thenByDescending { it.ext == "mp4" }
                        .thenByDescending { it.vcodec.startsWith("vp9") || it.vcodec.startsWith("vp09") }
                        .thenByDescending { it.tbr }
                ).firstOrNull()
            }
            .sortedWith(compareByDescending<RawVideo> { it.height }.thenByDescending { it.fps })

        val options = mutableListOf<MediaQualityOption>()

        for (v in pickedVideos) {
            val isMp4 = v.ext == "mp4" || v.vcodec.startsWith("avc") || v.vcodec.contains("h264")
            val pairedAudio = when {
                v.hasEmbeddedAudio -> null
                isMp4 -> bestM4a ?: bestAnyAudio ?: bestOpus
                else -> bestOpus ?: bestAnyAudio ?: bestM4a
            }
            val combinedSize = v.sizeBytes + (pairedAudio?.sizeBytes ?: 0L)
            val codecBadge = when {
                v.vcodec.startsWith("av01") -> "AV1"
                v.vcodec.startsWith("vp9") || v.vcodec.startsWith("vp09") -> "VP9"
                v.vcodec.startsWith("hev") || v.vcodec.startsWith("hvc") -> "HEVC"
                v.vcodec.startsWith("avc") || v.vcodec.contains("h264") -> "H.264"
                else -> v.ext.uppercase(Locale.ROOT)
            }
            val hasAudio = v.hasEmbeddedAudio || pairedAudio != null
            val noteText = when {
                v.height >= 2160 && !v.hasEmbeddedAudio -> "$codecBadge + Audio • FFmpeg 4K Merge"
                v.height >= 1440 && !v.hasEmbeddedAudio -> "$codecBadge + Audio • FFmpeg 2K Merge"
                !v.hasEmbeddedAudio && pairedAudio != null -> "$codecBadge + Audio • On-device"
                v.hasEmbeddedAudio -> "$codecBadge • Ready to play"
                else -> "$codecBadge • Video only"
            }

            options.add(
                MediaQualityOption(
                    quality = buildQualityLabel(v.height, v.fps),
                    downloadUrl = v.url,
                    audioUrl = pairedAudio?.url,
                    format = if (!v.hasEmbeddedAudio && ffmpegReady) "mp4" else v.ext,
                    fileSize = if (combinedSize > 0L) formatBytes(combinedSize) else null,
                    mediaType = MediaType.VIDEO,
                    hasAudio = hasAudio,
                    isVideoOnly = !hasAudio,
                    note = noteText
                )
            )
        }

        // Add clean audio-only options
        bestM4a?.let { a ->
            val kbps = if (a.abr > 0) "${a.abr.toInt()} kbps" else "High"
            options.add(
                MediaQualityOption(
                    quality = "Audio Only (M4A • $kbps)",
                    downloadUrl = a.url,
                    audioUrl = null,
                    format = "m4a",
                    fileSize = if (a.sizeBytes > 0L) formatBytes(a.sizeBytes) else null,
                    mediaType = MediaType.AUDIO,
                    hasAudio = true,
                    isAudioOnly = true,
                    note = "Pure audio • On-device"
                )
            )
        }
        if (bestOpus != null && bestOpus.url != bestM4a?.url) {
            val kbps = if (bestOpus.abr > 0) "${bestOpus.abr.toInt()} kbps" else "HQ"
            options.add(
                MediaQualityOption(
                    quality = "Audio Only (WEBM • $kbps)",
                    downloadUrl = bestOpus.url,
                    audioUrl = null,
                    format = "m4a",
                    fileSize = if (bestOpus.sizeBytes > 0L) formatBytes(bestOpus.sizeBytes) else null,
                    mediaType = MediaType.AUDIO,
                    hasAudio = true,
                    isAudioOnly = true,
                    note = "Best audio • Converted to M4A"
                )
            )
        } else if (bestM4a == null && bestAnyAudio != null) {
            options.add(
                MediaQualityOption(
                    quality = "Audio Only (${bestAnyAudio.ext.uppercase(Locale.ROOT)})",
                    downloadUrl = bestAnyAudio.url,
                    audioUrl = null,
                    format = bestAnyAudio.ext,
                    fileSize = if (bestAnyAudio.sizeBytes > 0L) formatBytes(bestAnyAudio.sizeBytes) else null,
                    mediaType = MediaType.AUDIO,
                    hasAudio = true,
                    isAudioOnly = true,
                    note = "Pure audio • On-device"
                )
            )
        }

        if (options.isEmpty()) return null

        return VideoMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = thumbnail,
            duration = durationStr,
            sourcePlatform = platform,
            author = author,
            availableFormats = options,
            rawJson = ""
        )
    }

    private fun bucketHeight(height: Int): Int = when {
        height >= 4000 -> 4320
        height >= 2000 -> 2160
        height >= 1300 -> 1440
        height >= 1000 -> 1080
        height >= 680 -> 720
        height >= 440 -> 480
        height >= 320 -> 360
        height >= 200 -> 240
        else -> 144
    }

    private fun buildQualityLabel(height: Int, fps: Int): String {
        val base = when (bucketHeight(height)) {
            4320 -> "4320p 8K"
            2160 -> "2160p 4K UHD"
            1440 -> "1440p 2K QHD"
            1080 -> "1080p Full HD"
            720 -> "720p HD"
            480 -> "480p SD"
            360 -> "360p"
            240 -> "240p"
            else -> "144p"
        }
        return if (fps >= 50) "$base ${fps}fps" else base
    }

    fun parseTargetHeight(qualityLabel: String): Int {
        val q = qualityLabel.lowercase(Locale.ROOT)
        return when {
            q.contains("4320") || q.contains("8k") -> 4320
            q.contains("2160") || q.contains("4k") -> 2160
            q.contains("1440") || q.contains("2k") -> 1440
            q.contains("1080") || q.contains("fhd") -> 1080
            q.contains("720") || q.contains("hd") -> 720
            q.contains("480") || q.contains("sd") -> 480
            q.contains("360") -> 360
            q.contains("240") -> 240
            q.contains("144") -> 144
            else -> 0
        }
    }

    private fun parseProgressLine(
        line: String,
        rawPercent: Float,
        rawEtaSec: Long,
        fallbackPercent: Int
    ): YtDlpProgress {
        val isMerging = mergingRegex.containsMatchIn(line)
        val match = sizeSpeedRegex.find(line)
        if (match != null) {
            val pct = match.groupValues[1].toFloatOrNull()?.toInt()?.coerceIn(0, 100)
                ?: rawPercent.toInt().coerceIn(0, 100)
            val totalVal = match.groupValues[2].toDoubleOrNull() ?: 0.0
            val totalUnit = match.groupValues[3]
            val totalBytes = toBytes(totalVal, totalUnit)

            val speedVal = match.groupValues[4].toDoubleOrNull() ?: 0.0
            val speedUnit = match.groupValues[5]
            val speedBytes = toBytes(speedVal, speedUnit)

            val etaSec = if (match.groupValues[6].isNotEmpty() && match.groupValues[7].isNotEmpty()) {
                val p1 = match.groupValues[6].toLongOrNull() ?: 0L
                val p2 = match.groupValues[7].toLongOrNull() ?: 0L
                val p3 = match.groupValues[8].toLongOrNull()
                if (p3 != null) p1 * 3600 + p2 * 60 + p3 else p1 * 60 + p2
            } else {
                rawEtaSec.coerceAtLeast(0L)
            }

            val downloaded = if (totalBytes > 0L) (totalBytes * pct) / 100L else 0L
            return YtDlpProgress(
                percent = if (isMerging) 98 else pct,
                speedBytesPerSec = speedBytes,
                etaSeconds = etaSec,
                downloadedBytes = downloaded,
                totalBytes = totalBytes,
                isMerging = isMerging,
                rawLine = line
            )
        }

        val simplePct = simplePercentRegex.find(line)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.toInt()
            ?: if (rawPercent >= 0f) rawPercent.toInt() else fallbackPercent

        return YtDlpProgress(
            percent = if (isMerging) 98 else simplePct.coerceIn(0, 99),
            speedBytesPerSec = 0L,
            etaSeconds = rawEtaSec.coerceAtLeast(0L),
            downloadedBytes = 0L,
            totalBytes = 0L,
            isMerging = isMerging,
            rawLine = line
        )
    }

    private fun toBytes(value: Double, unit: String): Long {
        if (value <= 0.0) return 0L
        val mult = when (unit.uppercase(Locale.ROOT)) {
            "KIB" -> 1024.0
            "KB" -> 1000.0
            "MIB" -> 1024.0 * 1024.0
            "MB" -> 1000.0 * 1000.0
            "GIB" -> 1024.0 * 1024.0 * 1024.0
            "GB" -> 1000.0 * 1000.0 * 1000.0
            "TIB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            "TB" -> 1000.0 * 1000.0 * 1000.0 * 1000.0
            else -> 1.0
        }
        return (value * mult).toLong()
    }

    private fun isSafeHttpUrl(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    }

    private fun formatDuration(seconds: Long): String {
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, 3)
        return String.format(
            Locale.getDefault(),
            "%.1f %s",
            bytes / 1024.0.pow(digitGroups.toDouble()),
            units[digitGroups]
        )
    }
}
