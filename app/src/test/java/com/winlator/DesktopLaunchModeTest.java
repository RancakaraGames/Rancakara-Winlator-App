package com.winlator;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.winlator.core.DesktopLaunchMode;

import org.junit.Test;

public class DesktopLaunchModeTest {
    @Test
    public void defaultSessionShowsDesktop() {
        assertFalse(DesktopLaunchMode.isApplicationLaunch(false, false));
    }

    @Test
    public void shortcutLaunchHidesDesktop() {
        assertTrue(DesktopLaunchMode.isApplicationLaunch(true, false));
    }

    @Test
    public void executableLaunchHidesDesktop() {
        assertTrue(DesktopLaunchMode.isApplicationLaunch(false, true));
    }

    @Test
    public void shortcutAndExecutableStillCountAsApplicationLaunch() {
        assertTrue(DesktopLaunchMode.isApplicationLaunch(true, true));
    }
}
