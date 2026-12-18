package io.github.llphxd.gittoolboxlite

fun main(args: Array<String>) {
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
    println("5 blame checks passed")
    check(parseBlame(sample("b".repeat(40)))?.label("Uncommitted", false) == "张 三 · fix: a b")
    val headers = "# branch.oid abc12345\n# branch.head main\n# branch.upstream origin/main\n"
    check(parseSync(headers + "# branch.ab +17 -4")?.display() == "main  ↑17 ↓4")
    check(parseSync(headers)?.reason == "failed")
    check(parseSync("# branch.oid (initial)\n# branch.head main")?.reason == "unborn")
    check(parseSync("") == null)
    val keys = listOf("", "_zh_CN").map { suffix ->
        val path = "/messages/LiteBundle$suffix.properties"
        java.util.Properties().apply {
            checkNotNull(Blame::class.java.getResourceAsStream(path)).reader(Charsets.UTF_8).use { load(it) }
        }.stringPropertyNames()
    }
    check(keys.first().isNotEmpty() && keys.first() == keys.last())
    println("6 display, branch and localization checks passed")
    var nanos = 0L
    val cache = LineCache(2) { nanos }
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
}
