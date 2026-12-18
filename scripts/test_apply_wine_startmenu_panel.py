#!/usr/bin/env python3
"""Regression tests for the Wine Start panel source injector."""
import pathlib
import re
import subprocess
import sys
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
INJECTOR = ROOT / "scripts" / "apply-wine-startmenu-panel.py"


class StartPanelInjectorTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = pathlib.Path(self.temp.name)
        self.patch = self.root / "panel.patch"
        self.source = self.root / "startmenu.c"
        self.patch.write_text(
            "--- a/startmenu.c\n"
            "+++ b/startmenu.c\n"
            "@@ -10,1 +10,5 @@\n"
            "-void do_startmenu(HWND hwnd)\n"
            "+static void helper(void) { }\n"
            "+static void launch(void) { }\n"
            "+/* refresh_start_panel_list scan_start_panel_folder START_PANEL_SEARCH START_PANEL_PIN LBN_SELCHANGE Unpin app GetPrivateProfileStringW WritePrivateProfileStringW */\n"
            "+/* ShellExecuteW(hwnd, L\"open\", L\"explorer.exe\", NULL, NULL, SW_SHOWNORMAL) */\n"
            "+void do_startmenu(HWND hwnd)\n"
            "@@ -11,1 +15,3 @@\n"
            " {\n"
            "+    show_start_panel(hwnd);\n"
            "+    return;\n",
            encoding="utf-8",
        )
        self.source.write_text(
            "void do_startmenu(HWND hwnd)\n{\n    old_menu();\n}\n",
            encoding="utf-8",
        )

    def run_injector(self):
        return subprocess.run(
            [sys.executable, str(INJECTOR), str(self.patch), str(self.source)],
            text=True, capture_output=True, check=False,
        )

    def test_inserts_helpers_and_routes_start_command_once(self):
        result = self.run_injector()
        self.assertEqual(result.returncode, 0, result.stderr)
        source = self.source.read_text(encoding="utf-8")
        self.assertIn("static void helper(void)", source)
        self.assertIn("refresh_start_panel_list", source)
        self.assertIn("void do_startmenu(HWND hwnd)\n{\n    show_start_panel(hwnd);\n    return;", source)
        self.assertEqual(source.count("show_start_panel(hwnd);"), 1)

    def test_refuses_duplicate_injection(self):
        self.assertEqual(self.run_injector().returncode, 0)
        result = self.run_injector()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("already appears to be applied", result.stderr)

    def test_patch_hunk_line_counts_match_content(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8").splitlines()
        hunk_indices = [i for i, line in enumerate(patch) if line.startswith("@@ ")]
        self.assertGreater(len(hunk_indices), 0)

        for position, hunk_index in enumerate(hunk_indices):
            header = patch[hunk_index]
            match = re.search(r"@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@", header)
            self.assertIsNotNone(match, header)
            old_count = new_count = 0
            end = hunk_indices[position + 1] if position + 1 < len(hunk_indices) else len(patch)
            for line in patch[hunk_index + 1:end]:
                if line.startswith(" ") :
                    old_count += 1
                    new_count += 1
                elif line.startswith("+") and not line.startswith("+++"):
                    new_count += 1
                elif line.startswith("-") and not line.startswith("---"):
                    old_count += 1
            self.assertEqual(old_count, int(match.group(2) or 1), header)
            self.assertEqual(new_count, int(match.group(4) or 1), header)

    def test_search_field_handles_escape_down_and_enter(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("start_panel_search_wndproc", patch)
        self.assertIn("GWLP_WNDPROC", patch)
        self.assertIn("wparam == VK_ESCAPE", patch)
        self.assertIn("wparam == VK_DOWN", patch)
        self.assertIn("wparam == VK_UP", patch)
        self.assertIn("count - 1", patch)
        self.assertIn("wparam == VK_RETURN", patch)
        self.assertIn("LB_GETCURSEL, 0, 0) == LB_ERR", patch)
        self.assertIn("LB_SETCURSEL, 0, 0", patch)

    def test_start_panel_entries_are_sorted_and_path_deduplicated(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("if (!lstrcmpiW((*cursor)->path, path)) return;", patch)
        self.assertIn("lstrcmpiW((*cursor)->name, entry->name) < 0", patch)
        self.assertIn("entry->next = *cursor;", patch)

    def test_start_panel_scan_skips_reparse_point_directories(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("FILE_ATTRIBUTE_REPARSE_POINT", patch)
        self.assertIn("if (!(data.dwFileAttributes & FILE_ATTRIBUTE_REPARSE_POINT))", patch)

    def test_home_folder_shortcut_opens_profile_in_wine_explorer(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("START_PANEL_HOME", patch)
        self.assertIn("SHGetSpecialFolderPathW(hwnd, folder, CSIDL_PROFILE, FALSE)", patch)
        self.assertIn('ShellExecuteW(hwnd, L"open", L"explorer.exe", folder, NULL, SW_SHOWNORMAL)', patch)

    def test_pin_toggle_refreshes_button_label_after_selection_restore(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("entry->pinned ? L\"Unpin app\" : L\"Pin app\"", patch)
        self.assertIn("GetDlgItem(start_panel_window, START_PANEL_PIN)", patch)

    def test_pin_button_label_tracks_selected_shortcut_state(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("HIWORD(wparam) == LBN_SELCHANGE", patch)
        self.assertIn('entry ? (entry->pinned ? L"Unpin app" : L"Pin app")', patch)
        self.assertIn("GetDlgItem(hwnd, START_PANEL_PIN)", patch)

    def test_pinned_apps_are_persisted_and_rendered_before_other_apps(self):
        patch = (ROOT / "patches" / "wine-10.10-startmenu-panel.patch").read_text(encoding="utf-8")
        self.assertIn("START_PANEL_PIN", patch)
        self.assertIn("CSIDL_APPDATA", patch)
        self.assertIn("StartPanel.ini", patch)
        self.assertIn('GetPrivateProfileStringW(L"Pinned"', patch)
        self.assertIn('WritePrivateProfileStringW(L"Pinned"', patch)
        self.assertIn("entry->pinned = !entry->pinned;", patch)
        self.assertIn("if ((int)entry->pinned != pass) continue;", patch)
        self.assertIn('DrawTextW(draw->hDC, L"Pinned"', patch)

    def test_keeps_shortcut_display_name_without_trailing_dot(self):
        patch = self.patch.read_text(encoding="utf-8").replace(
            "+static void helper(void) { }",
            "+lstrcpynW(name, filename, min(length - 3, MAX_PATH));",
        )
        self.patch.write_text(patch, encoding="utf-8")
        result = self.run_injector()
        self.assertEqual(result.returncode, 0, result.stderr)
        source = self.source.read_text(encoding="utf-8")
        self.assertIn("lstrcpynW(name, filename, min(length - 3, MAX_PATH));", source)
        self.assertNotIn("min(length - 2, MAX_PATH)", source)


if __name__ == "__main__":
    unittest.main()
