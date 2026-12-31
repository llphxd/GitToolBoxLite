# Contributing to GitToolBoxLite

English · [简体中文](CONTRIBUTING.zh-CN.md) · [Project overview](README.md)

Start from the latest `main` and create a short-lived branch such as `fix/hover-delay` or `feat/line-history`. Keep each pull request focused on one issue. Write commit messages, PR titles and descriptions in English. Explain how to reproduce the problem and how you verified the change.

1. On macOS, run `./scripts/local` to test Git operations in a temporary repository.
2. Run `./scripts/dev check buildPlugin verifyPluginStructure`, then `./scripts/check-package`.
3. Open a pull request against `main`. Wait for the `plugin` check to pass and resolve review comments before using **Squash and merge**.

Keep signing keys, tokens, local paths and test repositories out of commits. CI produces test artifacts only. Signing, tagging and publishing are separate steps.
