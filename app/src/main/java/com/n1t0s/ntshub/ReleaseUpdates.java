package com.n1t0s.ntshub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/** Checks GitHub Releases. Installation is always initiated by the user. */
final class ReleaseUpdates {
    private static final String REPO = "it2281337-rgb/NTS-Hub-Android";
    private static final String PREFS = "nts_release_updates";
    private static final long INTERVAL = 12L * 60L * 60L * 1000L;
    private static final AtomicBoolean CHECKING = new AtomicBoolean();
    private static final Pattern TAG = Pattern.compile("v[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}");
    private ReleaseUpdates() {}

    static void check(Activity activity, boolean manual) {
        long now = System.currentTimeMillis();
        android.content.SharedPreferences prefs = activity.getSharedPreferences(PREFS, 0);
        long last = prefs.getLong("last_success", 0);
        long attempt = prefs.getLong("last_attempt", 0);
        if (!manual && ((last <= now && now - last < INTERVAL)
            || (attempt <= now && now - attempt < 10L * 60L * 1000L))) return;
        if (!CHECKING.compareAndSet(false, true)) return;
        prefs.edit().putLong("last_attempt", now).apply();
        new Thread(() -> {
            try {
                JSONObject release = getRelease();
                prefs.edit().putLong("last_success", System.currentTimeMillis()).apply();
                if (release == null) {
                    if (manual) message(activity, "Публичных обновлений пока нет.");
                    return;
                }
                PackageInfo installed = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
                String tag = release.optString("tag_name");
                if (!TAG.matcher(tag).matches() || release.optBoolean("draft") || release.optBoolean("prerelease"))
                    throw new IllegalStateException("Unsupported release");
                if (!newer(tag, installed.versionName)) {
                    if (manual) message(activity, "У тебя последняя версия.");
                    return;
                }
                String assetName = "NTS-Hub-" + tag.substring(1) + ".apk";
                JSONArray assets = release.optJSONArray("assets");
                String stable = "https://github.com/" + REPO + "/releases/download/" + tag + "/" + assetName;
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    if (assetName.equals(asset.optString("name")) && stable.equals(asset.optString("browser_download_url"))) {
                        activity.runOnUiThread(() -> {
                            if (activity.isFinishing() || activity.isDestroyed()) return;
                            new AlertDialog.Builder(activity).setTitle("Обновление NTS Hub")
                                .setMessage("Доступна версия " + tag.substring(1) + ". Скачать APK с GitHub? Установку нужно подтвердить в Android.")
                                .setNegativeButton("Позже", null)
                                .setPositiveButton("Скачать", (d, w) -> {
                                    try { activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(stable))); }
                                    catch (android.content.ActivityNotFoundException ex) { message(activity, "Не нашёл браузер для загрузки обновления."); }
                                }).show();
                        });
                        return;
                    }
                }
                if (manual) message(activity, "Релиз найден, но APK ещё не опубликован.");
            } catch (Exception ex) {
                if (manual) message(activity, "Не удалось проверить обновления. Попробуй позже.");
            } finally { CHECKING.set(false); }
        }, "nts-release-check").start();
    }

    private static boolean newer(String available, String installed) {
        if (installed == null || !TAG.matcher("v" + installed).matches()) return false;
        String[] x = available.substring(1).split("\\.");
        String[] y = installed.split("\\.");
        for (int i = 0; i < 3; i++) {
            int a = Integer.parseInt(x[i]);
            int b = Integer.parseInt(y[i]);
            if (a != b) return a > b;
        }
        return false;
    }

    private static JSONObject getRelease() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO + "/releases/latest").openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(6000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IllegalStateException("Release check failed");
            try (InputStream input = c.getInputStream(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                for (int n; (n = input.read(buffer)) != -1;) {
                    if (bytes.size() + n > 1024 * 1024) throw new IllegalStateException("Large response");
                    bytes.write(buffer, 0, n);
                }
                return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally { c.disconnect(); }
    }

    private static void message(Activity a, String msg) {
        a.runOnUiThread(() -> { if (!a.isFinishing() && !a.isDestroyed()) Toast.makeText(a, msg, Toast.LENGTH_SHORT).show(); });
    }
}
