package com.offlineai.app.core.format

import java.util.Calendar
import java.util.Locale

/**
 * Pure-Kotlin Gregorian to Jalali (Shamsi) calendar conversion for Persian date formatting
 * without external dependencies.
 */
object JalaliCalendar {

    private val MONTH_NAMES = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    data class JalaliDate(val year: Int, val month: Int, val day: Int)

    fun fromGregorian(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]

        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val (jm, jd) = if (days < 186) {
            (1 + (days / 31)) to (1 + (days % 31))
        } else {
            (7 + ((days - 186) / 30)) to (1 + ((days - 186) % 30))
        }
        return JalaliDate(jy, jm, jd)
    }

    fun formatDateTime(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val jalali = fromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val monthName = MONTH_NAMES[(jalali.month - 1).coerceIn(0, 11)]
        val time = String.format(Locale.US, "%02d:%02d", hour, minute)
        return PersianFormat.digitsOnly("${jalali.day} $monthName ${jalali.year} • $time")
    }

    fun formatDateOnly(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val jalali = fromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val monthName = MONTH_NAMES[(jalali.month - 1).coerceIn(0, 11)]
        return PersianFormat.digitsOnly("${jalali.day} $monthName ${jalali.year}")
    }

    fun isSameLocalDay(firstMillis: Long, secondMillis: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = firstMillis }
        val c2 = Calendar.getInstance().apply { timeInMillis = secondMillis }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}
