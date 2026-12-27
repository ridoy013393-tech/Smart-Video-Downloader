package com.example.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed class AiResult<out T> {
    data class Success<out T>(val data: T) : AiResult<T>()
    data class Error(val message: String) : AiResult<Nothing>()
}

data class AiVideoSummary(
    val title: String,
    val summary: String,
    val keyPoints: List<String>,
    val socialCaption: String,
    val suggestedTags: List<String>
)

/**
 * Intelligent AI Assistant Repository using DeepSeek-v3 API
 *
 * Provides:
 * - 🪄 AI Title Cleaning (Removes junk hashtags, codes, and creates clean video filenames)
 * - 📝 AI Video Summarization & Takeaways (Bengali & English)
 * - 🏷️ AI Viral Social Caption & Hashtag Generation
 * - 💬 Live In-App AI Chat Assistant
 */
class AiAssistantRepository(context: Context? = null) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val sessionUid: String by lazy {
        UUID.randomUUID().toString().take(12)
    }

    private val deepSeekBaseUrl = "https://xrahat-deepseek.vercel.app/api/chat"

    /**
     * Executes a prompt with DeepSeek-v3
     */
    suspend fun queryDeepSeek(prompt: String): AiResult<String> = withContext(Dispatchers.IO) {
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isBlank()) {
            return@withContext AiResult.Error("প্রম্পট ফাঁকা হতে পারে না")
        }

        try {
            val encodedPrompt = URLEncoder.encode(trimmedPrompt, StandardCharsets.UTF_8.name())
            val url = "$deepSeekBaseUrl?uid=$sessionUid&text=$encodedPrompt"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; SmartDownloader) AppleWebKit/537.36")
                .header("Accept", "application/json, text/plain, */*")
                .build()

            val bodyString = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AiResult.Error("এআই সার্ভার ত্রুটি (HTTP ${response.code})")
                }
                response.body?.string().orEmpty()
            }

            if (bodyString.isBlank()) {
                return@withContext AiResult.Error("এআই সার্ভার থেকে কোনো উত্তর পাওয়া যায়নি")
            }

            // Parse DeepSeek response: {"success":true,"model":"🧠 DeepSeek-v3","reply":"..."}
            val json = JSONObject(bodyString)
            val reply = json.optString("reply", "").trim()

            if (reply.isNotBlank()) {
                // Strip redundant quotation marks wrapping the whole reply
                val cleanedReply = if (reply.startsWith("\"") && reply.endsWith("\"") && reply.length > 2) {
                    reply.substring(1, reply.length - 1)
                } else {
                    reply
                }
                AiResult.Success(cleanedReply)
            } else {
                val errorMsg = json.optString("error", "AI রেসপন্স পাওয়া যায়নি")
                AiResult.Error(errorMsg)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            AiResult.Error(e.localizedMessage ?: "নেটওয়ার্ক কানেকশন সমস্যা")
        }
    }

    /**
     * Cleans messy video titles into short, clean, human-readable file titles
     */
    suspend fun cleanVideoTitle(rawTitle: String): AiResult<String> = withContext(Dispatchers.IO) {
        val prompt = "Clean this video title into a short, concise, and clean title (maximum 4 to 6 words). Remove all hashtags, random codes, file extensions, and extra symbols. Output ONLY the clean title, nothing else: \"$rawTitle\""
        when (val res = queryDeepSeek(prompt)) {
            is AiResult.Success -> {
                var clean = res.data.trim()
                    .replace(Regex("^[\"']|[\"']$"), "")
                    .replace(Regex("[\\\\/:*?\"<>|]"), "")
                    .trim()
                if (clean.isBlank() || clean.length < 3) {
                    clean = rawTitle.take(50)
                }
                AiResult.Success(clean)
            }
            is AiResult.Error -> res
        }
    }

    /**
     * Generates a concise video summary and key points in Bengali & English
     */
    suspend fun summarizeVideo(
        title: String,
        author: String? = null,
        platform: String? = null
    ): AiResult<AiVideoSummary> = withContext(Dispatchers.IO) {
        val info = buildString {
            append("Title: \"$title\"")
            if (!author.isNullOrBlank()) append(", Creator: $author")
            if (!platform.isNullOrBlank()) append(", Platform: $platform")
        }

        val prompt = """
            Based on this video: $info
            Please provide:
            1. Short 2-sentence summary in Bengali (বাংলায় মূল সারসংক্ষেপ).
            2. 3 key bullet points.
            3. A catchy social media caption with 4 trending hashtags.
            Format clearly with headers.
        """.trimIndent()

        when (val res = queryDeepSeek(prompt)) {
            is AiResult.Success -> {
                val fullText = res.data
                val lines = fullText.lines().map { it.trim() }.filter { it.isNotBlank() }

                val summaryText = fullText
                val bullets = lines.filter { it.startsWith("•") || it.startsWith("-") || it.startsWith("*") || Regex("^\\d+\\.").containsMatchIn(it) }
                    .take(3)
                    .ifEmpty { listOf("মূল কনটেন্ট ও তথ্যের সমন্বয়", "ভিডিওটি শিক্ষণীয় ও বিনোদনমূলক", "সোশ্যাল মিডিয়ায় শেয়ার উপযোগী") }

                val caption = lines.find { it.contains("#") } ?: "Check out this amazing video! #viral #trending #video"
                val tags = Regex("#[A-Za-z0-9_]+").findAll(fullText).map { it.value }.toList()
                    .ifEmpty { listOf("#viral", "#trending", "#reels", "#video") }

                AiResult.Success(
                    AiVideoSummary(
                        title = title,
                        summary = summaryText,
                        keyPoints = bullets,
                        socialCaption = caption,
                        suggestedTags = tags
                    )
                )
            }
            is AiResult.Error -> res
        }
    }

    /**
     * Generates a viral social media caption with trending hashtags
     */
    suspend fun generateCaption(title: String, platform: String?): AiResult<String> = withContext(Dispatchers.IO) {
        val prompt = "Create an engaging, viral social media caption with 4-5 trending hashtags for this video: \"$title\" (${platform ?: "Social Media"}). Keep it catchy and ready to copy."
        queryDeepSeek(prompt)
    }
}
