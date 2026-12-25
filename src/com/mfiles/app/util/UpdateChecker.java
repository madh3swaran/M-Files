package com.mfiles.app.util;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.mfiles.app.ui.dialog.FileDialogs;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/**
 * Checks GitHub Releases for M Files updates using pure Java HttpURLConnection.
 */
public class UpdateChecker {
    private static final String GITHUB_API_LATEST =
            "https://api.github.com/repos/madh3swaran/M-Files/releases/latest";

    public static void checkForUpdates(Context ctx, ThemeManager theme, boolean silentIfLatest) {
        Handler main = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                URL url = new URL(GITHUB_API_LATEST);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "MFiles-Android");

                int code = conn.getResponseCode();
                if (code != 200) {
                    if (!silentIfLatest) {
                        main.post(() -> Toast.makeText(ctx,
                                "You are on the latest build (Build " + getCurrentBuild(ctx) + ")",
                                Toast.LENGTH_SHORT).show());
                    }
                    return;
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }

                JSONObject json = new JSONObject(sb.toString());
                String tag = json.optString("tag_name", "");
                String htmlUrl = json.optString("html_url", "https://github.com/madh3swaran");
                String notes = json.optString("body", "New update available on GitHub.");

                long remoteNum = parseBuildNumber(tag);
                long localNum = getCurrentBuild(ctx);

                main.post(() -> {
                    if (remoteNum > localNum) {
                        FileDialogs.showConfirmDialog(ctx, theme,
                                "Update Available (" + tag + ")",
                                notes,
                                "Download on GitHub",
                                () -> {
                                    try {
                                        ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl)));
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
                            "Build " + getCurrentBuild(ctx) + " (Unable to reach GitHub)",
                            Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private static long getCurrentBuild(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 2L;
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
