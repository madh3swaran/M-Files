package com.mfiles.app.util;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.mfiles.app.R;
import com.mfiles.app.ui.dialog.FileDialogs;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/**
 * Checks GitHub Releases (and raw AndroidManifest fallback) for M Files updates
 * and posts a system notification whenever a new build is available.
 */
public class UpdateChecker {
    private static final String GITHUB_API_LATEST =
            "https://api.github.com/repos/madh3swaran/M-Files/releases/latest";
    private static final String GITHUB_RAW_MANIFEST =
            "https://raw.githubusercontent.com/madh3swaran/M-Files/main/AndroidManifest.xml";
    private static final String CHANNEL_ID = "mfiles_updates";

    public static void checkForUpdates(Context ctx, ThemeManager theme, boolean silentIfLatest) {
        Handler main = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            long localNum = getCurrentBuild(ctx);
            try {
                long remoteNum = 0L;
                String tag = "";
                String htmlUrl = "https://github.com/madh3swaran/M-Files/releases";
                String notes = "A newer build of M Files is available on GitHub.";

                HttpURLConnection conn = openGet(GITHUB_API_LATEST, "application/vnd.github+json");
                if (conn.getResponseCode() == 200) {
                    String body = readBody(conn);
                    JSONObject json = new JSONObject(body);
                    tag = json.optString("tag_name", "");
                    htmlUrl = json.optString("html_url", htmlUrl);
                    notes = json.optString("body", notes);
                    remoteNum = parseBuildNumber(tag);
                } else {
                    HttpURLConnection rawConn = openGet(GITHUB_RAW_MANIFEST, "text/plain");
                    if (rawConn.getResponseCode() == 200) {
                        String manifest = readBody(rawConn);
                        Matcher m = Pattern.compile("android:versionCode=\"(\\d+)\"").matcher(manifest);
                        if (m.find()) {
                            remoteNum = Long.parseLong(m.group(1));
                            tag = "Build " + remoteNum;
                        }
                    }
                }

                final long finalRemote = remoteNum;
                final String finalTag = tag.isEmpty() ? ("Build " + remoteNum) : tag;
                final String finalUrl = htmlUrl;
                final String finalNotes = notes;

                main.post(() -> {
                    if (finalRemote > localNum) {
                        postUpdateNotification(ctx, finalTag, finalUrl);
                        FileDialogs.showConfirmDialog(ctx, theme,
                                "Update Available (" + finalTag + ")",
                                finalNotes,
                                "Download on GitHub",
                                () -> {
                                    try {
                                        ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)));
                                    } catch (Exception ignored) {
                                    }
                                });
                    } else if (!silentIfLatest) {
                        Toast.makeText(ctx, "M Files is up to date (Build " + localNum + ")", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Throwable e) {
                if (!silentIfLatest) {
                    main.post(() -> Toast.makeText(ctx,
                            "Build " + localNum + " (Check network or GitHub repo)",
                            Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private static void postUpdateNotification(Context ctx, String tag, String url) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "M Files Updates", NotificationManager.IMPORTANCE_DEFAULT);
                nm.createNotificationChannel(ch);
            }
            Intent openIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            int flags = Build.VERSION.SDK_INT >= 23
                    ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                    : PendingIntent.FLAG_UPDATE_CURRENT;
            PendingIntent pi = PendingIntent.getActivity(ctx, 9001, openIntent, flags);

            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, CHANNEL_ID)
                    : new Notification.Builder(ctx);
            b.setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("M Files Update Available")
                    .setContentText(tag + " is ready on GitHub. Tap to download.")
                    .setContentIntent(pi)
                    .setAutoCancel(true);
            nm.notify(9001, b.build());
        } catch (Throwable ignored) {
        }
    }

    private static HttpURLConnection openGet(String rawUrl, String accept) throws Exception {
        URL url = new URL(rawUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(6000);
        conn.setRequestProperty("Accept", accept);
        conn.setRequestProperty("User-Agent", "MFiles-Android");
        return conn;
    }

    private static String readBody(HttpURLConnection conn) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private static long getCurrentBuild(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 4L;
        }
    }

    private static long parseBuildNumber(String tag) {
        try {
            String digits = tag.replaceAll("[^0-9]", "");
            return digits.isEmpty() ? 0L : Long.parseLong(digits);
        } catch (Exception e) {
            return 0L;
        }
    }
}
