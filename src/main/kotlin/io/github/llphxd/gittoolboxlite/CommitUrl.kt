package io.github.llphxd.gittoolboxlite

private val originPattern = Regex("""(?:https://|ssh://git@)([a-zA-Z0-9.-]+)/([a-zA-Z0-9_./-]+)/?""")
private val scpPattern = Regex("""git@([a-zA-Z0-9.-]+):([a-zA-Z0-9_./-]+)/?""")
internal val fullHash = Regex("[0-9a-f]{40}|[0-9a-f]{64}")

internal data class CommitLink(val provider: String, val url: String)

internal fun validHost(host: String) = host.length <= 253 && '.' in host &&
    host !in setOf("github.com", "gitee.com") && host.split('.').all {
        it.matches(Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"))
    }

internal fun commitLink(origin: String, hash: String, gitlab: String = ""): CommitLink? {
    if (!fullHash.matches(hash) || hash.all { it == '0' }) return null
    val match = originPattern.matchEntire(origin) ?: scpPattern.matchEntire(origin) ?: return null
    val host = match.groupValues[1].lowercase()
    val custom = host == gitlab && validHost(host)
    val repo = match.groupValues[2].removeSuffix("/").removeSuffix(".git")
    val parts = repo.split('/')
    if (parts.size < 2 || (host != "gitlab.com" && !custom && parts.size != 2) ||
        parts.any { it.isEmpty() || it == "." || it == ".." }) return null
    val (provider, route) = when (host) {
        "github.com" -> "GitHub" to "commit"
        "gitlab.com" -> "GitLab" to "-/commit"
        "gitee.com" -> "Gitee" to "commit"
        else -> if (custom) "GitLab" to "-/commit" else return null
    }
    return CommitLink(provider, "https://$host/$repo/$route/$hash")
}
