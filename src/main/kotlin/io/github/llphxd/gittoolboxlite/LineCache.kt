package io.github.llphxd.gittoolboxlite

data class LineKey(val path: String, val stamp: Long, val line: Int)

// Confined to the editor's event thread. Cache only the short display text.
class LineCache(private val capacity: Int = 64, private val now: () -> Long = System::nanoTime) {
    private val entries = LinkedHashMap<LineKey, Pair<Long, String>>(capacity, 0.75f, true)

    operator fun get(key: LineKey): String? {
        val (created, label) = entries[key] ?: return null
        if (now() - created < 30_000_000_000L) return label
        entries.remove(key)
        return null
    }

    operator fun set(key: LineKey, label: String) {
        entries[key] = now() to label
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }

    fun clear() = entries.clear()
}
