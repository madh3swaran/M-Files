package com.mfiles.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import com.mfiles.app.provider.LocalFileProvider;
import com.mfiles.app.ui.dialog.FileDialogs;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileIconHelper;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hi-Tech Recycle Bin: loads trashed files asynchronously (zero main-thread I/O),
 * lets users view/preview, restore to original path, inspect properties, or delete permanently.
 */
public class RecycleBinActivity extends Activity {
    private ThemeManager theme;
    private LinearLayout listCol;
    private TextView statsBanner;
    private LinearLayout liveProgressPanel;
    private TextView liveProgressText;
    private com.mfiles.app.ui.view.WaveProgressView liveProgressBar;
    private final ExecutorService bgExec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private final java.util.Set<String> selectedTrashNames = new java.util.HashSet<>();
    private final List<BinRowData> currentRows = new ArrayList<>();
    private long currentTotalSize = 0L;

    private static class BinRowData {
        final FileUtils.TrashItem trashItem;
        final FileItem fileItem;
        final long size;
        BinRowData(FileUtils.TrashItem ti, FileItem fi, long size) {
            this.trashItem = ti;
            this.fileItem = fi;
            this.size = size;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PrefsManager prefs = new PrefsManager(this);
        theme = ThemeManager.fromContext(this, prefs.getThemeMode());
        getWindow().setStatusBarColor(theme.bgPrimary);
        getWindow().setNavigationBarColor(theme.bgPrimary);
        if (!theme.isDark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        buildUi();
        loadBinAsync();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        bgExec.shutdownNow();
    }

    private void buildUi() {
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
        title.setText("Recycle Bin");
        title.setTextColor(theme.textPrimary);
        title.setTextSize(19f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(UiUtils.dp(this, 14), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView restoreAll = makePill("Restore All", theme.accentSoft, theme.accent);
        restoreAll.setOnClickListener(v -> bgExec.execute(() -> {
            List<FileUtils.TrashItem> items = FileUtils.listTrashItems(this);
            if (items.isEmpty()) return;
            int ok = 0;
            for (FileUtils.TrashItem ti : items) {
                if (FileUtils.restoreFromTrash(this, ti)) ok++;
            }
            final int count = ok;
            main.post(() -> {
                Toast.makeText(this, "Restored " + count + " item(s)", Toast.LENGTH_SHORT).show();
                loadBinAsync();
            });
        }));
        LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        raLp.setMarginEnd(UiUtils.dp(this, 8));
        top.addView(restoreAll, raLp);

        TextView emptyBtn = makePill("Empty", theme.danger, 0xFFFFFFFF);
        emptyBtn.setOnClickListener(v -> FileDialogs.showConfirmDialog(this, theme, "Empty Recycle Bin?",
                "Permanently delete all items in Recycle Bin?", "Empty", this::liveEmptyBin));
        top.addView(emptyBtn);
        root.addView(top);

        statsBanner = new TextView(this);
        statsBanner.setText("Loading Recycle Bin...");
        statsBanner.setTextColor(theme.accent);
        statsBanner.setTextSize(12.5f);
        statsBanner.setTypeface(null, Typeface.BOLD);
        statsBanner.setBackgroundColor(theme.accentSoft);
        statsBanner.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 10), UiUtils.dp(this, 16), UiUtils.dp(this, 10));
        root.addView(statsBanner);

        liveProgressPanel = new LinearLayout(this);
        liveProgressPanel.setOrientation(LinearLayout.VERTICAL);
        liveProgressPanel.setBackgroundColor(theme.bgElevated);
        liveProgressPanel.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 10), UiUtils.dp(this, 16), UiUtils.dp(this, 10));
        liveProgressPanel.setVisibility(View.GONE);
        liveProgressText = new TextView(this);
        liveProgressText.setTextColor(theme.textPrimary);
        liveProgressText.setTextSize(12.5f);
        liveProgressText.setTypeface(null, Typeface.BOLD);
        liveProgressPanel.addView(liveProgressText);
        liveProgressBar = new com.mfiles.app.ui.view.WaveProgressView(this);
        liveProgressBar.setColors(theme.bgCard, theme.accent);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(this, 18));
        pbLp.topMargin = UiUtils.dp(this, 6);
        liveProgressPanel.addView(liveProgressBar, pbLp);
        root.addView(liveProgressPanel);

        ScrollView sv = new ScrollView(this);
        listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 14);
        listCol.setPadding(pad, pad, pad, UiUtils.dp(this, 28));
        sv.addView(listCol, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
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

    private void loadBinAsync() {
        bgExec.execute(() -> {
            List<BinRowData> rows = new ArrayList<>();
            long totalSize = 0L;
            try {
                List<FileUtils.TrashItem> items = FileUtils.listTrashItems(this);
                for (FileUtils.TrashItem ti : items) {
                    FileItem fi = new FileItem(ti.trashFile);
                    long sz = fi.isDirectory ? 0L : fi.size;
                    totalSize += sz;
                    rows.add(new BinRowData(ti, fi, sz));
                }
            } catch (Throwable ignored) {
            }
            final long finalTotal = totalSize;
            main.post(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    renderRows(rows, finalTotal);
                }
            });
        });
    }

    private void renderRows(List<BinRowData> rows, long totalSize) {
        listCol.removeAllViews();
        currentRows.clear();
        currentRows.addAll(rows);
        currentTotalSize = totalSize;
        statsBanner.setText(rows.size() + " item(s) in vault  •  " + FileUtils.formatSize(totalSize) + " recoverable");

        if (rows.isEmpty()) {
            selectedTrashNames.clear();
            TextView empty = new TextView(this);
            empty.setText("Recycle Bin is empty.\nDeleted files can be recovered here.");
            empty.setTextColor(theme.textSecondary);
            empty.setTextSize(14.5f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiUtils.dp(this, 48), 0, 0);
            listCol.addView(empty);
            return;
        }

        // Select All / Selected Actions Tick Bar
        LinearLayout selBar = new LinearLayout(this);
        selBar.setOrientation(LinearLayout.HORIZONTAL);
        selBar.setGravity(Gravity.CENTER_VERTICAL);
        selBar.setPadding(0, 0, 0, UiUtils.dp(this, 10));
        boolean allChecked = selectedTrashNames.size() == rows.size() && !rows.isEmpty();
        TextView selAllBtn = makePill(allChecked ? "☑ Select All" : "☐ Select All",
                allChecked ? theme.accent : theme.bgCard, allChecked ? 0xFFFFFFFF : theme.textPrimary);
        selAllBtn.setOnClickListener(v -> {
            if (allChecked) selectedTrashNames.clear();
            else for (BinRowData rd : rows) selectedTrashNames.add(rd.trashItem.trashName);
            renderRows(new ArrayList<>(currentRows), currentTotalSize);
        });
        selBar.addView(selAllBtn);

        if (!selectedTrashNames.isEmpty()) {
            TextView resSel = makePill("Restore (" + selectedTrashNames.size() + ")", theme.accentSoft, theme.accent);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMarginStart(UiUtils.dp(this, 8));
            resSel.setOnClickListener(v -> bgExec.execute(() -> {
                int ok = 0;
                for (BinRowData rd : currentRows) {
                    if (selectedTrashNames.contains(rd.trashItem.trashName)) {
                        if (FileUtils.restoreFromTrash(this, rd.trashItem)) ok++;
                    }
                }
                selectedTrashNames.clear();
                final int c = ok;
                main.post(() -> {
                    Toast.makeText(this, "Restored " + c + " item(s)", Toast.LENGTH_SHORT).show();
                    loadBinAsync();
                });
            }));
            selBar.addView(resSel, rlp);

            TextView delSel = makePill("Delete (" + selectedTrashNames.size() + ")", theme.danger, 0xFFFFFFFF);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.setMarginStart(UiUtils.dp(this, 8));
            delSel.setOnClickListener(v -> FileDialogs.showConfirmDialog(this, theme,
                    "Delete Selected?", "Permanently delete " + selectedTrashNames.size() + " selected item(s)?",
                    "Delete", () -> bgExec.execute(() -> {
                        for (BinRowData rd : currentRows) {
                            if (selectedTrashNames.contains(rd.trashItem.trashName)) {
                                FileUtils.deleteNative(this, rd.trashItem.trashFile, null, new int[]{0}, 1);
                                java.io.File meta = new java.io.File(rd.trashItem.trashFile.getParentFile(), rd.trashItem.trashName + ".meta");
                                if (meta.exists()) meta.delete();
                            }
                        }
                        selectedTrashNames.clear();
                        main.post(this::loadBinAsync);
                    })));
            selBar.addView(delSel, dlp);
        }
        listCol.addView(selBar);

        for (BinRowData rowData : rows) {
            FileUtils.TrashItem ti = rowData.trashItem;
            FileItem fi = rowData.fileItem;
            String displayName = ti.trashName.replaceFirst("^\\d+_", "");

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
            card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
            AnimUtils.attachTouchAnim(card);

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            ImageView icon = new ImageView(this);
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            int iconSz = UiUtils.dp(this, 44);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSz, iconSz);
            iconLp.setMarginEnd(UiUtils.dp(this, 12));
            topRow.addView(icon, iconLp);
            FileIconHelper.loadIcon(this, fi, icon, theme);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView nameTv = new TextView(this);
            nameTv.setText(displayName);
            nameTv.setTextColor(theme.textPrimary);
            nameTv.setTextSize(15f);
            nameTv.setTypeface(null, Typeface.BOLD);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            info.addView(nameTv);

            TextView metaTv = new TextView(this);
            metaTv.setText(FileUtils.formatSize(rowData.size) + "  •  Deleted " + FileUtils.formatDate(ti.deletedAt));
            metaTv.setTextColor(theme.textSecondary);
            metaTv.setTextSize(11.5f);
            info.addView(metaTv);

            if (ti.originalPath != null && !ti.originalPath.isEmpty()) {
                TextView origTv = new TextView(this);
                origTv.setText("From: " + ti.originalPath);
                origTv.setTextColor(theme.textMuted);
                origTv.setTextSize(11f);
                origTv.setSingleLine(true);
                origTv.setEllipsize(TextUtils.TruncateAt.START);
                info.addView(origTv);
            }
            topRow.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            boolean isTicked = selectedTrashNames.contains(ti.trashName);
            TextView tick = new TextView(this);
            tick.setGravity(Gravity.CENTER);
            tick.setText(isTicked ? "✓" : "");
            tick.setTextColor(0xFFFFFFFF);
            tick.setTextSize(12.5f);
            tick.setTypeface(null, Typeface.BOLD);
            int cbSz = UiUtils.dp(this, 24);
            tick.setBackground(isTicked
                    ? UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 6))
                    : UiUtils.roundedRectStroke(0x00000000, theme.textMuted, UiUtils.dp(this, 1), UiUtils.dp(this, 6)));
            tick.setOnClickListener(v -> {
                if (isTicked) selectedTrashNames.remove(ti.trashName);
                else selectedTrashNames.add(ti.trashName);
                renderRows(new ArrayList<>(currentRows), currentTotalSize);
            });
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(cbSz, cbSz);
            tLp.setMarginStart(UiUtils.dp(this, 8));
            topRow.addView(tick, tLp);
            card.addView(topRow);

            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            actRow.setGravity(Gravity.END);
            actRow.setPadding(0, UiUtils.dp(this, 10), 0, 0);

            if (!fi.isDirectory) {
                TextView previewBtn = makePill("View", theme.bgElevated, theme.textPrimary);
                previewBtn.setOnClickListener(v -> previewTrashedFile(fi));
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.setMarginEnd(UiUtils.dp(this, 6));
                actRow.addView(previewBtn, pLp);
            }

            TextView infoBtn = makePill("Info", theme.bgElevated, theme.textPrimary);
            infoBtn.setOnClickListener(v -> FileDialogs.showPropertiesDialog(this, fi, theme));
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            iLp.setMarginEnd(UiUtils.dp(this, 6));
            actRow.addView(infoBtn, iLp);

            TextView restoreBtn = makePill("↺ Restore", theme.accentSoft, theme.accent);
            restoreBtn.setOnClickListener(v -> bgExec.execute(() -> {
                boolean ok = FileUtils.restoreFromTrash(this, ti);
                main.post(() -> {
                    Toast.makeText(this, ok ? "Restored " + displayName : "Restore failed", Toast.LENGTH_SHORT).show();
                    loadBinAsync();
                });
            }));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMarginEnd(UiUtils.dp(this, 6));
            actRow.addView(restoreBtn, rLp);

            TextView delBtn = makePill("Delete", theme.danger, 0xFFFFFFFF);
            delBtn.setOnClickListener(v -> FileDialogs.showConfirmDialog(this, theme,
                    "Delete Permanently?", "Remove " + displayName + " forever?", "Delete", () ->
                            liveDeleteSingle(ti, displayName, card)));
            actRow.addView(delBtn);

            card.addView(actRow);
            card.setOnClickListener(v -> {
                if (!fi.isDirectory) previewTrashedFile(fi);
            });

            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = UiUtils.dp(this, 10);
            listCol.addView(card, cLp);
        }
        AnimUtils.fadeSlideIn(listCol);
    }

    private void liveDeleteSingle(FileUtils.TrashItem ti, String displayName, View card) {
        liveProgressPanel.setVisibility(View.VISIBLE);
        liveProgressText.setText("Deleting: " + displayName + "...");
        liveProgressBar.setProgress(0);
        bgExec.execute(() -> {
            int total = Math.max(1, countFiles(ti.trashFile));
            int[] done = {0};
            deleteWithLiveCallback(ti.trashFile, done, total);
                        java.io.File meta = new java.io.File(ti.trashFile.getParentFile(), ti.trashName + ".meta");
            if (meta.exists()) meta.delete();
            main.post(() -> {
                listCol.removeView(card);
                liveProgressBar.setProgress(1.0f);
                liveProgressText.setText("Deleted " + displayName);
                main.postDelayed(() -> {
                    liveProgressPanel.setVisibility(View.GONE);
                    loadBinAsync();
                }, 400);
            });
        });
    }

    private void liveEmptyBin() {
        liveProgressPanel.setVisibility(View.VISIBLE);
        liveProgressText.setText("Preparing live deletion...");
        liveProgressBar.setProgress(0);
        bgExec.execute(() -> {
            List<FileUtils.TrashItem> items = FileUtils.listTrashItems(this);
            int total = 0;
            for (FileUtils.TrashItem ti : items) total += Math.max(1, countFiles(ti.trashFile));
            final int totalCount = Math.max(1, total);
            int[] done = {0};
            for (FileUtils.TrashItem ti : items) {
                deleteWithLiveCallback(ti.trashFile, done, totalCount);
                            java.io.File meta = new java.io.File(ti.trashFile.getParentFile(), ti.trashName + ".meta");
            if (meta.exists()) meta.delete();
            }
            main.post(() -> {
                liveProgressBar.setProgress(1.0f);
                liveProgressText.setText("Recycle Bin emptied (" + done[0] + " files deleted)");
                main.postDelayed(() -> {
                    liveProgressPanel.setVisibility(View.GONE);
                    loadBinAsync();
                }, 500);
            });
        });
    }

    private int countFiles(java.io.File f) {
        if (f == null || !f.exists()) return 0;
        if (!f.isDirectory()) return 1;
        java.io.File[] children = f.listFiles();
        int c = 1;
        if (children != null) {
            for (java.io.File ch : children) c += countFiles(ch);
        }
        return c;
    }

    private void deleteWithLiveCallback(java.io.File f, int[] done, int total) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            java.io.File[] children = f.listFiles();
            if (children != null) {
                for (java.io.File ch : children) deleteWithLiveCallback(ch, done, total);
            }
        }
        String name = f.getName();
        f.delete();
        done[0]++;
        int pct = Math.min(100, (done[0] * 100) / Math.max(1, total));
        main.post(() -> {
            liveProgressBar.setProgress(pct / 100f);
            liveProgressText.setText("Deleting (" + done[0] + "/" + total + "): " + name);
        });
    }

    private void previewTrashedFile(FileItem item) {
        if (item.category == FileCategory.IMAGE) {
            Intent i = new Intent(this, ImageViewerActivity.class);
            i.putExtra(ImageViewerActivity.EXTRA_PATH, item.path);
            startActivity(i);
        } else if (FileCategory.isEditableText(item.extension)) {
            Intent i = new Intent(this, TextEditorActivity.class);
            i.putExtra(TextEditorActivity.EXTRA_PATH, item.path);
            startActivity(i);
        } else {
            try {
                Uri uri = LocalFileProvider.getUriForFile(item.file);
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, item.mimeType);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(intent, "Open"));
            } catch (Exception e) {
                FileDialogs.showPropertiesDialog(this, item, theme);
            }
        }
    }
}
