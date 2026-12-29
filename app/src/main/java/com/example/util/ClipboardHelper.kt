package com.example.util

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import java.net.URI
import java.util.regex.Pattern

/**
 * Universal Clipboard & Link Extraction Helper
 *
 * Universal Support:
 * - Detects and extracts any valid HTTP/HTTPS web video URL from any browser, app, or website.
 * - Extracts clean URLs even when shared with surrounding text (e.g. "Check out: https://...").
 * - Complies with Android 10+ (API 29+) Privacy Guidelines by performing safe in-app checks.
 * - Implements duplicate protection to avoid repeating notifications for identical URLs.
 */
object ClipboardHelper {

    // Regex pattern to extract any HTTP/HTTPS URL from any text
    private val URL_REGEX_PATTERN = Pattern.compile(
        "https?://[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(?:/[^\\s]*)?",
        Pattern.CASE_INSENSITIVE
    )

    // Tracks last processed & notified URL to prevent duplicate prompts and spam
    private var lastNotifiedUrl: String? = null
    private var lastDismissedUrl: String? = null

    /**
     * Extracts a universal HTTP/HTTPS URL from clipboard text safely
     */
    fun getDetectedVideoUrl(context: Context): String? {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            if (!clipboard.hasPrimaryClip()) return null

            val clipDescription = clipboard.primaryClipDescription ?: return null
            if (!clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) &&
                !clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
            ) {
                return null
            }

            val item = clipboard.primaryClip?.getItemAt(0) ?: return null
            val rawText = item.text?.toString()?.trim() ?: return null

            val extractedUrl = extractUniversalUrl(rawText) ?: return null

            // Duplicate protection: don't re-trigger if already dismissed or currently active
            if (extractedUrl == lastDismissedUrl) {
                return null
            }

            return extractedUrl
        } catch (e: Exception) {
            // Respect Android privacy restrictions if background clipboard access is blocked
        }
        return null
    }

    /**
     * Extracts all universal HTTP/HTTPS URLs from clipboard text safely
     */
    fun getDetectedVideoUrls(context: Context): List<String> {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return emptyList()
            if (!clipboard.hasPrimaryClip()) return emptyList()

            val clipDescription = clipboard.primaryClipDescription ?: return emptyList()
            if (!clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) &&
                !clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
            ) {
                return emptyList()
            }

            val item = clipboard.primaryClip?.getItemAt(0) ?: return emptyList()
            val rawText = item.text?.toString()?.trim() ?: return emptyList()

            return extractAllUniversalUrls(rawText)
        } catch (e: Exception) {
            // Respect Android privacy restrictions
        }
        return emptyList()
    }

    /**
     * Extracts the first valid HTTP or HTTPS URL from raw shared text
     */
    fun extractUniversalUrl(rawText: String): String? {
        if (rawText.isBlank()) return null
        val trimmed = rawText.trim()

        // Direct clean URL check
        if ((trimmed.startsWith("http://") || trimmed.startsWith("https://")) && isValidUrl(trimmed)) {
            return cleanUrl(trimmed)
        }

        // Regex match for URL inside mixed text/share messages
        val matcher = URL_REGEX_PATTERN.matcher(trimmed)
        if (matcher.find()) {
            val candidate = matcher.group()
            if (isValidUrl(candidate)) {
                return cleanUrl(candidate)
            }
        }

        return null
    }

    data class BatchExtractionResult(
        val totalFound: Int,
        val uniqueUrls: List<String>,
        val duplicatesCount: Int
    )

    /**
     * Reads plain text directly from the system clipboard
     */
    fun getRawClipboardText(context: Context): String? {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            if (!clipboard.hasPrimaryClip()) return null

            val clipDescription = clipboard.primaryClipDescription ?: return null
            if (!clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) &&
                !clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
            ) {
                return null
            }

            val item = clipboard.primaryClip?.getItemAt(0) ?: return null
            return item.text?.toString()?.trim()
        } catch (e: Exception) {
            return null
        }
    }

    /**
     * Extracts all universal HTTP/HTTPS URLs with complete duplicate count statistics
     */
    fun extractAllUniversalUrlsWithStats(rawText: String): BatchExtractionResult {
        if (rawText.isBlank()) return BatchExtractionResult(0, emptyList(), 0)

        val allExtracted = mutableListOf<String>()
        val lines = rawText.lines()

        for (line in lines) {
            val trimmedLine = line.trim()
            if (trimmedLine.isBlank()) continue

            // Regex matcher to capture URLs even with arbitrary prefixes, labels, or formatting
            val matcher = URL_REGEX_PATTERN.matcher(trimmedLine)
            var foundInLine = false
            while (matcher.find()) {
                val candidate = matcher.group()
                val cleaned = cleanUrl(candidate)
                if (isValidUrl(cleaned)) {
                    allExtracted.add(cleaned)
                    foundInLine = true
                }
            }

            if (!foundInLine && (trimmedLine.startsWith("http://", ignoreCase = true) || trimmedLine.startsWith("https://", ignoreCase = true))) {
                val cleaned = cleanUrl(trimmedLine)
                if (isValidUrl(cleaned)) {
                    allExtracted.add(cleaned)
                    foundInLine = true
                }
            }

            if (!foundInLine) {
                // Split tokens by commas, semicolons, or whitespace to capture scheme-less links (e.g. youtu.be/xxx or www.youtube.com/...)
                val tokens = trimmedLine.split(Regex("[,;\\s]+"))
                for (token in tokens) {
                    val candidateToken = cleanUrl(token.trim())
                    if (candidateToken.isBlank()) continue
                    if (candidateToken.startsWith("http://", ignoreCase = true) || candidateToken.startsWith("https://", ignoreCase = true)) {
                        if (isValidUrl(candidateToken)) {
                            allExtracted.add(candidateToken)
                        }
                    } else if (candidateToken.contains(".") && (candidateToken.contains("/") || candidateToken.startsWith("www.", ignoreCase = true))) {
                        val withScheme = "https://$candidateToken"
                        if (isValidUrl(withScheme)) {
                            allExtracted.add(withScheme)
                        }
                    }
                }
            }
        }

        val totalFound = allExtracted.size
        val uniqueList = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        for (url in allExtracted) {
            if (seen.add(url.lowercase())) {
                uniqueList.add(url)
            }
        }

        val duplicates = totalFound - uniqueList.size
        return BatchExtractionResult(
            totalFound = totalFound,
            uniqueUrls = uniqueList,
            duplicatesCount = duplicates
        )
    }

    /**
     * Extracts all valid unique HTTP or HTTPS URLs from raw text (multi-line, comma, or space separated)
     */
    fun extractAllUniversalUrls(rawText: String): List<String> {
        return extractAllUniversalUrlsWithStats(rawText).uniqueUrls
    }

    /**
     * Universal URL validator (Platform-independent)
     */
    fun isValidUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val clean = url.trim()
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            return false
        }

        return try {
            val uri = android.net.Uri.parse(clean)
            val host = uri.host?.trim()
            !host.isNullOrBlank() && host.contains(".")
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Cleans trailing punctuation that might get attached when extracting from text (e.g. trailing period or parenthesis)
     */
    private fun cleanUrl(url: String): String {
        return url.trimEnd('.', ',', ')', ']', '}', '>', '\"', '\'')
    }

    /**
     * Checks if notification should be shown (Duplicate Protection)
     */
    fun shouldNotifyUrl(url: String): Boolean {
        if (url == lastNotifiedUrl || url == lastDismissedUrl) {
            return false
        }
        return true
    }

    /**
     * Marks URL as notified
     */
    fun markUrlNotified(url: String) {
        lastNotifiedUrl = url
    }

    /**
     * Marks URL as dismissed
     */
    fun markUrlDismissed(url: String) {
        lastDismissedUrl = url
    }

    /**
     * Clears tracked history on demand
     */
    fun resetTracking() {
        lastNotifiedUrl = null
        lastDismissedUrl = null
    }
}
