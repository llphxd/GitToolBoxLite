package io.github.llphxd.gittoolboxlite

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val variable = Regex("""\{(author|hash|message|date|date_slash|time_ago)}""")
private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val slashDateFormat = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")

// Resolve the original template only. A summary containing "{hash}" is literal text.
fun Blame.render(template: String, uncommitted: String, includeHash: Boolean, chinese: Boolean,
                 now: Long = Instant.now().epochSecond, zone: ZoneId = ZoneId.systemDefault()): String {
    if (template.isBlank() || hash.all { it == '0' }) return label(uncommitted, includeHash)
    return variable.replace(template) {
        when (val key = it.groupValues[1]) {
            "author" -> author
            "hash" -> hash.take(8)
            "message" -> summary
            "date", "date_slash" -> authorTime?.let { seconds ->
                val formatter = if (key == "date_slash") slashDateFormat else dateFormat
                formatter.format(Instant.ofEpochSecond(seconds).atZone(zone))
            } ?: "—"
            "time_ago" -> authorTime?.let { seconds -> relativeTime(now - seconds, chinese) } ?: "—"
            else -> it.value
        }
    }
}

private fun relativeTime(seconds: Long, chinese: Boolean): String {
    if (seconds < 60) return if (chinese) "刚刚" else "just now"
    val (count, unit) = when {
        seconds < 3600 -> seconds / 60 to if (chinese) "分钟" else "minute"
        seconds < 86400 -> seconds / 3600 to if (chinese) "小时" else "hour"
        else -> seconds / 86400 to if (chinese) "天" else "day"
    }
    return if (chinese) "$count ${unit}前" else "$count $unit${if (count == 1L) "" else "s"} ago"
}
