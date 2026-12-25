package com.mfiles.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import com.mfiles.app.provider.LocalFileProvider;
import com.mfiles.app.ui.dialog.FileDialogs;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.NativeScanner;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Smart Cleaner & File Tools: Duplicate Finder, Empty Folder Cleaner, Large Files (>50 MB), and APK Installer Cleanup.
 */
public class ToolsActivity extends Activity {
    private ThemeManager theme;
    private LinearLayout contentCol;
    private TextView statusBanner;
    private final ExecutorService bgExec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PrefsManager prefs = new PrefsManager(this);
        theme = ThemeManager.fromContext(this, prefs.getThemeMode());
        getWindow().setStatusBarColor(theme.bgPrimary);
        getWindow().setNavigationBarColor(theme.bgPrimary);
        if (!theme.isDark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bgPrimary);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(theme.bgSurface);
        top.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));

        TextView back = makePill("← Back", theme.bgElevated, theme.textPrimary);
        back.setOnClickListener(v -> finish());
        top.addView(back);

        TextView title = new TextView(this);
        title.setText(theme.isAnime ? "⚡ Smart Tools" : "Smart Cleaner & Tools");
        title.setTextColor(theme.textPrimary);
        title.setTextSize(19f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(UiUtils.dp(this, 14), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(top);

        statusBanner = new TextView(this);
        statusBanner.setText("Choose a tool below to optimize storage");
        statusBanner.setTextColor(theme.accent);
        statusBanner.setTextSize(12.5f);
        statusBanner.setTypeface(null, Typeface.BOLD);
        statusBanner.setBackgroundColor(theme.accentSoft);
        statusBanner.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 10), UiUtils.dp(this, 16), UiUtils.dp(this, 10));
        root.addView(statusBanner);

        ScrollView sv = new ScrollView(this);
        contentCol = new LinearLayout(this);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 16);
        contentCol.setPadding(pad, pad, pad, UiUtils.dp(this, 28));
        sv.addView(contentCol, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        renderHomeTools();
    }

    private void renderHomeTools() {
        contentCol.removeAllViews();
        addToolCard("🔍 Duplicate File Finder",
                "Find identical files wasting space and keep one copy",
                "Scan Duplicates", this::runDuplicateScan);
        addToolCard("📁 Empty Folder Cleaner",
                "Locate and remove empty directories safely",
                "Scan Empty", this::runEmptyFolderScan);
        addToolCard("📦 Large Files (>50 MB)",
                "Instantly list oversized videos, archives, and downloads",
                "Find Large", this::runLargeFileScan);
        addToolCard("📱 APK Installer Cleaner",
                "Review leftover .apk installers in storage",
                "Scan APKs", this::runApkScan);
    }

    private void addToolCard(String title, String desc, String actionLabel, Runnable onAction) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 16), UiUtils.dp(this, 16), UiUtils.dp(this, 16));
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 20)));
        AnimUtils.attachTouchAnim(card);
        card.setOnClickListener(v -> onAction.run());

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(theme.textPrimary);
        t.setTextSize(15.5f);
        t.setTypeface(null, Typeface.BOLD);
        txt.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(theme.textSecondary);
        d.setTextSize(12.5f);
        d.setPadding(0, UiUtils.dp(this, 3), UiUtils.dp(this, 10), 0);
        txt.addView(d);

        card.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(makePill(actionLabel, theme.accentSoft, theme.accent));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 12);
        contentCol.addView(card, lp);
    }

    private void runDuplicateScan() {
        statusBanner.setText("Scanning for duplicate files...");
        bgExec.execute(() -> {
            File root = Environment.getExternalStorageDirectory();
            List<FileItem> all = NativeScanner.collectCategory(root, FileCategory.IMAGE, false, 1500);
            List<FileItem> docs = NativeScanner.collectCategory(root, FileCategory.DOCUMENT, false, 800);
            List<FileItem> zips = NativeScanner.collectCategory(root, FileCategory.ARCHIVE, false, 400);
            List<FileItem> apks = NativeScanner.collectCategory(root, FileCategory.APK, false, 400);
            List<FileItem> pool = new ArrayList<>();
            if (all != null) pool.addAll(all);
            if (docs != null) pool.addAll(docs);
            if (zips != null) pool.addAll(zips);
            if (apks != null) pool.addAll(apks);

            Map<Long, List<FileItem>> bySize = new HashMap<>();
            for (FileItem fi : pool) {
                if (fi.size <= 1024) continue;
                bySize.computeIfAbsent(fi.size, k -> new ArrayList<>()).add(fi);
            }

            List<List<FileItem>> dupGroups = new ArrayList<>();
            for (List<FileItem> group : bySize.values()) {
                if (group.size() < 2) continue;
                Map<String, List<FileItem>> byHash = new HashMap<>();
                for (FileItem fi : group) {
                    String h = quickHash(fi.file);
                    if (h != null) byHash.computeIfAbsent(h, k -> new ArrayList<>()).add(fi);
                }
                for (List<FileItem> dg : byHash.values()) {
                    if (dg.size() >= 2) dupGroups.add(dg);
                }
            }

            main.post(() -> {
                renderHomeTools();
                statusBanner.setText("Found " + dupGroups.size() + " duplicate group(s)");
                if (dupGroups.isEmpty()) {
                    Toast.makeText(this, "No duplicate files found!", Toast.LENGTH_SHORT).show();
                    return;
                }
                for (List<FileItem> dg : dupGroups) {
                    for (int i = 1; i < dg.size(); i++) {
                        addRemovableFileRow(dg.get(i), "Duplicate of " + dg.get(0).name);
                    }
                }
            });
        });
    }

    private void runEmptyFolderScan() {
        statusBanner.setText("Scanning for empty folders...");
        bgExec.execute(() -> {
            List<File> empty = new ArrayList<>();
            findEmptyDirs(Environment.getExternalStorageDirectory(), empty, 0);
            main.post(() -> {
                renderHomeTools();
                statusBanner.setText("Found " + empty.size() + " empty folder(s)");
                if (empty.isEmpty()) {
                    Toast.makeText(this, "No empty folders found!", Toast.LENGTH_SHORT).show();
                    return;
                }
                TextView cleanAll = makePill("Clean All " + empty.size() + " Empty Folders", theme.danger, 0xFFFFFFFF);
                cleanAll.setGravity(Gravity.CENTER);
                cleanAll.setOnClickListener(v -> bgExec.execute(() -> {
                    int del = 0;
                    for (File d : empty) {
                        if (d.delete()) del++;
                    }
                    final int finalDel = del;
                    main.post(() -> {
                        Toast.makeText(this, "Removed " + finalDel + " empty folder(s)", Toast.LENGTH_SHORT).show();
                        renderHomeTools();
                    });
                }));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = UiUtils.dp(this, 10);
                contentCol.addView(cleanAll, lp);
            });
        });
    }

    private void runLargeFileScan() {
        statusBanner.setText("Scanning files > 50 MB...");
        bgExec.execute(() -> {
            List<FileItem> large = NativeScanner.scanLargeFiles(
                    Environment.getExternalStorageDirectory(), 50L * 1024L * 1024L, 60);
            if (large == null) large = new ArrayList<>();
            Collections.sort(large, (a, b) -> Long.compare(b.size, a.size));
            final List<FileItem> finalLarge = large;
            main.post(() -> {
                renderHomeTools();
                statusBanner.setText("Found " + finalLarge.size() + " large file(s) (>50 MB)");
                for (FileItem fi : finalLarge) addRemovableFileRow(fi, fi.path);
            });
        });
    }

    private void runApkScan() {
        statusBanner.setText("Scanning APK installers...");
        bgExec.execute(() -> {
            List<FileItem> apks = NativeScanner.collectCategory(
                    Environment.getExternalStorageDirectory(), FileCategory.APK, false, 150);
            if (apks == null) apks = new ArrayList<>();
            final List<FileItem> finalApks = apks;
            main.post(() -> {
                renderHomeTools();
                statusBanner.setText("Found " + finalApks.size() + " APK installer(s)");
                for (FileItem fi : finalApks) addRemovableFileRow(fi, fi.path);
            });
        });
    }

    private void addRemovableFileRow(FileItem fi, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
        row.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 16)));

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(fi.name);
        name.setTextColor(theme.textPrimary);
        name.setTextSize(14f);
        name.setTypeface(null, Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        txt.addView(name);

        TextView sub = new TextView(this);
        sub.setText(FileUtils.formatSize(fi.size) + " • " + subtitle);
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(11.5f);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.START);
        txt.addView(sub);
        row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView del = makePill("Trash", theme.danger, 0xFFFFFFFF);
        del.setOnClickListener(v -> FileDialogs.showConfirmDialog(this, theme, "Move to Recycle Bin?",
                "Move " + fi.name + " to Recycle Bin?", "Move", () -> bgExec.execute(() -> {
                    boolean ok = FileUtils.moveToTrash(this, fi.file);
                    main.post(() -> {
                        if (ok) contentCol.removeView(row);
                        Toast.makeText(this, ok ? "Moved to Bin" : "Failed", Toast.LENGTH_SHORT).show();
                    });
                })));
        row.addView(del);

        row.setOnClickListener(v -> {
            try {
                Uri uri = LocalFileProvider.getUriForFile(fi.file);
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, fi.mimeType);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(intent, "Open"));
            } catch (Exception ignored) {
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 8);
        contentCol.addView(row, lp);
    }

    private void findEmptyDirs(File dir, List<File> out, int depth) {
        if (dir == null || depth > 10 || out.size() >= 150) return;
        String abs = dir.getAbsolutePath();
        if (abs.endsWith("/Android/data") || abs.endsWith("/Android/obb")) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        if (children.length == 0 && depth > 0 && !dir.getName().startsWith(".")) {
            out.add(dir);
            return;
        }
        for (File ch : children) {
            if (ch.isDirectory() && !ch.getName().startsWith(".")) {
                findEmptyDirs(ch, out, depth + 1);
            }
        }
    }

    private String quickHash(File f) {
        try (FileInputStream fis = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            int n = fis.read(buf);
            if (n > 0) md.update(buf, 0, n);
            byte[] dig = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8 && i < dig.length; i++) {
                sb.append(String.format("%02x", dig[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private TextView makePill(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 7), UiUtils.dp(this, 12), UiUtils.dp(this, 7));
        tv.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(this, 14)));
        AnimUtils.attachTouchAnim(tv);
        return tv;
    }
}
