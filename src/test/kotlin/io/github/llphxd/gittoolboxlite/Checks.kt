package io.github.llphxd.gittoolboxlite

private fun parseBlame(output: String) = parseBlock(output).values.firstOrNull()

fun main(args: Array<String>) {
    if (args.contentEquals(arrayOf("--history"))) {
        fun git(vararg args: String, input: ByteArray? = null): String {
            val process = ProcessBuilder("git", "-c", "core.quotePath=false", *args).start()
            if (input != null) process.outputStream.use { it.write(input) }
            check(process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() == 0)
            return process.inputStream.bufferedReader().readText()
        }
        val start = historyStart(git("-C", "sub", "blame", NO_TEXTCONV, "--porcelain", "-L", "3,3", "--", "示例 file"))!!
        check(start.line == 2 && start.path == "sub/示例 file")
        val entries = parseHistory(git(*start.logArgs().toTypedArray()))
        check(entries.map { it.summary } == listOf("修改一行", "初始版本"))
        check(entries.first().hash == start.hash)
        check(historyStart(git("-C", "sub", "blame", NO_TEXTCONV, "--porcelain", "-L", "1,1", "--", "示例 file")) == null)
        println("4 Git line history checks passed")
        val disk = java.io.File("sub/示例 file")
        val before = disk.readBytes()
        fun unsaved(text: String): Map<Int, Blame> {
            val bytes = checkNotNull(BlameSnapshot(text, Charsets.UTF_8, "\n", null).bytes())
            return parseBlock(git("-C", "sub", "blame", NO_TEXTCONV, "--porcelain", "--contents", "-", "--", "示例 file", input = bytes))
        }
        val inserted = unsaved("新行\nfirst\nupdated\nthird\n")
        check(inserted[0]?.hash == "0".repeat(40))
        check(inserted[1]?.summary == "初始版本" && inserted[2]?.hash == start.hash)
        check(unsaved("updated\nthird\n")[0]?.hash == start.hash)
        check(unsaved("first\nchanged\nthird\n")[1]?.hash == "0".repeat(40))
        check(before.contentEquals(disk.readBytes()))
        println("5 unsaved Git checks passed")
        fun status() = parseChangedStatus(git("status", "--porcelain=v2", "--branch", "-z", "--untracked-files=all"))
        check(status()?.changed == 1)
        git("mv", "sample file", "renamed file")
        check(status()?.changed == 2)
        java.io.File("new file").writeText("new")
        check(status()?.changed == 3)
        println("3 changed file checks passed")

        val demo = java.io.File("demo.md")
        demo.writeText("a\nb\nc\n")
        git("add", "demo.md")
        git("commit", "-qm", "original", "--", "demo.md")
        demo.writeText("a\nB\nc\n")
        git("commit", "-qm", "second", "--", "demo.md")
        java.io.File(".gitattributes").writeText("*.md diff=review\n")
        git("config", "diff.review.textconv", "sed '1d'")
        val saved = parseBlock(git("blame", NO_TEXTCONV, "--porcelain", "-L", "1,3", "--", "demo.md"))
        check((0..2).map { saved[it]?.summary } == listOf("original", "second", "original"))
        val edited = parseBlock(git("blame", NO_TEXTCONV, "--porcelain", "--contents", "-", "--", "demo.md",
            input = "a\nEDIT\nc\n".toByteArray()))
        check(edited[0] == saved[0] && edited[1]?.hash == "0".repeat(40) && edited[2] == saved[2])
        val first = historyStart(git("blame", NO_TEXTCONV, "--porcelain", "-L", "1,1", "--", "demo.md"))
        check(first?.hash == saved[0]?.hash && first?.line == 1)
        println("3 textconv checks passed")
        return
    }
    if (args.size == 1) {
        val lines = parseBlock(java.io.File(args[0]).readText())
        check(lines.keys.toList() == listOf(0, 1, 2))
        check(lines[0]?.summary == "initial test")
        check(lines[1]?.hash == "0".repeat(40))
        check(lines[2] == lines[0])
        println("4 multi-line Git checks passed")
        return
    }
    if (args.size == 4) {
        val states = args.map { parseSync(java.io.File(it).readText()) ?: error("Missing branch") }
        check(states[0].reason == "upstream" && states[0].counts == null)
        check(states[1].counts == (0 to 0))
        check(states[2].counts == (1 to 2))
        check(states[3].reason == "detached" && states[3].branch.length == 8)
        println("4 Git tracking checks passed")
        return
    }
    if (args.size == 2) {
        val committed = parseBlame(java.io.File(args[0]).readText())
        check(committed?.author == "Tester" && committed.summary == "initial test")
        check(parseBlame(java.io.File(args[1]).readText())?.label("未提交的更改") == "未提交的更改")
        println("2 Git integration checks passed")
        return
    }
    fun sample(hash: String) = "$hash 1 1 1\nauthor 张 三\nsummary fix: a b\nfilename a.txt\n\ttext"
    check(parseBlame(sample("a".repeat(40)))?.label("未提交的更改") == "张 三 · aaaaaaaa · fix: a b")
    check(parseBlame(sample("0".repeat(40)))?.label("未提交的更改") == "未提交的更改")
    check(parseBlame(sample("b".repeat(64)))?.hash?.length == 64)
    check(parseBlame("fatal: error") == null)
    check(parseBlame("a".repeat(40) + " 1 1 1") == null)
    check(parseBlame(sample("a".repeat(40)).replace("summary ", "author-time 9223372036854775807\nsummary "))!!.authorTime == null)
    println("6 blame checks passed")
    val timed = parseBlame(sample("a".repeat(40)).replace("summary ", "author-time 3600\nsummary "))!!
    fun formatted(age: Long, zh: Boolean = true, format: String = "{time_ago}") =
        timed.render(format, "pending", true, zh, 3600 + age, java.time.ZoneOffset.UTC)
    check(formatted(7200, format = "") == "张 三, 1970/01/01 01:00 • aaaaaaaa • fix: a b")
    check(formatted(0) == "刚刚")
    check(formatted(60) == "1 分钟前")
    check(formatted(7200) == "2 小时前")
    check(formatted(86400) == "1 天前")
    check(formatted(3600, false) == "1 hour ago")
    check(formatted(7200, false) == "2 hours ago")
    check(formatted(-60, false) == "just now")
    check(formatted(0, format = "{author} {date} {hash} {message}") == "张 三 1970-01-01 01:00 aaaaaaaa fix: a b")
    check(timed.copy(summary = "{time_ago}").render("{message}", "pending", true, true) == "{time_ago}")
    check(timed.copy(hash = "0".repeat(40)).render("{time_ago}", "pending", true, true) == "pending")
    check(timed.copy(authorTime = null).render("{time_ago}", "pending", true, true) == "—")
    check(formatted(0, format = "{date} | {date_slash}") == "1970-01-01 01:00 | 1970/01/01 01:00")
    check(timed.render("{date_slash}", "pending", true, false, zone = java.time.ZoneOffset.ofHours(-2)) == "1969/12/31 23:00")
    check(timed.copy(authorTime = null).render("{date_slash}", "pending", true, true) == "—")
    check(templateText("", false) == "{author}, {date_slash} • {message}")
    check(templateText("", true) == HASH_FORMAT)
    check(Options(template = DEFAULT_FORMAT, hash = true).normalizedTemplate() == Options())
    check(Options(hash = true).normalizedTemplate() == Options(template = HASH_FORMAT))
    val modified = DEFAULT_FORMAT.replace("{date_slash}", "{date}")
    check(templateText(modified, false) == modified)
    check(Options(template = modified).normalizedTemplate().template == modified)
    check(Options(template = "{hash}").normalizedTemplate().template == "{hash}")
    check(Options(template = HASH_FORMAT).normalizedTemplate() == Options(template = HASH_FORMAT))
    val compact = "{author} • {message}"
    check(Options(template = compact, hash = true).normalizedTemplate() == Options(template = compact))
    check(Options(template = "   ").normalizedTemplate() == Options())
    println("25 template checks passed")
    val bom = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte())
    val snapshot = BlameSnapshot("中文\nnext", Charsets.UTF_8, "\r\n", bom)
    check(snapshot.bytes()!!.contentEquals(bom + "中文\r\nnext".toByteArray()))
    check(BlameSnapshot("中".repeat(AUTO_LIMIT.toInt() / 3 + 1), Charsets.UTF_8, "\n", null).bytes() == null)
    println("2 snapshot encoding and size checks passed")
    val defaults = Options()
    val localChange = timed.copy(hash = "0".repeat(40))
    for (chinese in listOf(true, false)) {
        check(localChange.inlineSegments(defaults.copy(template = "{time_ago}"), chinese) ==
            listOf(Segment("Uncommitted changes", Part.MESSAGE)))
    }
    println("2 inline uncommitted checks passed")
    val parts = timed.segments(defaults.template, "pending", defaults.hash, true, zone = java.time.ZoneOffset.UTC)
    check(parts.joinToString("") { it.text } == "张 三, 1970/01/01 01:00 • fix: a b")
    check(parts.map { defaults.color(it.part).rgb and 0xffffff } ==
        listOf(0x8294D2, 0x666D75, 0xCBA5A5, 0x666D75, 0x8CB683))
    check(defaults.copy(authorColor = 0xABCDEF).color(Part.AUTHOR).rgb == 0xFFABCDEF.toInt())
    check(timed.copy(summary = timed.author).segments("{message}{author}{time_ago}{date}", "", false, false)
        .map { it.part } == listOf(Part.MESSAGE, Part.AUTHOR, Part.TIME, Part.TIME))
    check(timed.copy(hash = "0".repeat(40)).segments("", "pending", false, true) ==
        listOf(Segment("pending", Part.MESSAGE)))
    check(listOf(Segment("a".repeat(94) + "😀!", Part.MESSAGE)).shortened().single().text == "a".repeat(94) + "…")
    check(parts.shortened() == parts)
    println("7 inline style checks passed")
    val sha = "a".repeat(40)
    for (url in listOf("https://github.com/team/tool.git", "git@github.com:team/tool.git", "ssh://git@github.com/team/tool")) {
        check(commitLink(url, sha)?.url == "https://github.com/team/tool/commit/$sha")
    }
    check(commitLink("https://github.com.evil.invalid/team/tool", sha) == null)
    check(commitLink("https://github.com/team/..", sha) == null)
    check(commitLink("https://github.com/team/tool", "HEAD") == null)
    check(commitLink("https://token@github.com/team/tool", sha) == null)
    check(commitLink("git@gitlab.com:group/sub/tool.git", sha) ==
        CommitLink("GitLab", "https://gitlab.com/group/sub/tool/-/commit/$sha"))
    check(commitLink("ssh://git@gitee.com/org/tool.git", sha) ==
        CommitLink("Gitee", "https://gitee.com/org/tool/commit/$sha"))
    check(commitLink("https://gitlab.com/a/b/", sha)?.provider == "GitLab")
    check(commitLink("https://gitee.com/a/b", sha)?.provider == "Gitee")
    check(commitLink("git@gitlab.com:group/../tool.git", sha) == null)
    check(commitLink("https://gitee.com/a/b/c", sha) == null)
    check(commitLink("https://gitlab.com/a/b?token=abc", sha) == null)
    check(commitLink("https://gitlab.com/a//b", sha) == null)
    check(commitLink("https://gitlab.com/a/b", "0".repeat(40)) == null)
    println("16 commit URL checks passed")
    val github = checkNotNull(repositoryLink("git@github.com:team/tool.git"))
    check(github.url == "https://github.com/team/tool")
    check(github.file(sha, "dir/a #b?.kt") == "${github.url}/blob/$sha/dir/a%20%23b%3F.kt")
    check(github.file(sha, "../file") == null && github.file("branch", "file") == null)
    check(github.issue("Fix #42") == "${github.url}/issues/42")
    check(github.issue("user/project#123") == null && github.issue("no ticket") == null)
    val lab = checkNotNull(repositoryLink("https://gitlab.com/group/sub/tool.git"))
    check(lab.file(sha, "文.kt") == "${lab.url}/-/blob/$sha/%E6%96%87.kt")
    check(lab.issue("Fixes #74") == "${lab.url}/-/issues/74")
    check(repositoryLink("https://secret@github.com/team/tool") == null)
    check(Sync("main", 0 to 0, changed = 1).compact() == "1 Δ / up-to-date")
    check(Sync("main", 0 to 0).compact() == "up-to-date")
    check(Sync("main").compact() == "—")
    check(Sync("main", 2 to 0).compact() == "2↑ 0↓")
    check(Sync("main", 0 to 3).compact() == "0↑ 3↓")
    println("13 repository, issue and status checks passed")
    check(parseHistory("bad data").isEmpty())
    check(historyStart("$sha 1 2 1\nfilename ../file") == null)
    val row = "${sha}\u00003600\u0000Alex\u0000Fix: parsing"
    check(parseHistory(row).single() == Blame("Alex", "Fix: parsing", sha, 3600))
    check(parseHistory(List(35) { row }.joinToString("\n")).size == 30)
    println("4 history parsing checks passed")
    check(parseBlame(sample("b".repeat(40)))?.label("Uncommitted", false) == "张 三 · fix: a b")
    val headers = "# branch.oid abc12345\n# branch.head main\n# branch.upstream origin/main\n"
    check(parseSync(headers + "# branch.ab +17 -4")?.compact() == "17↑ 4↓")
    check(parseSync(headers)?.reason == "failed")
    check(parseSync("# branch.oid (initial)\n# branch.head main")?.reason == "unborn")
    check(parseSync("") == null)
    val keys = listOf("", "_zh_CN").map { suffix ->
        val path = "/messages/LiteBundle$suffix.properties"
        java.util.Properties().apply {
            checkNotNull(Blame::class.java.getResourceAsStream(path)).reader(Charsets.UTF_8).use { load(it) }
        }.stringPropertyNames()
    }
    check(keys.first().isNotEmpty() && keys.first().filterNot { it.startsWith("action.GitToolBoxLite.") }.toSet() == keys.last())
    println("6 display, branch and localization checks passed")
    check(commitLink("git@code-1.example.org:group/team/project.git", sha, "code-1.example.org")?.url ==
        "https://code-1.example.org/group/team/project/-/commit/$sha")
    check(commitLink("https://code.example.org/group/project", sha) == null)
    check(commitLink("https://code.example.org.evil/a/b", sha, "code.example.org") == null)
    check(!validHost("https://example.org") && !validHost("code.example.org:8443"))
    check(!validHost("host..com") && !validHost("a.com/path"))
    check(!Options().changes && Options().statusBlame)
    check(Sync("main", 1 to 2, changed = 3).compact() == "3 Δ / 1↑ 2↓")
    check(parseChangedStatus("# branch.oid abc12345\u0000# branch.head main\u0000u conflict\u0000? a\nb\u0000")?.changed == 2)
    println("8 remote and status checks passed")
    val roots = LineCache<Int>()
    val left = LineKey("/work/app/src/A.kt", 1, 0)
    val right = left.copy(path = "/work/app-lib/src/A.kt")
    roots[left] = 1
    roots[right] = 2
    roots.removeMatching { withinRoot(it.path, "/work/app") }
    check(roots[left] == null)
    check(roots[right] == 2)
    check(withinRoot("/work/app", "/work/app"))
    check(withinRoot("C:/work/app/a", "C:/work/app/"))
    check(withinRoot("/work/app", "/"))
    check(!withinRoot("/work/app2", "/work/app"))
    println("6 repository scope checks passed")
    check(remainingDelay(CACHE_WAIT_MS * 1_000_000L) == 188)
    check(remainingDelay(199_999_999L) == 1)
    check(remainingDelay(200_000_000L) == 0)
    check(remainingDelay(300_000_000L) == 0)
    check(remainingDelay(0L) == 200)
    println("5 cache miss delay checks passed")
    var nanos = 0L
    val details = TimedCache<CommitKey, CommitDetails>(64) { nanos }
    val commit = CommitKey("one", sha)
    val message = CommitDetails("subject", commitLink("git@github.com:team/tool", sha))
    details[commit] = message
    check(details[commit.copy()] == message)
    check(details[commit.copy(directory = "two")] == null)
    check(details[commit.copy(hash = "b".repeat(40))] == null)
    nanos += 29_999_999_999L
    check(details[commit] == message)
    nanos++
    check(details[commit] == null)
    details[commit] = message
    details.clear()
    check(details[commit] == null)
    println("6 commit detail cache checks passed")
    val cache = LineCache<String>(2) { nanos }
    val key = LineKey("a", 3, 1)
    cache[key] = "first"
    check(cache[key.copy(stamp = 4)] == null)
    check(cache[key.copy(path = "b")] == null)
    cache[key.copy(line = 2)] = "second"
    check(cache[key] == "first")
    cache[key.copy(line = 3)] = "third"
    check(cache[key.copy(line = 2)] == null)
    nanos += 30_000_000_000L
    check(cache[key] == null)
    cache[key] = "new"
    cache.clear()
    check(cache[key] == null)
    println("6 cache checks passed")
    check(blameWindow(3, 100, 1000) == 0..99)
    check(blameWindow(64, 3000, 50000) == 64..127)
    check(blameWindow(129, 130, 50000) == 128..129)
    check(blameWindow(25, 3000, AUTO_LIMIT) == 25..25)
    check(blameWindow(0, 1, AUTO_LIMIT + 1) == null)
    check(blameWindow(0, 1, 0) == null)
    check(blameWindow(1, 1, 5) == null)
    val misses = LineCache<String>(2, 5_000_000_000L) { nanos }
    misses[key] = ""
    check(misses[key] == "")
    nanos += 5_000_000_000L
    check(misses[key] == null)
    val repeated = sample("a".repeat(40)) + "\n" + "a".repeat(40) + " 2 2\n\tsummary misleading"
    check(parseBlock(repeated)[1]?.summary == "fix: a b")
    println("10 window, negative cache and compact format checks passed")
}
