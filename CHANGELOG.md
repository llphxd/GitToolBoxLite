# GitToolBoxLite

## 1.0.0-rc.4

- 合并连续换行事件，优先显示缓存结果。未命中时沿用原有查询延迟，不预加载。
- Coalesce caret changes and show cached blame early. Cache misses retain the configured delay without preloading.

## 1.0.0-rc.3

- 移除「精简」预设和短哈希开关，保留已有模板。选择「详细」或插入 `{hash}` 可显示短哈希。
- Removed the Compact preset and hash checkbox. Existing formats are preserved. Use Detailed or insert `{hash}`.

## 1.0.0-rc.2

- 默认模板可直接编辑。点击「默认」会填回完整内容。保留已有自定义模板和行尾提示延迟。
- Edit the default template in place or restore its full text with Default. Existing custom formats and blame delays are preserved.

## 1.0.0-rc.1

### 简体中文

- 行尾显示提交作者、日期和摘要。支持四种预设、六个变量、分段配色和注释行配色。
- 悬停查看提交详情，复制作者、摘要、完整哈希或完整提交信息。可追溯当前行最近 30 次相关提交。
- 在状态栏查看分支同步情况，按需开启未提交文件计数和项目级自动 Fetch。
- 支持 GitHub、GitLab、Gitee 和指定的自建 GitLab 域名。
- 修复长摘要复制截断、异常提交时间导致显示失败及旧查询结果误显示的问题。补充 IDEA 263 的版本控制模块依赖。

### English

- Inline blame with four presets, six variables, field colors and comment-aware styling.
- Hover details, copy actions and history for up to 30 commits affecting the current line.
- Branch divergence, optional changed-file counts and project-specific automatic fetch.
- Commit links for GitHub, GitLab, Gitee and a configured self-hosted GitLab hostname.
- Fixed truncated subject copies, invalid timestamp handling and stale manual query results. Declared the separate VCS dependency for IDEA 263.
