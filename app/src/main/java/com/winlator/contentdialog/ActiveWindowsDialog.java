package com.winlator.contentdialog;

import android.graphics.Bitmap;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import com.winlator.R;
import com.winlator.XServerDisplayActivity;
import com.winlator.core.ImageUtils;
import com.winlator.core.UnitUtils;
import com.winlator.renderer.GLRenderer;
import com.winlator.xserver.Drawable;
import com.winlator.xserver.Window;
import com.winlator.xserver.XLock;
import com.winlator.xserver.XServer;
import com.winlator.winhandler.WinHandler;

import java.util.ArrayList;

public class ActiveWindowsDialog extends ContentDialog {
    private static final int SW_MINIMIZE = 6;
    private static final int SW_MAXIMIZE = 3;
    private final XServerDisplayActivity activity;
    private final ArrayList<View> windowItems = new ArrayList<>();
    private final ArrayList<Window> windowEntries = new ArrayList<>();
    private HorizontalScrollView windowScrollView;
    private int selectedWindowIndex = -1;

    public ActiveWindowsDialog(XServerDisplayActivity activity) {
        super(activity, R.layout.active_windows_dialog);
        this.activity = activity;
        setCancelable(false);
        setTitle(R.string.active_windows);
        setIcon(R.drawable.icon_active_windows);
        windowScrollView = findViewById(R.id.HSVWindowList);

        setOnKeyListener((dialog, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                return keyCode == KeyEvent.KEYCODE_TAB;
            }
            if (keyCode == KeyEvent.KEYCODE_TAB) {
                selectWindow(selectedWindowIndex + (event.isShiftPressed() ? -1 : 1));
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                selectWindow(selectedWindowIndex + 1);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                selectWindow(selectedWindowIndex - 1);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                activateSelectedWindow();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_BACK) {
                dismiss();
                return true;
            }
            return false;
        });

        Button showDesktopButton = findViewById(R.id.BTCancel);
        showDesktopButton.setVisibility(View.VISIBLE);
        showDesktopButton.setText(R.string.show_desktop);
        showDesktopButton.setOnClickListener((v) -> {
            activity.getWinHandler().showDesktop();
            dismiss();
        });

        ArrayList<Window> windows = collectActiveWindows();
        loadWindowViews(windows);
        View windowActions = findViewById(R.id.LLWindowActions);
        windowActions.setVisibility(windowItems.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.BTMinimizeWindow).setOnClickListener(v -> applyWindowCommand(SW_MINIMIZE));
        findViewById(R.id.BTMaximizeWindow).setOnClickListener(v -> applyWindowCommand(SW_MAXIMIZE));
        findViewById(R.id.BTRestoreWindow).setOnClickListener(v -> applyWindowCommand(WinHandler.SW_RESTORE));
        if (!windowItems.isEmpty()) selectWindow(0);
        setOnShowListener(dialog -> {
            if (selectedWindowIndex >= 0 && selectedWindowIndex < windowItems.size()) {
                windowItems.get(selectedWindowIndex).requestFocus();
            }
        });
    }

    private void loadWindowViews(ArrayList<Window> windows) {
        if (windows.isEmpty()) {
            findViewById(R.id.TVEmptyText).setVisibility(View.VISIBLE);
            return;
        }

        XServer xServer = activity.getXServer();
        LinearLayout llWindowList = findViewById(R.id.LLWindowList);
        llWindowList.removeAllViews();
        GLRenderer renderer = xServer.getRenderer();

        LayoutInflater inflater = LayoutInflater.from(activity);
        float iconSize = UnitUtils.dpToPx(24);
        int imageHeight = (int)UnitUtils.dpToPx(116);

        for (int i = windows.size()-1; i >= 0; i--) {
            final Window window = windows.get(i);
            Window parent = window.getParent();
            View itemView = inflater.inflate(R.layout.active_window_list_item, llWindowList, false);
            ImageView ivIcon = itemView.findViewById(R.id.IVIcon);
            final ImageView ivWindow = itemView.findViewById(R.id.IVWindow);
            TextView tvName = itemView.findViewById(R.id.TVName);

            String title = window.getName();
            if (title.isEmpty()) title = parent.getName();
            tvName.setText(title);

            Bitmap icon = xServer.pixmapManager.getWindowIcon(window);
            if (icon == null) icon = xServer.pixmapManager.getWindowIcon(parent);

            ivIcon.setImageResource(R.drawable.taskmgr_process);
            if (icon != null) ivIcon.setImageBitmap(icon);

            if (!window.isIconic()) {
                Drawable content = window.getContent();
                int[] scaledSize = ImageUtils.getScaledSize(content.width, content.height, 0, imageHeight);
                tvName.setMaxWidth((int)(scaledSize[0] - iconSize));
                ivWindow.setLayoutParams(new FrameLayout.LayoutParams(scaledSize[0], scaledSize[1]));

                renderer.takeWindowScreenshot(content, (bitmap) -> ivWindow.post(() -> ivWindow.setImageBitmap(bitmap)));
            }
            else {
                itemView.findViewById(R.id.IVHidden).setVisibility(View.VISIBLE);
                itemView.findViewById(R.id.IVDashedFrame).setVisibility(View.VISIBLE);
                tvName.setMaxWidth((int)(imageHeight - iconSize));
                ivWindow.setLayoutParams(new FrameLayout.LayoutParams(imageHeight, imageHeight));
            }

            itemView.setFocusable(true);
            itemView.setFocusableInTouchMode(true);
            itemView.setOnClickListener((v) -> {
                selectedWindowIndex = windowItems.indexOf(v);
                activateWindow(window);
            });
            windowItems.add(itemView);
            windowEntries.add(window);
            llWindowList.addView(itemView);
        }
    }

    private void selectWindow(int index) {
        if (windowItems.isEmpty()) return;
        selectedWindowIndex = (index % windowItems.size() + windowItems.size()) % windowItems.size();
        View selected = windowItems.get(selectedWindowIndex);
        selected.requestFocus();
        if (windowScrollView != null) {
            selected.post(() -> {
                int itemLeft = selected.getLeft();
                int itemRight = selected.getRight();
                int visibleLeft = windowScrollView.getScrollX();
                int visibleRight = visibleLeft + windowScrollView.getWidth();
                if (itemLeft < visibleLeft) windowScrollView.smoothScrollTo(itemLeft, 0);
                else if (itemRight > visibleRight) windowScrollView.smoothScrollTo(itemRight - windowScrollView.getWidth(), 0);
            });
        }
        for (int i = 0; i < windowItems.size(); i++) {
            windowItems.get(i).setAlpha(i == selectedWindowIndex ? 1.0f : 0.58f);
        }
    }

    public void cycleSelection(boolean reverse) {
        selectWindow(selectedWindowIndex + (reverse ? -1 : 1));
    }

    private void applyWindowCommand(int command) {
        if (selectedWindowIndex < 0 || selectedWindowIndex >= windowEntries.size()) return;
        Window window = windowEntries.get(selectedWindowIndex);
        long handle = window.getHandle();
        if (handle == 0) return;
        activity.getWinHandler().showWindow(handle, command);
        if (command != SW_MINIMIZE) {
            activity.getWinHandler().bringToFront(window.getClassName(), handle);
        }
        dismiss();
    }

    private void activateSelectedWindow() {
        if (selectedWindowIndex < 0 || selectedWindowIndex >= windowEntries.size()) return;
        activateWindow(windowEntries.get(selectedWindowIndex));
    }

    private void activateWindow(Window window) {
        long handle = window.getHandle();
        if (window.isIconic() && handle != 0) {
            activity.getWinHandler().showWindow(handle, WinHandler.SW_RESTORE);
        }
        activity.getWinHandler().bringToFront(window.getClassName(), handle);
        dismiss();
    }

    private void collectActiveWindows(Window window, ArrayList<Window> result) {
        if (!window.isRenderable()) return;

        XServer xServer = activity.getXServer();
        if ((window != xServer.windowManager.rootWindow && !window.isDesktopWindow() && !window.getName().isEmpty()) || window.isSurface()) {
            result.add(window);
        }

        for (Window child : window.getChildren()) {
            collectActiveWindows(child, result);
        }
    }

    private ArrayList<Window> collectActiveWindows() {
        XServer xServer = activity.getXServer();
        ArrayList<Window> result = new ArrayList<>();

        try (XLock lock = xServer.lock(XServer.Lockable.WINDOW_MANAGER, XServer.Lockable.DRAWABLE_MANAGER)) {
            collectActiveWindows(xServer.windowManager.rootWindow, result);
        }

        return result;
    }
}
