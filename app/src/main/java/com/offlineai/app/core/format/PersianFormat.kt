package com.offlineai.app.core.format

import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Utilities for Persian digit conversion and localized formatting of durations, timestamps,
 * percentages, and file sizes.
 */
object PersianFormat {
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(PERSIAN_DIGITS[ch - '0'])
                '.' -> sb.append('٫')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Converts only ASCII digits 0-9 to Persian digits without altering dots/punctuation. */
    fun digitsOnly(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(PERSIAN_DIGITS[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun number(value: Int): String = digitsOnly(value.toString())

    fun number(value: Long): String = digitsOnly(value.toString())

    fun percent(fraction: Float): String {
        val pct = (fraction.coerceIn(0f, 1f) * 100f).roundToInt()
        return "${digitsOnly(pct.toString())}٪"
    }

    fun bytes(bytes: Long): String {
        val safe = max(0L, bytes)
        return when {
            safe < 1024L -> "${digitsOnly(safe.toString())} بایت"
            safe < 1024L * 1024L -> {
                val kb = safe / 1024.0
                "${toPersianDigits(String.format(Locale.US, "%.1f", kb))} کیلوبایت"
            }
            safe < 1024L * 1024L * 1024L -> {
                val mb = safe / (1024.0 * 1024.0)
                "${toPersianDigits(String.format(Locale.US, "%.1f", mb))} مگابایت"
            }
            else -> {
                val gb = safe / (1024.0 * 1024.0 * 1024.0)
                "${toPersianDigits(String.format(Locale.US, "%.2f", gb))} گیگابایت"
            }
        }
    }

    fun speed(bytesPerSecond: Long): String {
        val safe = max(0L, bytesPerSecond)
        return when {
            safe < 1024L -> "${digitsOnly(safe.toString())} بایت/ثانیه"
            safe < 1024L * 1024L -> {
                val kb = safe / 1024.0
                "${toPersianDigits(String.format(Locale.US, "%.0f", kb))} کیلوبایت/ثانیه"
            }
            else -> {
                val mb = safe / (1024.0 * 1024.0)
                "${toPersianDigits(String.format(Locale.US, "%.1f", mb))} مگابایت/ثانیه"
            }
        }
    }

    fun durationSeconds(totalSeconds: Float): String {
        val sec = max(0, totalSeconds.roundToInt())
        val hours = sec / 3600
        val minutes = (sec % 3600) / 60
        val seconds = sec % 60
        val formatted = if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
        return digitsOnly(formatted)
    }

    fun timestampRange(startSec: Float, endSec: Float): String {
        return "${durationSeconds(startSec)} تا ${durationSeconds(endSec)}"
    }
}
