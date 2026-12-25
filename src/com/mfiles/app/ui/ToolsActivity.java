package com.mfiles.app.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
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
import com.mfiles.app.ui.view.LoadingSpinnerView;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.NativeScanner;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import com.mfiles.app.util.WebShareServer;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Smart Cleaner & File Tools: Wi-Fi Sharing, Duplicate Finder, Empty Folder Cleaner,
 * Large Files (>50 MB), APK Installer Cleaner, and E2EE Vault—with List/Grid toggle on top.
 */
public class ToolsActivity extends Activity {
    private ThemeManager theme;
    private PrefsManager prefs;
    private LinearLayout contentCol;
    private LinearLayout statusRow;
    private LoadingSpinnerView statusSpinner;
    private TextView statusBanner;
    private TextView modeToggleBtn;
    private boolean gridMode = false;
    private final ExecutorService bgExec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private static class ToolDef {
        final String icon;
        final String title;
        final String desc;
        final String actionLabel;
        final Runnable action;

        ToolDef(String icon, String title, String desc, String actionLabel, Runnable action) {
            this.icon = icon;
            this.title = title;
            this.desc = desc;
            this.actionLabel = actionLabel;
            this.action = action;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsManager(this);
        gridMode = prefs.isGridView();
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
        title.setText(theme.isAnime ? "⚡ Smart Tools" : "Smart Tools");
        title.setTextColor(theme.textPrimary);
        title.setTextSize(18f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(UiUtils.dp(this, 12), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        modeToggleBtn = makePill(gridMode ? "☰ List" : "⊞ Grid", theme.accentSoft, theme.accent);
        modeToggleBtn.setOnClickListener(v -> {
            gridMode = !gridMode;
            modeToggleBtn.setText(gridMode ? "☰ List" : "⊞ Grid");
            renderHomeTools();
        });
        top.addView(modeToggleBtn);
        root.addView(top);

        statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setBackgroundColor(theme.accentSoft);
        statusRow.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 10), UiUtils.dp(this, 16), UiUtils.dp(this, 10));

        statusSpinner = new LoadingSpinnerView(this);
        statusSpinner.setColors(theme.accent, theme.accentSecondary);
        statusSpinner.setVisibility(View.GONE);
        int spSz = UiUtils.dp(this, 18);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(spSz, spSz);
        spLp.setMarginEnd(UiUtils.dp(this, 10));
        statusRow.addView(statusSpinner, spLp);

        statusBanner = new TextView(this);
        statusBanner.setText("Choose a tool below");
        statusBanner.setTextColor(theme.accent);
        statusBanner.setTextSize(12.5f);
        statusBanner.setTypeface(null, Typeface.BOLD);
        statusRow.addView(statusBanner, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(statusRow);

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

    private void setBusy(boolean busy, String message) {
        statusSpinner.setVisibility(busy ? View.VISIBLE : View.GONE);
        statusBanner.setText(message);
    }

    private void renderHomeTools() {
        contentCol.removeAllViews();
        List<ToolDef> tools = new ArrayList<>();
        tools.add(new ToolDef("📡", "Wi-Fi Sharing",
                "Share files or full folders over Wi-Fi with password lock & ZIP",
                WebShareServer.getActive() != null ? "Active" : "Start", this::openWifiShareTool));
        tools.add(new ToolDef("🔍", "Duplicate Finder",
                "Find identical files wasting space and keep one copy",
                "Scan", this::runDuplicateScan));
        tools.add(new ToolDef("📁", "Empty Folders",
                "Locate and clean empty directories safely",
                "Scan", this::runEmptyFolderScan));
        tools.add(new ToolDef("📦", "Large Files (>50 MB)",
                "Instantly inspect oversized videos, archives, and downloads",
                "Scan", this::runLargeFileScan));
        tools.add(new ToolDef("📱", "APK Cleaner",
                "Review leftover .apk installers in storage",
                "Scan", this::runApkScan));
        tools.add(new ToolDef("🔐", "Hidden Storage",
                "Open E2EE encrypted vault for private files",
                "Open", () -> startActivity(new Intent(this, HiddenVaultActivity.class))));

        if (gridMode) {
            for (int i = 0; i < tools.size(); i += 2) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.addView(buildGridToolCard(tools.get(i)), makeWeightedLp(0, UiUtils.dp(this, 5)));
                if (i + 1 < tools.size()) {
                    row.addView(buildGridToolCard(tools.get(i + 1)), makeWeightedLp(UiUtils.dp(this, 5), 0));
                } else {
                    row.addView(new View(this), makeWeightedLp(UiUtils.dp(this, 5), 0));
                }
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = UiUtils.dp(this, 10);
                contentCol.addView(row, rlp);
            }
        } else {
            for (ToolDef td : tools) {
                contentCol.addView(buildListToolCard(td));
            }
        }
    }

    private LinearLayout.LayoutParams makeWeightedLp(int startM, int endM) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(startM);
        lp.setMarginEnd(endM);
        return lp;
    }

    private View buildListToolCard(ToolDef td) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 15), UiUtils.dp(this, 16), UiUtils.dp(this, 15));
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 20)));
        AnimUtils.attachTouchAnim(card);
        card.setOnClickListener(v -> td.action.run());

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(td.icon + "  " + td.title);
        t.setTextColor(theme.textPrimary);
        t.setTextSize(15f);
        t.setTypeface(null, Typeface.BOLD);
        txt.addView(t);

        TextView d = new TextView(this);
        d.setText(td.desc);
        d.setTextColor(theme.textSecondary);
        d.setTextSize(12f);
        d.setPadding(0, UiUtils.dp(this, 3), UiUtils.dp(this, 10), 0);
        txt.addView(d);

        card.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(makePill(td.actionLabel, theme.accentSoft, theme.accent));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private View buildGridToolCard(ToolDef td) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 16), UiUtils.dp(this, 14), UiUtils.dp(this, 14));
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 20)));
        AnimUtils.attachTouchAnim(card);
        card.setOnClickListener(v -> td.action.run());

        TextView ico = new TextView(this);
        ico.setText(td.icon);
        ico.setTextSize(24f);
        card.addView(ico);

        TextView t = new TextView(this);
        t.setText(td.title);
        t.setTextColor(theme.textPrimary);
        t.setTextSize(14f);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, UiUtils.dp(this, 6), 0, UiUtils.dp(this, 4));
        card.addView(t);

        TextView d = new TextView(this);
        d.setText(td.desc);
        d.setTextColor(theme.textSecondary);
        d.setTextSize(11f);
        d.setMaxLines(2);
        d.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(d);

        TextView btn = makePill(td.actionLabel, theme.accentSoft, theme.accent);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = UiUtils.dp(this, 10);
        card.addView(btn, blp);
        return card;
    }

    private void openWifiShareTool() {
        if (WebShareServer.getActive() != null) {
            FileDialogs.showConfirmDialog(this, theme, "📡 Wi-Fi Sharing Running",
                    "Stop the currently running Wi-Fi Share server or start a new one?",
                    "Stop Server", () -> {
                        WebShareServer.stopActive();
                        Toast.makeText(this, "Wi-Fi Share stopped", Toast.LENGTH_SHORT).show();
                        renderHomeTools();
                    });
            return;
        }
        File rootDir = Environment.getExternalStorageDirectory();
        List<File> candidates = new ArrayList<>();
        if (rootDir != null && rootDir.listFiles() != null) {
            for (File f : rootDir.listFiles()) {
                if (!f.isHidden()) candidates.add(f);
            }
        }
        if (candidates.isEmpty()) {
            Toast.makeText(this, "No files or folders found in Internal Storage", Toast.LENGTH_SHORT).show();
            return;
        }
        int limit = Math.min(15, candidates.size());
        String[] names = new String[limit + 1];
        names[0] = "Share ALL " + candidates.size() + " files & folders in Internal Storage";
        for (int i = 0; i < limit; i++) {
            File c = candidates.get(i);
            names[i + 1] = (c.isDirectory() ? "📁 " : "📄 ") + c.getName();
        }
        FileDialogs.showChoiceDialog(this, theme, "📡 Select File or Full Folder", names, idx -> {
            List<File> toShare = new ArrayList<>();
            if (idx == 0) toShare.addAll(candidates);
            else toShare.add(candidates.get(idx - 1));
            FileDialogs.showInputDialog(this, theme, "📡 Wi-Fi Sharing Config",
                    "Optional Password (leave blank for open access)", "", password -> {
                        WebShareServer server = new WebShareServer(toShare, password);
                        try {
                            String url = server.start(this);
                            String pwNote = server.getPassword().isEmpty()
                                    ? "Password: None (Open)"
                                    : "Password: " + server.getPassword();
                            renderHomeTools();
                            FileDialogs.showConfirmDialog(this, theme, "Wi-Fi Sharing Active",
                                    "Open in any browser on the same Wi-Fi:\n\n" + url
                                            + "\n\n" + pwNote
                                            + "\nSharing " + toShare.size() + " item(s).",
                                    "Copy URL", () -> {
                                        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                                        if (cm != null) {
                                            cm.setPrimaryClip(ClipData.newPlainText("WebShare", url));
                                            Toast.makeText(this, "URL copied!", Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        } catch (IOException e) {
                            server.stop();
                            Toast.makeText(this, "Wi-Fi Sharing failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        });
    }

    private void runDuplicateScan() {
        setBusy(true, "Scanning for duplicate files...");
        bgExec.execute(() -> {
            File root = Environment.getExternalStorageDirectory();
            List<FileItem> imgs = NativeScanner.collectCategory(root, FileCategory.IMAGE, false, 1500);
            List<FileItem> docs = NativeScanner.collectCategory(root, FileCategory.DOCUMENT, false, 800);
            List<FileItem> zips = NativeScanner.collectCategory(root, FileCategory.ARCHIVE, false, 400);
            List<FileItem> apks = NativeScanner.collectCategory(root, FileCategory.APK, false, 400);
            List<FileItem> pool = new ArrayList<>();
            if (imgs != null) pool.addAll(imgs);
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
                setBusy(false, "Found " + dupGroups.size() + " duplicate group(s)");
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
        setBusy(true, "Scanning for empty folders...");
        bgExec.execute(() -> {
            List<File> empty = new ArrayList<>();
            findEmptyDirs(Environment.getExternalStorageDirectory(), empty, 0);
            main.post(() -> {
                renderHomeTools();
                setBusy(false, "Found " + empty.size() + " empty folder(s)");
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
        setBusy(true, "Scanning files > 50 MB...");
        bgExec.execute(() -> {
            List<FileItem> large = NativeScanner.scanLargeFiles(
                    Environment.getExternalStorageDirectory(), 50L * 1024L * 1024L, 60);
            if (large == null) large = new ArrayList<>();
            Collections.sort(large, (a, b) -> Long.compare(b.size, a.size));
            final List<FileItem> finalLarge = large;
            main.post(() -> {
                renderHomeTools();
                setBusy(false, "Found " + finalLarge.size() + " large file(s) (>50 MB)");
                for (FileItem fi : finalLarge) addRemovableFileRow(fi, fi.path);
            });
        });
    }

    private void runApkScan() {
        setBusy(true, "Scanning APK installers...");
        bgExec.execute(() -> {
            List<FileItem> apks = NativeScanner.collectCategory(
                    Environment.getExternalStorageDirectory(), FileCategory.APK, false, 150);
            if (apks == null) apks = new ArrayList<>();
            final List<FileItem> finalApks = apks;
            main.post(() -> {
                renderHomeTools();
                setBusy(false, "Found " + finalApks.size() + " APK installer(s)");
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

        row.setOnClickListener(v -> previewFile(fi));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 8);
        contentCol.addView(row, lp);
    }

    private void previewFile(FileItem fi) {
        if (fi.category == FileCategory.IMAGE) {
            Intent i = new Intent(this, ImageViewerActivity.class);
            i.putExtra(ImageViewerActivity.EXTRA_PATH, fi.path);
            startActivity(i);
        } else if (FileCategory.isEditableText(fi.extension)) {
            Intent i = new Intent(this, TextEditorActivity.class);
            i.putExtra(TextEditorActivity.EXTRA_PATH, fi.path);
            startActivity(i);
        } else {
            try {
                Uri uri = LocalFileProvider.getUriForFile(fi.file);
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, fi.mimeType);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(intent, "Preview " + fi.name));
            } catch (Exception e) {
                FileDialogs.showPropertiesDialog(this, fi, theme);
            }
        }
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
