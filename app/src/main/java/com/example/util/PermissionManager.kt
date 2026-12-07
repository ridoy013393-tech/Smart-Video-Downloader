package com.example.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Centralized Permission Manager
 *
 * Handles runtime permission checks, version-aware permission lists (Storage, Notifications, Media),
 * permission state evaluation, and system settings navigation.
 */
object PermissionManager {

    /**
     * Returns the exact list of runtime permissions required for this device's Android OS version.
     */
    fun getRequiredPermissions(): List<String> {
        val permissions = mutableListOf<String>()

        // 1. Notification Permission (Android 13+ / API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        // 2. Storage & Media Permissions based on OS level
        when {
            // Android 14+ (API 34+) uses Granular Media + Visual User Selected
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                permissions.add(Manifest.permission.READ_MEDIA_VIDEO)
                permissions.add(Manifest.permission.READ_MEDIA_AUDIO)
                permissions.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }
            // Android 13 (API 33) uses Granular Media Permissions
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                permissions.add(Manifest.permission.READ_MEDIA_VIDEO)
                permissions.add(Manifest.permission.READ_MEDIA_AUDIO)
            }
            // Android 10-12 (API 29-32)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            // Android 9 and lower (API <= 28)
            else -> {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        return permissions
    }

    /**
     * Checks which required permissions have not yet been granted.
     */
    fun getMissingPermissions(context: Context): List<String> {
        val required = getRequiredPermissions()
        val missing = required.filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        }.toMutableList()

        // On Android 14+, if either READ_MEDIA_VIDEO or READ_MEDIA_VISUAL_USER_SELECTED is granted, video access is satisfied
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasVideoOrSelected = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
            if (hasVideoOrSelected) {
                missing.remove(Manifest.permission.READ_MEDIA_VIDEO)
                missing.remove(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }
        }

        return missing
    }

    /**
     * Returns true if all required runtime permissions are currently granted.
     */
    fun hasAllRequiredPermissions(context: Context): Boolean {
        return getMissingPermissions(context).isEmpty()
    }

    /**
     * Returns true if notification permission is granted or not required (Android < 13).
     */
    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Returns true if storage/media access permissions are granted.
     */
    fun hasStoragePermission(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val hasVideo = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
                val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
                hasVideo || hasAudio
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val hasVideo = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
                val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
                hasVideo && hasAudio
            }
            else -> {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    /**
     * Human-readable title/description for a permission in Bengali & English
     */
    fun getPermissionLabel(permission: String): String {
        return when (permission) {
            Manifest.permission.POST_NOTIFICATIONS -> "নোটিফিকেশন পারমিশন (ডাউনলোড প্রোগ্রেস ও অ্যালার্টের জন্য)"
            Manifest.permission.READ_MEDIA_VIDEO -> "ভিডিও মিডিয়া এক্সেস পারমিশন"
            Manifest.permission.READ_MEDIA_AUDIO -> "অডিও মিডিয়া এক্সেস পারমিশন"
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED -> "ফটো/ভিডিও সিলেকশন পারমিশন (Android 14+)"
            Manifest.permission.READ_EXTERNAL_STORAGE -> "স্টোরেজ রিড পারমিশন"
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> "স্টোরেজ রাইট পারমিশন"
            else -> permission
        }
    }

    /**
     * Opens the application's detailed system settings screen.
     */
    fun openAppSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
