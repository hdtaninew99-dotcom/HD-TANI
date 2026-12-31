package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object WibTimeUtils {
    private val wibZone: TimeZone = TimeZone.getTimeZone(WIB_TIMEZONE_ID)
    private val idLocale = Locale("id", "ID")

    private fun formatter(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, idLocale).apply { timeZone = wibZone }

    fun todayWibDate(nowMillis: Long = System.currentTimeMillis()): String =
        formatter("yyyy-MM-dd").format(Date(nowMillis))

    fun currentWibMonth(nowMillis: Long = System.currentTimeMillis()): String =
        formatter("yyyy-MM").format(Date(nowMillis))

    fun nowWibTimeHm(nowMillis: Long = System.currentTimeMillis()): String =
        formatter("HH:mm").format(Date(nowMillis))

    fun nowWibClockHms(nowMillis: Long = System.currentTimeMillis()): String =
        formatter("HH:mm:ss").format(Date(nowMillis))

    fun formatFullIndonesianDate(nowMillis: Long = System.currentTimeMillis()): String =
        formatter("EEEE, d MMMM yyyy").format(Date(nowMillis))

    fun formatDateDisplay(yyyyMmDd: String): String {
        return try {
            val parsed = formatter("yyyy-MM-dd").parse(yyyyMmDd) ?: return yyyyMmDd
            formatter("d MMM yyyy").format(parsed)
        } catch (_: Exception) {
            yyyyMmDd
        }
    }

    fun formatTimestampWib(millis: Long): String =
        formatter("d MMM yyyy HH:mm").format(Date(millis)) + " WIB"

    /** Returns day of week 1 = Monday .. 7 = Sunday in WIB. */
    fun dayOfWeekIso(dateStr: String): Int {
        val cal = Calendar.getInstance(wibZone)
        try {
            cal.time = formatter("yyyy-MM-dd").parse(dateStr) ?: Date()
        } catch (_: Exception) {
            cal.time = Date()
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun dateDaysAgo(daysAgo: Int, baseMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(wibZone)
        cal.timeInMillis = baseMillis
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return formatter("yyyy-MM-dd").format(cal.time)
    }

    fun parseMinutesOfDay(hhMm: String): Int? {
        val parts = hhMm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun evaluateClockInStatus(
        clockInHm: String,
        scheduledStartHm: String,
        graceMinutes: Long
    ): AttendanceStatus {
        val actual = parseMinutesOfDay(clockInHm) ?: return AttendanceStatus.TEPAT_WAKTU
        val scheduled = parseMinutesOfDay(scheduledStartHm) ?: 360 // default 06:00
        return if (actual <= scheduled + graceMinutes.toInt()) {
            AttendanceStatus.TEPAT_WAKTU
        } else {
            AttendanceStatus.TERLAMBAT
        }
    }

    fun computeDurationMinutes(clockInMillis: Long, clockOutMillis: Long): Long {
        if (clockOutMillis <= clockInMillis) return 0L
        return ((clockOutMillis - clockInMillis) / 60_000L).coerceIn(0L, 1440L)
    }

    fun formatDuration(minutes: Long): String {
        if (minutes <= 0L) return "-"
        val hours = minutes / 60
        val mins = minutes % 60
        return if (hours > 0) "${hours}j ${mins}m" else "${mins}m"
    }

    fun dayLabelShort(isoDay: Int): String = when (isoDay) {
        1 -> "Sen"
        2 -> "Sel"
        3 -> "Rab"
        4 -> "Kam"
        5 -> "Jum"
        6 -> "Sab"
        7 -> "Min"
        else -> "?"
    }

    fun isValidTimeFormat(value: String): Boolean =
        Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(value.trim())

    fun isValidDateFormat(value: String): Boolean =
        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value.trim())
}
