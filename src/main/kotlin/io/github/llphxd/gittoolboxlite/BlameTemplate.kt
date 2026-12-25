package io.github.llphxd.gittoolboxlite

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val variable = Regex("""\{(author|hash|message|date|date_slash|time_ago)}""")
private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val slashDateFormat = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")

internal enum class Part(val rgb: Int) {
    AUTHOR(0x8294D2), TIME(0xCBA5A5), MESSAGE(0x8CB683), SEPARATOR(0x666D75)
}

internal data class Segment(val text: String, val part: Part)

internal const val DEFAULT_FORMAT = "{author}, {date_slash} • {message}"
internal const val HASH_FORMAT = "{author}, {date_slash} • {hash} • {message}"

internal fun templateText(template: String, includeHash: Boolean) =
    template.ifBlank { if (includeHash) HASH_FORMAT else DEFAULT_FORMAT }

// Migrate the former checkbox to an explicit template without changing custom formats.
internal fun Options.normalizedTemplate(): Options {
    val format = templateText(template.trim(), hash)
    return copy(template = if (format == DEFAULT_FORMAT) "" else format, hash = false)
}

fun Blame.render(template: String, uncommitted: String, includeHash: Boolean, chinese: Boolean,
                 now: Long = Instant.now().epochSecond, zone: ZoneId = ZoneId.systemDefault()): String =
    segments(template, uncommitted, includeHash, chinese, now, zone).joinToString("") { it.text }

internal fun Blame.inlineSegments(settings: Options, chinese: Boolean): List<Segment> =
    segments(settings.template, "Uncommitted changes", settings.hash, chinese)

// Keep token boundaries even when the author and message contain identical text.
internal fun Blame.segments(template: String, uncommitted: String, includeHash: Boolean, chinese: Boolean,
                            now: Long = Instant.now().epochSecond, zone: ZoneId = ZoneId.systemDefault()): List<Segment> {
    if (hash.all { it == '0' }) return listOf(Segment(uncommitted, Part.MESSAGE))
    val format = templateText(template, includeHash)
    return buildList {
        var start = 0
        for (match in variable.findAll(format)) {
            if (start < match.range.first) add(Segment(format.substring(start, match.range.first), Part.SEPARATOR))
            add(when (val key = match.groupValues[1]) {
                "author" -> Segment(author, Part.AUTHOR)
                "hash" -> Segment(hash.take(8), Part.SEPARATOR)
                "message" -> Segment(summary, Part.MESSAGE)
                "date", "date_slash" -> Segment(authorTime?.let { seconds ->
                    val formatter = if (key == "date_slash") slashDateFormat else dateFormat
                    formatter.format(Instant.ofEpochSecond(seconds).atZone(zone))
                } ?: "—", Part.TIME)
                "time_ago" -> Segment(authorTime?.let { relativeTime(now - it, chinese) } ?: "—", Part.TIME)
                else -> Segment(match.value, Part.SEPARATOR)
            })
            start = match.range.last + 1
        }
        if (start < format.length) add(Segment(format.substring(start), Part.SEPARATOR))
    }
}

internal fun List<Segment>.shortened(): List<Segment> {
    if (sumOf { it.text.length } <= 96) return this
    var remaining = 95
    return buildList {
        for (segment in this@shortened) {
            if (segment.text.length >= remaining) {
                val end = if (segment.text[remaining - 1].isHighSurrogate()) remaining - 1 else remaining
                add(segment.copy(text = segment.text.take(end) + "…"))
                break
            }
            add(segment)
            remaining -= segment.text.length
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
