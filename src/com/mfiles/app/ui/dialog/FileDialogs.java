package com.mfiles.app.ui.dialog;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.model.FileItem;
import com.mfiles.app.provider.LocalFileProvider;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import java.io.File;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Material 3 rounded-corner (24dp) dialogs, flush half-screen bottom intro sheet, and changelog modal.
 */
public class FileDialogs {

    public interface TextCallback { void onSubmit(String text); }
    public interface SortCallback { void onSortSelected(int sortBy, boolean asc); }
    public interface ChoiceCallback { void onChoice(int index); }

    /**
     * Flush half-screen bottom sheet intro (50% of screen height, edge-to-edge bottom).
     */
    public static void showHalfScreenIntro(Context ctx, ThemeManager theme, boolean needsPerm, Runnable onGrantAndStart) {
        Dialog dialog = new Dialog(ctx, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.setCancelable(false);

        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int sheetH = (int) (screenH * 0.50f);

        LinearLayout sheet = new LinearLayout(ctx);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(UiUtils.topRoundedRect(theme.bgCard, theme.divider, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 28)));
        int pad = UiUtils.dp(ctx, 22);
        sheet.setPadding(pad, UiUtils.dp(ctx, 12), pad, UiUtils.dp(ctx, 20));

        // Drag handle pill
        View handle = new View(ctx);
        handle.setBackground(UiUtils.roundedRect(theme.textMuted, UiUtils.dp(ctx, 3)));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(UiUtils.dp(ctx, 42), UiUtils.dp(ctx, 5));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.bottomMargin = UiUtils.dp(ctx, 16);
        sheet.addView(handle, hLp);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);

        long buildNum = 5L;
        try {
            android.content.pm.PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            buildNum = android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception ignored) {
        }

        TextView badge = new TextView(ctx);
        badge.setText("M FILES  •  BUILD " + buildNum);
        badge.setTextColor(theme.accent);
        badge.setTextSize(11f);
        badge.setTypeface(android.graphics.Typeface.MONOSPACE, Typeface.BOLD);
        badge.setPadding(UiUtils.dp(ctx, 10), UiUtils.dp(ctx, 4), UiUtils.dp(ctx, 10), UiUtils.dp(ctx, 4));
        badge.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(ctx, 10)));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        content.addView(badge, bLp);

        TextView title = new TextView(ctx);
        title.setText("Modern File Explorer");
        title.setTextColor(theme.textPrimary);
        title.setTextSize(22f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, UiUtils.dp(ctx, 10), 0, UiUtils.dp(ctx, 8));
        content.addView(title);

        TextView desc = new TextView(ctx);
        desc.setText("⚡  Native C99 engine for instant folder & media browsing\n"
                + "🧰  Smart Tools: Quick Share, Duplicates, Empty Folders & Vault\n"
                + "☑  One-tap tick boxes & dual-pane drag-and-drop\n"
                + "🔄  Built-in GitHub updates & background notifications");
        desc.setTextColor(theme.textSecondary);
        desc.setTextSize(13f);
        desc.setLineSpacing(0, 1.35f);
        desc.setPadding(UiUtils.dp(ctx, 12), UiUtils.dp(ctx, 12), UiUtils.dp(ctx, 12), UiUtils.dp(ctx, 12));
        desc.setBackground(UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 16)));
        content.addView(desc);

        sv.addView(content);
        sheet.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView cta = makePillBtn(ctx,
                needsPerm ? "Grant Storage Permission & Start" : "Get Started",
                theme.accent, 0xFFFFFFFF, v -> {
                    dialog.dismiss();
                    onGrantAndStart.run();
                });
        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctaLp.topMargin = UiUtils.dp(ctx, 12);
        sheet.addView(cta, ctaLp);

        dialog.setContentView(sheet);

        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.getDecorView().setPadding(0, 0, 0, 0);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = sheetH;
            lp.gravity = Gravity.BOTTOM;
            lp.dimAmount = 0.55f;
            w.setAttributes(lp);
        }
        dialog.show();
        AnimUtils.slideUpFromBottom(sheet, sheetH);
    }

    public static void showChangelogDialog(Context ctx, ThemeManager theme, long versionCode) {
        LinearLayout box = createDialogBox(ctx, theme,
                (theme.isAnime ? "✨ What's New — Build " : "What's New — Build ") + versionCode);
        final AlertDialog[] holder = new AlertDialog[1];

        TextView body = new TextView(ctx);
        body.setText("• Build " + versionCode + ": Native C99 scanner, Smart Tools (Grid), & E2EE Hidden Storage.\n"
                + "• Character icon packs for DBZ, Pokémon, Avengers & Harry Potter (non-repeating).\n"
                + "• Password-protected Wi-Fi Sharing for files & full folders with ZIP download.\n"
                + "• Live Recycle Bin deletion with mathematical wave progress & GitHub update alerts.");
        body.setTextColor(theme.textSecondary);
        body.setTextSize(13.5f);
        body.setLineSpacing(0, 1.25f);
        body.setPadding(0, 0, 0, UiUtils.dp(ctx, 18));
        box.addView(body);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setGravity(Gravity.END);
        btnRow.addView(makePillBtn(ctx, "Awesome!", theme.accent, 0xFFFFFFFF, v -> {
            if (holder[0] != null) holder[0].dismiss();
        }));
        box.addView(btnRow);
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    private static AlertDialog showRoundedDialog(Context ctx, ThemeManager theme, View content) {
        AlertDialog dialog = new AlertDialog.Builder(ctx).setView(content).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(UiUtils.roundedRectStroke(
                    theme.bgCard, theme.divider, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 24)));
        }
        dialog.show();
        AnimUtils.popIn(content);
        return dialog;
    }

    private static LinearLayout createDialogBox(Context ctx, ThemeManager theme, String title) {
        int pad = UiUtils.dp(ctx, 22);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, UiUtils.dp(ctx, 18));

        TextView titleTv = new TextView(ctx);
        titleTv.setText(title);
        titleTv.setTextColor(theme.textPrimary);
        titleTv.setTextSize(19f);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setPadding(0, 0, 0, UiUtils.dp(ctx, 12));
        box.addView(titleTv);
        return box;
    }

    private static TextView makePillBtn(Context ctx, String label, int bg, int fg, View.OnClickListener onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(fg);
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(UiUtils.dp(ctx, 18), UiUtils.dp(ctx, 11), UiUtils.dp(ctx, 18), UiUtils.dp(ctx, 11));
        btn.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(ctx, 20)));
        AnimUtils.attachTouchAnim(btn);
        btn.setOnClickListener(onClick);
        return btn;
    }

    public static void showChoiceDialog(Context ctx, ThemeManager theme, String title, String[] items, ChoiceCallback cb) {
        LinearLayout box = createDialogBox(ctx, theme, title);
        final AlertDialog[] holder = new AlertDialog[1];

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView row = new TextView(ctx);
            row.setText(items[i]);
            row.setTextColor(theme.textPrimary);
            row.setTextSize(15f);
            row.setPadding(UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 12), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 12));
            row.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(ctx, 14)));
            AnimUtils.attachTouchAnim(row);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiUtils.dp(ctx, 8);
            row.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                cb.onChoice(idx);
            });
            box.addView(row, lp);
        }
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    public static void showConfirmDialog(Context ctx, ThemeManager theme, String title, String message,
                                         String positiveLabel, Runnable onConfirm) {
        LinearLayout box = createDialogBox(ctx, theme, title);
        final AlertDialog[] holder = new AlertDialog[1];

        TextView msg = new TextView(ctx);
        msg.setText(message);
        msg.setTextColor(theme.textSecondary);
        msg.setTextSize(14f);
        msg.setPadding(0, 0, 0, UiUtils.dp(ctx, 18));
        box.addView(msg);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        btnRow.addView(makePillBtn(ctx, "Cancel", theme.bgElevated, theme.textPrimary, v -> {
            if (holder[0] != null) holder[0].dismiss();
        }));

        TextView ok = makePillBtn(ctx, positiveLabel, theme.accent, 0xFFFFFFFF, v -> {
            if (holder[0] != null) holder[0].dismiss();
            onConfirm.run();
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okLp.setMarginStart(UiUtils.dp(ctx, 10));
        btnRow.addView(ok, okLp);

        box.addView(btnRow);
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    public static void showInputDialog(Context ctx, ThemeManager theme, String title, String hint, String initial, TextCallback cb) {
        LinearLayout box = createDialogBox(ctx, theme, title);
        final AlertDialog[] holder = new AlertDialog[1];

        EditText input = new EditText(ctx);
        input.setHint(hint);
        input.setHintTextColor(theme.textMuted);
        input.setTextColor(theme.textPrimary);
        input.setTextSize(15f);
        input.setPadding(UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 12), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 12));
        input.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(ctx, 14)));
        if (initial != null) {
            input.setText(initial);
            input.setSelection(initial.length());
        }
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.bottomMargin = UiUtils.dp(ctx, 18);
        box.addView(input, inLp);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        btnRow.addView(makePillBtn(ctx, "Cancel", theme.bgElevated, theme.textPrimary, v -> {
            if (holder[0] != null) holder[0].dismiss();
        }));

        TextView ok = makePillBtn(ctx, "Confirm", theme.accent, 0xFFFFFFFF, v -> {
            String val = input.getText().toString().trim();
            if (holder[0] != null) holder[0].dismiss();
            if (!val.isEmpty()) cb.onSubmit(val);
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okLp.setMarginStart(UiUtils.dp(ctx, 10));
        btnRow.addView(ok, okLp);

        box.addView(btnRow);
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    public static void showSortDialog(Context ctx, ThemeManager theme, int currentSort, boolean currentAsc, SortCallback cb) {
        String[] options = {
                "Name (A → Z)", "Name (Z → A)",
                "Date (Newest first)", "Date (Oldest first)",
                "Size (Largest first)", "Size (Smallest first)",
                "Type (A → Z)"
        };
        int checked = 0;
        if (currentSort == PrefsManager.SORT_NAME) checked = currentAsc ? 0 : 1;
        else if (currentSort == PrefsManager.SORT_DATE) checked = currentAsc ? 3 : 2;
        else if (currentSort == PrefsManager.SORT_SIZE) checked = currentAsc ? 5 : 4;
        else if (currentSort == PrefsManager.SORT_TYPE) checked = 6;

        LinearLayout box = createDialogBox(ctx, theme, theme.isAnime ? "⚡ Sort Order" : "Sort By");
        final AlertDialog[] holder = new AlertDialog[1];

        for (int i = 0; i < options.length; i++) {
            final int which = i;
            boolean active = (i == checked);
            TextView row = new TextView(ctx);
            row.setText((active ? (theme.isAnime ? "★ " : "✓ ") : "    ") + options[i]);
            row.setTextColor(active ? theme.accent : theme.textPrimary);
            row.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            row.setTextSize(14.5f);
            row.setPadding(UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 11), UiUtils.dp(ctx, 14), UiUtils.dp(ctx, 11));
            row.setBackground(UiUtils.roundedRect(active ? theme.accentSoft : theme.bgElevated, UiUtils.dp(ctx, 14)));
            AnimUtils.attachTouchAnim(row);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiUtils.dp(ctx, 6);
            row.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                switch (which) {
                    case 0: cb.onSortSelected(PrefsManager.SORT_NAME, true); break;
                    case 1: cb.onSortSelected(PrefsManager.SORT_NAME, false); break;
                    case 2: cb.onSortSelected(PrefsManager.SORT_DATE, false); break;
                    case 3: cb.onSortSelected(PrefsManager.SORT_DATE, true); break;
                    case 4: cb.onSortSelected(PrefsManager.SORT_SIZE, false); break;
                    case 5: cb.onSortSelected(PrefsManager.SORT_SIZE, true); break;
                    case 6: cb.onSortSelected(PrefsManager.SORT_TYPE, true); break;
                }
            });
            box.addView(row, lp);
        }
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    public static void showPropertiesDialog(Context ctx, FileItem item, ThemeManager theme) {
        LinearLayout box = createDialogBox(ctx, theme, theme.isAnime ? "🔮 File Properties" : "Properties");
        final AlertDialog[] holder = new AlertDialog[1];

        ScrollView sv = new ScrollView(ctx);
        LinearLayout propsCol = new LinearLayout(ctx);
        propsCol.setOrientation(LinearLayout.VERTICAL);
        sv.addView(propsCol);

        addPropRow(ctx, propsCol, "Name", item.name, theme);
        addPropRow(ctx, propsCol, "Path", item.path, theme);
        addPropRow(ctx, propsCol, "Type", item.isDirectory ? "Directory" : (item.category.label + " (" + item.mimeType + ")"), theme);
        addPropRow(ctx, propsCol, "Permissions", item.permissions, theme);
        addPropRow(ctx, propsCol, "Modified", FileUtils.formatDate(item.lastModified), theme);

        TextView sizeVal = addPropRow(ctx, propsCol, "Size",
                item.isDirectory ? "Calculating..." : FileUtils.formatSize(item.size) + " (" + item.size + " B)", theme);
        TextView md5Val = item.isDirectory ? null : addPropRow(ctx, propsCol, "MD5", "Computing...", theme);
        TextView shaVal = item.isDirectory ? null : addPropRow(ctx, propsCol, "SHA-256", "Computing...", theme);

        Handler main = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            if (item.isDirectory) {
                long total = FileUtils.calculateDirSize(item.file);
                main.post(() -> sizeVal.setText(FileUtils.formatSize(total) + " (" + item.childCount + " direct items)"));
            } else {
                String md5 = FileUtils.computeHash(item.file, "MD5");
                String sha = FileUtils.computeHash(item.file, "SHA-256");
                main.post(() -> {
                    if (md5Val != null) md5Val.setText(md5);
                    if (shaVal != null) shaVal.setText(sha);
                });
            }
        });

        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(ctx, 280));
        svLp.bottomMargin = UiUtils.dp(ctx, 16);
        box.addView(sv, svLp);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        btnRow.addView(makePillBtn(ctx, "Copy Path", theme.bgElevated, theme.textPrimary, v -> {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Path", item.path));
                Toast.makeText(ctx, "Path copied", Toast.LENGTH_SHORT).show();
            }
        }));

        TextView close = makePillBtn(ctx, "Close", theme.accent, 0xFFFFFFFF, v -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMarginStart(UiUtils.dp(ctx, 10));
        btnRow.addView(close, clp);

        box.addView(btnRow);
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    private static TextView addPropRow(Context ctx, LinearLayout parent, String label, String value, ThemeManager theme) {
        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextSize(11f);
        lbl.setTextColor(theme.accent);
        lbl.setTypeface(null, Typeface.BOLD);
        lbl.setPadding(0, UiUtils.dp(ctx, 8), 0, 0);
        parent.addView(lbl);

        TextView val = new TextView(ctx);
        val.setText(value);
        val.setTextSize(13f);
        val.setTextColor(theme.textPrimary);
        val.setTextIsSelectable(true);
        parent.addView(val);
        return val;
    }

    public static void showApkDialog(Context ctx, File apkFile, ThemeManager theme) {
        PackageManager pm = ctx.getPackageManager();
        PackageInfo info = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), PackageManager.GET_PERMISSIONS);
        StringBuilder sb = new StringBuilder();
        if (info != null && info.applicationInfo != null) {
            info.applicationInfo.sourceDir = apkFile.getAbsolutePath();
            info.applicationInfo.publicSourceDir = apkFile.getAbsolutePath();
            CharSequence appLabel = info.applicationInfo.loadLabel(pm);
            sb.append("App Name: ").append(appLabel).append("\n");
            sb.append("Package: ").append(info.packageName).append("\n");
            long vc = android.os.Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            sb.append("Version: ").append(info.versionName).append(" (").append(vc).append(")\n");
            sb.append("Min SDK: ").append(info.applicationInfo.minSdkVersion).append("\n");
            sb.append("Size: ").append(FileUtils.formatSize(apkFile.length())).append("\n");
            if (info.requestedPermissions != null && info.requestedPermissions.length > 0) {
                sb.append("\nPermissions (").append(info.requestedPermissions.length).append("):\n");
                int max = Math.min(8, info.requestedPermissions.length);
                for (int i = 0; i < max; i++) {
                    sb.append("• ").append(info.requestedPermissions[i].replace("android.permission.", "")).append("\n");
                }
                if (info.requestedPermissions.length > max) {
                    sb.append("...and ").append(info.requestedPermissions.length - max).append(" more");
                }
            }
        } else {
            sb.append("Unable to parse APK metadata.\nSize: ").append(FileUtils.formatSize(apkFile.length()));
        }

        showConfirmDialog(ctx, theme, "APK Inspector", sb.toString(), "Install", () -> installApk(ctx, apkFile));
    }

    private static File pendingInstallApk = null;

    public static void resumePendingApkInstall(Context ctx) {
        if (pendingInstallApk == null) return;
        if (Build.VERSION.SDK_INT >= 26 && !ctx.getPackageManager().canRequestPackageInstalls()) return;
        File apk = pendingInstallApk;
        pendingInstallApk = null;
        if (apk.exists()) {
            installApk(ctx, apk);
        }
    }

    public static void installApk(Context ctx, File apkFile) {
        if (apkFile == null || !apkFile.exists()) {
            Toast.makeText(ctx, "APK file not found", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 26 && !ctx.getPackageManager().canRequestPackageInstalls()) {
                pendingInstallApk = apkFile;
                Toast.makeText(ctx, "Allow M Files to install apps — installer will open automatically", Toast.LENGTH_LONG).show();
                Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + ctx.getPackageName()));
                if (!(ctx instanceof Activity)) {
                    perm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                ctx.startActivity(perm);
                return;
            }
            pendingInstallApk = null;
            Uri uri = LocalFileProvider.getUriForFile(apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.setClipData(ClipData.newUri(ctx.getContentResolver(), apkFile.getName(), uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (!(ctx instanceof Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            List<ResolveInfo> resolved = ctx.getPackageManager().queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY);
            for (ResolveInfo ri : resolved) {
                if (ri.activityInfo != null && ri.activityInfo.packageName != null) {
                    ctx.grantUriPermission(ri.activityInfo.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
            }
            try {
                ctx.startActivity(intent);
            } catch (Throwable primaryErr) {
                Intent fb = new Intent(Intent.ACTION_INSTALL_PACKAGE);
                fb.setData(uri);
                fb.setClipData(ClipData.newUri(ctx.getContentResolver(), apkFile.getName(), uri));
                fb.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
                fb.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (!(ctx instanceof Activity)) {
                    fb.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                ctx.startActivity(fb);
            }
        } catch (Throwable e) {
            Toast.makeText(ctx, "Unable to launch installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public static void showLicenseDialog(Context ctx, ThemeManager theme) {
        LinearLayout box = createDialogBox(ctx, theme, "MIT License & Source");
        final AlertDialog[] holder = new AlertDialog[1];

        ScrollView sv = new ScrollView(ctx);
        TextView tv = new TextView(ctx);
        tv.setText("M Files — Pure Java Android File Manager\n"
                + "Developer: Mady (@madh3swaran)\n\n"
                + "MIT License\n\n"
                + "Copyright (c) 2026 Mady\n\n"
                + "Permission is hereby granted, free of charge, to any person obtaining a copy "
                + "of this software and associated documentation files (the \"Software\"), to deal "
                + "in the Software without restriction, including without limitation the rights "
                + "to use, copy, modify, merge, publish, distribute, sublicense, and/or sell "
                + "copies of the Software, and to permit persons to whom the Software is "
                + "furnished to do so, subject to the following conditions:\n\n"
                + "The above copyright notice and this permission notice shall be included in all "
                + "copies or substantial portions of the Software.\n\n"
                + "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND.");
        tv.setTextColor(theme.textSecondary);
        tv.setTextSize(12.5f);
        sv.addView(tv);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(ctx, 240));
        svLp.bottomMargin = UiUtils.dp(ctx, 14);
        box.addView(sv, svLp);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setGravity(Gravity.END);
        btnRow.addView(makePillBtn(ctx, "Close", theme.accent, 0xFFFFFFFF, v -> {
            if (holder[0] != null) holder[0].dismiss();
        }));
        box.addView(btnRow);
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    public static void showThanksDialog(Context ctx, ThemeManager theme) {
        LinearLayout box = createDialogBox(ctx, theme, "Thanks & Credits");
        final AlertDialog[] holder = new AlertDialog[1];

        TextView tv = new TextView(ctx);
        tv.setText("Special thanks to Rendy for the clean & modern Dashboard UI design inspiration.\n\n"
                + "Designer: @designbyrendy\n"
                + "Figma: https://www.figma.com/@designbyrendy");
        tv.setTextColor(theme.textSecondary);
        tv.setTextSize(13.5f);
        tv.setPadding(0, 0, 0, UiUtils.dp(ctx, 16));
        box.addView(tv);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);

        btnRow.addView(makePillBtn(ctx, "Close", theme.bgElevated, theme.textPrimary, v -> {
            if (holder[0] != null) holder[0].dismiss();
        }));

        TextView openFigma = makePillBtn(ctx, "Open Figma", theme.accent, 0xFFFFFFFF, v -> {
            if (holder[0] != null) holder[0].dismiss();
            try {
                ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.figma.com/@designbyrendy")));
            } catch (Exception ignored) {
            }
        });
        LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oLp.setMarginStart(UiUtils.dp(ctx, 10));
        btnRow.addView(openFigma, oLp);

        box.addView(btnRow);
        holder[0] = showRoundedDialog(ctx, theme, box);
    }

    public static class ProgressDialogController {
        private final AlertDialog dialog;
        private final ProgressBar bar;
        private final TextView status;
        public final AtomicBoolean cancelled = new AtomicBoolean(false);

        public ProgressDialogController(Context ctx, ThemeManager theme, String title) {
            LinearLayout box = createDialogBox(ctx, theme, title);

            status = new TextView(ctx);
            status.setText("Preparing...");
            status.setTextColor(theme.textSecondary);
            status.setTextSize(13f);
            box.addView(status);

            bar = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
            bar.setIndeterminate(false);
            bar.setMax(100);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = UiUtils.dp(ctx, 12);
            lp.bottomMargin = UiUtils.dp(ctx, 16);
            box.addView(bar, lp);

            LinearLayout btnRow = new LinearLayout(ctx);
            btnRow.setGravity(Gravity.END);
            btnRow.addView(makePillBtn(ctx, "Cancel", theme.bgElevated, theme.textPrimary, v -> cancelled.set(true)));
            box.addView(btnRow);

            dialog = new AlertDialog.Builder(ctx).setView(box).setCancelable(false).create();
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(UiUtils.roundedRectStroke(
                        theme.bgCard, theme.divider, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 24)));
            }
            dialog.show();
        }

        public void update(String name, int processed, int total) {
            status.setText(name);
            int pct = total > 0 ? Math.min(100, (processed * 100) / total) : 0;
            bar.setProgress(pct);
        }

        public void dismiss() {
            if (dialog.isShowing()) dialog.dismiss();
        }
    }
}
