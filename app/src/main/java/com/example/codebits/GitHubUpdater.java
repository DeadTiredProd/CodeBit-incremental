package com.example.codebits;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Updates the game from the latest GitHub Release of REPO.
 *
 * Flow: ask GitHub for the latest release -> skip if the installed app is already newer ->
 * download the .apk attached to that release -> hand it to Android's package installer.
 * Android still shows its own install confirmation, and the APK must be signed with the same key
 * as the installed app, otherwise Android refuses the update.
 */
final class GitHubUpdater {

    static final String REPO = "DeadTiredProd/CodeBit-incremental";
    private static final String LATEST_RELEASE_URL = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String APK_TYPE = "application/vnd.android.package-archive";

    /** Receives short status messages. Always called on the main thread. */
    interface Listener {
        void onStatus(String text);
    }

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean busy = false;

    GitHubUpdater(Context context) {
        appContext = context.getApplicationContext();
    }

    boolean isBusy() {
        return busy;
    }

    /** Receives the tag of a newer release, or null when the app is current or the check failed. */
    interface UpdateCheck {
        void onResult(String newerTag);
    }

    /**
     * Checks GitHub once in the background. It never downloads or installs anything by itself;
     * the caller decides whether to ask the player.
     */
    void checkForNewerRelease(UpdateCheck callback) {
        new Thread(() -> {
            String found = null;
            try {
                JSONObject release = fetchLatestRelease();
                if (release != null && findApkUrl(release) != null) {
                    long publishedMillis = parseIsoTime(release.optString("published_at", ""));
                    if (publishedMillis > 0 && publishedMillis > installedUpdateTime()) {
                        found = release.optString("tag_name", "?");
                    }
                }
            } catch (Exception e) {
                // Offline or GitHub unreachable: stay quiet, the check runs again next time the game opens
            }
            String result = found;
            mainHandler.post(() -> callback.onResult(result));
        }, "github-check").start();
    }

    /** Returns the download URL of the first .apk asset in a release, or null. */
    private static String findApkUrl(JSONObject release) {
        JSONArray assets = release.optJSONArray("assets");
        if (assets == null) return null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset != null && asset.optString("name", "").toLowerCase(Locale.US).endsWith(".apk")) {
                return asset.optString("browser_download_url", null);
            }
        }
        return null;
    }

    /** Runs the whole check, download and install flow on a background thread. */
    void start(Listener listener) {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            try {
                run(listener);
            } catch (Exception e) {
                report(listener, "Update failed: " + e.getClass().getSimpleName());
            } finally {
                busy = false;
            }
        }, "github-update").start();
    }

    private void run(Listener listener) throws Exception {
        report(listener, "Checking GitHub...");
        JSONObject release = fetchLatestRelease();
        if (release == null) {
            report(listener, "No GitHub release found yet");
            return;
        }

        String tag = release.optString("tag_name", "?");
        long publishedMillis = parseIsoTime(release.optString("published_at", ""));
        if (publishedMillis > 0 && publishedMillis <= installedUpdateTime()) {
            report(listener, "Already up to date (" + tag + ")");
            return;
        }

        String apkUrl = null;
        long apkSize = 0;
        JSONArray assets = release.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.getJSONObject(i);
                if (asset.optString("name", "").toLowerCase(Locale.US).endsWith(".apk")) {
                    apkUrl = asset.optString("browser_download_url", null);
                    apkSize = asset.optLong("size", 0);
                    break;
                }
            }
        }
        if (apkUrl == null) {
            report(listener, "Release " + tag + " has no .apk attached");
            return;
        }

        report(listener, "Downloading " + tag + "...");
        File apk = download(apkUrl, apkSize);

        report(listener, "Opening installer...");
        install(apk);
        report(listener, "Confirm the install to finish");
    }

    /** Returns the latest release JSON, or null when the repo has no release yet. */
    private JSONObject fetchLatestRelease() throws Exception {
        HttpURLConnection conn = open(LATEST_RELEASE_URL);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            if (conn.getResponseCode() == HttpURLConnection.HTTP_NOT_FOUND) return null;
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("GitHub returned " + conn.getResponseCode());
            }
            JSONObject json = new JSONObject(readText(conn.getInputStream()));
            return json.has("tag_name") ? json : null;
        } finally {
            conn.disconnect();
        }
    }

    private File download(String url, long expectedSize) throws Exception {
        File dir = new File(appContext.getCacheDir(), "update");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create update folder");
        File out = new File(dir, "CodeBits-update.apk");

        HttpURLConnection conn = open(url);
        try {
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("download returned " + conn.getResponseCode());
            }
            try (InputStream in = conn.getInputStream();
                 OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) != -1) os.write(buf, 0, n);
            }
        } finally {
            conn.disconnect();
        }

        // An APK is a zip file: anything else means the download was not the app
        if (out.length() < 4 || !startsWithZipMagic(out)) {
            throw new IllegalStateException("downloaded file is not an APK");
        }
        if (expectedSize > 0 && out.length() != expectedSize) {
            throw new IllegalStateException("download incomplete");
        }
        return out;
    }

    private void install(File apk) {
        Uri uri = FileProvider.getUriForFile(appContext, appContext.getPackageName() + ".fileprovider", apk);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, APK_TYPE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        appContext.startActivity(intent);
    }

    private long installedUpdateTime() throws PackageManager.NameNotFoundException {
        PackageInfo info = appContext.getPackageManager().getPackageInfo(appContext.getPackageName(), 0);
        return info.lastUpdateTime;
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "CodeBits-Android");
        return conn;
    }

    private static String readText(InputStream in) throws Exception {
        try (InputStream is = in) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) bytes.write(buf, 0, n);
            return bytes.toString("UTF-8");
        }
    }

    private static boolean startsWithZipMagic(File f) throws Exception {
        try (InputStream in = new java.io.FileInputStream(f)) {
            return in.read() == 'P' && in.read() == 'K';
        }
    }

    /** Parses GitHub's "2026-12-02T07:46:18Z" timestamps. Returns 0 if unparseable. */
    private static long parseIsoTime(String iso) {
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = fmt.parse(iso);
            return d == null ? 0 : d.getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    private void report(Listener listener, String text) {
        mainHandler.post(() -> listener.onStatus(text));
    }
}
