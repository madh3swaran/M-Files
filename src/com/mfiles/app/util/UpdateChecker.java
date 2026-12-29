package com.mfiles.app.util;

import android.app.Activity;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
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
import com.mfiles.app.service.UpdateCheckJobService;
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

    private static final int JOB_ID_BG_UPDATE = 7041;

    public static void scheduleBackgroundCheck(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            ComponentName cn = new ComponentName(ctx, UpdateCheckJobService.class);
            JobInfo info = new JobInfo.Builder(JOB_ID_BG_UPDATE, cn)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(6L * 60L * 60L * 1000L)
                    .setPersisted(true)
                    .build();
            js.schedule(info);
        } catch (Throwable ignored) {
        }
    }

    public static void cancelBackgroundCheck(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js != null) js.cancel(JOB_ID_BG_UPDATE);
        } catch (Throwable ignored) {
        }
    }

    public static void checkInBackground(Context ctx, Runnable onDone) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                long localNum = getCurrentBuild(ctx);
                ReleaseInfo rel = fetchLatestRelease();
                if (rel.remoteNum > localNum) {
                    String tag = rel.tag.isEmpty() ? ("Build " + rel.remoteNum) : rel.tag;
                    postUpdateNotification(ctx, tag, rel.apkSizeBytes, rel.htmlUrl);
                }
            } catch (Throwable ignored) {
            } finally {
                if (onDone != null) onDone.run();
            }
        });
    }

    private static class ReleaseInfo {
        long remoteNum = 0L;
        String tag = "";
        String htmlUrl = "https://github.com/madh3swaran/M-Files/releases";
        String apkUrl = "";
        long apkSizeBytes = 0L;
        String notes = "A newer build of M Files is available.";
    }

    private static ReleaseInfo fetchLatestRelease() throws Exception {
        ReleaseInfo rel = new ReleaseInfo();
        HttpURLConnection conn = openGet(GITHUB_API_LATEST, "application/vnd.github+json");
        if (conn.getResponseCode() == 200) {
            String body = readBody(conn);
            JSONObject json = new JSONObject(body);
            rel.tag = json.optString("tag_name", "");
            rel.htmlUrl = json.optString("html_url", rel.htmlUrl);
            rel.notes = json.optString("body", rel.notes);
            rel.remoteNum = parseBuildNumber(rel.tag);
            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String name = a.optString("name", "");
                    if (name.endsWith(".apk")) {
                        rel.apkUrl = a.optString("browser_download_url", "");
                        rel.apkSizeBytes = a.optLong("size", 0L);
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
                    rel.remoteNum = Long.parseLong(m.group(1));
                    rel.tag = "Build " + rel.remoteNum;
                }
            }
        }
        return rel;
    }

    public static void checkForUpdates(Context ctx, ThemeManager theme, boolean silentIfLatest) {
        Handler main = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            long localNum = getCurrentBuild(ctx);
            try {
                ReleaseInfo rel = fetchLatestRelease();
                final long finalRemote = rel.remoteNum;
                final String finalTag = rel.tag.isEmpty() ? ("Build " + rel.remoteNum) : rel.tag;
                final String finalHtmlUrl = rel.htmlUrl;
                final String finalApkUrl = rel.apkUrl;
                final long finalApkSize = rel.apkSizeBytes;
                final String finalNotes = rel.notes;

                main.post(() -> {
                    if (finalRemote > localNum) {
                        postUpdateNotification(ctx, finalTag, finalApkSize, finalHtmlUrl);
                        if (ctx instanceof Activity && !((Activity) ctx).isFinishing()) {
                            showBottomUpdatePopup(ctx, theme, finalTag, finalApkSize, finalNotes, finalApkUrl, finalHtmlUrl);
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

    private static void showBottomUpdatePopup(Context ctx, ThemeManager theme, String tag, long apkSizeBytes,
                                              String notes, String apkUrl, String htmlUrl) {
        Dialog dialog = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 14));
        wrap.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.accent, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 20)));
        wrap.setElevation(UiUtils.dp(ctx, 10));

        String sizeBadge = apkSizeBytes > 0 ? " (" + FileUtils.formatSize(apkSizeBytes) + ")" : "";
        TextView title = new TextView(ctx);
        title.setText("🚀 Update Available • " + tag + sizeBadge);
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
        String dlLabel = hasApk
                ? ("Download" + (apkSizeBytes > 0 ? " (" + FileUtils.formatSize(apkSizeBytes) + ")" : ""))
                : "Open GitHub";
        TextView dlBtn = makePill(ctx, dlLabel, theme.accent, 0xFFFFFFFF);
        dlBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (hasApk) {
                downloadAndInstallApk(ctx, theme, tag, apkSizeBytes, apkUrl);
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

    private static void downloadAndInstallApk(Context ctx, ThemeManager theme, String tag, long knownSize, String apkUrl) {
        Dialog progDialog = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        progDialog.setCancelable(false);

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 16), UiUtils.dp(ctx, 16));
        wrap.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.accent, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 20)));

        TextView status = new TextView(ctx);
        status.setText("Downloading " + tag + (knownSize > 0 ? " (" + FileUtils.formatSize(knownSize) + ")" : "") + "...");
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
                if (total <= 0 && knownSize > 0) total = knownSize;
                final long effectiveTotal = total;
                long downloaded = 0L;
                byte[] buf = new byte[16384];
                try (BufferedInputStream bis = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream fos = new FileOutputStream(apkFile)) {
                    int n;
                    while ((n = bis.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                        downloaded += n;
                        final long dlNow = downloaded;
                        if (effectiveTotal > 0) {
                            final float p = (float) downloaded / effectiveTotal;
                            final int pct = Math.min(100, (int) (p * 100));
                            main.post(() -> {
                                wave.setProgress(p);
                                status.setText("Downloading " + tag + " • "
                                        + FileUtils.formatSize(dlNow) + " / " + FileUtils.formatSize(effectiveTotal)
                                        + " (" + pct + "%)");
                            });
                        } else {
                            main.post(() -> status.setText("Downloading " + tag + " • " + FileUtils.formatSize(dlNow)));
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
        com.mfiles.app.ui.dialog.FileDialogs.installApk(ctx, apkFile);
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

    private static void postUpdateNotification(Context ctx, String tag, long apkSizeBytes, String url) {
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
            String sizePart = apkSizeBytes > 0 ? " (" + FileUtils.formatSize(apkSizeBytes) + ")" : "";
            b.setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("M Files Update Available")
                    .setContentText(tag + sizePart + " is ready. Open M Files to download & install.")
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
