#!/usr/bin/env python3
"""Apply the searchable Start panel to the exact Wine 10.10 startmenu source."""
import pathlib
import sys

patch_path = pathlib.Path(sys.argv[1])
source_path = pathlib.Path(sys.argv[2])
patch_lines = patch_path.read_text(encoding="utf-8").splitlines()
hunks = [i for i, line in enumerate(patch_lines) if line.startswith("@@ ")]
if len(hunks) < 2:
    raise SystemExit("Start panel source patch is missing its insertion hunk")

added = []
for line in patch_lines[hunks[0] + 1:hunks[1]]:
    if line.startswith("+++") or line.startswith("---"):
        continue
    if line.startswith("+"):
        added.append(line[1:])
    elif line.startswith("-") or line.startswith("\\"):
        continue
    else:
        raise SystemExit("Unexpected context in Start panel source block: " + line)

if not added or added[-1].strip() != "void do_startmenu(HWND hwnd)":
    raise SystemExit("Start panel helper block does not end at do_startmenu()")
added.pop()
helper = "\n".join(added).rstrip() + "\n\n"

source = source_path.read_text(encoding="utf-8")
anchor = "void do_startmenu(HWND hwnd)\n{"
if source.count(anchor) != 1:
    raise SystemExit("Expected exactly one Wine do_startmenu() anchor; source may have changed")
if "show_start_panel(hwnd);" in source:
    raise SystemExit("Start panel already appears to be applied; refusing duplicate insertion")
source = source.replace(anchor, helper + anchor + "\n    show_start_panel(hwnd);\n    return;", 1)
required = ("show_start_panel(hwnd);", "refresh_start_panel_list", "scan_start_panel_folder",
            "START_PANEL_SEARCH", "START_PANEL_PIN", "LBN_SELCHANGE", "Unpin app", "GetPrivateProfileStringW", "WritePrivateProfileStringW", "ShellExecuteW(hwnd, L\"open\", L\"explorer.exe\"")
for marker in required:
    if marker not in source:
        raise SystemExit("Start panel validation failed; missing " + marker)
source_path.write_text(source, encoding="utf-8")
print("Applied searchable Start panel: helper block inserted and do_startmenu routed.")
