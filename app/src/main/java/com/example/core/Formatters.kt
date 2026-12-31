package com.example.core

import java.text.DateFormat
import java.text.DecimalFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var idx = 0
        while (value >= 1024.0 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        val pattern = if (idx == 0) "#,##0" else "#,##0.0"
        return "${DecimalFormat(pattern).format(value)} ${units[idx]}"
    }

    fun formatShortHash(hash: String, prefix: Int = 8, suffix: Int = 6): String {
        if (hash.length <= prefix + suffix + 3) return hash
        return "${hash.take(prefix)}…${hash.takeLast(suffix)}"
    }

    fun formatFingerprintColon(hex: String): String {
        val clean = hex.replace(":", "").uppercase(Locale.US)
        return clean.chunked(2).joinToString(":")
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = abs(nowMillis - timestampMillis)
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        return when {
            seconds < 60 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(timestampMillis))
        }
    }

    fun formatDateTime(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "Unknown"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(timestampMillis))
    }

    fun formatSdkName(apiLevel: Int): String {
        return when (apiLevel) {
            24 -> "Android 7.0 (API 24)"
            25 -> "Android 7.1 (API 25)"
            26 -> "Android 8.0 (API 26)"
            27 -> "Android 8.1 (API 27)"
            28 -> "Android 9 (API 28)"
            29 -> "Android 10 (API 29)"
            30 -> "Android 11 (API 30)"
            31 -> "Android 12 (API 31)"
            32 -> "Android 12L (API 32)"
            33 -> "Android 13 (API 33)"
            34 -> "Android 14 (API 34)"
            35 -> "Android 15 (API 35)"
            36 -> "Android 16 (API 36)"
            37 -> "Android 17 (API 37)"
            else -> "API $apiLevel"
        }
    }

    fun checkAbiCompatibility(apkAbis: List<String>, deviceAbis: Array<String>): Boolean {
        if (apkAbis.isEmpty()) return true // pure DEX/Java/Kotlin APK works on all ABIs
        return apkAbis.any { it in deviceAbis }
    }

    fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120).ifBlank { "app.apk" }
    }
}
