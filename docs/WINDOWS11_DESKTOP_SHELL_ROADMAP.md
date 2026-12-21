# Windows 11-style Desktop Shell Roadmap

## Product direction

Rancakara Winlator should open into one familiar desktop session rather than making users manage containers as their primary interface. The visual target is a Windows 11-inspired desktop, not a claim that the runtime is Microsoft Windows.

Keep the existing Wine, Box64, XServer, graphics/audio drivers, input controls, and container implementation. Containers remain isolated runtime profiles in the background. The normal user flow starts with one default container; additional containers are optional.

## Repository workflow

- Keep `main` as the stable/default branch.
- Use only `feature/windows11-desktop-shell` for ongoing Windows 11 desktop-shell work.
- CI workflows for the APK and patched Wine Explorer now trigger only from `feature/windows11-desktop-shell`; the old runtime branch is no longer part of this workstream.
- Do not create another feature branch for routine changes. Remove obsolete remote branches only after confirming they contain no unique commits; branch deletion is an administrative GitHub operation and is not available through the current repository write interface.

## Architecture decision

The desktop and application windows must share the same XServer display and coordinate space. Do not implement the desktop as an Android Activity overlay above the XServer renderer: that would split input, focus, z-order, scaling, and window lifecycle between two unrelated systems.

The current session starts Wine Explorer with `wine explorer /desktop=shell`. The Android `XServerDisplayActivity` already observes XServer window map/unmap/content/geometry events, and the XServer `WindowManager` owns the window tree, focus, and stacking order. Any future shell work must preserve those paths.

## Existing implementation facts

- `XServerDisplayActivity` creates the XServer and registers a `WindowManager.OnWindowModificationListener`.
- The listener already receives map, unmap, content, geometry, and z-order changes.
- `WindowManager` maintains the X11 root window, child windows, focus, and stacking order.
- `GLRenderer` registers as a `WindowManager.OnWindowModificationListener`: it rebuilds the render scene for map/unmap and z-order changes, updates geometry for move/resize, and requests redraws for content updates. New shell UI must reuse this listener/render path rather than add a parallel Android overlay or duplicate window renderer.
- `DesktopHelper` sets XServer focus and forwards focus to WinHandler for application windows.
- `WineThemeManager` writes Wine registry colors and a BMP wallpaper. It does not implement a modern Start menu, taskbar, Explorer, or window manager.
- Wine's current Explorer desktop/taskbar is the existing shell. The vertical desktop icon patch is independent of a modern shell.

## Required behavior

1. Desktop: wallpaper, left-aligned desktop icons, selection, context menu, refresh, and shortcuts.
2. Taskbar: Start, Search, pinned/running apps, active-window indication, system tray, clock, and notifications.
3. Start menu: installed apps, search, pinned items, user/profile actions, and power/session actions.
4. File Explorer: drives, folders, navigation, file operations, and launching supported EXE/MSI files.
5. Window behavior: focus, activation, minimize, restore, maximize, close, move, resize, and Alt+Tab.
6. Settings: display size, input, audio, graphics/runtime settings, and desktop personalization.
7. Container UX: create one default container on first use; make extra containers optional; do not run multiple containers concurrently by default.

## Implementation constraints

- Do not remove or bypass XServer window management, WinHandler, or the existing input pipeline.
- Do not replace Wine/Box64 or graphics/audio drivers as part of the shell redesign.
- Do not delete the existing Wine Explorer shell until a replacement can launch, manage windows, and recover from failures.
- Do not claim Windows 11 compatibility; describe the interface as Windows 11-inspired and retain Wine compatibility caveats.
- Preserve direct EXE/shortcut launch behavior and the existing no-GUI path used for launching a single program.
- Optimize for mid-range Android devices: one active container, bounded background work, and no unnecessary duplicate desktop rendering.

## Delivery gates

### Phase A — shell foundation
- Confirm the current Wine Explorer desktop/taskbar lifecycle and the exact XServer renderer composition order.
- Define a replaceable shell boundary and a safe fallback to the current Wine Explorer desktop.
- Add automated build/static checks without changing the current runtime behavior.

### Phase B — desktop and taskbar
- Implement shell windows as clients inside the existing XServer display, or extend the Wine shell itself.
- Verify pointer/touch hit testing, focus, stacking, and window resize behavior before adding more UI.

### Phase C — Start menu and Explorer
- Add real application enumeration and shortcut launch integration.
- Reuse existing container filesystem paths and launcher code; do not create a second unrelated app registry.

### Phase D — settings and polish
- Add settings, notifications, accessibility/scaling, and optional desktop personalization.
- Test on actual Android hardware before marking runtime behavior complete.

## Current status

### Completed foundation work
- Source inspection confirmed that Wine Explorer is the current desktop/taskbar shell and that the Android app renders XServer windows through the existing renderer.
- Added a dedicated launch-mode helper so a normal session shows the desktop while shortcut/EXE launches retain the no-desktop path.
- Added four unit tests for launch-mode selection.
- The APK workflow now runs `testDebugUnitTest` before assembling the debug APK.
- A baseline debug APK build completed successfully on this branch (workflow run 49895797555). This baseline contains the existing Wine desktop; it is not a completed Windows 11 shell.

### In progress
- Phase B taskbar groundwork is implemented in the Wine 10.10 Explorer source patch: center the Start/running-app button group, leave notification icons on the right, increase taskbar height, use a dark taskbar surface, draw flat dark buttons, and show a blue active-window indicator.
- The centered-taskbar, dark flat-button, and blue active-indicator patch passed Wine Explorer cross-compilation and the dependent Android APK build (workflow runs 49933326713 and 49933326757, commit `cee1db2663625a9e81db37109c5d1681cf12aee2`). The APK workflow also passed `testDebugUnitTest` and `assembleDebug`.
- The Wine Start menu now uses owner-drawn dark rows, a responsive width constrained to the available display, taller touch-friendly rows, application icons resolved from the existing shell PIDLs, a distinct selected state, and subdued disabled text. Its existing shell-folder enumeration and ShellExecute shortcut path remain intact. CI checks these integration points before cross-compiling Wine Explorer. The Start menu also exposes direct File Explorer and Control Panel/Settings launch entries through Wine ShellExecute, without bypassing the existing shell.

### Not yet implemented or verified
- Start-panel shortcut enumeration now sorts entries case-insensitively by display name (path as a stable tie-breaker), skips duplicate paths, and does not recurse into directory reparse points. Regression checks cover these safeguards; Wine Explorer cross-compilation and the dependent APK build both passed on commit `caadf9b966074656c6ab06899fff2a7007abadf6` (workflow runs 50253254152 and 50253254150).
- The Start menu now opens a dedicated in-desktop Wine popup panel with live text filtering over user and common Start Menu `.lnk` shortcuts, touch-height owner-drawn rows, resolved shortcut icons, and File Explorer / Control Panel / Run / Power actions. It also includes a Home folder action that resolves the user's profile with `CSIDL_PROFILE` and opens that directory in Wine Explorer. Keyboard handling includes Enter to launch, Escape to close, and Up/Down from the search field to move selection into the app list. This is still basic keyboard support, not full accessibility; pinned/recommended sections, profile controls, and richer search (including settings/files) remain outstanding.
- The Start-panel pin control now reflects the selected shortcut state (`Pin app` / `Unpin app`) through the list's selection-change notification, avoiding an ambiguous action label. Regression coverage checks this state mapping. The follow-up fix also refreshes the caption immediately after pin/unpin reorders the list. Wine Explorer cross-compilation and the dependent Android debug APK build both passed on commit `788f79eb92f59eaab64b6fcf2ebba57fd3103b31` (workflow runs `50315734295` and `50315734087`). This confirms CI compilation and packaging, not on-device runtime behavior.
- The Active Windows switcher restores minimized windows with Win32 `SW_RESTORE` before the existing `bringToFront` request. Hardware-keyboard `Alt+Tab` opens the switcher; repeated `Alt+Tab` cycles forward and `Shift+Alt+Tab` cycles backward without stacking duplicate dialogs. The dialog supports arrow-key selection, forward/reverse Tab cycling (including Shift+Tab while the dialog owns keyboard focus), Enter/center activation, and Escape dismissal. The dialog requests initial row focus after it is shown, visually emphasizes the selected preview by dimming unselected entries, and automatically scrolls the horizontal preview strip to keep the selected window visible during keyboard cycling. It now also exposes Minimize, Maximize, and Restore actions for the selected window through the existing WinHandler `showWindow` command path; the controls are hidden when no active windows are available. It only consumes Tab key-up, leaving unrelated key releases to normal dialog handling. It reuses the existing WinHandler/XServer path. CI compilation has passed for keyboard navigation, reverse cycling, dialog focus/key-release handling, selected-preview emphasis, and auto-scroll; Wine Explorer cross-compilation and the dependent Android debug APK build passed on commit `c9035a7e18fb8a792bc50784a66a792fec6dd5d9` (workflow run `50515013366`, including launch-mode unit tests, APK assembly, and artifact upload). This confirms CI compilation and packaging, not on-device runtime behavior; physical-device validation remains required; a native-style in-place animated switcher is still outstanding.
- After pinning or unpinning, the restored selection also refreshes the button caption immediately; this prevents a stale `Pin app`/`Unpin app` label after the list is reordered.
- Added a real Start-panel pin/unpin action for discovered shortcuts. Pin state is stored per Wine user under `%APPDATA%\\Rancakara\\StartPanel.ini` using the Win32 profile APIs, restored when the panel is recreated, and pinned shortcuts are sorted ahead of unpinned entries with a visible `Pinned` marker. Python injector regression tests passed, and Wine Explorer 10.10 cross-compilation plus payload packaging passed on workflow run `50313730645`. This confirms source integration and compilation, not on-device runtime behavior.
- The Android APK workflow passed again after repository resolution was hardened: `google()` and `mavenCentral()` are now preferred before Aliyun fallback mirrors. APK workflow run `50281388782` passed all stages, including `testDebugUnitTest`, `assembleDebug`, and artifact upload. This remains an internal engineering checkpoint, not the final APK.
- A live taskbar clock is integrated into the Wine 10.10 taskbar. The injector creates a native in-taskbar clock, refreshes it from Wine local time, and reserves its width between running-app buttons and notification icons. A follow-up correction preserves the enlarged taskbar height from the existing desktop-icons patch; the regression fixture now models that patched source and asserts the height is not reset. Injector tests, application to the real Wine source, Explorer cross-compilation, and payload packaging all passed in Wine Explorer workflow run `50759933952` (Build #128) on commit `42c06cf1d63c7ee24d21e1161b5c5b5c477ee9f0`. Runtime appearance/positioning still requires Android device validation; CI success does not establish on-device behavior.
- File Explorer source audit: the existing Wine 10.10 `winefile.exe` already provides drive enumeration, Shell namespace navigation, directory listing, file launching, copy/move/delete, refresh, and native context-menu integration. The current UI is a legacy dual-pane Win32/MDI interface with a drive toolbar and status bar; it must be modernized in place rather than replaced by a separate Android overlay or a second filesystem implementation. Next implementation work is to reshape this existing client into a touch-friendly single-pane Explorer surface while preserving its ShellExecute, Shell namespace, and file-operation paths.
- A redesigned File Explorer, desktop context menus/selection polish, Settings experience, notification center, and complete window-management polish remain outstanding.
- Full device testing for touch, focus, stacking, resizing, memory use, and GPU load. CI success confirms compilation and unit tests, not runtime behavior on an Android device.
- Final APK packaging and delivery as a completed Windows 11-inspired release. The latest successful APK is an engineering checkpoint, not the final release.

Do not describe the current build as Windows 11-ready until the remaining shell components and Android device validation are complete.
