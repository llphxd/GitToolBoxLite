package io.github.llphxd.gittoolboxlite

import com.intellij.codeInsight.hint.HintManager
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.ide.BrowserUtil
import com.intellij.ide.trustedProjects.TrustedProjects
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.vcs.IssueNavigationConfiguration
import com.intellij.openapi.vcs.IssueNavigationLink
import com.intellij.util.io.URLUtil
import com.intellij.vcs.log.impl.HashImpl
import com.intellij.vcs.log.impl.VcsProjectLog
import git4idea.GitUtil
import git4idea.repo.GitRepositoryManager

class ToggleInline : ToggleAction(), com.intellij.openapi.project.DumbAware {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT
    override fun isSelected(e: AnActionEvent) = options().inline
    override fun setSelected(e: AnActionEvent, state: Boolean) {
        service<LiteSettings>().loadState(options().copy(inline = state))
        ApplicationManager.getApplication().messageBus.syncPublisher(settingsChanged).changed()
    }
}

class ShowLine : DumbAwareAction() {
    override fun actionPerformed(e: AnActionEvent) {
        e.getData(CommonDataKeys.EDITOR)?.let { runLineAction(it, "ShowLine") }
    }
}

// Opening the menu itself does no Git work.
open class MenuAction : DumbAwareAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val action = ActionManager.getInstance().getId(this)?.substringAfterLast('.') ?: return
        e.getData(CommonDataKeys.EDITOR)?.let { runLineAction(it, action) }
    }
}

class RepositoryLinkAction : MenuAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.icon = templatePresentation.icon
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val repo = GitRepositoryManager.getInstance(project).getRepositoryForFileQuick(file) ?: return
        val origin = repo.remotes.firstOrNull { it.name == "origin" }?.firstUrl ?: return
        if (repositoryLink(origin)?.provider == "GitHub") {
            e.presentation.icon = com.intellij.icons.AllIcons.Vcs.Vendors.Github
        }
    }
}

internal fun runLineAction(editor: Editor, action: String) {
    val owner = editor.project ?: return
    if (owner.isDisposed || editor.isDisposed || !TrustedProjects.isProjectTrusted(owner)) return
    val doc = editor.document
    val files = FileDocumentManager.getInstance()
    val file = files.getFile(doc)?.takeIf { it.isValid && it.isInLocalFileSystem } ?: return
    val path = file.path
    val dir = file.parent?.path ?: return
    val name = file.name
    val stamp = doc.modificationStamp
    val line = editor.caretModel.logicalPosition.line
    val key = LineKey(path, stamp, line)
    val target = action.removePrefix("Open").removePrefix("Copy")
    val needsLine = target !in setOf("File", "Repository", "FileCommit")
    val service = owner.service<BlameService>()
    val cached = if (needsLine) service.cached(key) else null
    fun hint(key: String) = HintManager.getInstance().showInformationHint(editor, msg(key))
    val snapshot = if (needsLine && cached == null && files.isDocumentUnsaved(doc)) {
        if (doc.textLength > AUTO_LIMIT || file.length > AUTO_LIMIT) return hint("save")
        BlameSnapshot(doc.immutableCharSequence, file.charset, file.detectedLineSeparator ?: "\n", file.bom)
    } else null
    val gitlab = options().gitlab
    fun current() = !owner.isDisposed && !editor.isDisposed && editor.contentComponent.isShowing &&
        file.isValid && file.path == path && stamp == doc.modificationStamp &&
        line == editor.caretModel.logicalPosition.line && TrustedProjects.isProjectTrusted(owner)

    fun perform(info: Blame?) {
        if (needsLine && info == null) return hint("unavailable")
        if (info != null && info.hash.all { it == '0' }) return hint("uncommitted")
        val hash = info?.hash.orEmpty()
        val commitKey = CommitKey(dir, hash)
        when (target) {
            "GitLog" -> {
                showGitLog(owner, file, hash)
                return
            }
            "Affected" -> return GitUtil.showSubmittedFiles(owner, hash, file, false, false)
            "ShowLine" -> service.details[commitKey]?.let {
                showDetails(editor, file, line, info!!, it)
                return
            }
        }
        object : Task.Backgroundable(owner, "GitToolBoxLite", true) {
            private var details: CommitDetails? = null
            private var url: String? = null
            override fun run(indicator: ProgressIndicator) {
                fun git(vararg args: String): String? {
                    indicator.checkCanceled()
                    val cmd = GeneralCommandLine(gitPath(owner), "--no-pager", "--literal-pathspecs", *args)
                        .withWorkDirectory(dir).withCharset(Charsets.UTF_8).withEnvironment("GIT_NO_LAZY_FETCH", "1")
                    return try {
                        val out = CapturingProcessHandler(cmd).runProcessWithProgressIndicator(indicator, 3000, true)
                        out.stdout.trimEnd('\r', '\n').takeIf { !out.isTimeout && out.exitCode == 0 }
                    } catch (_: ExecutionException) { null }
                }
                fun origin() = git("remote", "get-url", "origin")?.let { repositoryLink(it, gitlab) }
                when (target) {
                    "ShowLine", "Issue" -> {
                        val text = git("show", "-s", "--no-show-signature", "--no-notes", "--format=%ae%x00%B", hash)
                        val body = text?.substringAfter('\u0000')?.take(4096).orEmpty().ifBlank { info!!.summary }
                        if (target == "ShowLine") {
                            details = CommitDetails(body, origin()?.commit(hash), text?.substringBefore('\u0000').orEmpty())
                        } else {
                            url = issueUrl(body, IssueNavigationConfiguration.getInstance(owner).links, ::origin)
                        }
                    }
                    "Repository" -> url = origin()?.url
                    "LineCommit" -> url = origin()?.commit(hash)?.url
                    "FileCommit" -> {
                        val last = git("log", "-1", "--format=%H", "--", name) ?: return
                        url = origin()?.commit(last)?.url
                    }
                    "File" -> {
                        val head = git("rev-parse", "--verify", "HEAD") ?: return
                        val prefix = git("rev-parse", "--show-prefix") ?: return
                        url = origin()?.file(head, prefix + name)
                    }
                }
            }
            override fun onSuccess() {
                if (!current()) return
                details?.let {
                    service.details[commitKey] = it
                    showDetails(editor, file, line, info!!, it)
                    return
                }
                val link = url ?: return hint(if (target == "Issue") "issue.none" else "link.none")
                if (action.startsWith("Copy")) copyText(link) else BrowserUtil.browse(link)
            }
        }.queue()
    }
    if (!needsLine || cached != null) return perform(cached)
    object : Task.Backgroundable(owner, "GitToolBoxLite", true) {
        private var result: Blame? = null
        override fun run(indicator: ProgressIndicator) {
            result = queryBlock(owner, dir, name, (line + 1)..(line + 1), indicator, snapshot)?.get(line)
        }
        override fun onSuccess() {
            if (current()) perform(result)
        }
    }.queue()
}

internal fun showGitLog(owner: com.intellij.openapi.project.Project, file: com.intellij.openapi.vfs.VirtualFile, hash: String) {
    val root = GitRepositoryManager.getInstance(owner).getRepositoryForFileQuick(file)?.root
    if (root == null) VcsProjectLog.getInstance(owner).showRevisionInMainLog(HashImpl.build(hash))
    else VcsProjectLog.getInstance(owner).showRevisionInMainLog(root, HashImpl.build(hash))
}

internal fun issueUrl(body: String, rules: List<IssueNavigationLink>, origin: () -> CommitLink?): String? {
    // URLUtil expects lowercase schemes. Fold one character at a time to preserve UTF-16 offsets.
    val scan = buildString(body.length) { body.forEach { append(it.lowercaseChar()) } }
    val urls = generateSequence(URLUtil.findUrl(scan, 0, scan.length)) {
        URLUtil.findUrl(scan, it.endOffset, scan.length)
    }.toList()
    fun outsideUrls(start: Int, end: Int) = urls.none { start < it.endOffset && end > it.startOffset }

    val matches = mutableListOf<IssueNavigationConfiguration.LinkMatch>()
    for (rule in rules) IssueNavigationConfiguration.findIssueLinkMatches(body, rule, matches)
    return matches.asSequence()
        .filter { it.targetUrl.startsWith("https://") && outsideUrls(it.range.startOffset, it.range.endOffset) }
        .minByOrNull { it.range.startOffset }?.targetUrl
        ?: origin()?.issue(body) { outsideUrls(it.first, it.last + 1) }
}
