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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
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

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS) // Long polling needs timeout > 20s
        .writeTimeout(60, TimeUnit.SECONDS)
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

    companion object {
        data class CachedAnalysisEntry(
            val url: String,
            val metadata: VideoMetadata,
            val timestamp: Long
        )
        private val cachedAnalyses = ConcurrentHashMap<String, CachedAnalysisEntry>()
        @Volatile private var lastKnownMetadata: VideoMetadata? = null
    }

    // Active progress messages: downloadId -> (chatId, messageId)
    private val activeProgressMessages = ConcurrentHashMap<Long, Pair<String, Long>>()

    private var pollingJob: Job? = null
    private var lastUpdateOffset: Long = 0L

    init {
        // Automatically check connection on init
        scope.launch {
            val token = userSettings.telegramBotToken.value
            if (token.isNotBlank()) {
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

    fun addLog(type: TelegramActivityLog.LogType, message: String, detail: String? = null) {
        val newLog = TelegramActivityLog(type = type, message = message, detail = detail)
        val current = _activityLogs.value.toMutableList()
        current.add(0, newLog)
        if (current.size > 100) {
            _activityLogs.value = current.take(100)
        } else {
            _activityLogs.value = current
        }
    }

    fun clearLogs() {
        _activityLogs.value = emptyList()
    }

    suspend fun checkConnection(token: String): Result<TelegramBotInfo> = withContext(Dispatchers.IO) {
        val trimmed = token.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Bot Token cannot be blank"))
        }

        try {
            val request = Request.Builder()
                .url("https://api.telegram.org/bot$trimmed/getMe")
                .header("User-Agent", CentralApiConfig.USER_AGENT)
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: ""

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
                    "Connected to @${info.username} (${info.firstName})",
                    "Bot ID: ${info.id}"
                )
                Result.success(info)
            } else {
                val desc = json.optString("description", "Unknown error")
                Result.failure(IOException(desc))
            }
        } catch (e: Exception) {
            addLog(TelegramActivityLog.LogType.ERROR, "Failed to connect to Telegram: ${e.localizedMessage}")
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

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (response.isSuccessful) {
                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    Result.success(true)
                } else {
                    Result.failure(IOException(json.optString("description", "Failed to send message")))
                }
            } else {
                // If HTML parse failed, retry sending plain text
                if (parseMode.isNotBlank()) {
                    val plainText = text.replace(Regex("<[^>]*>"), "")
                    sendTextMessage(targetChatId, plainText, parseMode = "", replyMarkup = replyMarkup)
                } else {
                    Result.failure(IOException("HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendTextMessageReturnId(
        chatId: String,
        text: String,
        replyMarkup: JSONObject? = null
    ): Long? = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        val targetChatId = chatId.trim().ifBlank { userSettings.telegramChatId.value.trim() }

        if (token.isBlank() || targetChatId.isBlank()) return@withContext null

        try {
            val formBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", targetChatId)
                .addFormDataPart("text", text)
                .addFormDataPart("parse_mode", "HTML")

            if (replyMarkup != null) {
                formBuilder.addFormDataPart("reply_markup", replyMarkup.toString())
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(formBuilder.build())
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (response.isSuccessful && body.isNotBlank()) {
                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    val resultObj = json.optJSONObject("result")
                    return@withContext resultObj?.optLong("message_id")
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
        replyMarkup: JSONObject? = null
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
                .addFormDataPart("parse_mode", "HTML")

            if (replyMarkup != null) {
                formBuilder.addFormDataPart("reply_markup", replyMarkup.toString())
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/editMessageText")
                .post(formBuilder.build())
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (response.isSuccessful) {
                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    Result.success(true)
                } else {
                    Result.failure(IOException(json.optString("description", "Failed to edit message")))
                }
            } else {
                Result.failure(IOException("HTTP ${response.code}"))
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

            httpClient.newCall(request).execute().close()
        } catch (_: Exception) {}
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
                    put("text", "🛑 Cancel")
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
                    put("text", "🎥 HD Video")
                    put("callback_data", "dl_hd:$key")
                })
                put(JSONObject().apply {
                    put("text", "📱 Normal Video")
                    put("callback_data", "dl_sd:$key")
                })
            })
            put(JSONArray().apply {
                put(JSONObject().apply {
                    put("text", "🎵 Audio (MP3)")
                    put("callback_data", "dl_audio:$key")
                })
                put(JSONObject().apply {
                    put("text", "❌ Cancel")
                    put("callback_data", "cancel_prompt:$key")
                })
            })
        }
        return JSONObject().put("inline_keyboard", keyboard)
    }

    suspend fun sendVideoFile(chatId: String, videoFile: File, caption: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val token = userSettings.telegramBotToken.value.trim()
        val targetChatId = chatId.trim().ifBlank { userSettings.telegramChatId.value.trim() }

        if (!videoFile.exists() || videoFile.length() <= 0) {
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

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (response.isSuccessful) {
                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    addLog(TelegramActivityLog.LogType.SUCCESS, "Uploaded video to Telegram chat: ${videoFile.name}")
                    Result.success(true)
                } else {
                    Result.failure(IOException(json.optString("description", "Upload failed")))
                }
            } else {
                Result.failure(IOException("HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            addLog(TelegramActivityLog.LogType.ERROR, "Failed to upload video: ${e.localizedMessage}")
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

        if (!audioFile.exists() || audioFile.length() <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Audio file does not exist or is empty"))
        }

        try {
            val fileBody = audioFile.asRequestBody("audio/mpeg".toMediaTypeOrNull())
            val formBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", targetChatId)
                .addFormDataPart("title", title)
                .addFormDataPart("performer", performer)
                .addFormDataPart("caption", "🎵 <b>${escapeHtml(title)}</b>\n👨‍💻 Built by @ridoy4215")
                .addFormDataPart("parse_mode", "HTML")
                .addFormDataPart("audio", audioFile.name, fileBody)
                .build()

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendAudio")
                .post(formBody)
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (response.isSuccessful) {
                val json = JSONObject(body)
                if (json.optBoolean("ok", false)) {
                    addLog(TelegramActivityLog.LogType.SUCCESS, "Uploaded audio MP3 to Telegram chat: ${audioFile.name}")
                    Result.success(true)
                } else {
                    Result.failure(IOException(json.optString("description", "Audio upload failed")))
                }
            } else {
                Result.failure(IOException("HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            addLog(TelegramActivityLog.LogType.ERROR, "Failed to upload audio: ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    fun startPolling() {
        if (_isPolling.value) return
        val token = userSettings.telegramBotToken.value.trim()
        if (token.isBlank()) return

        _isPolling.value = true
        addLog(TelegramActivityLog.LogType.INFO, "Started Telegram Bot link listener...")

        pollingJob = scope.launch {
            while (isActive) {
                try {
                    val currentToken = userSettings.telegramBotToken.value.trim()
                    if (currentToken.isBlank()) {
                        delay(5000)
                        continue
                    }

                    val url = "https://api.telegram.org/bot$currentToken/getUpdates?offset=$lastUpdateOffset&timeout=20"
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", CentralApiConfig.USER_AGENT)
                        .build()

                    val response = httpClient.newCall(request).execute()
                    val body = response.body?.string() ?: ""

                    if (response.isSuccessful && body.isNotBlank()) {
                        val json = JSONObject(body)
                        if (json.optBoolean("ok", false)) {
                            val results = json.optJSONArray("result") ?: JSONArray()
                            for (i in 0 until results.length()) {
                                val update = results.getJSONObject(i)
                                val updateId = update.getLong("update_id")
                                lastUpdateOffset = updateId + 1

                                // Handle Inline Button clicks (Callback Queries)
                                val callbackQuery = update.optJSONObject("callback_query")
                                if (callbackQuery != null) {
                                    scope.launch {
                                        handleCallbackQuery(callbackQuery)
                                    }
                                    continue
                                }

                                // Handle Regular Messages
                                val message = update.optJSONObject("message")
                                    ?: update.optJSONObject("edited_message")
                                    ?: update.optJSONObject("channel_post")
                                if (message != null) {
                                    handleIncomingMessage(message)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e !is kotlinx.coroutines.CancellationException) {
                        delay(4000)
                    }
                }
            }
            _isPolling.value = false
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
        _isPolling.value = false
        addLog(TelegramActivityLog.LogType.INFO, "Stopped Telegram Bot listener")
    }

    private suspend fun handleCallbackQuery(callbackQuery: JSONObject) = withContext(Dispatchers.IO) {
        val queryId = callbackQuery.optString("id", "")
        val data = callbackQuery.optString("data", "").trim()
        val messageObj = callbackQuery.optJSONObject("message")
        val chatObj = messageObj?.optJSONObject("chat")
        val fromObj = callbackQuery.optJSONObject("from")

        val msgChatId = chatObj?.opt("id")?.toString()?.trim() ?: ""
        val fromId = fromObj?.opt("id")?.toString()?.trim() ?: ""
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
                    answerCallbackQuery(queryId, "Download Cancelled")
                    if (messageId != null) {
                        editMessageText(chatId, messageId, "🛑 <b>Download Cancelled</b>")
                    }
                    addLog(TelegramActivityLog.LogType.INFO, "User cancelled download #$downloadId")
                } else {
                    answerCallbackQuery(queryId, "Could not cancel")
                }
            }

            data.startsWith("cancel_prompt:") -> {
                val key = data.removePrefix("cancel_prompt:")
                cachedAnalyses.remove(key)
                answerCallbackQuery(queryId, "Cancelled")
                if (messageId != null) {
                    editMessageText(chatId, messageId, "❌ <b>Download Cancelled</b>")
                }
            }

            data.startsWith("dl_hd:") -> {
                val key = data.removePrefix("dl_hd:")
                val metadata = cachedAnalyses[key]?.metadata ?: lastKnownMetadata
                if (metadata != null) {
                    val formats = metadata.availableFormats
                    val hdFormat = formats.filter { it.mediaType == MediaType.VIDEO }
                        .maxByOrNull { opt ->
                            when {
                                opt.quality.contains("2160") || opt.quality.contains("4K", true) -> 2160
                                opt.quality.contains("1440") || opt.quality.contains("2K", true) -> 1440
                                opt.quality.contains("1080") || opt.quality.contains("FHD", true) -> 1080
                                opt.quality.contains("720") || opt.quality.contains("HD", true) -> 720
                                opt.quality.contains("480") -> 480
                                else -> 360
                            }
                        } ?: formats.firstOrNull { it.mediaType == MediaType.VIDEO } ?: formats.firstOrNull()

                    if (hdFormat != null) {
                        answerCallbackQuery(queryId, "Starting HD Video Download...")
                        startTelegramDownload(metadata, hdFormat, chatId, messageId, typeLabel = "HD Video", isAudioOnly = false)
                    } else {
                        answerCallbackQuery(queryId, "No video stream found")
                    }
                } else {
                    answerCallbackQuery(queryId, "Link expired, please resend link")
                }
            }

            data.startsWith("dl_sd:") -> {
                val key = data.removePrefix("dl_sd:")
                val metadata = cachedAnalyses[key]?.metadata ?: lastKnownMetadata
                if (metadata != null) {
                    val formats = metadata.availableFormats
                    val sdFormat = formats.filter { it.mediaType == MediaType.VIDEO }
                        .firstOrNull { it.quality.contains("480") || it.quality.contains("360") || it.quality.contains("SD", true) }
                        ?: formats.filter { it.mediaType == MediaType.VIDEO }.minByOrNull { opt ->
                            when {
                                opt.quality.contains("360") -> 360
                                opt.quality.contains("480") -> 480
                                opt.quality.contains("720") -> 720
                                opt.quality.contains("1080") -> 1080
                                else -> 500
                            }
                        } ?: formats.firstOrNull { it.mediaType == MediaType.VIDEO } ?: formats.firstOrNull()

                    if (sdFormat != null) {
                        answerCallbackQuery(queryId, "Starting Normal Video Download...")
                        startTelegramDownload(metadata, sdFormat, chatId, messageId, typeLabel = "Normal Video", isAudioOnly = false)
                    } else {
                        answerCallbackQuery(queryId, "No video stream found")
                    }
                } else {
                    answerCallbackQuery(queryId, "Link expired, please resend link")
                }
            }

            data.startsWith("dl_audio:") -> {
                val key = data.removePrefix("dl_audio:")
                val metadata = cachedAnalyses[key]?.metadata ?: lastKnownMetadata
                if (metadata != null) {
                    val formats = metadata.availableFormats
                    val audioFormat = formats.firstOrNull { it.mediaType == MediaType.AUDIO }
                        ?: formats.firstOrNull { it.format.equals("mp3", true) || it.format.equals("m4a", true) }
                        ?: formats.firstOrNull()

                    if (audioFormat != null) {
                        answerCallbackQuery(queryId, "Downloading Audio MP3...")
                        startTelegramDownload(metadata, audioFormat, chatId, messageId, typeLabel = "Audio MP3", isAudioOnly = true)
                    } else {
                        answerCallbackQuery(queryId, "No audio stream found")
                    }
                } else {
                    answerCallbackQuery(queryId, "Link expired, please resend link")
                }
            }

            else -> {
                answerCallbackQuery(queryId, "Acknowledged")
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

        // Auto-save Telegram Chat ID if blank so users never have to configure manually
        if (userSettings.telegramChatId.value.isBlank()) {
            userSettings.setTelegramChatId(chatId)
            addLog(TelegramActivityLog.LogType.INFO, "Auto-detected Chat ID: $chatId")
        }

        // Command: /start or /help
        if (text.equals("/start", ignoreCase = true) || text.equals("/help", ignoreCase = true)) {
            sendWelcomeMessage(chatId)
            return@withContext
        }

        // Extract video URLs using robust regex
        val urlPattern = Pattern.compile("https?://[^\\s<>\"']+")
        val matcher = urlPattern.matcher(text)

        if (matcher.find()) {
            var extractedUrl = matcher.group().trim()
            while (extractedUrl.endsWith(".") || extractedUrl.endsWith(",") || extractedUrl.endsWith(")") || extractedUrl.endsWith("!")) {
                extractedUrl = extractedUrl.dropLast(1)
            }
            _lastReceivedUrl.value = extractedUrl
            addLog(
                TelegramActivityLog.LogType.DOWNLOAD,
                "Received video link from $senderName",
                extractedUrl
            )

            // Send brief initial prompt
            val analyzingMsgId = sendTextMessageReturnId(
                chatId,
                "🔍 <i>Checking video link...</i>"
            )

            // Analyze video link
            val analysisResult = videoRepo.analyzeVideoUrl(extractedUrl)

            when (analysisResult) {
                is VideoAnalysisResult.Success -> {
                    val metadata = analysisResult.metadata
                    val linkKey = UUID.randomUUID().toString().take(8)
                    cachedAnalyses[linkKey] = CachedAnalysisEntry(extractedUrl, metadata, System.currentTimeMillis())
                    lastKnownMetadata = metadata

                    // Clean cache of entries older than 30 minutes
                    val cutoff = System.currentTimeMillis() - 30 * 60 * 1000L
                    cachedAnalyses.entries.removeIf { it.value.timestamp < cutoff }

                    val safeTitle = escapeHtml(metadata.title)
                    val duration = escapeHtml(metadata.duration ?: "").trim()

                    val promptText = if (duration.isNotBlank()) {
                        "🎬 <b>$safeTitle</b>\n⏱️ $duration"
                    } else {
                        "🎬 <b>$safeTitle</b>"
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
                    val errorMsg = "❌ <b>Could not process video link.</b>\n<i>Please check if the video is public and accessible.</i>"
                    addLog(
                        TelegramActivityLog.LogType.ERROR,
                        "Analysis failed: ${analysisResult.userFriendlyMessage}",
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
        typeLabel: String = "Video",
        isAudioOnly: Boolean = false
    ) {
        val safeTitle = escapeHtml(metadata.title)
        val progressCard = """
            ⬇️ <b>Downloading $typeLabel...</b>
            🎬 $safeTitle
            📊 <code>[░░░░░░░░░░] 0%</code>
        """.trimIndent()

        // 1. Enqueue download in app repository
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

        // 2. Track completion to notify and edit message smoothly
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
        var completed = false
        var attempts = 0
        val maxAttempts = 360 // Max 6 minutes
        var lastReportedPercent = -1
        var lastProgressUpdateTime = 0L

        while (!completed && attempts < maxAttempts) {
            attempts++
            delay(1200)

            val progressMap = downloadRepository.liveProgress.value
            val info = progressMap[downloadId]

            if (info != null) {
                if (info.status == DownloadStatus.COMPLETED) {
                    completed = true
                    activeProgressMessages.remove(downloadId)
                    handleCompletedDownload(downloadId, chatId, messageId, videoTitle, isAudioOnly)
                    break
                } else if (info.status == DownloadStatus.FAILED) {
                    activeProgressMessages.remove(downloadId)
                    val failedMsg = "⚠️ <b>Download Failed</b>\n<i>Please check your connection and try again.</i>"
                    if (messageId != null) {
                        editMessageText(chatId, messageId, failedMsg)
                    } else {
                        sendTextMessage(chatId, failedMsg)
                    }
                    break
                } else if (info.status == DownloadStatus.DOWNLOADING) {
                    val now = System.currentTimeMillis()
                    val currentPercent = info.progressPercentage

                    // Update in-place progress every ~1.8 seconds or on significant percent jump
                    if (messageId != null && now - lastProgressUpdateTime >= 1800 && currentPercent != lastReportedPercent) {
                        lastReportedPercent = currentPercent
                        lastProgressUpdateTime = now

                        val bar = makeVisualProgressBar(currentPercent)
                        val speedStr = if (info.speedBytesPerSec > 0) FileUtils.formatSpeed(info.speedBytesPerSec) else ""
                        val speedInfo = if (speedStr.isNotBlank()) " • $speedStr" else ""

                        val updateText = """
                            ⬇️ <b>Downloading $typeLabel...</b>
                            🎬 <b>${escapeHtml(videoTitle)}</b>
                            📊 <code>[$bar] $currentPercent%</code>$speedInfo
                        """.trimIndent()

                        editMessageText(
                            chatId,
                            messageId,
                            updateText,
                            replyMarkup = buildCancelKeyboard(downloadId)
                        )
                    }
                }
            }
        }

        if (!completed && attempts >= maxAttempts) {
            val timeoutMsg = "⚠️ <b>Download Timeout:</b> অতিরিক্ত সময় লাগছে।"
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
        val completedList = downloadRepository.getCompletedDownloads().firstOrNull() ?: emptyList()
        val item = completedList.find { it.id == downloadId }
        val filePath = item?.filePath

        val file = if (!filePath.isNullOrBlank()) File(filePath) else null
        val fileSizeStr = if (file != null && file.exists()) FileUtils.formatFileSize(file.length()) else ""

        val safeTitle = escapeHtml(videoTitle)
        val sizeText = if (fileSizeStr.isNotBlank()) "\n💾 $fileSizeStr" else ""
        val completionMsg = "✅ <b>Download Complete!</b>\n🎬 $safeTitle$sizeText"

        if (messageId != null) {
            editMessageText(chatId, messageId, completionMsg)
        } else {
            sendTextMessage(chatId, completionMsg)
        }

        // Upload media file directly to Telegram chat if enabled and <= 50MB
        if (userSettings.telegramSendVideoBack.value && file != null && file.exists()) {
            if (file.length() <= 50L * 1024 * 1024) {
                if (isAudioOnly || file.extension.equals("mp3", ignoreCase = true)) {
                    sendAudioFile(chatId, file, title = videoTitle)
                } else {
                    sendVideoFile(chatId, file, caption = "🎬 $safeTitle")
                }
            }
        }
    }

    private suspend fun sendWelcomeMessage(chatId: String) {
        val text = """
            👋 <b>Smart Downloader Bot</b>
            
            Send any YouTube or TikTok link to download.
        """.trimIndent()
        sendTextMessage(chatId, text)
    }

    suspend fun simulateLink(url: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val targetChatId = userSettings.telegramChatId.value.trim()
        if (targetChatId.isBlank()) {
            return@withContext Pair(false, "Please set or detect your Chat ID first")
        }

        try {
            val messageJson = JSONObject().apply {
                put("chat", JSONObject().apply {
                    put("id", targetChatId.toLongOrNull() ?: 6027251089L)
                    put("first_name", "In-App Tester")
                })
                put("text", url)
            }
            handleIncomingMessage(messageJson)
            Pair(true, "Simulated video link dispatched to bot pipeline")
        } catch (e: Exception) {
            Pair(false, e.localizedMessage ?: "Simulation error")
        }
    }
}
