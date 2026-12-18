# GitToolBoxLite 1.0.0 发布检查

本次产物为本地未签名 ZIP。没有创建远程仓库、版本标签、GitHub Release 或 Marketplace 条目。

## 验证范围

| 项目 | 本次结果 |
| --- | --- |
| 本机检查 | 109 项通过，含临时 Git 仓库及本地 Fetch |
| Gradle | check、buildPlugin、verifyPluginStructure 通过 |
| IDEA 2026.1 | 以 261 API 模块编译最终源码通过，未运行图形实例 |
| IDEA 2026.2 | 早期开发版做过 API 检查，未单独验证 1.0.0 |
| IDEA 2026.3.1 | macOS Apple Silicon 中英文沙箱验证模板、变量插入、状态栏、详情窗口及两条历史记录。复制按钮仅核对界面，未修改系统剪贴板 |
| JetBrains Plugin Verifier 1.411 | 安装包对 IU-263.8311.190 离线验证为 Compatible |
| GitHub Actions | 已本地解析 YAML，未在 GitHub 上运行 |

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
2. 在隔离仓库验证 SSH 或 HTTPS 认证和自动 Fetch。确保默认关闭，关闭后停止后续请求。
3. 确认仓库可见性、发布渠道和签名安排。GitHub 工作流使用只读仓库权限，针对 2026.1 运行 Gradle 测试与结构检查，保存 ZIP 和校验文件，不执行发布。首次运行需要下载 IDE 和构建依赖。
4. 核对发布版本、更新日志、许可证与校验值。仅在明确决定发布后创建标签并上传对应产物。
