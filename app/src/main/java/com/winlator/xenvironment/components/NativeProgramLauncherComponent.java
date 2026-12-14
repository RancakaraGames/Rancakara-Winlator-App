package com.winlator.xenvironment.components;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.winlator.core.Callback;
import com.winlator.core.EnvVars;
import com.winlator.core.FileUtils;
import com.winlator.core.ProcessHelper;
import com.winlator.core.TarCompressorUtils;
import com.winlator.xenvironment.EnvironmentComponent;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

public class NativeProgramLauncherComponent extends EnvironmentComponent {
    private static final String RUNTIME_URL = "https://github.com/RancakaraGames/Rancakara-Winlator-App/releases/download/chrome-runtime-arm64/chrome-runtime-arm64.tar.zst";
    private static final String CHECKSUM_URL = RUNTIME_URL + ".sha256";

    private final EnvVars envVars = new EnvVars();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private File downloadDirectory;
    private Callback<Integer> terminationCallback;
    private ProgressDialog progressDialog;
    private volatile int pid = -1;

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

        try {
            if (!chrome.isFile()) installRuntime(context, runtimeDir);
            if (!chrome.isFile()) throw new IllegalStateException("Chrome runtime tidak lengkap setelah ekstraksi.");
            launchChrome(context, rootDir, filesDir, chromeDir, chrome, loader);
        }
        catch (Exception e) {
            hideProgress();
            showMessage(context, "Chrome belum dapat dipasang: " + e.getMessage());
            if (terminationCallback != null) terminationCallback.call(-1);
        }
    }

    private void installRuntime(Context context, File runtimeDir) throws Exception {
        File filesDir = context.getFilesDir();
        File archive = new File(filesDir, "chrome-runtime-arm64.tar.zst.part");
        File staging = new File(filesDir, "chrome-runtime-staging");
        showProgress(context);

        String expectedHash = downloadText(CHECKSUM_URL).trim().split("\\s+")[0].toLowerCase();
        if (!expectedHash.matches("[0-9a-f]{64}")) throw new IllegalStateException("Checksum runtime tidak valid.");

        downloadArchive(archive);
        String actualHash = sha256(archive);
        if (!expectedHash.equals(actualHash)) {
            archive.delete();
            throw new IllegalStateException("Verifikasi checksum runtime gagal.");
        }

        FileUtils.delete(staging);
        if (!TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, archive, staging)) {
            archive.delete();
            throw new IllegalStateException("Ekstraksi runtime Chrome gagal.");
        }
        FileUtils.delete(runtimeDir);
        if (!staging.renameTo(runtimeDir)) throw new IllegalStateException("Tidak bisa memasang folder runtime Chrome.");
        archive.delete();
        hideProgress();
    }

    private String downloadText(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)new URL(address).openConnection();
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "Rancakara-Winlator");
        try (InputStream input = connection.getInputStream();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toString("UTF-8");
        }
        finally {
            connection.disconnect();
        }
    }

    private void downloadArchive(File destination) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)new URL(RUNTIME_URL).openConnection();
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(60000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "Rancakara-Winlator");
        try {
            int response = connection.getResponseCode();
            if (response < 200 || response >= 300) throw new IllegalStateException("Server runtime memberi HTTP " + response);
            long total = connection.getContentLengthLong();
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(destination))) {
                byte[] buffer = new byte[1024 * 1024];
                long downloaded = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    downloaded += count;
                    if (total > 0) {
                        final int percent = (int)(downloaded * 100 / total);
                        mainHandler.post(() -> {
                            if (progressDialog != null) progressDialog.setProgress(percent);
                        });
                    }
                }
            }
        }
        finally {
            connection.disconnect();
        }
    }

    private String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[1024 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format("%02x", value & 0xff));
        return result.toString();
    }

    private void launchChrome(Context context, File rootDir, File filesDir, File chromeDir, File chrome, File loader) {
        if (!loader.isFile()) throw new IllegalStateException("Loader ARM64 RootFS tidak ditemukan.");

        File runtimeDir = new File(filesDir, "chrome-runtime");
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
        FileUtils.chmod(xdgRuntimeDir, 0700);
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
        if (pid <= 0) throw new IllegalStateException("Proses Chrome tidak bisa dimulai.");
    }

    private void showProgress(Context context) {
        if (!(context instanceof Activity)) return;
        mainHandler.post(() -> {
            progressDialog = new ProgressDialog(context);
            progressDialog.setTitle("Memasang Chrome");
            progressDialog.setMessage("Mengunduh runtime Chrome ARM64 (sekitar 201 MB)...");
            progressDialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            progressDialog.setIndeterminate(false);
            progressDialog.setMax(100);
            progressDialog.setProgress(0);
            progressDialog.setCancelable(false);
            progressDialog.show();
        });
    }

    private void hideProgress() {
        mainHandler.post(() -> {
            if (progressDialog != null) {
                progressDialog.dismiss();
                progressDialog = null;
            }
        });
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
        hideProgress();
    }
}
