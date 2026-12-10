package com.linkbox.ui.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 时间统一存 Unix 毫秒，只在展示时转成本地时间。 */
object TimeFormat {

    fun relative(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - timestamp
        if (diff < 60_000L) return "刚刚"
        if (diff < 3_600_000L) return "${diff / 60_000L} 分钟前"

        val today = startOfDay(now)
        val target = startOfDay(timestamp)
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        return when {
            target == today -> clock
            target == today - DAY -> "昨天 $clock"
            now - timestamp < 7 * DAY -> "${(now - timestamp) / DAY + 1} 天前"
            else -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun fullDate(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

    private fun startOfDay(time: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = time
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private const val DAY = 86_400_000L
}

object TextFormat {
    fun shortDomain(url: String): String {
        val host = com.linkbox.network.UrlNormalizer.hostOf(url)
        return host.removePrefix("https://").removePrefix("http://").trimEnd('/')
    }

    fun truncated(text: String, max: Int = 90): String =
        if (text.length <= max) text else text.take(max).trimEnd() + "…"
}
