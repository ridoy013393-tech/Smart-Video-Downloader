package com.example.data.remote

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * AI Image Generation Repository using Pollinations.ai API
 *
 * Generates custom, aesthetic music album art and video thumbnails
 * on the fly based on video/audio titles.
 */
object AiImageRepository {

    private const val POLLINATIONS_BASE_URL = "https://image.pollinations.ai/prompt"

    /**
     * Builds an AI Cover Art URL for an audio track or video
     */
    fun buildCoverArtUrl(title: String, stylePrompt: String = "aesthetic modern album cover, vibrant digital art, clean 4k"): String {
        val cleanTitle = title.replace(Regex("[^a-zA-Z0-9 ]"), " ").trim().take(60)
        val fullPrompt = "$cleanTitle, $stylePrompt"
        val encodedPrompt = URLEncoder.encode(fullPrompt, StandardCharsets.UTF_8.name())
        return "$POLLINATIONS_BASE_URL/$encodedPrompt?width=600&height=600&nologo=true&enhance=true"
    }

    /**
     * Builds a custom thumbnail for video topics
     */
    fun buildCustomPromptUrl(prompt: String): String {
        val encoded = URLEncoder.encode(prompt.trim(), StandardCharsets.UTF_8.name())
        return "$POLLINATIONS_BASE_URL/$encoded?width=800&height=450&nologo=true&enhance=true"
    }
}
