package io.github.llphxd.gittoolboxlite

data class LineKey(val path: String, val stamp: Long, val line: Int)

// Confined to the editor's event thread. Cache commit data, never the source lines.
typealias LineCache<T> = TimedCache<LineKey, T>

class TimedCache<K : Any, T : Any>(private val capacity: Int = 64, private val ttl: Long = 30_000_000_000L, private val now: () -> Long = System::nanoTime) {
    private val entries = LinkedHashMap<K, Pair<Long, T>>(capacity, 0.75f, true)

    operator fun get(key: K): T? {
        val (created, label) = entries[key] ?: return null
        if (now() - created < ttl) return label
        entries.remove(key)
        return null
    }

    operator fun set(key: K, label: T) {
        entries[key] = now() to label
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }

    fun removeMatching(matches: (K) -> Boolean) {
        entries.keys.removeIf(matches)
    }

    fun clear() = entries.clear()
}

// VirtualFile paths use forward slashes, including on Windows.
internal fun withinRoot(path: String, root: String): Boolean =
    path == root || path.startsWith(if (root.endsWith('/')) root else "$root/")

// Coalesce rapid caret events before reading the cache. The cache miss delay
// includes this first wait and any time spent in the EDT queue.
internal const val CACHE_WAIT_MS = 12
private const val CACHE_MISS_DELAY_MS = 200

internal fun remainingDelay(elapsedNanos: Long): Int =
    (CACHE_MISS_DELAY_MS - elapsedNanos.coerceAtLeast(0) / 1_000_000L).coerceAtLeast(0).toInt()

const val AUTO_LIMIT = 2L * 1024 * 1024

// All internal lines are zero-based. Do not request a phantom line after a final LF.
fun blameWindow(line: Int, count: Int, bytes: Long): IntRange? {
    if (bytes !in 1..AUTO_LIMIT || line !in 0 until count) return null
    val width = when {
        bytes > 512 * 1024 -> 1
        bytes <= 64 * 1024 && count <= 128 -> 128
        else -> 64
    }
    val first = line / width * width
    return first until minOf(first + width, count)
}
