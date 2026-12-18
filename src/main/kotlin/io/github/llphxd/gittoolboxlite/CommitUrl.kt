package io.github.llphxd.gittoolboxlite

private val originPattern = Regex("""(?:https://github\.com/|git@github\.com:|ssh://git@github\.com/)([a-zA-Z0-9-]+/[a-zA-Z0-9_.-]+)/?""")

fun githubCommit(origin: String, hash: String): String? {
    if (!hash.matches(Regex("[0-9a-f]{40}|[0-9a-f]{64}"))) return null
    val repo = originPattern.matchEntire(origin)?.groupValues?.get(1)?.removeSuffix(".git") ?: return null
    if (repo.substringAfter('/') in setOf("", ".", "..")) return null
    return "https://github.com/$repo/commit/$hash"
}
