package com.example.telegram

import android.content.Context
import com.example.data.downloader.DownloadManagerRepository
import com.example.data.local.UserSettings
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaQualityOption
import com.example.data.model.MediaType
import com.example.data.model.VideoMetadata
import com.example.data.remote.CentralApiConfig
import com.example.data.remote.VideoAnalysisResult
import com.example.data.remote.VideoInfoRepository
import com.example.util.FileUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern

data class TelegramBotInfo(
    val id: Long,
    val firstName: String,
    val username: String
)

data class TelegramActivityLog(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val type: LogType,
    val message: String,
    val detail: String? = null
) {
    enum class LogType { INFO, SUCCESS, ERROR, DOWNLOAD }
}

class TelegramBotManager(
    private val context: Context,
    private val userSettings: UserSettings,
    private val downloadRepository: DownloadManagerRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val videoRepo = VideoInfoRepository()

    private val pollingClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val uploadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val _isPolling = MutableStateFlow(false)
    val isPolling: StateFlow<Boolean> = _isPolling.asStateFlow()

    private val _botInfo = MutableStateFlow<TelegramBotInfo?>(null)
    val botInfo: StateFlow<TelegramBotInfo?> = _botInfo.asStateFlow()

    private val _activityLogs = MutableStateFlow<List<TelegramActivityLog>>(emptyList())
    val activityLogs: StateFlow<List<TelegramActivityLog>> = _activityLogs.asStateFlow()

    private val _lastReceivedUrl = MutableStateFlow<String?>(null)
    val lastReceivedUrl: StateFlow<String?> = _lastReceivedUrl.asStateFlow()

    private val isPollingGuard = AtomicBoolean(false)
    private val pollingLock = Any()

    // Active progress messages: downloadId -> (chatId, messageId)
    private val activeProgressMessages = ConcurrentHashMap<Long, Pair<String, Long>>()

    @Volatile
    private var pollingJob: Job? = null

    @Volatile
    private var lastUpdateOffset: Long = userSettings.getTelegramLastUpdateOffset()

    companion object {
        private const val MAX_TELEGRAM_UPLOAD_BYTES = 50L * 1024L * 1024L
        private const val ALLOWED_UPDATES_JSON = "[\"message\",\"edited_message\",\"channel_post\",\"callback_query\"]"

        data class CachedAnalysisEntry(
            val url: String,
            val metadata: VideoMetadata,
            val timestamp: Long
        )

        private val cachedAnalyses = ConcurrentHashMap<String, CachedAnalysisEntry>()

        @Volatile
        private var lastKnownMetadata: VideoMetadata? = null
    }

    init {
        scope.launch {
            val token = userSettings.telegramBotToken.value.trim()
            if (token.isNotBlank() && userSettings.telegramBotEnabled.value) {
                val info = checkConnection(token).getOrNull()
                if (info != null && userSettings.telegramBotEnabled.value) {
                    startPolling()
                }
            }
        }
    }

    private fun escapeHtml(text: String): String {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    private fun parseResolutionScore(quality: String): Int {
        val q = quality.lowercase()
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

    private fun pickBestVideoFormat(metadata: VideoMetadata): MediaQualityOption? {
        val formats = metadata.availableFormats
        val videoFormats = formats.filter { it.mediaType == MediaType.VIDEO }
        if (videoFormats.isEmpty()) return formats.firstOrNull()

        return videoFormats.sortedWith(
            compareByDescending<MediaQualityOption> { it.hasAudio }
                .thenByDescending { parseResolutionScore(it.quality) }
                .thenByDescending { it.format.equals("mp4", ignoreCase = true) }
                .thenByDescending { it.audioUrl == null }
        ).firstOrNull()
    }

    private fun pickStandardVideoFormat(metadata: VideoMetadata): MediaQualityOption? {
        val formats = metadata.availableFormats
        val videoFormats = formats.filter { it.mediaType == MediaType.VIDEO }
        if (videoFormats.isEmpty()) return formats.firstOrNull()

        return videoFormats.firstOrNull {
            val q = it.quality.lowercase()
            q.contains("standard") || q.contains("720") || q.contains("480") || q.contains("360") || q.contains("sd")
        } ?: videoFormats.minByOrNull { score ->
            val res = parseResolutionScore(score.quality)
            if (res == 0) 500 else res
        } ?: videoFormats.firstOrNull()
    }

    private fun pickBestAudioFormat(metadata: VideoMetadata): MediaQualityOption? {
        val formats = metadata.availableFormats
        return formats.filter { it.mediaType == MediaType.AUDIO }
            .maxByOrNull { opt ->
                val digits = Regex("(\\d+)").find(opt.quality)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                digits
            }
            ?: formats.firstOrNull { it.format.equals("mp3", true) || it.format.equals("m4a", true) }
            ?: formats.firstOrNull()
    }

    fun addLog(type: TelegramActivityLog.LogType, message: String, detail: String? = null) {
        val newLog = TelegramActivityLog(type = type, message = message, detail = detail)
        val current = _activityLogs.value.toMutableList()
        current.add(0, newLog)
        _activityLogs.value = if (current.size > 50) current.take(50) else current
    }

    fun clearLogs() {
        _activityLogs.value = emptyList()
    }

    private suspend fun deleteWebhook(token: String) = withContext(Dispatchers.IO) {
        val trimmed = token.trim()
        if (trimmed.isBlank()) return@withContext
        try {
            val request = Request.Builder()
                .url("https://api.telegram.org/bot$trimmed/deleteWebhook?drop_pending_updates=false")
                .header("User-Agent", CentralApiConfig.USER_AGENT)
                .build()
            pollingClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    if (body.contains("\"ok\":true")) {
                        addLog(TelegramActivityLog.LogType.INFO, "Polling webhook cleared")
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun checkConnection(token: String): Result<TelegramBotInfo> = withContext(Dispatchers.IO) {
        val trimmed = token.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Bot token is missing"))
        }

        try {
            val request = Request.Builder()
                .url("https://api.telegram.org/bot$trimmed/getMe")
                .header("User-Agent", CentralApiConfig.USER_AGENT)
                .build()

            pollingClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Telegram API error (HTTP ${response.code})"))
                }

                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    val resultObj = json.getJSONObject("result")
                    val info = TelegramBotInfo(
                        id = resultObj.getLong("id"),
                        firstName = resultObj.optString("first_name", "Bot"),
                        username = resultObj.optString("username", "")
                    )
                    _botInfo.value = info
                    addLog(
                        TelegramActivityLog.LogType.SUCCESS,
                        "Connected to @${info.username}",
                        info.firstName
                    )
                    Result.success(info)
                } else {
                    val desc = json.optString("description", "Connection failed")
                    Result.failure(IOException(desc))
                }
            }
        } catch (e: Exception) {
            addLog(TelegramActivityLog.LogType.ERROR, "Connection failed: ${e.localizedMessage ?: "Network error"}")
            Result.failure(e)
        }
    }

    suspend fun sendTextMessage(
        chatId: String,
        text: String,
        parseMode: String = "HTML",
        replyMarkup: JSONObject? = null
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        val targetChatId = chatId.trim().ifBlank { userSettings.telegramChatId.value.trim() }

        if (token.isBlank() || targetChatId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Missing Bot Token or Chat ID"))
        }

        try {
            val formBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", targetChatId)
                .addFormDataPart("text", text)

            if (parseMode.isNotBlank()) {
                formBuilder.addFormDataPart("parse_mode", parseMode)
            }
            if (replyMarkup != null) {
                formBuilder.addFormDataPart("reply_markup", replyMarkup.toString())
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(formBuilder.build())
                .build()

            pollingClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        return@withContext Result.success(true)
                    } else {
                        return@withContext Result.failure(IOException(json.optString("description", "Failed to send message")))
                    }
                } else if (parseMode.isNotBlank()) {
                    val plainText = text.replace(Regex("<[^>]*>"), "")
                    return@withContext sendTextMessage(targetChatId, plainText, parseMode = "", replyMarkup = replyMarkup)
                } else {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendTextMessageReturnId(
        chatId: String,
        text: String,
        replyMarkup: JSONObject? = null,
        parseMode: String = "HTML"
    ): Long? = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        val targetChatId = chatId.trim().ifBlank { userSettings.telegramChatId.value.trim() }

        if (token.isBlank() || targetChatId.isBlank()) return@withContext null

        try {
            val formBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", targetChatId)
                .addFormDataPart("text", text)

            if (parseMode.isNotBlank()) {
                formBuilder.addFormDataPart("parse_mode", parseMode)
            }
            if (replyMarkup != null) {
                formBuilder.addFormDataPart("reply_markup", replyMarkup.toString())
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(formBuilder.build())
                .build()

            pollingClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        return@withContext json.optJSONObject("result")?.optLong("message_id")
                    }
                } else if (parseMode.isNotBlank()) {
                    val plainText = text.replace(Regex("<[^>]*>"), "")
                    return@withContext sendTextMessageReturnId(
                        chatId = targetChatId,
                        text = plainText,
                        replyMarkup = replyMarkup,
                        parseMode = ""
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun editMessageText(
        chatId: String,
        messageId: Long,
        text: String,
        replyMarkup: JSONObject? = null,
        parseMode: String = "HTML"
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        if (token.isBlank() || chatId.isBlank() || messageId <= 0L) {
            return@withContext Result.failure(IllegalStateException("Invalid parameters for editMessageText"))
        }

        try {
            val formBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .addFormDataPart("message_id", messageId.toString())
                .addFormDataPart("text", text)

            if (parseMode.isNotBlank()) {
                formBuilder.addFormDataPart("parse_mode", parseMode)
            }
            if (replyMarkup != null) {
                formBuilder.addFormDataPart("reply_markup", replyMarkup.toString())
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/editMessageText")
                .post(formBuilder.build())
                .build()

            pollingClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        return@withContext Result.success(true)
                    } else {
                        val desc = json.optString("description", "Failed to edit message")
                        if (desc.contains("message is not modified", ignoreCase = true)) {
                            return@withContext Result.success(true)
                        }
                        return@withContext Result.failure(IOException(desc))
                    }
                } else if (response.code == 400 && parseMode.isNotBlank()) {
                    val plainText = text.replace(Regex("<[^>]*>"), "")
                    return@withContext editMessageText(chatId, messageId, plainText, replyMarkup, parseMode = "")
                } else {
                    return@withContext Result.failure(IOException("HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun answerCallbackQuery(callbackQueryId: String, text: String? = null) = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        if (token.isBlank() || callbackQueryId.isBlank()) return@withContext
        try {
            val formBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("callback_query_id", callbackQueryId)

            if (!text.isNullOrBlank()) {
                formBuilder.addFormDataPart("text", text)
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/answerCallbackQuery")
                .post(formBuilder.build())
                .build()

            pollingClient.newCall(request).execute().use { }
        } catch (_: Exception) {
        }
    }

    fun makeVisualProgressBar(percent: Int, length: Int = 10): String {
        val clamped = percent.coerceIn(0, 100)
        val filled = (clamped * length) / 100
        val empty = length - filled
        return "█".repeat(filled) + "░".repeat(empty)
    }

    fun buildCancelKeyboard(downloadId: Long): JSONObject {
        val keyboard = JSONArray().apply {
            put(JSONArray().apply {
                put(JSONObject().apply {
                    put("text", "Cancel")
                    put("callback_data", "cancel_$downloadId")
                })
            })
        }
        return JSONObject().put("inline_keyboard", keyboard)
    }

    fun buildFormatChoiceKeyboard(key: String): JSONObject {
        val keyboard = JSONArray().apply {
            put(JSONArray().apply {
                put(JSONObject().apply {
                    put("text", "HD Video")
                    put("callback_data", "dl_hd:$key")
                })
                put(JSONObject().apply {
                    put("text", "Standard")
                    put("callback_data", "dl_sd:$key")
                })
            })
            put(JSONArray().apply {
                put(JSONObject().apply {
                    put("text", "Audio (MP3)")
                    put("callback_data", "dl_audio:$key")
                })
                put(JSONObject().apply {
                    put("text", "Cancel")
                    put("callback_data", "cancel_prompt:$key")
                })
            })
        }
        return JSONObject().put("inline_keyboard", keyboard)
    }

    suspend fun sendVideoFile(chatId: String, videoFile: File, caption: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        val targetChatId = chatId.trim().ifBlank { userSettings.telegramChatId.value.trim() }

        if (!videoFile.exists() || videoFile.length() <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("Video file does not exist or is empty"))
        }

        try {
            val fileBody = videoFile.asRequestBody("video/mp4".toMediaTypeOrNull())
            val formBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", targetChatId)
                .addFormDataPart("caption", caption)
                .addFormDataPart("parse_mode", "HTML")
                .addFormDataPart("supports_streaming", "true")
                .addFormDataPart("video", videoFile.name, fileBody)
                .build()

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendVideo")
                .post(formBody)
                .build()

            uploadClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        addLog(TelegramActivityLog.LogType.SUCCESS, "Sent video: ${videoFile.name}")
                        Result.success(true)
                    } else {
                        Result.failure(IOException(json.optString("description", "Upload failed")))
                    }
                } else {
                    Result.failure(IOException("HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            addLog(TelegramActivityLog.LogType.ERROR, "Video upload failed: ${e.localizedMessage ?: "Timeout"}")
            Result.failure(e)
        }
    }

    suspend fun sendAudioFile(
        chatId: String,
        audioFile: File,
        title: String,
        performer: String = "Smart Downloader"
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        val targetChatId = chatId.trim().ifBlank { userSettings.telegramChatId.value.trim() }

        if (!audioFile.exists() || audioFile.length() <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("Audio file does not exist or is empty"))
        }

        try {
            val fileBody = audioFile.asRequestBody("audio/mpeg".toMediaTypeOrNull())
            val formBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", targetChatId)
                .addFormDataPart("title", title)
                .addFormDataPart("performer", performer)
                .addFormDataPart("caption", "<b>${escapeHtml(title)}</b>")
                .addFormDataPart("parse_mode", "HTML")
                .addFormDataPart("audio", audioFile.name, fileBody)
                .build()

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendAudio")
                .post(formBody)
                .build()

            uploadClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        addLog(TelegramActivityLog.LogType.SUCCESS, "Sent audio: ${audioFile.name}")
                        Result.success(true)
                    } else {
                        Result.failure(IOException(json.optString("description", "Audio upload failed")))
                    }
                } else {
                    Result.failure(IOException("HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            addLog(TelegramActivityLog.LogType.ERROR, "Audio upload failed: ${e.localizedMessage ?: "Timeout"}")
            Result.failure(e)
        }
    }

    fun startPolling() {
        synchronized(pollingLock) {
            if (pollingJob?.isActive == true || !isPollingGuard.compareAndSet(false, true)) {
                return
            }
            val token = userSettings.telegramBotToken.value.trim()
            if (token.isBlank()) {
                isPollingGuard.set(false)
                return
            }

            _isPolling.value = true
            addLog(TelegramActivityLog.LogType.INFO, "Bot listener started")

            val encodedUpdates = URLEncoder.encode(ALLOWED_UPDATES_JSON, StandardCharsets.UTF_8.name())

            pollingJob = scope.launch {
                try {
                    // Always clear any conflicting webhook before starting long-polling
                    deleteWebhook(token)

                    while (isActive) {
                        val currentToken = userSettings.telegramBotToken.value.trim()
                        if (currentToken.isBlank() || !userSettings.telegramBotEnabled.value) {
                            break
                        }

                        try {
                            val url = "https://api.telegram.org/bot$currentToken/getUpdates?offset=$lastUpdateOffset&timeout=25&allowed_updates=$encodedUpdates"
                            val request = Request.Builder()
                                .url(url)
                                .header("User-Agent", CentralApiConfig.USER_AGENT)
                                .build()

                            val backoffMs = pollingClient.newCall(request).execute().use { response ->
                                val code = response.code
                                val body = response.body?.string().orEmpty()

                                when {
                                    code == 401 -> {
                                        addLog(TelegramActivityLog.LogType.ERROR, "Invalid bot token (HTTP 401)")
                                        15_000L
                                    }
                                    code == 409 -> {
                                        addLog(TelegramActivityLog.LogType.ERROR, "Conflict (HTTP 409) — clearing webhook")
                                        deleteWebhook(currentToken)
                                        5_000L
                                    }
                                    code == 429 -> {
                                        val retryAfter = try {
                                            JSONObject(body).optJSONObject("parameters")?.optLong("retry_after", 10L) ?: 10L
                                        } catch (_: Exception) {
                                            10L
                                        }
                                        addLog(TelegramActivityLog.LogType.ERROR, "Rate limited, waiting ${retryAfter}s")
                                        retryAfter * 1000L
                                    }
                                    !response.isSuccessful || body.isBlank() -> {
                                        addLog(TelegramActivityLog.LogType.ERROR, "Polling error (HTTP $code)")
                                        4_000L
                                    }
                                    else -> {
                                        val json = JSONObject(body)
                                        if (json.optBoolean("ok", false)) {
                                            val results = json.optJSONArray("result") ?: JSONArray()
                                            for (i in 0 until results.length()) {
                                                val update = results.getJSONObject(i)
                                                val updateId = update.getLong("update_id")
                                                lastUpdateOffset = updateId + 1
                                                userSettings.setTelegramLastUpdateOffset(lastUpdateOffset)

                                                val callbackQuery = update.optJSONObject("callback_query")
                                                if (callbackQuery != null) {
                                                    scope.launch { handleCallbackQuery(callbackQuery) }
                                                    continue
                                                }

                                                val message = update.optJSONObject("message")
                                                    ?: update.optJSONObject("edited_message")
                                                    ?: update.optJSONObject("channel_post")
                                                if (message != null) {
                                                    scope.launch { handleIncomingMessage(message) }
                                                }
                                            }
                                            0L
                                        } else {
                                            4_000L
                                        }
                                    }
                                }
                            }

                            if (backoffMs > 0L) {
                                delay(backoffMs)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            delay(4_000L)
                        }
                    }
                } finally {
                    isPollingGuard.set(false)
                    _isPolling.value = false
                }
            }
        }
    }

    fun stopPolling() {
        synchronized(pollingLock) {
            pollingJob?.cancel()
            pollingJob = null
            isPollingGuard.set(false)
            _isPolling.value = false
            addLog(TelegramActivityLog.LogType.INFO, "Bot listener stopped")
        }
    }

    private suspend fun handleCallbackQuery(callbackQuery: JSONObject) = withContext(Dispatchers.IO) {
        val queryId = callbackQuery.optString("id", "")
        val data = callbackQuery.optString("data", "").trim()
        val messageObj = callbackQuery.optJSONObject("message")
        val chatObj = messageObj?.optJSONObject("chat")
        val fromObj = callbackQuery.optJSONObject("from")

        val msgChatId = chatObj?.opt("id")?.toString()?.trim().orEmpty()
        val fromId = fromObj?.opt("id")?.toString()?.trim().orEmpty()
        val configuredChatId = userSettings.telegramChatId.value.trim()

        val chatId = when {
            msgChatId.isNotBlank() && msgChatId != "0" -> msgChatId
            fromId.isNotBlank() && fromId != "0" -> fromId
            configuredChatId.isNotBlank() && configuredChatId != "0" -> configuredChatId
            else -> ""
        }
        val messageId = messageObj?.opt("message_id")?.toString()?.toLongOrNull()?.takeIf { it > 0L }

        if (chatId.isBlank() || data.isBlank()) {
            answerCallbackQuery(queryId, "Action expired")
            return@withContext
        }

        when {
            data.startsWith("cancel_") -> {
                val downloadId = data.removePrefix("cancel_").toLongOrNull()
                if (downloadId != null) {
                    downloadRepository.cancelDownload(downloadId)
                    activeProgressMessages.remove(downloadId)
                    answerCallbackQuery(queryId, "Download cancelled")
                    if (messageId != null) {
                        editMessageText(chatId, messageId, "<b>Download cancelled</b>")
                    }
                    addLog(TelegramActivityLog.LogType.INFO, "Cancelled download #$downloadId")
                } else {
                    answerCallbackQuery(queryId, "Could not cancel")
                }
            }

            data.startsWith("cancel_prompt:") -> {
                val key = data.removePrefix("cancel_prompt:")
                cachedAnalyses.remove(key)
                answerCallbackQuery(queryId, "Cancelled")
                if (messageId != null) {
                    editMessageText(chatId, messageId, "<b>Cancelled</b>")
                }
            }

            data.startsWith("dl_hd:") -> {
                val key = data.removePrefix("dl_hd:")
                val metadata = cachedAnalyses[key]?.metadata ?: lastKnownMetadata
                if (metadata != null) {
                    val hdFormat = pickBestVideoFormat(metadata)
                    if (hdFormat != null) {
                        answerCallbackQuery(queryId, "Starting HD download...")
                        startTelegramDownload(
                            metadata = metadata,
                            format = hdFormat,
                            chatId = chatId,
                            initialMessageId = messageId,
                            typeLabel = hdFormat.quality,
                            isAudioOnly = false
                        )
                    } else {
                        answerCallbackQuery(queryId, "No video stream found")
                    }
                } else {
                    answerCallbackQuery(queryId, "Link expired, please resend")
                }
            }

            data.startsWith("dl_sd:") -> {
                val key = data.removePrefix("dl_sd:")
                val metadata = cachedAnalyses[key]?.metadata ?: lastKnownMetadata
                if (metadata != null) {
                    val sdFormat = pickStandardVideoFormat(metadata)
                    if (sdFormat != null) {
                        answerCallbackQuery(queryId, "Starting download...")
                        startTelegramDownload(
                            metadata = metadata,
                            format = sdFormat,
                            chatId = chatId,
                            initialMessageId = messageId,
                            typeLabel = sdFormat.quality,
                            isAudioOnly = false
                        )
                    } else {
                        answerCallbackQuery(queryId, "No video stream found")
                    }
                } else {
                    answerCallbackQuery(queryId, "Link expired, please resend")
                }
            }

            data.startsWith("dl_audio:") -> {
                val key = data.removePrefix("dl_audio:")
                val metadata = cachedAnalyses[key]?.metadata ?: lastKnownMetadata
                if (metadata != null) {
                    val audioFormat = pickBestAudioFormat(metadata)
                    if (audioFormat != null) {
                        answerCallbackQuery(queryId, "Downloading audio...")
                        startTelegramDownload(
                            metadata = metadata,
                            format = audioFormat,
                            chatId = chatId,
                            initialMessageId = messageId,
                            typeLabel = "Audio",
                            isAudioOnly = true
                        )
                    } else {
                        answerCallbackQuery(queryId, "No audio stream found")
                    }
                } else {
                    answerCallbackQuery(queryId, "Link expired, please resend")
                }
            }

            else -> {
                answerCallbackQuery(queryId, "OK")
            }
        }
    }

    private suspend fun handleIncomingMessage(message: JSONObject) = withContext(Dispatchers.IO) {
        val chatObj = message.optJSONObject("chat") ?: return@withContext
        val chatId = chatObj.optLong("id", 0L).toString()
        val text = message.optString("text", "").ifBlank {
            message.optString("caption", "")
        }.trim()
        val senderName = chatObj.optString("first_name", "User")

        if (chatId == "0" || text.isBlank()) return@withContext

        if (userSettings.telegramChatId.value.isBlank()) {
            userSettings.setTelegramChatId(chatId)
            addLog(TelegramActivityLog.LogType.INFO, "Linked chat ID: $chatId")
        }

        val lowerText = text.lowercase()
        when {
            lowerText == "/start" || lowerText == "/help" -> {
                sendWelcomeMessage(chatId)
                return@withContext
            }
            lowerText == "/ping" || lowerText == "/status" -> {
                val statusText = if (_isPolling.value) "Bot is online and ready." else "Bot is paused."
                sendTextMessage(chatId, statusText)
                return@withContext
            }
        }

        val urlPattern = Pattern.compile("https?://[^\\s<>\"']+")
        val matcher = urlPattern.matcher(text)

        if (matcher.find()) {
            var extractedUrl = matcher.group().trim()
            while (extractedUrl.endsWith(".") || extractedUrl.endsWith(",") || extractedUrl.endsWith(")") || extractedUrl.endsWith("!")) {
                extractedUrl = extractedUrl.dropLast(1)
            }
            _lastReceivedUrl.value = extractedUrl
            addLog(TelegramActivityLog.LogType.DOWNLOAD, "Link from $senderName", extractedUrl)

            val analyzingMsgId = sendTextMessageReturnId(chatId, "<i>Checking link...</i>")
            val analysisResult = videoRepo.analyzeVideoUrl(extractedUrl)

            when (analysisResult) {
                is VideoAnalysisResult.Success -> {
                    val metadata = analysisResult.metadata
                    val linkKey = UUID.randomUUID().toString().take(8)
                    cachedAnalyses[linkKey] = CachedAnalysisEntry(extractedUrl, metadata, System.currentTimeMillis())
                    lastKnownMetadata = metadata

                    val cutoff = System.currentTimeMillis() - 30 * 60 * 1000L
                    cachedAnalyses.entries.removeIf { it.value.timestamp < cutoff }

                    // Respect Auto-Download and Audio-Only preferences
                    if (userSettings.telegramAutoDownload.value) {
                        val isAudioOnly = userSettings.telegramAudioOnlyMode.value
                        val chosen = if (isAudioOnly) pickBestAudioFormat(metadata) else pickBestVideoFormat(metadata)
                        if (chosen != null) {
                            startTelegramDownload(
                                metadata = metadata,
                                format = chosen,
                                chatId = chatId,
                                initialMessageId = analyzingMsgId,
                                typeLabel = if (isAudioOnly) "Audio" else chosen.quality,
                                isAudioOnly = isAudioOnly
                            )
                            return@withContext
                        }
                    }

                    val safeTitle = escapeHtml(metadata.title)
                    val duration = escapeHtml(metadata.duration.orEmpty()).trim()
                    val bestQuality = pickBestVideoFormat(metadata)?.quality?.let { escapeHtml(it) }.orEmpty()

                    val promptText = buildString {
                        append("<b>$safeTitle</b>")
                        if (duration.isNotBlank()) append("\nDuration: $duration")
                        if (bestQuality.isNotBlank()) append("\nBest: $bestQuality")
                    }

                    if (analyzingMsgId != null) {
                        editMessageText(
                            chatId,
                            analyzingMsgId,
                            promptText,
                            replyMarkup = buildFormatChoiceKeyboard(linkKey)
                        )
                    } else {
                        sendTextMessage(
                            chatId,
                            promptText,
                            replyMarkup = buildFormatChoiceKeyboard(linkKey)
                        )
                    }
                }
                is VideoAnalysisResult.Error -> {
                    val errorMsg = "<b>Could not process link.</b>\n<i>Make sure the video is public and valid.</i>"
                    addLog(
                        TelegramActivityLog.LogType.ERROR,
                        "Link error: ${analysisResult.userFriendlyMessage}",
                        extractedUrl
                    )
                    if (analyzingMsgId != null) {
                        editMessageText(chatId, analyzingMsgId, errorMsg)
                    } else {
                        sendTextMessage(chatId, errorMsg)
                    }
                }
            }
        } else {
            sendWelcomeMessage(chatId)
        }
    }

    private suspend fun startTelegramDownload(
        metadata: VideoMetadata,
        format: MediaQualityOption,
        chatId: String,
        initialMessageId: Long?,
        typeLabel: String = "HD Video",
        isAudioOnly: Boolean = false
    ) {
        val safeTitle = escapeHtml(metadata.title)
        val safeLabel = escapeHtml(typeLabel)
        val progressCard = """
            <b>Downloading $safeLabel...</b>
            $safeTitle
            <code>[░░░░░░░░░░] 0%</code>
        """.trimIndent()

        val downloadId = downloadRepository.enqueueDownload(metadata, format)

        val editResult = if (initialMessageId != null) {
            editMessageText(chatId, initialMessageId, progressCard, replyMarkup = buildCancelKeyboard(downloadId))
        } else null

        val targetMsgId = if (editResult != null && editResult.isSuccess) {
            initialMessageId
        } else {
            sendTextMessageReturnId(chatId, progressCard, replyMarkup = buildCancelKeyboard(downloadId)) ?: initialMessageId
        }

        if (targetMsgId != null) {
            activeProgressMessages[downloadId] = Pair(chatId, targetMsgId)
        }

        scope.launch {
            trackDownloadCompletion(downloadId, chatId, targetMsgId, metadata.title, typeLabel, isAudioOnly)
        }
    }

    private suspend fun trackDownloadCompletion(
        downloadId: Long,
        chatId: String,
        messageId: Long?,
        videoTitle: String,
        typeLabel: String,
        isAudioOnly: Boolean
    ) {
        var finished = false
        var attempts = 0
        val maxAttempts = 450 // Up to ~9 minutes for large HD videos
        var lastReportedPercent = -1
        var lastProgressUpdateTime = 0L

        while (!finished && attempts < maxAttempts) {
            attempts++
            delay(1200)

            val info = downloadRepository.liveProgress.value[downloadId]
            val dbEntity = if (info == null || info.status == DownloadStatus.COMPLETED || info.status == DownloadStatus.FAILED || info.status == DownloadStatus.CANCELLED || attempts % 3 == 0) {
                downloadRepository.getDownloadByIdOnce(downloadId)
            } else null

            val effectiveStatus = info?.status ?: dbEntity?.status

            when (effectiveStatus) {
                DownloadStatus.COMPLETED -> {
                    finished = true
                    activeProgressMessages.remove(downloadId)
                    handleCompletedDownload(downloadId, chatId, messageId, videoTitle, isAudioOnly)
                }
                DownloadStatus.FAILED -> {
                    finished = true
                    activeProgressMessages.remove(downloadId)
                    val failedMsg = "<b>Download failed.</b>\n<i>Please check your connection and try again.</i>"
                    if (messageId != null) {
                        editMessageText(chatId, messageId, failedMsg)
                    } else {
                        sendTextMessage(chatId, failedMsg)
                    }
                }
                DownloadStatus.CANCELLED -> {
                    finished = true
                    activeProgressMessages.remove(downloadId)
                }
                DownloadStatus.DOWNLOADING -> {
                    val now = System.currentTimeMillis()
                    val currentPercent = info?.progressPercentage ?: 0
                    if (messageId != null && now - lastProgressUpdateTime >= 2000 && currentPercent != lastReportedPercent) {
                        lastReportedPercent = currentPercent
                        lastProgressUpdateTime = now

                        val bar = makeVisualProgressBar(currentPercent)
                        val speedBytes = info?.speedBytesPerSec ?: 0L
                        val speedInfo = if (speedBytes > 0) " • ${FileUtils.formatSpeed(speedBytes)}" else ""

                        val updateText = """
                            <b>Downloading ${escapeHtml(typeLabel)}...</b>
                            ${escapeHtml(videoTitle)}
                            <code>[$bar] $currentPercent%</code>$speedInfo
                        """.trimIndent()

                        editMessageText(
                            chatId,
                            messageId,
                            updateText,
                            replyMarkup = buildCancelKeyboard(downloadId)
                        )
                    }
                }
                else -> Unit
            }
        }

        if (!finished && attempts >= maxAttempts) {
            activeProgressMessages.remove(downloadId)
            val timeoutMsg = "<b>Download timed out.</b>\n<i>Check your phone's download queue for status.</i>"
            if (messageId != null) {
                editMessageText(chatId, messageId, timeoutMsg)
            } else {
                sendTextMessage(chatId, timeoutMsg)
            }
        }
    }

    private suspend fun handleCompletedDownload(
        downloadId: Long,
        chatId: String,
        messageId: Long?,
        videoTitle: String,
        isAudioOnly: Boolean
    ) {
        val item = downloadRepository.getDownloadByIdOnce(downloadId)
        val filePath = item?.filePath
        val file = if (!filePath.isNullOrBlank()) File(filePath) else null
        val exists = file != null && file.exists() && file.length() > 0L
        val fileSizeStr = if (exists && file != null) FileUtils.formatFileSize(file.length()) else ""

        val safeTitle = escapeHtml(videoTitle)
        val sizeLine = if (fileSizeStr.isNotBlank()) "\nSize: $fileSizeStr" else ""
        val overLimitNote = if (exists && file != null && file.length() > MAX_TELEGRAM_UPLOAD_BYTES && userSettings.telegramSendVideoBack.value) {
            "\n<i>Saved on phone (exceeds 50 MB Telegram upload limit).</i>"
        } else ""

        val completionMsg = "<b>Download Complete</b>\n$safeTitle$sizeLine$overLimitNote"

        if (messageId != null) {
            editMessageText(chatId, messageId, completionMsg)
        } else {
            sendTextMessage(chatId, completionMsg)
        }

        if (userSettings.telegramSendVideoBack.value && exists && file != null && file.length() <= MAX_TELEGRAM_UPLOAD_BYTES) {
            if (isAudioOnly || file.extension.equals("mp3", ignoreCase = true) || file.extension.equals("m4a", ignoreCase = true)) {
                sendAudioFile(chatId, file, title = videoTitle)
            } else {
                sendVideoFile(chatId, file, caption = safeTitle)
            }
        }
    }

    private suspend fun sendWelcomeMessage(chatId: String) {
        val text = "<b>Smart Video Downloader</b>\nSend any TikTok, YouTube, Instagram, or Facebook link to download in HD."
        sendTextMessage(chatId, text)
    }

    suspend fun simulateLink(url: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val targetChatId = userSettings.telegramChatId.value.trim()
        if (targetChatId.isBlank()) {
            return@withContext Pair(false, "Chat ID is missing")
        }

        try {
            val messageJson = JSONObject().apply {
                put("chat", JSONObject().apply {
                    put("id", targetChatId.toLongOrNull() ?: 0L)
                    put("first_name", "Tester")
                })
                put("text", url)
            }
            handleIncomingMessage(messageJson)
            Pair(true, "Link sent to bot pipeline")
        } catch (e: Exception) {
            Pair(false, e.localizedMessage ?: "Error")
        }
    }
}
