# <img src="src/main/resources/META-INF/pluginIcon.svg" width="40" alt=""> GitToolBoxLite

独立开发的 IntelliJ IDEA Git 插件。当前版本面向 macOS 上的 IDEA 2026.3（263 系列），使用 Kotlin 和本机 Git。

在受信任的项目中打开 Git 已跟踪的文本文件，光标停留 200 毫秒后，行尾会显示作者、短哈希和提交摘要。也可以在目标行右键选择 **GitToolBoxLite：查看当前行提交信息** 手动查询。

- 编辑时隐藏提示，保存后刷新。已保存但尚未提交的改动显示为“未提交的更改”。
- 切换行或失去焦点时取消旧查询，后台 Git 命令超时为 5 秒。未跟踪文件不自动显示提示。
- 每个编辑器最多缓存 64 条结果，查询时检查 30 秒有效期。编辑或接到 Git 仓库变更通知时清空缓存。
- 依赖 IDEA 的 Git 插件和进程环境中可用的 git 命令。

## 设置与状态栏

打开 **设置 → 版本控制 → GitToolBoxLite**。行尾提示、短哈希和分支状态默认开启，可分别关闭。光标停留时间可设为 50～2000 毫秒。配置保存在当前 IDEA 用户配置下，适用于所有项目。

界面跟随 IDEA 语言。简体中文界面使用中文，其他语言使用英文。提交摘要、分支名和作者名保留原文。

状态栏示例 `main ↑2 ↓1` 表示本地分支比上游多 2 个提交，上游也有 1 个提交尚未合入本地。切换文件或收到仓库变更通知后自动刷新，点击可手动刷新。结果基于本机上游引用，插件不会主动联网。需要最新远程状态时请先使用 IDEA 的 Fetch。

无上游、未创建首个提交、分离 HEAD 等情况显示横线，悬停查看原因。在非 Git 目录中不显示分支信息。

## 本机离线构建

在仓库根目录执行 `./scripts/local`。脚本复用本机 IDEA 内置 Kotlin 编译器和 JBR，执行解析检查并在临时 Git 仓库中验证已提交和未提交两种状态。生成 `build/local/GitToolBoxLite.zip`。不会安装插件或启动 IDEA。默认使用 /Applications/IntelliJ IDEA.app，可用 IDEA_HOME 指向其他包含 Kotlin 编译器的 .app。

## Gradle 开发路径

- `./scripts/dev check buildPlugin` 运行检查并打包。首次需要联网下载 Gradle 和插件依赖。
- `./scripts/dev runIde` 启动测试实例，沙箱位于 `.dev/sandbox`。建议用临时仓库测试，沙箱中的操作仍会影响打开的真实文件。
- 命令行 Wrapper 将 Gradle 用户目录固定在 `.dev/gradle-home`。升级 Wrapper 后要保留这项定制。
- IDEA 自带的 Gradle 同步可能绕过启动脚本。如果希望保持隔离，在首次同步前将项目的 Gradle user home 指向项目内的 `.dev/gradle-home`，Gradle JVM 选 IDEA 自带的 JBR 25。只使用离线脚本时无需导入 Gradle。
- IDE 自身的索引、最近项目记录和系统临时文件不受这些脚本控制。

## 清理

先停止构建和测试实例，再执行 `./scripts/clean` 清除项目构建目录。加 `--all` 还会删除整个 .dev（包括依赖、沙箱配置和日志），下次 Gradle 构建需重新下载。两种模式都会提示确认。请勿将个人文件放入这些目录。

## 许可

Apache License 2.0，见 [LICENSE](LICENSE)。

H1 双环图标改编自 Jason Long 的 [Git Logo](https://git-scm.com/community/logos)，以闪电和双环替代原分支图形。图标采用 [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/) 许可。
