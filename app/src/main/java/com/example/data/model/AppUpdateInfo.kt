package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AppUpdateInfo(
    @Json(name = "latest_version_code")
    val latestVersionCode: Int = 1,

    @Json(name = "latest_version_name")
    val latestVersionName: String = "1.0.0",

    @Json(name = "apk_download_url")
    val apkDownloadUrl: String = "",

    @Json(name = "release_notes")
    val releaseNotes: String = "",

    @Json(name = "is_force_update")
    val isForceUpdate: Boolean = false,

    @Json(name = "update_title")
    val updateTitle: String = "",

    @Json(name = "update_message")
    val updateMessage: String = "",

    @Json(name = "update_button_text")
    val updateButtonText: String = "",

    @Json(name = "later_button_text")
    val laterButtonText: String = "",

    val releaseNotesList: List<String> = emptyList(),

    val releasePageUrl: String = "",

    val sourceLabel: String = ""
)

data class SocialLinkItem(
    val id: String,
    val enabled: Boolean = true,
    val title: String = "",
    val username: String = "",
    val url: String = "",
    val description: String = ""
)

data class SocialSectionInfo(
    val enabled: Boolean = true,
    val title: String = "আমাদের সাথে যুক্ত থাকুন ❤️",
    val subtitle: String = "সর্বশেষ খবর, আপডেট ও ভিডিও পেতে আমাদের সোশ্যাল প্ল্যাটফর্মগুলোতে যুক্ত থাকুন।",
    val links: List<SocialLinkItem> = emptyList()
)

sealed class UpdateDownloadState {
    object Idle : UpdateDownloadState()
    data class Downloading(
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedFormatted: String
    ) : UpdateDownloadState()
    data class Completed(val apkFilePath: String) : UpdateDownloadState()
    data class Failed(val error: String) : UpdateDownloadState()
}

sealed class UpdateCheckState {
    object Idle : UpdateCheckState()
    object Checking : UpdateCheckState()
    data class UpdateAvailable(val updateInfo: AppUpdateInfo) : UpdateCheckState()
    data class LatestVersionInstalled(val currentVersion: String) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

