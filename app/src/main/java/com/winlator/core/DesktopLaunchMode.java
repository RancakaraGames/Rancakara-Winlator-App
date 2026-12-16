package com.winlator.core;

/**
 * Resolves whether a Winlator session should show the Wine desktop shell
 * or launch one application without the desktop.
 */
public final class DesktopLaunchMode {
    private DesktopLaunchMode() {}

    public static boolean isApplicationLaunch(boolean hasShortcut, boolean hasExecPath) {
        return hasShortcut || hasExecPath;
    }
}
