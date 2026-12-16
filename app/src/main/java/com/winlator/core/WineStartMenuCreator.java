package com.winlator.core;

import android.content.Context;

import com.winlator.container.Container;
import com.winlator.win32.MSLink;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

public abstract class WineStartMenuCreator {
    private static int parseShowCommand(String value) {
        if (value.equals("SW_SHOWMAXIMIZED")) {
            return MSLink.SW_SHOWMAXIMIZED;
        }
        else if (value.equals("SW_SHOWMINNOACTIVE")) {
            return MSLink.SW_SHOWMINNOACTIVE;
        }
        else return MSLink.SW_SHOWNORMAL;
    }

    private static void createMenuEntry(JSONObject item, File currentDir) throws JSONException {
        if (item.has("children")) {
            currentDir = new File(currentDir, item.getString("name"));
            currentDir.mkdirs();

            JSONArray children = item.getJSONArray("children");
            for (int i = 0; i < children.length(); i++) createMenuEntry(children.getJSONObject(i), currentDir);
        }
        else {
            File outputFile = new File(currentDir, item.getString("name")+".lnk");
            MSLink.LinkInfo linkInfo = new MSLink.LinkInfo();
            linkInfo.targetPath = item.getString("path");
            linkInfo.arguments = item.optString("cmdArgs");
            linkInfo.iconLocation = item.optString("iconLocation", linkInfo.targetPath);
            linkInfo.iconIndex = item.optInt("iconIndex", 0);
            if (item.has("showCommand")) linkInfo.showCommand = parseShowCommand(item.getString("showCommand"));
            MSLink.createFile(linkInfo, outputFile);
        }
    }

    private static void removeMenuEntry(JSONObject item, File currentDir) throws JSONException {
        if (item.has("children")) {
            currentDir = new File(currentDir, item.getString("name"));

            JSONArray children = item.getJSONArray("children");
            for (int i = 0; i < children.length(); i++) removeMenuEntry(children.getJSONObject(i), currentDir);

            if (FileUtils.isEmpty(currentDir)) currentDir.delete();
        }
        else (new File(currentDir, item.getString("name")+".lnk")).delete();
    }

    private static void removeOldMenu(File containerStartMenuFile, File startMenuDir) {
        if (!containerStartMenuFile.isFile()) return;
        try {
            JSONArray data = new JSONArray(FileUtils.readString(containerStartMenuFile));
            for (int i = 0; i < data.length(); i++) removeMenuEntry(data.getJSONObject(i), startMenuDir);
        }
        catch (JSONException e) {
            containerStartMenuFile.delete();
        }
    }

    private static void removeLegacyDuplicateDesktopEntries(File desktopDir) {
        // These names were created separately even though equivalent Start Menu
        // shortcuts are synchronized onto the desktop.
        String[] duplicates = {
            "File Explorer.lnk",
            "Computer.lnk",
            "7-Zip File Manager.lnk",
            "Control Panel.lnk",
            "Display Settings.lnk",
            "Programs and Features.lnk",
            "Chrome.lnk",
            "Google Chrome.lnk"
        };
        for (String name : duplicates) new File(desktopDir, name).delete();
    }

    private static void copyShortcut(File source, File destination) {
        if (destination.isFile()) return;
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory()) parent.mkdirs();

        try (FileInputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        }
        catch (IOException e) {
            destination.delete();
        }
    }

    private static boolean isChromeShortcut(String name) {
        String lowerName = name.toLowerCase();
        return lowerName.endsWith(".lnk") && lowerName.contains("chrome");
    }

    private static void removeChromeShortcuts(File directory) {
        File[] entries = directory.listFiles();
        if (entries == null) return;

        for (File entry : entries) {
            if (entry.isDirectory()) {
                removeChromeShortcuts(entry);
                if (FileUtils.isEmpty(entry)) entry.delete();
            }
            else if (entry.isFile() && isChromeShortcut(entry.getName())) {
                entry.delete();
            }
        }
    }

    private static boolean isStartMenuOnlyShortcut(String name) {
        return name.equalsIgnoreCase("File Explorer.lnk") ||
               name.equalsIgnoreCase("Control Panel.lnk") ||
               name.equalsIgnoreCase("Display Settings.lnk") ||
               name.equalsIgnoreCase("Programs and Features.lnk") ||
               isChromeShortcut(name);
    }

    private static void syncStartMenuShortcuts(File sourceDir, File desktopDir, String prefix) {
        File[] entries = sourceDir.listFiles();
        if (entries == null) return;

        for (File entry : entries) {
            if (entry.isDirectory()) {
                String childPrefix = prefix.isEmpty() ? entry.getName()+" - " : prefix+entry.getName()+" - ";
                syncStartMenuShortcuts(entry, desktopDir, childPrefix);
            }
            else if (entry.isFile() && entry.getName().toLowerCase().endsWith(".lnk") && !isStartMenuOnlyShortcut(entry.getName())) {
                copyShortcut(entry, new File(desktopDir, prefix+entry.getName()));
            }
        }
    }

    public static void syncInstalledAppShortcuts(Container container) {
        File desktopDir = new File(container.getUserDir(), "Desktop");
        File commonPrograms = new File(container.getStartMenuDir(), "Programs");
        File userPrograms = new File(container.getUserDir(), "Start Menu/Programs");

        if (commonPrograms.isDirectory()) syncStartMenuShortcuts(commonPrograms, desktopDir, "");
        if (userPrograms.isDirectory()) syncStartMenuShortcuts(userPrograms, desktopDir, "");

        // Chrome is launched from inside the Wine desktop, not through shortcuts.
        removeChromeShortcuts(commonPrograms);
        removeChromeShortcuts(userPrograms);
        removeChromeShortcuts(desktopDir);
    }

    public static void create(Context context, Container container) {
        File startMenuDir = container.getStartMenuDir();
        File desktopDir = new File(container.getUserDir(), "Desktop");
        desktopDir.mkdirs();
        File containerStartMenuFile = new File(container.getRootDir(), ".startmenu");
        removeOldMenu(containerStartMenuFile, startMenuDir);
        removeLegacyDuplicateDesktopEntries(desktopDir);

        try {
            JSONArray data = new JSONArray(FileUtils.readString(context, "wine_startmenu.json"));
            FileUtils.writeString(containerStartMenuFile, data.toString());
            for (int i = 0; i < data.length(); i++) createMenuEntry(data.getJSONObject(i), startMenuDir);
            syncInstalledAppShortcuts(container);
        }
        catch (JSONException e) {}
    }
}
