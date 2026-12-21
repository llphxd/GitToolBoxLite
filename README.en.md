# <img src="src/main/resources/META-INF/pluginIcon.svg" width="40" alt=""> GitToolBoxLite

[简体中文](README.md) · [Changelog](CHANGELOG.md) · [Release checks](docs/release.md)

See who last changed a line, when they changed it, and what the commit said. Follow earlier edits or check your branch against its upstream without leaving IntelliJ IDEA.

![Inline blame](docs/images/editor.png)

## Install

This unsigned release candidate is for testing. No release has been published.

Version 1.0.0-rc.4 targets IDEA 2026.1–2026.3 (builds 261–263). Enable the bundled Git plugin and configure a local Git executable.

1. Obtain or build `GitToolBoxLite-1.0.0-rc.4.zip`. Keep the ZIP intact.
2. Open **Settings → Plugins → Gear → Install Plugin from Disk**, select the ZIP and follow the IDE prompts.
3. Open a tracked text file in a trusted Git project. Pause on a line to see the author, local date and subject.

## Explore a line

Hover over the annotation for 400 ms to see the message. Copy the author, subject, hash or full commit, view changed files, or open the commit on GitHub, GitLab or Gitee. The preview shows up to 4,096 characters. Copying the full commit reads the complete message and metadata from Git.

![Commit details](docs/images/hover-en.png)

Choose **Line history** or right-click in the editor and select **GitToolBoxLite: Show Current Line History**. Select a commit to see its changes. History follows up to 30 commits using Git blame and `git log -L`. Save edits first. Uncommitted lines have no history, and shallow clones may have incomplete history.

![History](docs/images/history-en.png)

## Customize

Open **Settings → Version Control → GitToolBoxLite**. [View the settings panel](docs/images/settings-en.png).

- Choose Default, Detailed or Relative time. Edit the template directly or click a variable to insert it at the cursor. The default is `{author}, {date_slash} • {message}`. Use `{date}` for hyphenated dates, `{time_ago}` for relative time and `{hash}` for an eight-character ID.
- Set separate colors for the author, time, subject and separators. Lines ending in comments use the editor's comment color.
- Inline blame, hover details and the branch widget can be disabled separately. Unsaved edits hide inline annotations. Saved local edits show an optional uncommitted label.
- The widget displays the branch and counts such as `↑2 ↓1` for two commits ahead and one behind. Optional `Δ3` means three changed files, including untracked files. A dash indicates that counts are unavailable. Click for native Git actions, copy branch, refresh and settings.

## Git access and performance

Automatic fetch is **off by default**. Enable it per trusted project to fetch each mapped repository's origin every 5–240 minutes (default 15). The first fetch waits a full interval. It does not merge changes. Authentication must already be configured. Native Push, Pull and Fetch can contact remotes when invoked. Commit links use the origin URL and open in your browser on request. One exact self-hosted GitLab hostname can be configured without a protocol, path or port. Other display settings apply across projects.

Rapid caret events are coalesced for about 12 ms. Cached results display immediately after that. A cache miss waits 200 ms from the last movement (configurable from 50 to 2,000 ms) before querying Git. There is no speculative preloading. At most two automatic blame jobs run per project. Small files are read in full, larger files in blocks of 64 lines, and files over 512 KiB one line at a time. Above 2 MiB, use **Show Line Blame** manually. The project cache holds up to 2,048 lines for 30 seconds. Repository changes invalidate affected paths.

## Build on macOS

Use the JBR bundled with IDEA. Set `IDEA_HOME` to your IDEA application if it is outside the default location.

- `./scripts/local` runs offline checks including temporary Git repositories.
- `./scripts/dev check buildPlugin verifyPluginStructure` builds the distribution under `build/distributions`. The first Gradle run needs network access.
- `./scripts/check-package` inspects the ZIP and generates its SHA-256 checksum.
- `./scripts/dev runIde` launches a development sandbox. Files opened inside it are real files.

Source code is covered by the [Apache License 2.0](LICENSE). The icon adapts Jason Long's [Git Logo](https://git-scm.com/community/logos) under [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). See [NOTICE](NOTICE).
