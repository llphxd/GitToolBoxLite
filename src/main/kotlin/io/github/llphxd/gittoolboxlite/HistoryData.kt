package io.github.llphxd.gittoolboxlite

internal data class HistoryStart(val hash: String, val line: Int, val path: String)

internal fun historyStart(output: String): HistoryStart? {
    val header = output.substringBefore('\n').split(' ')
    val hash = header.first()
    if (!fullHash.matches(hash) || hash.all { it == '0' }) return null
    val line = header.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
    val path = output.lineSequence().firstOrNull { it.startsWith("filename ") }?.removePrefix("filename ") ?: return null
    if (path.isBlank() || path.startsWith('"') || path.startsWith('/') || ".." in path.split('/')) return null
    return HistoryStart(hash, line, path)
}

internal fun HistoryStart.logArgs() = listOf("log", "-n", "30", "--no-patch", "--no-show-signature",
    "--no-notes", "--format=%H%x00%at%x00%an%x00%s", "-L", "$line,$line:$path", hash)

internal fun parseHistory(output: String): List<Blame> = output.lineSequence().mapNotNull { row ->
    val fields = row.split('\u0000', limit = 4)
    if (fields.size != 4 || !fullHash.matches(fields[0])) return@mapNotNull null
    val timestamp = fields[1].toLongOrNull()?.takeIf { it in -62135596800L..253402300799L } ?: return@mapNotNull null
    Blame(fields[2].take(60), fields[3].take(160), fields[0], timestamp)
}.take(30).toList()
