package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AppUpdateInfo
import com.example.data.model.SocialLinkItem
import com.example.data.model.SocialSectionInfo
import com.example.data.model.UpdateDownloadState
import com.example.util.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

class UpdateRepository(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val noRedirectClient: OkHttpClient by lazy {
        client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    companion object {
        private const val TAG = "UpdateRepository"
    }

    /**
     * Checks both GitHub Releases API and Firebase Realtime Database for updates.
     * Picks whichever source reports the newer version (preferring GitHub Releases on tie)
     * so pushing a new release to GitHub automatically notifies installed users.
     */
    suspend fun fetchUpdateInfo(): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        val githubResult = runCatching { fetchBestGitHubRelease() }
        val firebaseResult = runCatching { fetchFirebaseUpdate() }

        val githubInfo = githubResult.getOrNull()
        val firebaseInfo = firebaseResult.getOrNull()?.takeIf {
            isSafeHttpsUrl(it.apkDownloadUrl) || isSafeHttpsUrl(it.releasePageUrl)
        }

        val selected = when {
            githubInfo != null && firebaseInfo != null -> {
                val versionCmp = compareVersions(githubInfo.latestVersionName, firebaseInfo.latestVersionName)
                when {
                    versionCmp > 0 -> githubInfo
                    versionCmp < 0 -> firebaseInfo
                    githubInfo.latestVersionCode >= firebaseInfo.latestVersionCode -> githubInfo
                    else -> firebaseInfo
                }
            }
            githubInfo != null -> githubInfo
            firebaseInfo != null -> firebaseInfo
            else -> null
        }

        if (selected != null) {
            Result.success(selected)
        } else {
            val cause = githubResult.exceptionOrNull() ?: firebaseResult.exceptionOrNull()
            Log.e(TAG, "Failed checking GitHub & Firebase updates", cause)
            Result.failure(cause ?: Exception("GitHub থেকে আপডেট তথ্য পাওয়া যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।"))
        }
    }

    /**
     * Checks GitHub using 3 independent methods so mobile carrier IP rate limits on api.github.com
     * can never hide a new release:
     * 1. GitHub REST API (/releases/latest)
     * 2. GitHub Releases Atom feed (/releases.atom) — no REST rate limit
     * 3. GitHub latest release 302 redirect (/releases/latest) — no REST rate limit
     */
    private fun fetchBestGitHubRelease(): AppUpdateInfo {
        val errors = mutableListOf<Throwable>()

        // 1. Primary: GitHub REST API
        runCatching { fetchGitHubReleaseUpdate() }
            .onSuccess { return it }
            .onFailure {
                Log.w(TAG, "GitHub REST API failed, trying Atom feed fallback", it)
                errors.add(it)
            }

        // 2. Rate-limit-free Fallback A: GitHub Releases Atom Feed (includes release notes & Build code)
        runCatching { fetchGitHubAtomRelease() }
            .onSuccess { return it }
            .onFailure {
                Log.w(TAG, "GitHub Atom feed failed, trying 302 redirect fallback", it)
                errors.add(it)
            }

        // 3. Rate-limit-free Fallback B: HTTP 302 redirect from /releases/latest -> /releases/tag/vX.Y.Z
        runCatching { fetchGitHubRedirectRelease() }
            .onSuccess { return it }
            .onFailure {
                Log.w(TAG, "GitHub redirect fallback failed", it)
                errors.add(it)
            }

        throw errors.firstOrNull() ?: Exception("Could not reach GitHub Releases")
    }

    /**
     * Fetches the latest published release from GitHub Releases API.
     */
    private fun fetchGitHubReleaseUpdate(): AppUpdateInfo {
        val bodyString = fetchHttpString(
            url = AppConfig.GITHUB_LATEST_RELEASE_API,
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to "SmartVideoDownloader-Updater",
                "Cache-Control" to "no-cache",
                "Pragma" to "no-cache"
            )
        ) ?: throw Exception("Could not reach GitHub Releases API")

        val json = JSONObject(bodyString)
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
            throw Exception("Latest GitHub release is not a public release")
        }

        val rawTag = json.optString("tag_name", "").trim()
        val versionName = rawTag.removePrefix("v").removePrefix("V").trim()
        if (versionName.isBlank()) {
            throw Exception("GitHub release tag is empty")
        }

        val htmlUrl = json.optString("html_url", "").trim()
            .ifBlank { AppConfig.GITHUB_RELEASES_PAGE_URL }
        val bodyMarkdown = json.optString("body", "").trim()

        // Find the first uploaded .apk asset in this GitHub Release
        var apkAssetUrl = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.startsWith("https://")) {
                    apkAssetUrl = downloadUrl
                    break
                }
            }
        }

        // Extract optional embedded versionCode marker: <!-- versionCode: 9 --> or (Build 9)
        val parsedBuildCode = Regex("""versionCode\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(bodyMarkdown)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: Regex("""Build\s+(\d+)""", RegexOption.IGNORE_CASE)
                .find(bodyMarkdown)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
            ?: 0

        val notesList = bodyMarkdown
            .lineSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotBlank() &&
                    !line.startsWith("<!--") &&
                    !line.startsWith("Download the `.apk`", ignoreCase = true)
            }
            .map { line ->
                line.replace(Regex("^#+\\s*"), "")
                    .replace(Regex("^[-*]\\s*"), "")
                    .trim()
            }
            .filter { it.isNotBlank() }
            .toList()

        val formattedNotes = notesList.joinToString("\n") { "• $it" }

        return AppUpdateInfo(
            latestVersionCode = parsedBuildCode,
            latestVersionName = versionName,
            apkDownloadUrl = apkAssetUrl.ifBlank { htmlUrl },
            releaseNotes = formattedNotes,
            isForceUpdate = false,
            updateTitle = "নতুন আপডেট চলে আসছে!",
            updateMessage = "GitHub-এ নতুন ভার্সন v$versionName পাওয়া গেছে। পুরোনো অ্যাপ আনইনস্টল না করেই সরাসরি আপডেট করতে পারবেন।",
            updateButtonText = "GitHub থেকে ডাউনলোড করুন",
            laterButtonText = "পরে",
            releaseNotesList = notesList,
            releasePageUrl = htmlUrl,
            sourceLabel = "GitHub Release"
        )
    }

    /**
     * Rate-limit-free fallback using GitHub's public Atom release feed.
     */
    private fun fetchGitHubAtomRelease(): AppUpdateInfo {
        val xml = fetchHttpString(
            url = AppConfig.GITHUB_RELEASES_ATOM_URL,
            headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36",
                "Cache-Control" to "no-cache",
                "Pragma" to "no-cache"
            )
        ) ?: throw Exception("GitHub Atom feed unavailable")

        val entry = Regex("""<entry>([\s\S]*?)</entry>""", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.getOrNull(1)
            ?: throw Exception("No release entries in GitHub Atom feed")

        val tagUrl = Regex("""href="(https://github\.com/[^"]+/releases/tag/([^"]+))"""")
            .find(entry)
        val releasePageUrl = tagUrl?.groupValues?.getOrNull(1)?.trim()
            ?: AppConfig.GITHUB_RELEASES_PAGE_URL
        val rawTag = tagUrl?.groupValues?.getOrNull(2)?.trim()
            ?: throw Exception("Release tag missing in Atom feed")

        val versionName = rawTag.removePrefix("v").removePrefix("V").trim()
        if (versionName.isBlank()) throw Exception("Empty version in Atom feed")

        val decodedContent = Regex("""<content[^>]*>([\s\S]*?)</content>""", RegexOption.IGNORE_CASE)
            .find(entry)?.groupValues?.getOrNull(1).orEmpty()
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")

        val parsedBuildCode = Regex("""Build\s+(\d+)""", RegexOption.IGNORE_CASE)
            .find(decodedContent)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val notesList = Regex("""<li[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
            .findAll(decodedContent)
            .map { it.groupValues[1].replace(Regex("<[^>]+>"), "").trim() }
            .filter { it.isNotBlank() }
            .toList()

        val formattedNotes = notesList.joinToString("\n") { "• $it" }
        val directApkUrl = "https://github.com/${AppConfig.GITHUB_REPO_OWNER}/${AppConfig.GITHUB_REPO_NAME}/releases/download/$rawTag/SmartVideoDownloader-v$versionName.apk"

        return AppUpdateInfo(
            latestVersionCode = parsedBuildCode,
            latestVersionName = versionName,
            apkDownloadUrl = directApkUrl,
            releaseNotes = formattedNotes,
            isForceUpdate = false,
            updateTitle = "নতুন আপডেট চলে আসছে!",
            updateMessage = "GitHub-এ নতুন ভার্সন v$versionName পাওয়া গেছে। পুরোনো অ্যাপ আনইনস্টল না করেই সরাসরি আপডেট করতে পারবেন।",
            updateButtonText = "GitHub থেকে ডাউনলোড করুন",
            laterButtonText = "পরে",
            releaseNotesList = notesList,
            releasePageUrl = releasePageUrl,
            sourceLabel = "GitHub Release"
        )
    }

    /**
     * Rate-limit-free fallback inspecting the 302 redirect on /releases/latest.
     */
    private fun fetchGitHubRedirectRelease(): AppUpdateInfo {
        val request = Request.Builder()
            .url(AppConfig.GITHUB_RELEASES_PAGE_URL)
            .head()
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
            .header("Cache-Control", "no-cache")
            .build()

        val location = noRedirectClient.newCall(request).execute().use { resp ->
            resp.header("Location")?.trim().orEmpty()
        }

        if (!location.contains("/releases/tag/", ignoreCase = true)) {
            throw Exception("GitHub latest redirect did not contain a release tag")
        }

        val rawTag = location.substringAfterLast("/releases/tag/").substringBefore("?").substringBefore("#").trim()
        val versionName = rawTag.removePrefix("v").removePrefix("V").trim()
        if (versionName.isBlank()) throw Exception("Empty release tag from redirect")

        val releasePageUrl = if (location.startsWith("https://")) location else "https://github.com$location"
        val directApkUrl = "https://github.com/${AppConfig.GITHUB_REPO_OWNER}/${AppConfig.GITHUB_REPO_NAME}/releases/download/$rawTag/SmartVideoDownloader-v$versionName.apk"

        return AppUpdateInfo(
            latestVersionCode = 0,
            latestVersionName = versionName,
            apkDownloadUrl = directApkUrl,
            releaseNotes = "• GitHub-এ নতুন ভার্সন v$versionName প্রকাশিত হয়েছে।",
            isForceUpdate = false,
            updateTitle = "নতুন আপডেট চলে আসছে!",
            updateMessage = "GitHub-এ নতুন ভার্সন v$versionName পাওয়া গেছে। পুরোনো অ্যাপ আনইনস্টল না করেই সরাসরি আপডেট করতে পারবেন।",
            updateButtonText = "GitHub থেকে ডাউনলোড করুন",
            laterButtonText = "পরে",
            releaseNotesList = listOf("GitHub-এ নতুন ভার্সন v$versionName প্রকাশিত হয়েছে।"),
            releasePageUrl = releasePageUrl,
            sourceLabel = "GitHub Release"
        )
    }

    /**
     * Checks Firebase Realtime Database for app update info.
     * Supports both direct /app_update.json and root /.json format,
     * handling both Array of Strings and single String release_notes.
     */
    private fun fetchFirebaseUpdate(): AppUpdateInfo {
        val primaryUrl = AppConfig.FIREBASE_UPDATE_URL
        var bodyString = fetchHttpString(primaryUrl)

        if (bodyString.isNullOrBlank() || bodyString.trim() == "null") {
            val rootUrl = "${AppConfig.FIREBASE_DATABASE_URL}/.json"
            bodyString = fetchHttpString(rootUrl)
        }

        if (bodyString.isNullOrBlank() || bodyString.trim() == "null") {
            throw Exception("No update info found on Firebase")
        }

        val rootJson = JSONObject(bodyString)
        val updateJson = if (rootJson.has("app_update")) {
            rootJson.optJSONObject("app_update") ?: rootJson
        } else {
            rootJson
        }

        val versionCode = updateJson.optInt("latest_version_code", 0)
        val versionName = updateJson.optString("latest_version_name", "1.0.0")
            .trim()
            .removePrefix("v")
            .removePrefix("V")
        val downloadUrl = updateJson.optString("apk_download_url", "").trim()
        val isForce = updateJson.optBoolean("is_force_update", false)
        val updateTitle = updateJson.optString("update_title", "")
        val updateMessage = updateJson.optString("update_message", "")
        val updateButtonText = updateJson.optString("update_button_text", "")
        val laterButtonText = updateJson.optString("later_button_text", "")

        // Handle release notes (can be JSON Array or String)
        val notesList = mutableListOf<String>()
        val releaseNotesFormatted: String = when {
            updateJson.has("release_notes") && updateJson.optJSONArray("release_notes") != null -> {
                val arr = updateJson.getJSONArray("release_notes")
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotBlank()) {
                        notesList.add(item)
                    }
                }
                notesList.joinToString("\n") { "• $it" }
            }
            updateJson.has("release_notes") -> {
                val str = updateJson.optString("release_notes", "").trim()
                if (str.isNotBlank()) {
                    str.split("\n").map { it.trim() }.filter { it.isNotBlank() }.forEach { notesList.add(it) }
                }
                str
            }
            else -> ""
        }

        return AppUpdateInfo(
            latestVersionCode = versionCode,
            latestVersionName = versionName,
            apkDownloadUrl = downloadUrl,
            releaseNotes = releaseNotesFormatted,
            isForceUpdate = isForce,
            updateTitle = updateTitle,
            updateMessage = updateMessage,
            updateButtonText = updateButtonText,
            laterButtonText = laterButtonText,
            releaseNotesList = notesList,
            releasePageUrl = if (downloadUrl.contains("github.com", ignoreCase = true)) downloadUrl else AppConfig.GITHUB_RELEASES_PAGE_URL,
            sourceLabel = "Server Update"
        )
    }

    /**
     * Fetches optional social links and social section info configured in Firebase
     */
    suspend fun fetchSocialSection(): Result<SocialSectionInfo> = withContext(Dispatchers.IO) {
        try {
            val rootUrl = "${AppConfig.FIREBASE_DATABASE_URL}/.json"
            val bodyString = fetchHttpString(rootUrl) ?: return@withContext Result.failure(Exception("Empty Firebase data"))

            val rootJson = JSONObject(bodyString)
            val sectionJson = rootJson.optJSONObject("social_section")
            val linksJson = rootJson.optJSONObject("social_links")

            val sectionTitle = sectionJson?.optString("title", "আমাদের সাথে যুক্ত থাকুন ❤️") ?: "আমাদের সাথে যুক্ত থাকুন ❤️"
            val sectionSubtitle = sectionJson?.optString("subtitle", "সর্বশেষ খবর, আপডেট ও ভিডিও পেতে আমাদের সোশ্যাল প্ল্যাটফর্মগুলোতে যুক্ত থাকুন।")
                ?: "সর্বশেষ খবর, আপডেট ও ভিডিও পেতে আমাদের সোশ্যাল প্ল্যাটফর্মগুলোতে যুক্ত থাকুন।"
            val sectionEnabled = sectionJson?.optBoolean("enabled", true) ?: true

            val linkItems = mutableListOf<SocialLinkItem>()

            linksJson?.let { lj ->
                val platforms = listOf("youtube", "facebook", "website")
                for (p in platforms) {
                    val pObj = lj.optJSONObject(p) ?: continue
                    val enabled = pObj.optBoolean("enabled", true)
                    val title = pObj.optString("title", p.replaceFirstChar { it.uppercase() })
                    val username = pObj.optString("username", "")
                    val url = pObj.optString("url", "")
                    val desc = pObj.optString("description", "")

                    if (url.isNotBlank()) {
                        linkItems.add(
                            SocialLinkItem(
                                id = p,
                                enabled = enabled,
                                title = title,
                                username = username,
                                url = url,
                                description = desc
                            )
                        )
                    }
                }
            }

            Result.success(
                SocialSectionInfo(
                    enabled = sectionEnabled,
                    title = sectionTitle,
                    subtitle = sectionSubtitle,
                    links = linkItems
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchHttpString(url: String, headers: Map<String, String> = emptyMap()): String? {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (key, value) -> builder.header(key, value) }
        return client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
        }
    }

    /**
     * Checks if the received update is newer than the currently installed app.
     * Supports both integer versionCode comparison and semantic versionName comparison
     * so GitHub Release tags like v1.5.0 work automatically.
     */
    fun isUpdateAvailable(updateInfo: AppUpdateInfo): Boolean {
        val currentBuild = AppConfig.getDisplayBuildNumber(context).toIntOrNull() ?: 1
        val currentVersion = AppConfig.getDisplayVersion(context)
        val hasValidUrl = isSafeHttpsUrl(updateInfo.apkDownloadUrl) || isSafeHttpsUrl(updateInfo.releasePageUrl)
        if (!hasValidUrl) return false

        val isNewerBuild = updateInfo.latestVersionCode > 0 && updateInfo.latestVersionCode > currentBuild
        val isNewerVersionName = compareVersions(updateInfo.latestVersionName, currentVersion) > 0
        return isNewerBuild || isNewerVersionName
    }

    /**
     * Opens the GitHub Release page or direct APK download URL in the user's browser.
     * Validates HTTPS scheme and safely falls back to the GitHub Releases page.
     */
    fun openUpdatePage(
        primaryUrl: String,
        fallbackUrl: String = AppConfig.GITHUB_RELEASES_PAGE_URL
    ): Boolean {
        val candidates = listOf(primaryUrl.trim(), fallbackUrl.trim(), AppConfig.GITHUB_RELEASES_PAGE_URL)
            .distinct()
            .filter { isSafeHttpsUrl(it) }

        for (target in candidates) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Failed opening update URL: $target", e)
            }
        }
        return false
    }

    private fun isSafeHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true)
    }

    /**
     * Semantic version comparison (e.g. "1.5.0" > "1.4.1", "1.4.10" > "1.4.2").
     * Returns > 0 if remote is newer, 0 if equal, < 0 if older.
     */
    fun compareVersions(remote: String, local: String): Int {
        val rParts = parseVersionParts(remote)
        val lParts = parseVersionParts(local)
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    private fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split(".").map { segment ->
            segment.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    /**
     * Downloads the APK file into app's cache directory with progress flow
     */
    fun downloadApk(downloadUrl: String, targetVersionName: String): Flow<UpdateDownloadState> = flow {
        emit(UpdateDownloadState.Downloading(0, 0, 0, "0 KB/s"))

        var inputStream: InputStream? = null
        var outputStream: OutputStream? = null

        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val cleanVersion = targetVersionName.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            val destinationFile = File(updatesDir, "SmartVideoDownloader_v$cleanVersion.apk")

            if (destinationFile.exists()) {
                destinationFile.delete()
            }

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "SmartVideoDownloader-Updater/1.0")
                .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(UpdateDownloadState.Failed("Download failed: HTTP ${response.code}"))
                    return@flow
                }

                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.contains("text/html", ignoreCase = true)) {
                    emit(UpdateDownloadState.Failed("ডাউনলোড লিংকটি সরাসরি APK ফাইল দেয়নি। নিচে 'GitHub Release' বাটনে ট্যাপ করে ডাউনলোড করুন।"))
                    return@flow
                }

                val body = response.body ?: run {
                    emit(UpdateDownloadState.Failed("Empty response from server"))
                    return@flow
                }

                val totalBytes = body.contentLength()
                val localIn = body.byteStream()
                val localOut = BufferedOutputStream(FileOutputStream(destinationFile), 256 * 1024)
                inputStream = localIn
                outputStream = localOut

                val buffer = ByteArray(128 * 1024)
                var bytesRead: Int
                var totalBytesRead = 0L
                var lastEmitTime = System.currentTimeMillis()
                var bytesSinceLastEmit = 0L

                while (localIn.read(buffer).also { bytesRead = it } != -1) {
                    localOut.write(buffer, 0, bytesRead)
                    totalBytesRead += bytesRead
                    bytesSinceLastEmit += bytesRead

                    val now = System.currentTimeMillis()
                    val delta = now - lastEmitTime
                    if (delta >= 400 || totalBytesRead == totalBytes) {
                        val speedBytesPerSec = if (delta > 0) (bytesSinceLastEmit * 1000) / delta else 0
                        val speedFormatted = formatSpeed(speedBytesPerSec)
                        val percent = if (totalBytes > 0) ((totalBytesRead * 100) / totalBytes).toInt() else 0

                        emit(
                            UpdateDownloadState.Downloading(
                                progressPercent = percent.coerceIn(0, 100),
                                downloadedBytes = totalBytesRead,
                                totalBytes = totalBytes,
                                speedFormatted = speedFormatted
                            )
                        )

                        lastEmitTime = now
                        bytesSinceLastEmit = 0L
                    }
                }

                localOut.flush()
            }

            // Verify if downloaded file is a valid APK package before marking complete
            val pkgInfo = context.packageManager.getPackageArchiveInfo(destinationFile.absolutePath, 0)
            if (pkgInfo == null || destinationFile.length() < 100000) {
                emit(UpdateDownloadState.Failed("Invalid APK: Download link did not return a valid APK file (Size: ${destinationFile.length()} bytes)"))
                destinationFile.delete()
            } else {
                emit(UpdateDownloadState.Completed(destinationFile.absolutePath))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed downloading update APK", e)
            emit(UpdateDownloadState.Failed(e.localizedMessage ?: "Unknown download error"))
        } finally {
            try { inputStream?.close() } catch (_: Exception) {}
            try { outputStream?.close() } catch (_: Exception) {}
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Launches Android Package Installer for downloaded APK
     */
    fun installApk(apkPath: String): Boolean {
        return try {
            val file = File(apkPath)
            if (!file.exists()) {
                Log.e(TAG, "APK file not found: $apkPath")
                return false
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                Toast.makeText(
                    context,
                    "আপডেট ইনস্টল করতে 'Allow from this source' চালু করুন",
                    Toast.LENGTH_LONG
                ).show()
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
                return false
            }

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch installer for APK", e)
            Toast.makeText(
                context,
                "ইনস্টলার খোলা যায়নি। ব্রাউজার থেকে ডাউনলোড করে ইনস্টল করুন।",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        return when {
            bytesPerSec >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
            bytesPerSec >= 1024 -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
            else -> "$bytesPerSec B/s"
        }
    }
}
