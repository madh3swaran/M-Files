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
 * Smart Cleaner & File Tools: each tool opens inside its own dedicated tool screen with its title and in-tool actions.
 */
public class ToolsActivity extends Activity {
    private ThemeManager theme;
    private PrefsManager prefs;
    private LinearLayout contentCol;
    private LoadingSpinnerView statusSpinner;
    private TextView headerTitle;
    private TextView statusBanner;
    private TextView modeToggleBtn;
    private TextView sizeToggleBtn;
    private boolean gridMode = true;
    private int toolsSize = 1; // 0=S, 1=M, 2=L
    private String activeToolTitle = null;
    private final java.util.Set<String> selectedPaths = new java.util.HashSet<>();
    private final List<File> selectableResults = new ArrayList<>();
    private final List<View> selectableRows = new ArrayList<>();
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
    protected void onResume() {
        super.onResume();
        FileDialogs.resumePendingApkInstall(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsManager(this);
        gridMode = true;
        toolsSize = prefs.getToolsSize();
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
        back.setOnClickListener(v -> handleBackNavigation());
        top.addView(back);

        headerTitle = new TextView(this);
        headerTitle.setText(theme.isAnime ? "⚡ Smart Tools" : "Smart Tools");
        headerTitle.setTextColor(theme.textPrimary);
        headerTitle.setTextSize(18f);
        headerTitle.setTypeface(null, Typeface.BOLD);
        headerTitle.setPadding(UiUtils.dp(this, 12), 0, 0, 0);
        top.addView(headerTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String[] sizeLabels = {"Size: S", "Size: M", "Size: L"};
        sizeToggleBtn = makePill(sizeLabels[toolsSize % 3], theme.bgElevated, theme.textPrimary);
        sizeToggleBtn.setOnClickListener(v -> {
            toolsSize = (toolsSize + 1) % 3;
            prefs.setToolsSize(toolsSize);
            sizeToggleBtn.setText(sizeLabels[toolsSize]);
            if (activeToolTitle == null) renderHomeTools();
        });
        LinearLayout.LayoutParams szLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        szLp.setMarginEnd(UiUtils.dp(this, 6));
        top.addView(sizeToggleBtn, szLp);

        modeToggleBtn = makePill("☰ List", theme.accentSoft, theme.accent);
        modeToggleBtn.setOnClickListener(v -> {
            gridMode = !gridMode;
            modeToggleBtn.setText(gridMode ? "☰ List" : "⊞ Grid");
            if (activeToolTitle == null) renderHomeTools();
        });
        top.addView(modeToggleBtn);
        root.addView(top);

        LinearLayout statusRow = new LinearLayout(this);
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

    @Override
    public void onBackPressed() {
        handleBackNavigation();
    }

    private void handleBackNavigation() {
        if (activeToolTitle != null) {
            renderHomeTools();
        } else {
            finish();
        }
    }

    private void enterToolScreen(String toolTitle, String initialStatus, boolean busy) {
        activeToolTitle = toolTitle;
        selectedPaths.clear();
        selectableResults.clear();
        selectableRows.clear();
        headerTitle.setText(toolTitle);
        modeToggleBtn.setVisibility(View.GONE);
        sizeToggleBtn.setVisibility(View.GONE);
        contentCol.removeAllViews();
        setBusy(busy, initialStatus);
    }

    private void setBusy(boolean busy, String message) {
        statusSpinner.setVisibility(busy ? View.VISIBLE : View.GONE);
        statusBanner.setText(message);
    }

    private void renderHomeTools() {
        activeToolTitle = null;
        headerTitle.setText(theme.isAnime ? "⚡ Smart Tools" : "Smart Tools");
        modeToggleBtn.setVisibility(View.VISIBLE);
        sizeToggleBtn.setVisibility(View.VISIBLE);
        setBusy(false, "Choose a tool below");
        contentCol.removeAllViews();

        List<ToolDef> tools = new ArrayList<>();
        tools.add(new ToolDef("🧭", "Scan Folder",
                "Pick any folder to scan files, subfolders & total size",
                "Open", this::openFolderScanTool));
        tools.add(new ToolDef("📤", "Quick Share",
                "Send files or package full folders as ZIP via Quick Share / Apps",
                "Open", this::openQuickShareTool));
        tools.add(new ToolDef("🔍", "Duplicate Finder",
                "Find identical files wasting space and keep one copy",
                "Open", this::runDuplicateScan));
        tools.add(new ToolDef("📁", "Empty Folders",
                "Locate and clean empty directories safely",
                "Open", this::runEmptyFolderScan));
        tools.add(new ToolDef("📦", "Large Files (>50 MB)",
                "Instantly inspect oversized videos, archives, and downloads",
                "Open", this::runLargeFileScan));
        tools.add(new ToolDef("📱", "APK Cleaner",
                "Review leftover .apk installers in storage",
                "Open", this::runApkScan));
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
        AnimUtils.fadeSlideIn(contentCol);
    }

    private LinearLayout.LayoutParams makeWeightedLp(int startM, int endM) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(startM);
        lp.setMarginEnd(endM);
        return lp;
    }

    private View buildListToolCard(ToolDef td) {
        int padV = UiUtils.dp(this, toolsSize == 0 ? 10 : (toolsSize == 2 ? 20 : 15));
        float titleSz = toolsSize == 0 ? 13.5f : (toolsSize == 2 ? 17f : 15f);
        float descSz = toolsSize == 0 ? 11f : (toolsSize == 2 ? 13.5f : 12f);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(UiUtils.dp(this, 16), padV, UiUtils.dp(this, 16), padV);
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 22)));
        AnimUtils.attachTouchAnim(card);
        card.setOnClickListener(v -> td.action.run());

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(td.icon + "  " + td.title);
        t.setTextColor(theme.textPrimary);
        t.setTextSize(titleSz);
        t.setTypeface(null, Typeface.BOLD);
        txt.addView(t);

        TextView d = new TextView(this);
        d.setText(td.desc);
        d.setTextColor(theme.textSecondary);
        d.setTextSize(descSz);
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
        int pad = UiUtils.dp(this, toolsSize == 0 ? 10 : (toolsSize == 2 ? 18 : 14));
        float icoSz = toolsSize == 0 ? 18f : (toolsSize == 2 ? 30f : 24f);
        float titleSz = toolsSize == 0 ? 12.5f : (toolsSize == 2 ? 16f : 14f);
        float descSz = toolsSize == 0 ? 10f : (toolsSize == 2 ? 12.5f : 11f);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 22)));
        AnimUtils.attachTouchAnim(card);
        card.setOnClickListener(v -> td.action.run());

        TextView ico = new TextView(this);
        ico.setText(td.icon);
        ico.setTextSize(icoSz);
        card.addView(ico);

        TextView t = new TextView(this);
        t.setText(td.title);
        t.setTextColor(theme.textPrimary);
        t.setTextSize(titleSz);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, UiUtils.dp(this, 6), 0, UiUtils.dp(this, 4));
        card.addView(t);

        TextView d = new TextView(this);
        d.setText(td.desc);
        d.setTextColor(theme.textSecondary);
        d.setTextSize(descSz);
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

    private void openFolderScanTool() {
        File rootDir = Environment.getExternalStorageDirectory();
        List<File> dirs = new ArrayList<>();
        dirs.add(rootDir);
        if (rootDir != null && rootDir.listFiles() != null) {
            for (File f : rootDir.listFiles()) {
                if (f.isDirectory() && !f.isHidden()) dirs.add(f);
            }
        }
        int limit = Math.min(14, dirs.size());
        String[] names = new String[limit];
        names[0] = "📂 Internal Storage (Full Scan)";
        for (int i = 1; i < limit; i++) names[i] = "📁 " + dirs.get(i).getName();
        FileDialogs.showChoiceDialog(this, theme, "🧭 Select Folder to Scan", names, idx -> {
            File target = dirs.get(idx);
            enterToolScreen("🧭 " + target.getName(), "Scanning " + target.getName() + "...", true);
            bgExec.execute(() -> {
                Map<FileCategory, FileUtils.CategoryStat> stats = FileUtils.scanCategoryStats(this, target, false);
                List<FileItem> large = NativeScanner.scanLargeFiles(target, 10L * 1024L * 1024L, 60);
                int totalCount = 0;
                long totalSize = 0L;
                for (FileUtils.CategoryStat st : stats.values()) {
                    totalCount += st.count;
                    totalSize += st.size;
                }
                final int fc = totalCount;
                final long fs = totalSize;
                final List<FileItem> fl = large != null ? large : new ArrayList<>();
                Collections.sort(fl, (a, b) -> Long.compare(b.size, a.size));
                main.post(() -> {
                    if (activeToolTitle == null) return;
                    setBusy(false, target.getName() + ": " + fc + " files • " + FileUtils.formatSize(fs));
                    if (fl.isEmpty()) addEmptyResultMessage("No files >10 MB in " + target.getName());
                    else for (FileItem fi : fl) addRemovableFileRow(fi, fi.path);
                    AnimUtils.fadeSlideIn(contentCol);
                });
            });
        });
    }

    private void openQuickShareTool() {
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
        String[] names = new String[limit];
        for (int i = 0; i < limit; i++) {
            File c = candidates.get(i);
            names[i] = (c.isDirectory() ? "📁 " : "📄 ") + c.getName();
        }
        FileDialogs.showChoiceDialog(this, theme, "📤 Quick Share & Send", names, idx -> {
            File chosen = candidates.get(idx);
            if (chosen.isFile()) {
                try {
                    Uri uri = LocalFileProvider.getUriForFile(chosen);
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("*/*");
                    i.putExtra(Intent.EXTRA_STREAM, uri);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(i, "Quick Share " + chosen.getName()));
                } catch (Exception e) {
                    Toast.makeText(this, "Share failed", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Packaging folder as ZIP...", Toast.LENGTH_SHORT).show();
                bgExec.execute(() -> {
                    try {
                        File outZip = new File(getCacheDir(), chosen.getName() + ".zip");
                        if (outZip.exists()) outZip.delete();
                        List<File> src = new ArrayList<>();
                        src.add(chosen);
                        FileUtils.zipFiles(src, outZip, null);
                        Uri uri = LocalFileProvider.getUriForFile(outZip);
                        main.post(() -> {
                            Intent i = new Intent(Intent.ACTION_SEND);
                            i.setType("application/zip");
                            i.putExtra(Intent.EXTRA_STREAM, uri);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(i, "Quick Share " + outZip.getName()));
                        });
                    } catch (Exception e) {
                        main.post(() -> Toast.makeText(this, "Failed to package folder", Toast.LENGTH_SHORT).show());
                    }
                });
            }
        });
    }

    private void runDuplicateScan() {
        enterToolScreen("🔍 Duplicate Finder", "Scanning for duplicate files...", true);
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
                if (activeToolTitle == null) return;
                setBusy(false, "Found " + dupGroups.size() + " duplicate group(s)");
                if (dupGroups.isEmpty()) {
                    addEmptyResultMessage("No duplicate files found!");
                    return;
                }
                for (List<FileItem> dg : dupGroups) {
                    for (int i = 1; i < dg.size(); i++) {
                        addRemovableFileRow(dg.get(i), "Duplicate of " + dg.get(0).name);
                    }
                }
                AnimUtils.fadeSlideIn(contentCol);
            });
        });
    }

    private void runEmptyFolderScan() {
        enterToolScreen("📁 Empty Folders", "Scanning for empty folders...", true);
        bgExec.execute(() -> {
            List<File> empty = new ArrayList<>();
            findEmptyDirs(Environment.getExternalStorageDirectory(), empty, 0);
            main.post(() -> {
                if (activeToolTitle == null) return;
                setBusy(false, "Found " + empty.size() + " empty folder(s)");
                if (empty.isEmpty()) {
                    addEmptyResultMessage("No empty folders found!");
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
                        runEmptyFolderScan();
                    });
                }));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = UiUtils.dp(this, 12);
                contentCol.addView(cleanAll, lp);

                for (File dir : empty) {
                    addEmptyFolderRow(dir);
                }
                AnimUtils.fadeSlideIn(contentCol);
            });
        });
    }

    private void addEmptyFolderRow(File dir) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
        row.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 16)));

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText("📁 " + dir.getName());
        name.setTextColor(theme.textPrimary);
        name.setTextSize(14f);
        name.setTypeface(null, Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        txt.addView(name);

        TextView sub = new TextView(this);
        sub.setText(dir.getAbsolutePath());
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(11.5f);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.START);
        txt.addView(sub);
        row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView del = makePill("Delete", theme.danger, 0xFFFFFFFF);
        del.setOnClickListener(v -> bgExec.execute(() -> {
            boolean ok = dir.delete();
            main.post(() -> {
                if (ok) contentCol.removeView(row);
                Toast.makeText(this, ok ? "Removed " + dir.getName() : "Failed", Toast.LENGTH_SHORT).show();
            });
        }));
        row.addView(del);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 8);
        contentCol.addView(row, lp);
    }

    private void runLargeFileScan() {
        enterToolScreen("📦 Large Files (>50 MB)", "Scanning files > 50 MB...", true);
        bgExec.execute(() -> {
            List<FileItem> large = NativeScanner.scanLargeFiles(
                    Environment.getExternalStorageDirectory(), 50L * 1024L * 1024L, 60);
            if (large == null) large = new ArrayList<>();
            Collections.sort(large, (a, b) -> Long.compare(b.size, a.size));
            final List<FileItem> finalLarge = large;
            main.post(() -> {
                if (activeToolTitle == null) return;
                setBusy(false, "Found " + finalLarge.size() + " large file(s) (>50 MB)");
                if (finalLarge.isEmpty()) addEmptyResultMessage("No files larger than 50 MB found.");
                else for (FileItem fi : finalLarge) addRemovableFileRow(fi, fi.path);
                AnimUtils.fadeSlideIn(contentCol);
            });
        });
    }

    private void runApkScan() {
        enterToolScreen("📱 APK Cleaner", "Scanning APK installers...", true);
        bgExec.execute(() -> {
            List<FileItem> apks = NativeScanner.collectCategory(
                    Environment.getExternalStorageDirectory(), FileCategory.APK, false, 150);
            if (apks == null) apks = new ArrayList<>();
            final List<FileItem> finalApks = apks;
            main.post(() -> {
                if (activeToolTitle == null) return;
                setBusy(false, "Found " + finalApks.size() + " APK installer(s)");
                if (finalApks.isEmpty()) addEmptyResultMessage("No leftover APK installers found.");
                else for (FileItem fi : finalApks) addRemovableFileRow(fi, fi.path);
                AnimUtils.fadeSlideIn(contentCol);
            });
        });
    }

    private void addEmptyResultMessage(String msg) {
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextColor(theme.textSecondary);
        tv.setTextSize(14f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, UiUtils.dp(this, 36), 0, 0);
        contentCol.addView(tv);
    }

    private void addRemovableFileRow(FileItem fi, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 10), UiUtils.dp(this, 12), UiUtils.dp(this, 10));
        row.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(row);

        android.widget.ImageView preview = new android.widget.ImageView(this);
        preview.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int pSz = UiUtils.dp(this, 38);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(pSz, pSz);
        pLp.setMarginEnd(UiUtils.dp(this, 12));
        row.addView(preview, pLp);
        com.mfiles.app.util.FileIconHelper.loadIcon(this, fi, preview, theme, 0);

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

        selectableResults.add(fi.file);
        selectableRows.add(row);
        if (selectableResults.size() == 1) addToolsSelectionBar();

        TextView tick = new TextView(this);
        tick.setGravity(Gravity.CENTER);
        boolean checked = selectedPaths.contains(fi.path);
        tick.setText(checked ? "✓" : "");
        tick.setTextColor(0xFFFFFFFF);
        tick.setTextSize(12f);
        int cbSz = UiUtils.dp(this, 22);
        tick.setBackground(checked
                ? UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 6))
                : UiUtils.roundedRectStroke(0x00000000, theme.textMuted, UiUtils.dp(this, 1), UiUtils.dp(this, 6)));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(cbSz, cbSz);
        tLp.setMarginEnd(UiUtils.dp(this, 10));
        tick.setOnClickListener(v -> {
            if (selectedPaths.contains(fi.path)) selectedPaths.remove(fi.path);
            else selectedPaths.add(fi.path);
            boolean now = selectedPaths.contains(fi.path);
            tick.setText(now ? "✓" : "");
            tick.setBackground(now
                    ? UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 6))
                    : UiUtils.roundedRectStroke(0x00000000, theme.textMuted, UiUtils.dp(this, 1), UiUtils.dp(this, 6)));
        });
        row.addView(tick, 0, tLp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 8);
        contentCol.addView(row, lp);
    }

    private void addToolsSelectionBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, 0, 0, UiUtils.dp(this, 10));

        TextView selAll = makePill("☑ Select All", theme.bgCard, theme.textPrimary);
        selAll.setOnClickListener(v -> {
            boolean all = selectedPaths.size() == selectableResults.size() && !selectableResults.isEmpty();
            selectedPaths.clear();
            if (!all) for (File f : selectableResults) selectedPaths.add(f.getAbsolutePath());
            for (View r : selectableRows) {
                if (r instanceof LinearLayout && ((LinearLayout) r).getChildCount() > 0) {
                    View first = ((LinearLayout) r).getChildAt(0);
                    if (first instanceof TextView) {
                        boolean on = !all;
                        ((TextView) first).setText(on ? "✓" : "");
                        first.setBackground(on
                                ? UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 6))
                                : UiUtils.roundedRectStroke(0x00000000, theme.textMuted, UiUtils.dp(this, 1), UiUtils.dp(this, 6)));
                    }
                }
            }
            selAll.setText(all ? "☑ Select All" : "☐ Deselect All");
        });
        bar.addView(selAll);

        TextView trashSel = makePill("Trash Selected", theme.danger, 0xFFFFFFFF);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.setMarginStart(UiUtils.dp(this, 8));
        trashSel.setOnClickListener(v -> {
            if (selectedPaths.isEmpty()) {
                Toast.makeText(this, "Tick items first", Toast.LENGTH_SHORT).show();
                return;
            }
            bgExec.execute(() -> {
                int moved = 0;
                for (String p : new ArrayList<>(selectedPaths)) {
                    if (FileUtils.moveToTrash(this, new File(p))) moved++;
                }
                final int m = moved;
                main.post(() -> {
                    Toast.makeText(this, "Moved " + m + " item(s) to Bin", Toast.LENGTH_SHORT).show();
                    renderHomeTools();
                });
            });
        });
        bar.addView(trashSel, tLp);
        contentCol.addView(bar, 0);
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
        } else if (fi.category == FileCategory.APK) {
            FileDialogs.showApkDialog(this, fi.file, theme);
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
