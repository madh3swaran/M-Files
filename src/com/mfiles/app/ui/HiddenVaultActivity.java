package com.mfiles.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.hardware.biometrics.BiometricPrompt;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import com.mfiles.app.util.VaultCrypto;
import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

/**
 * E2EE Hidden Storage Vault protected by Password + BiometricPrompt (Fingerprint & Face Lock).
 */
public class HiddenVaultActivity extends Activity {
    private ThemeManager theme;
    private LinearLayout root;
    private boolean openingPreview = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PrefsManager prefs = new PrefsManager(this);
        theme = ThemeManager.fromContext(this, prefs.getThemeMode());
        getWindow().setStatusBarColor(theme.bgPrimary);
        getWindow().setNavigationBarColor(theme.bgPrimary);
        if (!theme.isDark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bgPrimary);
        setContentView(root);

        if (!VaultCrypto.isVaultSetup(this)) {
            renderSetupScreen();
        } else if (!VaultCrypto.isUnlocked()) {
            renderLockScreen();
            triggerBiometric();
        } else {
            renderVaultContent();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        openingPreview = false;
        if (VaultCrypto.isVaultSetup(this) && !VaultCrypto.isUnlocked()) {
            renderLockScreen();
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!openingPreview) {
            VaultCrypto.lock();
            finish();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations() && !openingPreview) {
            VaultCrypto.lock();
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        VaultCrypto.lock();
    }

    private void renderSetupScreen() {
        root.removeAllViews();
        addTopBar("Setup Hidden Storage");

        LinearLayout card = makeCenterCard();
        TextView h = new TextView(this);
        h.setText("Create E2EE Vault Password");
        h.setTextColor(theme.textPrimary);
        h.setTextSize(19f);
        h.setTypeface(null, Typeface.BOLD);
        card.addView(h);

        TextView sub = new TextView(this);
        sub.setText("Files inside Hidden Storage are encrypted on-device using AES-256-GCM. Only your password, fingerprint, or face unlock can decrypt them.");
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(13f);
        sub.setPadding(0, UiUtils.dp(this, 6), 0, UiUtils.dp(this, 16));
        card.addView(sub);

        EditText pwd = makePasswordField("Enter password (min 4 chars)");
        card.addView(pwd);

        TextView btn = makeBtn("Create & Unlock Vault", theme.accent, 0xFFFFFFFF);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = UiUtils.dp(this, 14);
        btn.setOnClickListener(v -> {
            String p = pwd.getText().toString();
            if (p.length() < 4) {
                Toast.makeText(this, "Password must be at least 4 characters", Toast.LENGTH_SHORT).show();
                return;
            }
            if (VaultCrypto.setupVault(this, p)) {
                Toast.makeText(this, "E2EE Vault created!", Toast.LENGTH_SHORT).show();
                renderVaultContent();
            } else {
                Toast.makeText(this, "Setup failed", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(btn, bLp);
        root.addView(card);
    }

    private void renderLockScreen() {
        root.removeAllViews();
        addTopBar("Hidden Storage");

        LinearLayout card = makeCenterCard();
        TextView h = new TextView(this);
        h.setText("🔒 Vault Locked (AES-256-GCM)");
        h.setTextColor(theme.textPrimary);
        h.setTextSize(19f);
        h.setTypeface(null, Typeface.BOLD);
        card.addView(h);

        TextView sub = new TextView(this);
        sub.setText("Unlock with your password, fingerprint, or face unlock.");
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(13f);
        sub.setPadding(0, UiUtils.dp(this, 6), 0, UiUtils.dp(this, 16));
        card.addView(sub);

        EditText pwd = makePasswordField("Enter vault password");
        card.addView(pwd);

        TextView unlockBtn = makeBtn("Unlock with Password", theme.accent, 0xFFFFFFFF);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uLp.topMargin = UiUtils.dp(this, 14);
        unlockBtn.setOnClickListener(v -> {
            if (VaultCrypto.unlockWithPassword(this, pwd.getText().toString())) {
                renderVaultContent();
            } else {
                Toast.makeText(this, "Incorrect password", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(unlockBtn, uLp);

        TextView bioBtn = makeBtn("Fingerprint / Face Unlock", theme.accentSoft, theme.accent);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = UiUtils.dp(this, 10);
        bioBtn.setOnClickListener(v -> triggerBiometric());
        card.addView(bioBtn, bLp);

        root.addView(card);
    }

    private void triggerBiometric() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return;
        try {
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("Unlock Hidden Storage")
                    .setSubtitle("Use Fingerprint or Face Unlock")
                    .setNegativeButton("Use Password", getMainExecutor(), (d, w) -> {})
                    .build();
            prompt.authenticate(new CancellationSignal(), getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                            if (VaultCrypto.unlockWithBiometrics(HiddenVaultActivity.this)) {
                                renderVaultContent();
                            } else {
                                Toast.makeText(HiddenVaultActivity.this, "Please unlock once with password", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
        } catch (Exception ignored) {
        }
    }

    private void renderVaultContent() {
        root.removeAllViews();
        addTopBar("🔒 Hidden Storage (E2EE)");

        TextView banner = new TextView(this);
        banner.setText("AES-256-GCM Encrypted • Hardware-backed Biometric Key");
        banner.setTextColor(theme.accent);
        banner.setTextSize(12f);
        banner.setTypeface(null, Typeface.BOLD);
        banner.setBackgroundColor(theme.accentSoft);
        banner.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 9), UiUtils.dp(this, 16), UiUtils.dp(this, 9));
        root.addView(banner);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 14);
        col.setPadding(pad, pad, pad, UiUtils.dp(this, 24));
        sv.addView(col, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        List<VaultCrypto.VaultEntry> entries = VaultCrypto.listVaultEntries(this);
        if (entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No hidden files yet.\nUse 'Hide in Vault' from any file's ⋮ menu to encrypt it here.");
            empty.setTextColor(theme.textSecondary);
            empty.setTextSize(14f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, UiUtils.dp(this, 48), 0, 0);
            col.addView(empty);
            return;
        }

        for (VaultCrypto.VaultEntry ve : entries) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
            card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
            AnimUtils.attachTouchAnim(card);

            TextView n = new TextView(this);
            n.setText("🔒 " + ve.name);
            n.setTextColor(theme.textPrimary);
            n.setTextSize(15f);
            n.setTypeface(null, Typeface.BOLD);
            card.addView(n);

            TextView m = new TextView(this);
            m.setText(FileUtils.formatSize(ve.size) + "  •  " + FileUtils.formatDate(ve.hiddenAt));
            m.setTextColor(theme.textSecondary);
            m.setTextSize(12f);
            m.setPadding(0, UiUtils.dp(this, 3), 0, UiUtils.dp(this, 10));
            card.addView(m);

            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            actRow.setGravity(Gravity.END);

            TextView viewBtn = makeBtn("View", theme.bgElevated, theme.textPrimary);
            viewBtn.setOnClickListener(v -> previewEntry(ve));
            LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vLp.setMarginEnd(UiUtils.dp(this, 6));
            actRow.addView(viewBtn, vLp);

            TextView restoreBtn = makeBtn("↺ Unhide", theme.accentSoft, theme.accent);
            restoreBtn.setOnClickListener(v -> restoreEntry(ve));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMarginEnd(UiUtils.dp(this, 6));
            actRow.addView(restoreBtn, rLp);

            TextView delBtn = makeBtn("Delete", theme.danger, 0xFFFFFFFF);
            delBtn.setOnClickListener(v -> FileDialogs.showConfirmDialog(this, theme,
                    "Delete Forever?", "Permanently erase " + ve.name + "?", "Delete", () -> {
                        ve.vaultFile.delete();
                        renderVaultContent();
                    }));
            actRow.addView(delBtn);

            card.addView(actRow);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = UiUtils.dp(this, 10);
            col.addView(card, cLp);
        }
        AnimUtils.fadeSlideIn(col);
    }

    private void previewEntry(VaultCrypto.VaultEntry ve) {
        Toast.makeText(this, "Decrypting...", Toast.LENGTH_SHORT).show();
        Executors.newSingleThreadExecutor().execute(() -> {
            File tmp = new File(getCacheDir(), ve.name);
            boolean ok = VaultCrypto.decryptEntryToFile(ve, tmp);
            runOnUiThread(() -> {
                if (!ok) {
                    Toast.makeText(this, "Decryption failed", Toast.LENGTH_SHORT).show();
                    return;
                }
                FileItem item = new FileItem(tmp);
                if (item.category == FileCategory.IMAGE) {
                    openingPreview = true;
                    Intent i = new Intent(this, ImageViewerActivity.class);
                    i.putExtra(ImageViewerActivity.EXTRA_PATH, tmp.getAbsolutePath());
                    startActivity(i);
                } else if (FileCategory.isEditableText(item.extension)) {
                    openingPreview = true;
                    Intent i = new Intent(this, TextEditorActivity.class);
                    i.putExtra(TextEditorActivity.EXTRA_PATH, tmp.getAbsolutePath());
                    startActivity(i);
                } else {
                    try {
                        openingPreview = true;
                        Uri uri = LocalFileProvider.getUriForFile(tmp);
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        intent.setDataAndType(uri, item.mimeType);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(intent, "Open"));
                    } catch (Exception e) {
                        openingPreview = false;
                        Toast.makeText(this, "No app to open", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private void restoreEntry(VaultCrypto.VaultEntry ve) {
        Executors.newSingleThreadExecutor().execute(() -> {
            File dest = (ve.originalPath != null && !ve.originalPath.isEmpty())
                    ? new File(ve.originalPath)
                    : new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), ve.name);
            dest = FileUtils.resolveConflict(dest);
            boolean ok = VaultCrypto.decryptEntryToFile(ve, dest);
            if (ok) {
                ve.vaultFile.delete();
                FileUtils.notifyMediaScanner(this, dest);
            }
            runOnUiThread(() -> {
                Toast.makeText(this, ok ? "Restored " + ve.name : "Restore failed", Toast.LENGTH_SHORT).show();
                renderVaultContent();
            });
        });
    }

    private void addTopBar(String text) {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(theme.bgSurface);
        top.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));

        TextView back = makeBtn("← Back", theme.bgElevated, theme.textPrimary);
        back.setOnClickListener(v -> finish());
        top.addView(back);

        TextView title = new TextView(this);
        title.setText(text);
        title.setTextColor(theme.textPrimary);
        title.setTextSize(18f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(UiUtils.dp(this, 14), 0, 0, 0);
        top.addView(title);
        root.addView(top);
    }

    private LinearLayout makeCenterCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = UiUtils.dp(this, 22);
        card.setPadding(p, p, p, p);
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 24)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(UiUtils.dp(this, 18), UiUtils.dp(this, 28), UiUtils.dp(this, 18), 0);
        card.setLayoutParams(lp);
        return card;
    }

    private EditText makePasswordField(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(theme.textMuted);
        et.setTextColor(theme.textPrimary);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
        et.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(this, 14)));
        return et;
    }

    private TextView makeBtn(String label, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 9), UiUtils.dp(this, 14), UiUtils.dp(this, 9));
        tv.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(tv);
        return tv;
    }
}
