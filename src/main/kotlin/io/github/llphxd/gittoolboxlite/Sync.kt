package io.github.llphxd.gittoolboxlite

data class Sync(val branch: String, val counts: Pair<Int, Int>? = null, val reason: String = "upstream") {
    fun display(): String {
        val short = if (branch.length > 28) branch.take(12) + "…" + branch.takeLast(14) else branch
        return if (counts == null) "$short  —" else "$short  ↑${counts.first} ↓${counts.second}"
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
