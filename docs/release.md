# GitToolBoxLite 发布检查

1.0.0 通过 GitHub Release 分发未签名的 ZIP 和配套 SHA-256 校验文件。RC.9 日常试用未发现问题，专项场景以实际验证记录为准。

## 1.0.1 正式包

- 已完成 1.0.1-rc.1 日常试用。正式包沿用候选版的运行时代码、插件 ID、H1 图标和 252 至 263.* 的兼容范围。更新中英文说明和项目链接，暂不做开发者签名。
- 核对正式包与候选包的全部 class 文件、资源、版本和兼容范围。发布时使用同一构建生成的 ZIP、SHA-256 和更新源 XML。

## 1.0.1-rc.1 本地验证

- 最低构建号为 252。2025.1 缺少现用的项目信任检查和 Git 日志跳转 API，不为它单独适配。2025.2 缺少 `afterDocumentSaved`，单看 Plugin Verifier 仍可得到 Compatible。改用 `beforeDocumentSaving`，在现有 `invokeLater` 回调中安排刷新，保留编辑停顿和未保存快照逻辑。
- 用 2025.2 Apple 芯片版 SDK 执行 Gradle check、buildPlugin 和 verifyPluginStructure，均通过。2026.3.1 环境下的 147 项本地检查通过。
- Plugin Verifier 1.411 对同一候选包检查 IC-252.23892.409、IU-253.28294.334、IU-263.8311.190 均为 Compatible，各有一处注释配色实验性 API 提示。每个 SDK 的 9 个议题链接用例通过。此候选包未重测 2026.1 和 2026.2。
- 2025.2 首次启动停在语言和地区选择页，改用无界面编辑器。2026.3.1 使用图形沙箱。两版都模拟编辑器获得焦点，在临时 Git 仓库执行各 18 次行尾显示检查，覆盖注释配色、插入、删除、保存和连续输入。2025.2 尚未完成完整图形界面试用。

## 1.0.0 本地验证

- 147 项本地检查、Gradle 测试、构建、插件结构检查和 ZIP 校验通过。
- 本机构建的 1.0.0 与 RC.9 分发包内的 65 个类文件逐字节相同。JAR 内仅插件描述文件和清单有差异，插件 ID 和兼容范围保持不变。
- 用随包发布的 SHA-256 文件核对 ZIP。如后续提供签名包，需另行计算其校验值。

## RC.9 验证

- Plugin Verifier 1.411 对同一份 RC.9 安装包的检查结果均为 Compatible（IU-261.22158.277、IU-262.8665.258、IU-263.8311.190）。三版均提示注释配色使用实验性高亮接口。每个版本的 SDK 均通过 9 个议题匹配场景，未做三版本完整 GUI 测试。
- 使用 IDEA SDK 测试 Open Issue Link。提交说明为 `See https://docs.example/PROJ-123 then fix PROJ-456` 时选择正文里的 456，只有网址时不跳转。
- 网址的查询参数和片段中的 `#数字` 不参与回退匹配。保留正文中最早的 HTTPS 议题规则匹配，命中规则时不读取远程地址。
- 本地 147 项检查、Gradle 测试及结构检查通过。新增的两项议题测试由 Gradle JUnit 执行，不计入本地脚本的 147 项。

## RC.8 验证

- JetBrains Plugin Verifier 1.411 离线检查同一份 macOS 本机构建 ZIP，IU-261.22158.277、IU-262.8665.258 和 IU-263.8311.190 均为 Compatible。每个版本仅报告一次实验性 API 使用（注释配色的 HighlighterIterator.getTextAttributesKeys）。261、262 为静态检查，未在这两个版本运行 GUI。
- 状态栏通过项目服务获取 FileEditorManager。Kotlin 使用 JVM 默认方法，避免对旧版没有的监听方法生成桥接调用。议题导航使用公开的匹配接口，JUnit 验证忽略普通链接和非 HTTPS 规则，按提交文本顺序选择议题。
- 本地 147 项检查通过。Gradle `check` 在 macOS 和 Linux 上通过 `gitChecks` 与 `scripts/local` 共用临时仓库，覆盖原有 22 项 Git 检查及 3 项 textconv 回归。Windows 跳过 Bash 任务。
- 使用删除首行的 Git textconv 转换器，验证磁盘内容、未保存编辑及行历史起点均按原始行号归属。
- 在 IDEA 2026.3.1 隔离实例中加载分发包，打开临时项目并保留两个编辑器，连续禁用和重新启用两轮。每次禁用均清空两个旧会话，启用后自动恢复。测试程序指定焦点并换行，当前行恰有一个提示。此检查未测量类加载器的最终回收时间。
- 两次创建、编辑、重置和释放设置表单，验证默认模板、修改状态和控件释放。状态栏试验见[查询对照](blame-benchmark.md)。
- 公开分发前确认名称与图标的使用条件，保留署名和许可说明。此次测试未改插件标识、名称或图标。

## RC.7 本地验证

- `./scripts/local` 的 144 项检查通过，包括未保存内容、注释样式、链接解析、缓存及临时仓库集成测试。Gradle 离线重跑 `check` 和 `verifyPluginStructure` 通过。
- `./scripts/check-package` 和 SHA-256 校验通过。分发包内 JAR 与本次构建的 JAR 一致。
- 中英文 README 的本地链接和截图路径均已检查。

[RC.7 资源对照](blame-benchmark.md)记录了空闲、输入和跨区块移动的 CPU 时间、堆及 Git 调用。

### 真实项目试用清单

用 RC.7 日常开发 3～7 天，记录 IDEA 版本、项目规模、复现步骤和预期结果。

- [ ] 连续输入、插入或删除多行、撤销、保存后，核对当前行作者及未提交提示。
- [ ] 核对纯注释和行尾注释的颜色。快速换行后确认没有串行或残留提示。
- [ ] 日常切换分支和更新项目后，对照 Git 日志核对作者与提交。IDEA 提取后核对领先和落后数量。
- [ ] 跨仓库切换文件，确认状态栏、提交详情和链接指向当前仓库。展开状态菜单时保留作者信息。
- [ ] 长时间使用并多次关闭项目，关注持续 CPU 占用、卡顿和插件异常。出现问题时记录触发动作。

## RC.6 本地验证

- 144 项本机检查通过。Gradle check、buildPlugin、verifyPluginStructure 及安装包校验通过。RC.5 和 RC.6 的 SHA-256 均匹配。
- 在 IDEA 2026.3.1 隔离实例加载 RC.6 分发包。中英文入口均在原设置窗口选中 Git 页面，未切换原生自动提取开关。
- 临时仓库的上游新增一个提交后，调用 IDEA 原生 Fetch，插件状态栏自动从 `up-to-date` 更新到 `0↑ 1↓`。未等待 IDE 的定时周期，也未连接真实远端。
- 安装包已移除自动提取服务、配置类和启动入口，保留原生手动提取操作。旧开关和间隔不迁移。

以下是此前 1.0.0 本地预检包的历史记录。

## 早期预检范围

| 项目 | 历史结果 |
| --- | --- |
| 本机检查 | 109 项通过，含临时 Git 仓库及本地 Fetch |
| Gradle | check、buildPlugin、verifyPluginStructure 通过 |
| IDEA 2026.1 | 以 261 API 模块编译最终源码通过，未运行图形实例 |
| IDEA 2026.2 | 早期开发版做过 API 检查，未单独验证本地预检包 |
| IDEA 2026.3.1 | macOS Apple Silicon 中英文沙箱验证模板、变量插入、状态栏、详情窗口及两条历史记录。复制按钮仅核对界面，未修改系统剪贴板 |
| JetBrains Plugin Verifier 1.411 | 安装包对 IU-263.8311.190 离线验证为 Compatible |
| GitHub Actions | 请查看当前提交的 Actions 记录 |

Verifier 仍报告两处弃用 API 使用，均来自 SyncWidget 的 StatusBarWidget.getPresentation(PlatformType) 兼容桥接。注释行识别依赖实验接口 HighlighterIterator.getTextAttributesKeys()。升级平台时复测状态栏和行尾注释配色。Windows、Linux、真实远程认证和旧版 IDE 的实际安装仍待验证。

## 本地复现

在 macOS 仓库根目录执行以下命令。使用非默认 IDEA 安装时，请先设置 IDEA_HOME 指向应用包。

```sh
./scripts/local
./scripts/dev check buildPlugin verifyPluginStructure
./scripts/check-package
(cd build/distributions && shasum -a 256 -c GitToolBoxLite-1.0.1.zip.sha256)
```

正式分发使用 build/distributions 中的 ZIP。build/local 仅供离线开发测试。校验文件需和目标安装包配套生成，不要沿用旧构建的摘要。

可使用 JetBrains Plugin Verifier CLI 对其他本地 IDE 复核。将 VERIFIER_JAR 设为 CLI 的 all.jar 路径，IDE_CONTENTS 设为待测 IDEA 应用包的 Contents 目录。

```sh
"$IDE_CONTENTS/jbr/Contents/Home/bin/java" -jar "$VERIFIER_JAR" check-plugin \
  "$PWD/build/distributions/GitToolBoxLite-1.0.1.zip" "$IDE_CONTENTS" \
  -offline -verification-reports-dir "$PWD/build/verifier-final"
```

检查报告的 verification-verdict.txt，勿仅依赖进程退出码。

## 对外发布前

1. 在最低版本和实际使用环境安装 ZIP，检查菜单、切换分支、未提交行、长摘要复制和禁用插件后的行为。
2. 验证「配置 Git 自动提取」在同一窗口切换至 Git 设置。检查 IDE 提取后状态栏是否更新，插件不应自行发起定时提取。
3. 确认仓库可见性、发布渠道和签名安排。构建工作流使用只读仓库权限，针对 2025.2 运行 Gradle 测试与结构检查，保存 ZIP 和校验文件，不执行发布。首次运行需要下载 IDE 和构建依赖。
4. 核对发布版本、更新日志、许可证与校验值。仅在明确决定发布后创建标签并上传对应产物。

## IDEA 更新源

1. 正式版运行 `./scripts/check-package` 后，在 `build/distributions` 中核对本次的 ZIP、同名 `.zip.sha256` 和 `updatePlugins.xml`。XML 使用包内的插件 ID、版本和兼容范围，下载地址固定到对应标签。候选版不生成 XML。
2. 确认发布后，用个人账号把这三个文件一起上传到标签为 `vX.Y.Z` 的 Release 草稿。不要用通配符上传历史包。核对无误后再发布并标为 Latest。预发布版本标记为 Pre-release。
3. 发布后，`Check IDEA update source` 通过 README 中的固定地址检查最新正式版 XML、下载链接和 ZIP 校验值。也可在 Actions 手动运行。两个工作流均为只读，不创建或改写 Release。
