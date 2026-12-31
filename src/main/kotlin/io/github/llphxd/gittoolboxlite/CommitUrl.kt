package io.github.llphxd.gittoolboxlite

private val originPattern = Regex("""(?:https://|ssh://git@)([a-zA-Z0-9.-]+)/([a-zA-Z0-9_./-]+)/?""")
private val scpPattern = Regex("""git@([a-zA-Z0-9.-]+):([a-zA-Z0-9_./-]+)/?""")
internal val fullHash = Regex("[0-9a-f]{40}|[0-9a-f]{64}")

internal data class CommitLink(val provider: String, val url: String)

internal fun validHost(host: String) = host.length <= 253 && '.' in host &&
    host !in setOf("github.com", "gitee.com") && host.split('.').all {
        it.matches(Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"))
    }

internal fun repositoryLink(origin: String, gitlab: String = ""): CommitLink? {
    val match = originPattern.matchEntire(origin) ?: scpPattern.matchEntire(origin) ?: return null
    val host = match.groupValues[1].lowercase()
    val custom = host == gitlab && validHost(host)
    val repo = match.groupValues[2].removeSuffix("/").removeSuffix(".git")
    val parts = repo.split('/')
    if (parts.size < 2 || (host != "gitlab.com" && !custom && parts.size != 2) ||
        parts.any { it.isEmpty() || it == "." || it == ".." }) return null
    val provider = when (host) {
        "github.com" -> "GitHub"
        "gitee.com" -> "Gitee"
        else -> if (host == "gitlab.com" || custom) "GitLab" else return null
    }
    return CommitLink(provider, "https://$host/$repo")
}

internal fun commitLink(origin: String, hash: String, gitlab: String = "") =
    repositoryLink(origin, gitlab)?.commit(hash)

private fun CommitLink.route() = if (provider == "GitLab") "$url/-" else url

internal fun CommitLink.commit(hash: String): CommitLink? =
    if (fullHash.matches(hash) && hash.any { it != '0' }) copy(url = "${route()}/commit/$hash") else null

internal fun CommitLink.file(hash: String, path: String): String? {
    if (commit(hash) == null) return null
    val parts = path.split('/')
    if (parts.any { it.isEmpty() || it == "." || it == ".." }) return null
    val encoded = parts.joinToString("/") {
        java.net.URLEncoder.encode(it, Charsets.UTF_8).replace("+", "%20")
    }
    return "${route()}/blob/$hash/$encoded"
}

internal fun CommitLink.issue(text: String, accept: (IntRange) -> Boolean = { true }): String? {
    val id = Regex("""(?<![\w/])#([1-9][0-9]*)\b""").findAll(text)
        .firstOrNull { accept(it.range) }?.groupValues?.get(1) ?: return null
    return "${route()}/issues/$id"
}
