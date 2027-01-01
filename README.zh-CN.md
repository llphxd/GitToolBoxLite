# <img src="src/main/resources/META-INF/pluginIcon.svg" width="40" alt=""> GitToolBoxLite

[English](README.md) · 简体中文 · [更新日志](CHANGELOG.md) · [参与开发](CONTRIBUTING.zh-CN.md) · [发布检查](docs/release.md)

GitToolBoxLite 在 IntelliJ IDEA 中显示当前行的最后一次提交。无需离开编辑器，就能追溯修改记录、复制提交信息或查看分支与上游的差异。

![编辑器中的行尾提示](docs/images/editor.png)

## 安装与使用

当前源码构建的 1.0.1-rc.1 支持 IDEA 2025.2～2026.3（252～263 系列）。

从 [GitHub Release](https://github.com/llphxd/GitToolBoxLite/releases/tag/v1.0.0) 下载插件 ZIP 和对应的 SHA-256 校验文件。1.0.0 未签名，IDEA 安装时可能提示安全警告。

1.0.0 面向 IDEA 2026.1–2026.3（261–263 系列）。请启用 IDEA 的 Git 插件，并配置本机 Git。

1. 准备 `GitToolBoxLite-1.0.0.zip`，无需解压。自己构建时可运行 `./scripts/dev check buildPlugin verifyPluginStructure`，安装包位于 `build/distributions/`。
2. 打开 **设置 → 插件 → 齿轮菜单 → 从磁盘安装插件**，选择 ZIP，按 IDEA 提示完成安装。
3. 打开 **设置 → 版本控制 → GitToolBoxLite** 调整显示。插件不会定时访问远程仓库。

在受信任的项目中打开 Git 已跟踪的文本文件，光标换行后，行尾会显示作者、提交时间和提交摘要，例如 `Alex, 2023/12/20 17:27 • 修复缓存刷新问题`。也可以在目标行右键选择 **GitToolBoxLite → Show Blame Details** 手动查询。

- 在同一行连续编辑时，停顿 500 毫秒后按当前文档内容查询，无需保存。未提交的改动显示为“Uncommitted changes”。
- 切换行或失去焦点时取消旧查询，后台 Git 命令超时为 5 秒。未跟踪文件不自动显示提示。
- 依赖 IDEA 的 Git 插件，使用其配置的本机 Git 可执行文件。

## 在 IDEA 中接收更新

在 **设置 → 插件 → ⚙ → 管理插件仓库** 中添加以下地址，只需配置一次。

```text
https://github.com/llphxd/GitToolBoxLite/releases/latest/download/updatePlugins.xml
```

从磁盘安装的用户如果收到选择更新来源的提示，请在 **已安装 → GitToolBoxLite → 其他信息（Additional Info）→ 更新来源（Updates from）** 中选择该仓库。IDEA 会通过内置插件更新机制检查兼容的正式版。也可以继续手动安装 ZIP。

## 自动查询策略

| 条件 | 每次查询范围 |
| --- | --- |
| 不超过 64 KiB 且不超过 128 行 | 整个文件 |
| 其他不超过 512 KiB 的文件 | 光标所在的 64 行区块 |
| 超过 512 KiB，不超过 2 MiB | 当前行 |
| 超过 2 MiB | 关闭自动查询，仍可右键Show Blame Details |

每个项目最多同时运行两个自动 Blame 任务。相同文件版本的同一区块请求可以共享结果。项目缓存最多保留 2,048 条行的提交信息，查询时检查 30 秒有效期。文档变化后改用新的版本键，仓库变更时清除该仓库目录下的缓存并取消相关查询，其他并列仓库保留缓存。插件设置变化时清空项目缓存。详见[多仓库与资源回收检查](docs/blame-benchmark.md)。

未跟踪文件和非仓库文件的失败结果最多缓存 5 秒，最多 128 条。手动查询不受此限制。超时、Git 启动失败和取消操作不会写入负缓存。

## 右键菜单与提交详情

在编辑器中右键打开 Git 下方的 **GitToolBoxLite**，选择 **Show Blame Details**，或按 `Alt+Shift+B`（macOS 为 `⌥⇧B`）。也可以点击状态栏的 Blame 信息。详情卡显示文件名、行号、作者、邮箱、时间和提交说明，预览最多 4,096 个字符。

![右键菜单](docs/images/menu-zh-CN.png)
![提交详情](docs/images/card-zh-CN.png)

- **Git 日志** 定位本次提交，**涉及文件** 打开 IDEA 的提交变更列表。点击短哈希打开提交网页，未识别远端时复制完整哈希。点击 **…** 可复制作者、摘要或完整提交信息。
- **Show Inline Blame** 与设置页同步。关闭后仍可手动查看详情。
- **Open Issue Link** 优先使用 IDEA 议题导航中的 HTTPS 规则，再尝试提交说明中的 `#42` 这类编号。两种方式都会跳过网址内的编号。
- GitHub 仓库的链接操作显示 GitHub 图标，其他仓库使用通用图标。可以打开或复制仓库、文件、文件最近提交和当前行提交的链接。文件链接固定到本地 HEAD，未推送的提交可能暂时无法在远端查看。

### 查看当前行历史

![当前行历史](docs/images/history-zh-CN.png)

右键选择 **GitToolBoxLite → Show Line History**。列表显示最近最多 30 条相关提交，选择一条可在 IDEA 中查看该次提交的文件变更。

查询仅在手动触发时运行，限时 5 秒。请先保存文件。插件使用 Git Blame 找到该行对应的原始提交、文件和行号，再用 `git log -L` 追溯变更。未提交的行无法定位历史，浅克隆仓库也只能显示本地已有的记录。

## 设置

[查看设置页示例](docs/images/settings-zh-CN.png)

打开 **设置 → 版本控制 → GitToolBoxLite**。行尾提示、Git 同步状态和状态栏 Blame 默认开启，可分别关闭。行尾与状态栏共用一次 Blame 查询。连续换行先合并约 12 毫秒。缓存命中后直接显示，未命中时从最后一次换行起等待 200 毫秒再查询 Git。不主动预加载。未保存时，插件通过标准输入将当前文档传给本地 `git blame --contents -`，不自动保存文件。插件显示设置适用于所有项目。

链接支持 GitHub、GitLab（含子组）和 Gitee 的标准 HTTPS 或 SSH origin。可配置一个自建 GitLab 域名，例如 `gitlab.example.com`。带凭据的 HTTPS 地址、非标准端口和未知主机不会生成网页链接。

同一目录中相同提交的详情缓存 30 秒，每个项目最多保留 64 条。仓库变更时按目录清理详情缓存，应用设置时清空全部详情缓存。

默认模板为 `{author}, {date_slash} • {message}`，行尾信息使用编辑器斜体。可独立设置作者（`#8294D2`）、时间（`#CBA5A5`）、摘要（`#8CB683`）和分隔符（`#666D75`）的颜色。未提交提示使用提交摘要颜色，短哈希和模板中的固定文本沿用分隔符颜色。「恢复默认颜色」仅重置这四项。

点击「默认」「详细」或「相对时间」可替换当前模板。「默认」会把完整的默认格式填入输入框。点击输入框可直接修改任意部分。点击变量时，会在输入框光标位置插入变量，若已选中文字则替换选区。

输入模板或调整颜色时可实时预览示例数据，不读取实际仓库。「详细」预设包含短哈希。自定义格式中，短哈希由 `{hash}` 控制。例如 `{author} · {time_ago} · {message}` 显示作者、相对时间和提交摘要。

| 变量 | 内容 |
| --- | --- |
| `{author}` | 提交作者 |
| `{hash}` | 提交哈希前 8 位 |
| `{message}` | 提交摘要 |
| `{date}` | Git 作者时间，本地时区，例 `2026-12-18 17:30` |
| `{date_slash}` | Git 作者时间，本地时区，例 `2026/12/18 17:30` |
| `{time_ago}` | 距 Git 作者时间的时长，例如“2 小时前” |

默认不显示相对时间。使用时间变量时，未提交的代码仍显示“Uncommitted changes”。包含相对时间的行尾提示每分钟使用缓存数据刷新，无须重新执行 Git。已提交的纯注释行提示使用编辑器的注释前景色。代码与注释同一行时保留正常配色。

右键子菜单固定使用英文，其余界面跟随 IDEA 语言。简体中文界面使用中文，其他语言使用英文。提交摘要、分支名和作者名保留原文。

## 状态栏

![已同步](docs/images/status-synced.png)

![同时领先和落后](docs/images/status-diverged.png)

![状态栏菜单](docs/images/status-zh-CN.png)

蓝色图标旁显示同步状态，分支名在工具提示中。`2↑ 1↓` 表示本地分支比上游多 2 个提交，上游也有 1 个提交尚未合入本地。状态栏跟随最近的文件选择事件，切换文件或收到相关仓库变更通知后自动刷新，点击状态栏可复制当前分支名、手动刷新或打开插件设置。菜单还会按当前项目和 IDEA 的 Git 集成状态提供原生更新项目、推送、拉取和提取操作。用户主动选择这些操作时，IDEA 可能连接远程仓库。刷新状态仅读取本机引用，需要获取远端更新时请使用 Fetch。

无上游、未创建首个提交、分离 HEAD 等情况显示横线，悬停查看原因。在非 Git 目录中不显示分支信息。

### 可选的文件统计和自动 Fetch

「显示未提交文件数」默认关闭。开启后，状态栏中的 `3 Δ / up-to-date` 表示有 3 个未提交文件。包含暂存、未暂存、冲突和未跟踪文件，忽略 Git 已排除的文件。重命名和同一文件的暂存及未暂存修改各计一次。大型仓库开启后可能增加扫描开销。

点击状态栏设置下的 **配置 Git 自动提取 ↗**，在 IDEA 的 **版本控制 → Git** 页面按需勾选 **自动提取远程更改**。插件保留手动提取和仓库变更监听，不再定时提取。升级后不会把旧开关或间隔写入 IDEA。

## 本机离线构建

在仓库根目录执行 `./scripts/local`。脚本复用本机 IDEA 内置 Kotlin 编译器和 JBR，执行解析检查并在临时 Git 仓库中验证已提交和未提交两种状态。生成 `build/local/GitToolBoxLite.zip`。不会安装插件或启动 IDEA。默认使用 /Applications/IntelliJ IDEA.app，可用 IDEA_HOME 指向其他包含 Kotlin 编译器的 .app。

## Gradle 开发路径

- `./scripts/dev check buildPlugin` 运行检查并打包。首次需要联网下载 Gradle 和插件依赖。运行 `./scripts/check-package` 核对安装包并生成 SHA-256 校验文件。
- `./scripts/dev runIde` 启动测试实例，沙箱位于 `.dev/sandbox`。建议用临时仓库测试，沙箱中的操作仍会影响打开的真实文件。
- 命令行 Wrapper 将 Gradle 用户目录固定在 `.dev/gradle-home`。升级 Wrapper 后要保留这项定制。
- IDEA 自带的 Gradle 同步可能绕过启动脚本。如果希望保持隔离，在首次同步前将项目的 Gradle user home 指向项目内的 `.dev/gradle-home`，Gradle JVM 选 IDEA 自带的 JBR 25。只使用离线脚本时无需导入 Gradle。
- IDE 自身的索引、最近项目记录和系统临时文件不受这些脚本控制。

## 清理

先停止构建和测试实例，再执行 `./scripts/clean` 清除项目构建目录。加 `--all` 还会删除整个 .dev（包括依赖、沙箱配置和日志），下次 Gradle 构建需重新下载。两种模式都会提示确认。请勿将个人文件放入这些目录。

## 许可

Apache License 2.0，见 [LICENSE](LICENSE)。

H1 双环图标改编自 Jason Long 的 [Git Logo](https://git-scm.com/community/logos)，以闪电和双环替代原分支图形。图标采用 [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/) 许可。
