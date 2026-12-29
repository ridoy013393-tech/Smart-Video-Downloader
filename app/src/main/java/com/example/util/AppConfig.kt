package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.example.BuildConfig

/**
 * Centralized Application & Developer Configuration
 *
 * All developer identity, email, version, build, and support configurations
 * are maintained here to ensure consistency across the entire app.
 */
object AppConfig {
    const val APP_NAME = "Smart Video Downloader"
    const val DEVELOPER_NAME = "M.H Ridoy (@ridoy4215)"
    const val DEVELOPER_HANDLE = "@ridoy4215"
    const val DEVELOPER_EMAIL = "mehedi0169019@gmail.com"

    // Central App Version & Build info (keep synced with app/build.gradle.kts)
    const val APP_VERSION = "1.4.8"
    const val BUILD_NUMBER = "13"

    const val APP_DESCRIPTION =
        "Smart Video Downloader is a modern and easy-to-use video downloading application designed to provide a simple, fast and convenient downloading experience."

    const val COPYRIGHT_TEXT = "© 2026 M.H Ridoy (@ridoy4215). All rights reserved."
    const val CREDITS_TEXT = "Designed & Developed by\nM.H Ridoy (@ridoy4215)"
    const val MADE_WITH_LOVE = "Made with ❤️ by @ridoy4215"

    const val SUPPORT_EMAIL_SUBJECT = "Smart Video Downloader – Support"
    const val BUG_REPORT_EMAIL_SUBJECT = "Bug Report – Smart Video Downloader"

    // GitHub Releases Automatic Update Configuration
    const val GITHUB_REPO_OWNER = "ridoy013393-tech"
    const val GITHUB_REPO_NAME = "Smart-Video-Downloader"
    const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
    const val GITHUB_RELEASES_PAGE_URL = "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
    const val GITHUB_RELEASES_ATOM_URL = "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases.atom"

    // Firebase Update System Configuration (Fallback / Remote Overrides)
    const val FIREBASE_DATABASE_URL = "https://emergency-services-bc51e-default-rtdb.firebaseio.com"
    const val FIREBASE_UPDATE_URL = "$FIREBASE_DATABASE_URL/app_update.json"

    /**
     * Resolves app version dynamically or falls back to centralized constant
     */
    fun getDisplayVersion(context: Context): String {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            packageInfo.versionName ?: APP_VERSION
        } catch (e: Exception) {
            APP_VERSION
        }
    }

    /**
     * Resolves app build code dynamically or falls back to centralized constant
     */
    fun getDisplayBuildNumber(context: Context): String {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toString()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toString()
            }
        } catch (e: Exception) {
            BUILD_NUMBER
        }
    }

    /**
     * Opens user's email client to email the developer
     */
    fun openDeveloperEmail(context: Context, subject: String = SUPPORT_EMAIL_SUBJECT, bodyPrefix: String = "") {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$DEVELOPER_EMAIL")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                if (bodyPrefix.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, bodyPrefix)
                }
            }
            context.startActivity(Intent.createChooser(intent, "Send Email"))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No email client installed ($DEVELOPER_EMAIL)", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open email: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens email client with bug report template including device specs
     */
    fun openBugReportEmail(context: Context) {
        val deviceInfo = buildString {
            append("\n\n-------------------------\n")
            append("Device: ${Build.MANUFACTURER} ${Build.MODEL}\n")
            append("Android OS: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n")
            append("App: $APP_NAME v${getDisplayVersion(context)} (Build ${getDisplayBuildNumber(context)})\n")
            append("-------------------------\n")
            append("Please describe your issue or what happened above this line:\n")
        }
        openDeveloperEmail(context, subject = BUG_REPORT_EMAIL_SUBJECT, bodyPrefix = deviceInfo)
    }

    /**
     * Shares the app via standard Android chooser
     */
    fun shareApp(context: Context) {
        try {
            val shareText = "$APP_NAME - High-speed video downloader by $DEVELOPER_NAME.\nhttps://play.google.com/store/apps/details?id=${context.packageName}"
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, shareText)
                type = "text/plain"
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share $APP_NAME"))
        } catch (e: Exception) {
            Toast.makeText(context, "Could not share app", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Opens Play Store rating or shows message
     */
    fun openRateApp(context: Context) {
        try {
            val marketUri = Uri.parse("market://details?id=${context.packageName}")
            val goToMarket = Intent(Intent.ACTION_VIEW, marketUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
            context.startActivity(goToMarket)
        } catch (e: ActivityNotFoundException) {
            try {
                val webUri = Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (ex: Exception) {
                Toast.makeText(context, "Thank you for rating $APP_NAME!", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
