package com.example.core.util

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

object FormatUtils {
    private val YOUTUBE_ID_REGEX = Pattern.compile("^[a-zA-Z0-9_-]{11}$")
    private val ISO_DURATION_REGEX = Pattern.compile(
        "P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?"
    )

    fun isValidVideoId(videoId: String): Boolean = YOUTUBE_ID_REGEX.matcher(videoId).matches()

    fun parseIsoDurationSeconds(iso: String): Long {
        if (iso.isBlank()) return 0L
        val matcher = ISO_DURATION_REGEX.matcher(iso)
        if (!matcher.matches()) return 0L
        val days = matcher.group(1)?.toLongOrNull() ?: 0L
        val hours = matcher.group(2)?.toLongOrNull() ?: 0L
        val minutes = matcher.group(3)?.toLongOrNull() ?: 0L
        val seconds = matcher.group(4)?.toLongOrNull() ?: 0L
        return days * 86_400L + hours * 3_600L + minutes * 60L + seconds
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return ""
        val h = seconds / 3600L
        val m = (seconds % 3600L) / 60L
        val s = seconds % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun formatViewCount(views: Long?): String {
        if (views == null || views < 0L) return ""
        val df = DecimalFormat("#.#")
        return when {
            views >= 1_000_000_000L -> "${df.format(views / 1_000_000_000.0)}B views"
            views >= 1_000_000L -> "${df.format(views / 1_000_000.0)}M views"
            views >= 1_000L -> "${df.format(views / 1_000.0)}K views"
            views == 1L -> "1 view"
            else -> "$views views"
        }
    }

    fun formatCompactCount(count: Long?): String {
        if (count == null || count < 0L) return ""
        val df = DecimalFormat("#.#")
        return when {
            count >= 1_000_000_000L -> "${df.format(count / 1_000_000_000.0)}B"
            count >= 1_000_000L -> "${df.format(count / 1_000_000.0)}M"
            count >= 1_000L -> "${df.format(count / 1_000.0)}K"
            else -> count.toString()
        }
    }

    fun formatRelativeTime(publishedAtIso: String, nowMillis: Long = System.currentTimeMillis()): String {
        if (publishedAtIso.isBlank()) return ""
        val parsed = runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(publishedAtIso.take(19) + "Z")?.time
        }.getOrNull() ?: return ""

        val diffSeconds = ((nowMillis - parsed) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60 -> "Just now"
            diffSeconds < 3600 -> "${diffSeconds / 60} min ago"
            diffSeconds < 86_400 -> "${diffSeconds / 3600} hr ago"
            diffSeconds < 604_800 -> {
                val days = diffSeconds / 86_400
                if (days == 1L) "1 day ago" else "$days days ago"
            }
            diffSeconds < 2_592_000 -> {
                val weeks = diffSeconds / 604_800
                if (weeks == 1L) "1 week ago" else "$weeks weeks ago"
            }
            diffSeconds < 31_536_000 -> {
                val months = diffSeconds / 2_592_000
                if (months == 1L) "1 month ago" else "$months months ago"
            }
            else -> {
                val years = diffSeconds / 31_536_000
                if (years == 1L) "1 year ago" else "$years years ago"
            }
        }
    }

    fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
    }

    fun todayUtcString(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(System.currentTimeMillis())
    }
}

object DeviceUtils {
    @Suppress("DEPRECATION")
    fun isTelevisionDevice(context: Context): Boolean {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) {
            return true
        }
        val pm = context.packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
    }
}
