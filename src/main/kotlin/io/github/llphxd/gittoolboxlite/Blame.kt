package io.github.llphxd.gittoolboxlite

data class Blame(val author: String, val summary: String, val hash: String) {
    fun label(uncommitted: String, includeHash: Boolean = true) = if (hash.all { it == '0' }) uncommitted
                  else if (!includeHash) "$author · $summary"
                  else "$author · ${hash.take(8)} · $summary"
}

fun parseBlame(output: String): Blame? {
    val hash = output.substringBefore(' ')
    if (!hash.matches(Regex("[0-9a-f]{40}|[0-9a-f]{64}"))) return null
    fun field(key: String) = output.lineSequence().firstOrNull { it.startsWith("$key ") }
        ?.substringAfter(' ')
    return Blame(field("author") ?: return null, field("summary") ?: return null, hash)
}
