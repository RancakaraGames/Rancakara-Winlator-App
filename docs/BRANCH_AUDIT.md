# Branch Audit

Last reviewed: 2026-12-17

This repository uses one stable branch and one active development branch. GitHub does not support native labels on branch refs, so the status below is the repository's authoritative branch marker.

| Branch | Status | Decision | Code review |
|---|---|---|---|
| `main` | **STABLE — KEEP** | Retain as the stable baseline. | Baseline branch; do not use for ongoing shell experiments. |
| `feature/windows11-desktop-shell` | **ACTIVE — KEEP** | Only branch for ongoing Windows 11 shell work. | Contains the newer launch-mode helper, tests, current Wine Explorer patch, shortcut synchronization improvements, and active build workflows. |
| `feature/arm64-linux-app-runtime` | **NOT USED — SUPERSEDED** | Do not develop here; its work is already an ancestor of the active branch. | Comparison shows the active branch is 20 commits ahead and has no commits unique to this branch. Its runtime/launcher and build-workflow work is retained in the active branch. |
| `fix/wine-explorer-vertical-safe` | **NOT USED — SUPERSEDED** | Do not develop here. | Its vertical-launcher and runtime work is already represented in the active branch. Its four branch-only changes are older workflow variants that still trigger the former ARM64 branch, so they should not be copied back. |
| `rancakara-desktop-shell` | **NOT USED — SUPERSEDED** | Do not develop here. | Its older Start Menu/Desktop shortcut implementation is superseded by the active branch. The active branch adds safer duplicate cleanup, recursive Chrome shortcut cleanup, and installed-app shortcut synchronization; no unique code from this branch is currently needed. |

## Reusable foundation confirmed

- The existing Wine/XServer window stack is the correct integration point for a desktop shell; preserve Wine, Box64, XServer, graphics/audio drivers, and the current container model.
- `DesktopLaunchMode` and its unit tests preserve the distinction between the normal desktop session and direct/no-GUI app launches.
- `WineStartMenuCreator` is a useful compatibility layer for generating Wine `.lnk` shortcuts. Its current active-branch implementation also synchronizes installed application shortcuts to the desktop while filtering duplicate/Chrome entries.
- `patches/wine-10.10-desktop-icons-vertical.patch` is the current Wine Explorer customization base for vertical desktop icons and the centered/dark taskbar. Keep validating this patch against the pinned Wine source before adding larger shell features.

## Rules going forward

1. Make all ongoing shell changes on `feature/windows11-desktop-shell`.
2. Keep `main` as the stable baseline.
3. Do not copy old branch code unless a specific missing behavior is identified and reviewed against the active implementation.
4. The three branches marked **NOT USED** are not deleted by this audit. Branch deletion is a separate GitHub ref operation and is not exposed by the current connected write interface.
