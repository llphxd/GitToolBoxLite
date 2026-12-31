package io.github.llphxd.gittoolboxlite

// Editor line numbers refer to the original text, even with a custom diff driver.
internal const val NO_TEXTCONV = "--no-textconv"

data class Blame(val author: String, val summary: String, val hash: String, val authorTime: Long? = null) {
    fun label(uncommitted: String, includeHash: Boolean = true) = if (hash.all { it == '0' }) uncommitted
                  else if (!includeHash) "$author · $summary"
                  else "$author · ${hash.take(8)} · $summary"
}

// Git's compact porcelain repeats the hash but omits metadata for later lines
// from the same commit. Source text is tab-prefixed and never cached.
private val header = Regex("""([0-9a-f]{40}|[0-9a-f]{64}) \d+ (\d+)(?: \d+)?""")

fun parseBlock(output: String): Map<Int, Blame> {
    val commits = mutableMapOf<String, Blame>()
    val lines = mutableMapOf<Int, Blame>()
    var hash = ""
    var target = 0
    var time: Long? = null
    var author: String? = null
    var summary: String? = null
    for (line in output.lineSequence()) {
        when {
            line.startsWith('\t') -> {
                val info = commits[hash] ?: if (author != null && summary != null)
                    Blame(author, summary, hash, time).also { commits[hash] = it } else null
                if (target > 0 && info != null) lines[target - 1] = info
                target = 0
            }
            line.startsWith("author-time ") -> time = line.substringAfter(' ').toLongOrNull()?.takeIf { it in -62135596800L..253402300799L }
            line.startsWith("author ") -> author = line.substring(7).take(240)
            line.startsWith("summary ") -> summary = line.substring(8).take(240)
            else -> {
                val match = header.matchEntire(line) ?: continue
                hash = match.groupValues[1]
                target = match.groupValues[2].toIntOrNull() ?: 0
                time = null
                author = null
                summary = null
            }
        }
    }
    return lines
}
