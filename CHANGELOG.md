# GitToolBoxLite

## 1.0.1

- Add support for IntelliJ IDEA 2025.2 and 2025.3. Keep inline blame up to date when saving a file.
- Expand the English and Simplified Chinese plugin overview with setup instructions and links to the source and issue tracker.

- 新增对 IntelliJ IDEA 2025.2 和 2025.3 的支持，保存文件时刷新行尾提交信息。
- 完善中英文插件简介，补充使用说明、源码及问题反馈链接。

## 1.0.1-rc.1

- Support IntelliJ IDEA 2025.2 through 2026.3 using a shared document save callback.

- 扩展支持范围至 IntelliJ IDEA 2025.2～2026.3，使用各版本共有的文档保存事件刷新行尾提交信息。

## 1.0.0

- Customize inline blame templates and colors. Unchanged lines keep their attribution while you edit.
- Inspect commits, line history and affected files from the editor menu. Open or copy repository links.
- See the current author, ahead and behind counts and optional changed-file counts in the status bar. IDEA manages scheduled fetches.

- 在编辑器行尾查看提交作者、时间和摘要，自定义模板和配色。编辑未保存的文件时仍可查看未改动行的提交信息。
- 通过右键菜单查看提交详情、行历史和变更文件，打开或复制仓库链接。
- 状态栏显示当前行作者、分支同步状态和可选的改动文件数。自动提取由 IDEA 管理。

## 1.0.0-rc.9

- Skip references inside URLs when resolving configured issues and fallback `#number` links.

- 修复 Open Issue Link 将网址中的议题编号误作跳转目标的问题，覆盖 IDEA 议题规则和 `#数字` 回退匹配。

## 1.0.0-rc.8

- Keep blame and line history aligned with editor lines when a Git textconv driver is configured. Release editor sessions on unload and create settings controls on demand.
- Restore inline blame in open editors after re-enabling the plugin. Keep builds made with IDEA 2026.3 compatible with 2026.1 and 2026.2. Use the public issue navigation API.

- 行尾提示和行历史按原始文本定位，避免 Git textconv 改变行号。卸载时清理编辑器会话，打开设置页时再创建控件。
- 重新启用插件后恢复已打开文件的行尾提示。修复从 2026.3 构建的安装包在 2026.1 和 2026.2 上的兼容问题。议题导航改用公开接口。

## 1.0.0-rc.7

- Place the English editor submenu below Git and use the IDE’s GitHub icon for GitHub link actions.

- 编辑器右键菜单移至 Git 下方，操作名统一使用英文。GitHub 仓库的打开和复制链接操作使用 IDEA 内置 GitHub 图标。

## 1.0.0-rc.6

- Replace the plugin’s scheduled fetch with a link to the IDE’s Git settings. Keep manual fetch and event-driven status updates.

- 移除插件自动提取任务和间隔设置，新增 IDEA 原生 Git 设置入口。保留手动提取和仓库变更后的状态栏刷新。

## 1.0.0-rc.5

- Replace hover details with an editor menu and an on-demand commit card. Add Git log, affected files, issue and link actions, a sync icon and current line attribution in the status bar.
- Refresh inline blame for unsaved edits. Use the comment color on lines containing only comments and display `Uncommitted changes` on local edits.
- Coalesce caret changes and show cached blame early. Wait 200 ms on a caret cache miss and 500 ms after typing on the same line, without preloading.
- Show sync counts as `2↑ 1↓` or `up-to-date`, keep blame visible while the Git menu is open and link to the repository from settings and plugin details.

- 移除悬停触发和相关设置。右键菜单提供提交详情、日志、变更文件、议题和链接。状态栏增加同步图标和当前行作者、时间。
- 未保存的编辑也能显示行尾信息，纯注释行使用注释色，未提交行显示 `Uncommitted changes`。
- 合并连续换行事件，优先显示缓存结果。换行未命中时等待 200 毫秒，连续编辑同一行时等待 500 毫秒，不预加载。
- 同步状态改为 `2↑ 1↓` 或 `up-to-date`，展开 Git 菜单时保留状态栏 Blame。插件详情页和设置页提供仓库链接。

## 1.0.0-rc.4

- Coalesce caret changes and show cached blame early. Cache misses retain the configured delay without preloading.

- 合并连续换行事件，优先显示缓存结果。未命中时沿用原有查询延迟，不预加载。

## 1.0.0-rc.3

- Removed the Compact preset and hash checkbox. Existing formats are preserved. Use Detailed or insert `{hash}`.

- 移除「精简」预设和短哈希开关，保留已有模板。选择「详细」或插入 `{hash}` 可显示短哈希。

## 1.0.0-rc.2

- Edit the default template in place or restore its full text with Default. Existing custom formats and blame delays are preserved.

- 默认模板可直接编辑。点击「默认」会填回完整内容。保留已有自定义模板和行尾提示延迟。

## 1.0.0-rc.1

- Inline blame with four presets, six variables, field colors and comment-aware styling.
- Hover details, copy actions and history for up to 30 commits affecting the current line.
- Branch divergence, optional changed-file counts and project-specific automatic fetch.
- Commit links for GitHub, GitLab, Gitee and a configured self-hosted GitLab hostname.
- Fixed truncated subject copies, invalid timestamp handling and stale manual query results. Declared the separate VCS dependency for IDEA 263.

- 行尾显示提交作者、日期和摘要。支持四种预设、六个变量、分段配色和注释行配色。
- 悬停查看提交详情，复制作者、摘要、完整哈希或完整提交信息。可追溯当前行最近 30 次相关提交。
- 在状态栏查看分支同步情况，按需开启未提交文件计数和项目级自动 Fetch。
- 支持 GitHub、GitLab、Gitee 和指定的自建 GitLab 域名。
- 修复长摘要复制截断、异常提交时间导致显示失败及旧查询结果误显示的问题。补充 IDEA 263 的版本控制模块依赖。
