package com.winlator.xenvironment.components;

import android.app.Activity;
import android.content.Context;
import android.widget.Toast;

import com.winlator.core.Callback;
import com.winlator.core.EnvVars;
import com.winlator.core.ProcessHelper;
import com.winlator.xenvironment.EnvironmentComponent;

import java.io.File;

public class NativeProgramLauncherComponent extends EnvironmentComponent {
    private final EnvVars envVars = new EnvVars();
    private File downloadDirectory;
    private Callback<Integer> terminationCallback;
    private int pid = -1;

    public void setEnvVars(EnvVars values) {
        envVars.putAll(values);
    }

    public void setDownloadDirectory(File directory) {
        downloadDirectory = directory;
    }

    public void setTerminationCallback(Callback<Integer> callback) {
        terminationCallback = callback;
    }

    @Override
    public void start() {
        Context context = environment.getContext();
        File filesDir = context.getFilesDir();
        File rootDir = environment.getRootFS().getRootDir();
        File runtimeDir = new File(filesDir, "chrome-runtime");
        File chromeDir = new File(runtimeDir, "opt/google/chrome");
        File chrome = new File(chromeDir, "chrome");
        File loader = new File(rootDir, "lib/ld-linux-aarch64.so.1");
        if (!loader.isFile()) loader = new File(rootDir, "usr/lib/ld-linux-aarch64.so.1");

        if (!chrome.isFile() || !loader.isFile()) {
            showMessage(context, "Runtime Chrome belum terpasang. Paket Chrome ARM64 perlu dipasang terlebih dahulu.");
            if (terminationCallback != null) terminationCallback.call(-1);
            return;
        }

        File runtimeLibDir = new File(runtimeDir, "usr/lib");
        File rootLibDir = new File(rootDir, "usr/lib");
        File rootSystemLibDir = new File(rootDir, "lib");
        File profileDir = new File(filesDir, "chrome-profile");
        File xdgRuntimeDir = new File(filesDir, "chrome-xdg-runtime");
        File homeDir = new File(rootDir, "home/xuser");
        File tmpDir = new File(rootDir, "tmp");
        if (downloadDirectory == null) downloadDirectory = new File(homeDir, "Downloads");
        profileDir.mkdirs();
        xdgRuntimeDir.mkdirs();
        downloadDirectory.mkdirs();
        tmpDir.mkdirs();

        String libraryPath = chromeDir.getPath()+":"+runtimeLibDir.getPath()+":"+rootLibDir.getPath()+":"+rootSystemLibDir.getPath();
        envVars.put("HOME", homeDir.getPath());
        envVars.put("USER", "xuser");
        envVars.put("TMPDIR", tmpDir.getPath());
        envVars.put("XDG_RUNTIME_DIR", xdgRuntimeDir.getPath());
        envVars.put("DISPLAY", "unix:"+new File(rootDir, "tmp/.X11-unix/X0").getPath());
        envVars.put("LD_LIBRARY_PATH", libraryPath);
        envVars.put("FONTCONFIG_PATH", new File(rootDir, "etc/fonts").getPath());

        String command = loader.getPath()+" --library-path "+libraryPath+" "+chrome.getPath()
            +" --no-sandbox --disable-gpu --disable-dev-shm-usage --ozone-platform=x11"
            +" --no-first-run --no-default-browser-check"
            +" --user-data-dir="+profileDir.getPath()
            +" --download-default-directory="+downloadDirectory.getPath();

        pid = ProcessHelper.exec(command, envVars, chromeDir, terminationCallback);
        if (pid <= 0) {
            showMessage(context, "Chrome gagal dijalankan. Periksa runtime dan log Winlator.");
            if (terminationCallback != null) terminationCallback.call(-1);
        }
    }

    private void showMessage(Context context, String message) {
        if (context instanceof Activity) {
            ((Activity)context).runOnUiThread(() -> Toast.makeText(context, message, Toast.LENGTH_LONG).show());
        }
        else Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void stop() {
        if (pid > 0) ProcessHelper.killProcess(pid);
        pid = -1;
    }
}
