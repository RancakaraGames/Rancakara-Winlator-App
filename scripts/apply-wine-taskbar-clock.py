#!/usr/bin/env python3
"""Inject a small live clock into the Wine 10.10 taskbar."""
import pathlib
import sys

path = pathlib.Path(sys.argv[1])
source = path.read_text(encoding="utf-8")

def once(old, new, label):
    global source
    if source.count(old) != 1:
        raise SystemExit("Expected exactly one " + label + " anchor")
    source = source.replace(old, new, 1)

if "TASKBAR_CLOCK_TIMER" in source:
    raise SystemExit("Taskbar clock already injected")

once("static WCHAR start_label[50];",
     "static WCHAR start_label[50];\nstatic HWND taskbar_clock;\n#define TASKBAR_CLOCK_TIMER 0x5101\n#define TASKBAR_CLOCK_WIDTH 82",
     "taskbar globals")

once("/* update the taskbar buttons when something changed */",
     """static void update_taskbar_clock(void)
{
    SYSTEMTIME time;
    WCHAR text[32];

    if (!taskbar_clock) return;
    GetLocalTime(&time);
    if (GetTimeFormatW(LOCALE_USER_DEFAULT, TIME_NOSECONDS, &time, NULL,
                       text, ARRAY_SIZE(text)))
        SetWindowTextW(taskbar_clock, text);
}

/* update the taskbar buttons when something changed */""",
     "clock helper")

once("int right = tray_width - nb_displayed * icon_cx;",
     "int right = tray_width - nb_displayed * icon_cx - TASKBAR_CLOCK_WIDTH;",
     "reserved clock width")

once("    LIST_FOR_EACH_ENTRY( win, &taskbar_buttons, struct taskbar_button, entry )\n    {\n        if (!win->hwnd) continue;  /* start button */",
     """    if (taskbar_clock)
        SetWindowPos( taskbar_clock, 0, right, 0, TASKBAR_CLOCK_WIDTH, tray_height,
                      SWP_NOZORDER | SWP_NOACTIVATE | SWP_SHOWWINDOW );

    LIST_FOR_EACH_ENTRY( win, &taskbar_buttons, struct taskbar_button, entry )
    {
        if (!win->hwnd) continue;  /* start button */""",
     "clock placement")

once("    tray_height = max( icon_cy + 12, size.cy + 12 );",
     """    tray_height = max( icon_cy + 12, size.cy + 12 );
    if (!taskbar_clock)
        taskbar_clock = CreateWindowW( L"STATIC", L"", WS_CHILD | WS_VISIBLE | SS_CENTER | SS_CENTERIMAGE,
                                       0, 0, TASKBAR_CLOCK_WIDTH, tray_height, tray_window,
                                       NULL, GetModuleHandleW(NULL), NULL );
    update_taskbar_clock();
    SetTimer( tray_window, TASKBAR_CLOCK_TIMER, 30000, NULL );""",
     "clock creation")

once("    case WM_MOVE:\n        update_systray_balloon_position();\n        break;",
     """    case WM_MOVE:
        update_systray_balloon_position();
        break;

    case WM_TIMER:
        if (wparam == TASKBAR_CLOCK_TIMER)
        {
            update_taskbar_clock();
            return 0;
        }
        break;""",
     "clock timer")

path.write_text(source, encoding="utf-8")
print("Injected taskbar clock and reserved its width before notification icons.")
