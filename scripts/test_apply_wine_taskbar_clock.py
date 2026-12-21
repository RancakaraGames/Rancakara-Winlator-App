#!/usr/bin/env python3
"""Regression tests for the Wine taskbar clock injector."""
import pathlib
import subprocess
import sys
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
INJECTOR = ROOT / "scripts" / "apply-wine-taskbar-clock.py"

FIXTURE = """static WCHAR start_label[50];
/* update the taskbar buttons when something changed */
static void sync_taskbar_buttons(void)
{
    int right = tray_width - nb_displayed * icon_cx;
    LIST_FOR_EACH_ENTRY( win, &taskbar_buttons, struct taskbar_button, entry )
    {
        if (!win->hwnd)  /* start button */
    }
    /* shrink buttons if space is tight */
}
static void do_show_systray(void)
{
    tray_height = max( icon_cy, size.cy );
    start_button_width = size.cx;
    start_button_width = size.cx;
}
static LRESULT WINAPI shell_traywnd_proc( HWND hwnd, UINT msg, WPARAM wparam, LPARAM lparam )
{
    switch (msg)
    {
    case WM_MOVE:
        update_systray_balloon_position();
        break;
    }
}
"""

class TaskbarClockInjectorTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.source = pathlib.Path(self.temp.name) / "systray.c"
        self.source.write_text(FIXTURE, encoding="utf-8")

    def run_injector(self):
        return subprocess.run([sys.executable, str(INJECTOR), str(self.source)],
                              text=True, capture_output=True, check=False)

    def test_injects_clock_and_reserves_tray_space(self):
        result = self.run_injector()
        self.assertEqual(result.returncode, 0, result.stderr)
        source = self.source.read_text(encoding="utf-8")
        for marker in ("TASKBAR_CLOCK_TIMER", "GetLocalTime", "GetTimeFormatW",
                       "TASKBAR_CLOCK_WIDTH", "SetTimer", "SetWindowPos( taskbar_clock",
                       "update_taskbar_clock();"):
            self.assertIn(marker, source)

    def test_refuses_duplicate_injection(self):
        self.assertEqual(self.run_injector().returncode, 0)
        result = self.run_injector()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("already injected", result.stderr)

if __name__ == "__main__":
    unittest.main()
