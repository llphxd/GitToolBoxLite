# <img src="src/main/resources/META-INF/pluginIcon.svg" width="40" alt=""> GitToolBoxLite

English · [简体中文](README.zh-CN.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Release checks (Chinese)](docs/release.md)

See who last changed a line, when they changed it, and what the commit said. Follow earlier edits or check your branch against its upstream without leaving IntelliJ IDEA.

![Inline blame](docs/images/editor.png)

## Install

Version 1.0.1 supports IntelliJ IDEA 2025.2–2026.3 (builds 252–263). Version 1.0.0 requires IDEA 2026.1–2026.3. Enable the bundled Git plugin and configure a local Git executable.

Download the ZIP and its matching SHA-256 checksum from [GitHub Releases](https://github.com/llphxd/GitToolBoxLite/releases/latest). Check the release version before installing. IDEA may warn you when installing an unsigned ZIP.

1. Keep the downloaded ZIP intact. For a local build, use `build/distributions/GitToolBoxLite-1.0.1.zip`.
2. Open **Settings → Plugins → Gear → Install Plugin from Disk**, select the ZIP and follow the IDE prompts.
3. Open a tracked text file in a trusted Git project. Pause on a line to see the author, local date and subject.

## Get updates in IDEA

In **Settings → Plugins → ⚙ → Manage Plugin Repositories**, add this URL once:

```text
https://github.com/llphxd/GitToolBoxLite/releases/latest/download/updatePlugins.xml
```

If you installed from disk, go to **Installed → GitToolBoxLite → Additional Info → Updates from** and select this repository if prompted. IDEA checks for compatible stable releases through its plugin updater. You can also keep installing ZIPs manually.

## Explore a line

The English submenu appears directly below Git. Link actions use the GitHub icon for GitHub repositories. Right-click **GitToolBoxLite → Show Blame Details** or press `Alt+Shift+B` (`⌥⇧B` on macOS). Clicking the status bar Blame label also opens the card. It shows the file and line, author, email, timestamp and up to 4,096 characters of the commit message. Jump to the Git log, inspect affected files or copy the full revision. Use **…** to copy the author, subject or full commit.

![Editor menu](docs/images/menu-en.png)
![Commit details](docs/images/card-en.png)

Open or copy links to the repository, file at HEAD, latest file commit or line commit. Local commits must be pushed before they are available online. Issue links use configured HTTPS issue navigation rules or a reference such as `#42` in the commit message. Both ignore references inside URLs.

Choose **GitToolBoxLite → Show Line History**. Select a commit to see its changes. History follows up to 30 commits using Git blame and `git log -L`. Save edits first. Uncommitted lines have no history, and shallow clones may have incomplete history.

![History](docs/images/history-en.png)

## Customize

Open **Settings → Version Control → GitToolBoxLite**. [View the settings panel](docs/images/settings-en.png).

- Choose Default, Detailed or Relative time. Edit the template directly or click a variable to insert it at the cursor. The default is `{author}, {date_slash} • {message}`. Use `{date}` for hyphenated dates, `{time_ago}` for relative time and `{hash}` for an eight-character ID.
- Set separate colors for the author, time, subject and separators. Committed comment-only lines use the editor's comment color. Uncommitted lines use the subject color. Code with trailing comments keeps its regular colors.
- Inline blame, sync status and status bar blame are independently enabled by default. Both blame views share one lookup. For unsaved edits, inline blame passes the current document to local `git blame --contents -` via stdin without saving. Changed lines show `Uncommitted changes`.
- The sync widget shows the branch in its tooltip and counts such as `2↑ 1↓` for two commits ahead and one behind. Optional `3 Δ / up-to-date` means three changed files, including untracked files. A dash indicates that counts are unavailable. Click for native Git actions, copy branch, refresh and settings.

![Up to date](docs/images/status-synced.png)

![Diverged](docs/images/status-diverged.png)

![Git status menu](docs/images/status-en.png)

## Git access and performance

Click **Configure Git Auto-Fetch ↗** to open **Version Control → Git** and enable **Fetch remote changes automatically** if needed. The plugin no longer schedules fetches or migrates previous settings into the IDE. Native Push, Pull and Fetch can contact remotes when invoked. Commit links use the origin URL and open in your browser on request. One exact self-hosted GitLab hostname can be configured without a protocol, path or port. Other display settings apply across projects.

Rapid caret events are coalesced for about 12 ms. Cached results display immediately after that. A cache miss waits 200 ms from the last movement before querying Git. While typing on the same line, the plugin waits for a 500 ms pause before querying the edited document. There is no speculative preloading. At most two automatic blame jobs run per project. Small files are read in full, larger files in blocks of 64 lines, and files over 512 KiB one line at a time. Above 2 MiB, use **Show Blame Details** manually. The project cache holds up to 2,048 lines for 30 seconds. Repository changes invalidate affected paths.

## Build on macOS

Use the JBR bundled with IDEA. Set `IDEA_HOME` to your IDEA application if it is outside the default location.

- `./scripts/local` runs offline checks including temporary Git repositories.
- `./scripts/dev check buildPlugin verifyPluginStructure` builds the distribution under `build/distributions`. The first Gradle run needs network access.
- `./scripts/check-package` inspects the ZIP and generates its SHA-256 checksum.
- `./scripts/dev runIde` launches a development sandbox. Files opened inside it are real files.

Source code is covered by the [Apache License 2.0](LICENSE). The icon adapts Jason Long's [Git Logo](https://git-scm.com/community/logos) under [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). See [NOTICE](NOTICE).
