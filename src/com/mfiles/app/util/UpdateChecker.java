package com.mfiles.app.util;

import android.app.Activity;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.R;
import com.mfiles.app.provider.LocalFileProvider;
import com.mfiles.app.ui.view.WaveProgressView;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Checks GitHub Releases (and raw AndroidManifest fallback) for M Files updates,
 * shows a compact bottom popup, downloads the APK in-app, and launches the Android installer.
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
                String apkUrl = "";
                String notes = "A newer build of M Files is available.";

                HttpURLConnection conn = openGet(GITHUB_API_LATEST, "application/vnd.github+json");
                if (conn.getResponseCode() == 200) {
                    String body = readBody(conn);
                    JSONObject json = new JSONObject(body);
                    tag = json.optString("tag_name", "");
                    htmlUrl = json.optString("html_url", htmlUrl);
                    notes = json.optString("body", notes);
                    remoteNum = parseBuildNumber(tag);
                    JSONArray assets = json.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject a = assets.optJSONObject(i);
                            if (a == null) continue;
                            String name = a.optString("name", "");
                            if (name.endsWith(".apk")) {
                                apkUrl = a.optString("browser_download_url", "");
                                break;
                            }
                        }
                    }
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
                final String finalHtmlUrl = htmlUrl;
                final String finalApkUrl = apkUrl;
                final String finalNotes = notes;

                main.post(() -> {
                    if (finalRemote > localNum) {
                        postUpdateNotification(ctx, finalTag, finalHtmlUrl);
                        if (ctx instanceof Activity && !((Activity) ctx).isFinishing()) {
                            showBottomUpdatePopup(ctx, theme, finalTag, finalNotes, finalApkUrl, finalHtmlUrl);
                        }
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

    private static void showBottomUpdatePopup(Context ctx, ThemeManager theme, String tag,
                                              String notes, String apkUrl, String htmlUrl) {
        Dialog dialog = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 14));
        wrap.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.accent, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 20)));
        wrap.setElevation(UiUtils.dp(ctx, 10));

        TextView title = new TextView(ctx);
        title.setText("🚀 Update Available • " + tag);
        title.setTextColor(theme.textPrimary);
        title.setTextSize(14.5f);
        title.setTypeface(null, Typeface.BOLD);
        wrap.addView(title);

        TextView sub = new TextView(ctx);
        sub.setText(notes.replace("\n", " ").trim());
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(12f);
        sub.setMaxLines(2);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        sub.setPadding(0, UiUtils.dp(ctx, 4), 0, UiUtils.dp(ctx, 10));
        wrap.addView(sub);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        TextView laterBtn = makePill(ctx, "Later", theme.bgElevated, theme.textSecondary);
        laterBtn.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lLp.setMarginEnd(UiUtils.dp(ctx, 8));
        btnRow.addView(laterBtn, lLp);

        boolean hasApk = apkUrl != null && !apkUrl.isEmpty();
        TextView dlBtn = makePill(ctx, hasApk ? "Download & Install" : "Open GitHub", theme.accent, 0xFFFFFFFF);
        dlBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (hasApk) {
                downloadAndInstallApk(ctx, theme, tag, apkUrl);
            } else {
                try {
                    ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl)));
                } catch (Exception ignored) {
                }
            }
        });
        btnRow.addView(dlBtn);
        wrap.addView(btnRow);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int m = UiUtils.dp(ctx, 14);
        container.setPadding(m, 0, m, UiUtils.dp(ctx, 18));
        container.addView(wrap);
        dialog.setContentView(container);

        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM;
            w.setAttributes(lp);
        }
        dialog.show();
        AnimUtils.slideUpFromBottom(wrap, UiUtils.dp(ctx, 140));
    }

    private static void downloadAndInstallApk(Context ctx, ThemeManager theme, String tag, String apkUrl) {
        Dialog progDialog = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        progDialog.setCancelable(false);

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 16));
        wrap.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.accent, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 20)));

        TextView status = new TextView(ctx);
        status.setText("Downloading " + tag + "...");
        status.setTextColor(theme.textPrimary);
        status.setTextSize(13.5f);
        status.setTypeface(null, Typeface.BOLD);
        wrap.addView(status);

        WaveProgressView wave = new WaveProgressView(ctx);
        wave.setColors(theme.bgElevated, theme.accent);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(ctx, 18));
        wLp.topMargin = UiUtils.dp(ctx, 10);
        wrap.addView(wave, wLp);

        LinearLayout container = new LinearLayout(ctx);
        int m = UiUtils.dp(ctx, 14);
        container.setPadding(m, 0, m, UiUtils.dp(ctx, 18));
        container.addView(wrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        progDialog.setContentView(container);

        Window w = progDialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM;
            w.setAttributes(lp);
        }
        progDialog.show();

        Handler main = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) dir = ctx.getCacheDir();
                if (!dir.exists()) dir.mkdirs();
                File apkFile = new File(dir, "MFiles-Update.apk");

                HttpURLConnection conn = openFollowingRedirects(apkUrl);
                long total = conn.getContentLengthLong();
                long downloaded = 0L;
                byte[] buf = new byte[16384];
                try (BufferedInputStream bis = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream fos = new FileOutputStream(apkFile)) {
                    int n;
                    while ((n = bis.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                        downloaded += n;
                        if (total > 0) {
                            final float p = (float) downloaded / total;
                            final int pct = Math.min(100, (int) (p * 100));
                            main.post(() -> {
                                wave.setProgress(p);
                                status.setText("Downloading " + tag + " (" + pct + "%)");
                            });
                        }
                    }
                }
                main.post(() -> {
                    progDialog.dismiss();
                    installApk(ctx, apkFile);
                });
            } catch (Throwable e) {
                main.post(() -> {
                    progDialog.dismiss();
                    Toast.makeText(ctx, "Update download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private static void installApk(Context ctx, File apkFile) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !ctx.getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(ctx, "Allow M Files to install updates, then retry", Toast.LENGTH_LONG).show();
                Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + ctx.getPackageName()));
                perm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(perm);
                return;
            }
            Uri uri = LocalFileProvider.getUriForFile(apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable e) {
            Toast.makeText(ctx, "Unable to launch installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static TextView makePill(Context ctx, String text, int bg, int fg) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 8), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 8));
        tv.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(ctx, 14)));
        AnimUtils.attachTouchAnim(tv);
        return tv;
    }

    private static HttpURLConnection openFollowingRedirects(String urlStr) throws Exception {
        String cur = urlStr;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection conn = openGet(cur, "application/octet-stream");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                cur = conn.getHeaderField("Location");
                conn.disconnect();
                if (cur == null) break;
            } else {
                return conn;
            }
        }
        return openGet(cur, "application/octet-stream");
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
                    .setContentText(tag + " is ready. Open M Files to download & install.")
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
        conn.setReadTimeout(10000);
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
            return 5L;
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
