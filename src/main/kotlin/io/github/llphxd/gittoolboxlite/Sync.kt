package io.github.llphxd.gittoolboxlite

data class Sync(val branch: String, val counts: Pair<Int, Int>? = null, val reason: String = "upstream", val changed: Int? = null) {
    fun display(): String {
        val short = if (branch.length > 28) branch.take(12) + "…" + branch.takeLast(14) else branch
        val base = if (counts == null) "$short  —" else "$short  ↑${counts.first} ↓${counts.second}"
        return if (changed == null) base else "$base  Δ$changed"
    }
}

fun parseSync(output: String): Sync? {
    fun field(name: String) = output.lineSequence().firstOrNull { it.startsWith("# branch.$name ") }
        ?.substringAfter("# branch.$name ")
    val name = field("head") ?: return null
    val oid = field("oid") ?: return null
    if (name == "(detached)") return Sync(oid.take(8), reason = "detached")
    if (oid == "(initial)") return Sync(name, reason = "unborn")
    if (field("upstream") == null) return Sync(name)
    val match = Regex("""\+(\d+) -(\d+)""").matchEntire(field("ab").orEmpty())
        ?: return Sync(name, reason = "failed")
    return Sync(name, match.groupValues[1].toInt() to match.groupValues[2].toInt())
}

// Porcelain v2 -z uses a second NUL-delimited path for renames and copies.
internal fun parseChangedStatus(output: String): Sync? {
    val headers = StringBuilder()
    var count = 0
    val fields = output.splitToSequence('\u0000').iterator()
    while (fields.hasNext()) {
        val entry = fields.next()
        when {
            entry.startsWith("# ") -> headers.appendLine(entry)
            entry.startsWith("2 ") -> {
                if (!fields.hasNext() || fields.next().isEmpty()) return null
                count++
            }
            entry.startsWith("1 ") || entry.startsWith("u ") || entry.startsWith("? ") -> count++
        }
    }
    return parseSync(headers.toString())?.copy(changed = count)
}

internal val fetchArguments = listOf("-c", "credential.interactive=false", "fetch", "--quiet",
    "--no-auto-maintenance", "--no-recurse-submodules", "--no-prune", "--no-tags", "--no-write-fetch-head", "origin")
