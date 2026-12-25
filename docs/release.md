# GitToolBoxLite 1.0.0 发布检查

1.0.0 尚未签名或发布。RC.7 已在日常开发中试用多日，未收到问题反馈。下方清单保留为专项回归记录，未逐项确认的场景仍待验证。

## 1.0.0 本地验证

- 144 项本机检查、Gradle 测试、构建、插件结构检查及 ZIP 校验通过。
- 对比本机 RC.7 和 1.0.0 分发包内的 JAR，63 个类文件逐字节相同。仅插件描述文件和 JAR 清单有变化，插件 ID 和兼容范围保持不变。
- 本机校验值对应未签名包。签名后需重新生成最终 ZIP 的 SHA-256。

## RC.7 本地验证

- `./scripts/local` 的 144 项检查通过，包括未保存内容、注释样式、链接解析、缓存及临时仓库集成测试。Gradle 离线重跑 `check` 和 `verifyPluginStructure` 通过。
- `./scripts/check-package` 和 SHA-256 校验通过。分发包内 JAR 与本次构建的 JAR 一致。
- 中英文 README 的本地链接和截图路径均已检查。

[RC.7 资源对照](blame-benchmark.md)记录了空闲、输入和跨区块移动的 CPU 时间、堆及 Git 调用。

### 真实项目试用清单

复测时记录 IDEA 版本、项目规模、复现步骤和预期结果。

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
(cd build/distributions && shasum -a 256 -c GitToolBoxLite-1.0.0.zip.sha256)
```

正式分发使用 build/distributions 中的 ZIP。build/local 仅供离线开发测试。校验文件需和目标安装包配套生成，不要沿用旧构建的摘要。

可使用 JetBrains Plugin Verifier CLI 对其他本地 IDE 复核。将 VERIFIER_JAR 设为 CLI 的 all.jar 路径，IDE_CONTENTS 设为待测 IDEA 应用包的 Contents 目录。

```sh
"$IDE_CONTENTS/jbr/Contents/Home/bin/java" -jar "$VERIFIER_JAR" check-plugin \
  "$PWD/build/distributions/GitToolBoxLite-1.0.0.zip" "$IDE_CONTENTS" \
  -offline -verification-reports-dir "$PWD/build/verifier-final"
```

检查报告的 verification-verdict.txt，勿仅依赖进程退出码。

## 对外发布前

1. 在最低版本和实际使用环境安装 ZIP，检查菜单、切换分支、未提交行、长摘要复制和禁用插件后的行为。
2. 验证「配置 Git 自动提取」在同一窗口切换至 Git 设置。检查 IDE 提取后状态栏是否更新，插件不应自行发起定时提取。
3. 确认仓库可见性、发布渠道和签名安排。GitHub 工作流使用只读仓库权限，针对 2026.1 运行 Gradle 测试与结构检查，保存 ZIP 和校验文件，不执行发布。首次运行需要下载 IDE 和构建依赖。
4. 核对发布版本、更新日志、许可证与校验值。仅在明确决定发布后创建标签并上传对应产物。
