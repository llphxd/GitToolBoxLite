# 参与开发

[English](CONTRIBUTING.md) · 简体中文 · [项目首页](README.zh-CN.md)

从最新的 `main` 创建短期分支，例如 `fix/hover-delay` 或 `feat/line-history`。提交信息、PR 标题和正文使用英文。每个 PR 聚焦一个问题，说明复现方式和验证结果。

1. 在 macOS 运行 `./scripts/local`，使用临时仓库验证 Git 操作。
2. 运行 `./scripts/dev check buildPlugin verifyPluginStructure` 和 `./scripts/check-package`。
3. 提交 PR 到 `main`。等待 `plugin` 检查通过，解决讨论后通过 Squash and merge 合并。

不要提交签名密钥、令牌、个人路径或测试仓库。构建工作流只生成测试产物。签名、标签和正式发布单独处理。
