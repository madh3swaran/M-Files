package com.mfiles.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.ui.dialog.FileDialogs;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/**
 * Built-in monospace Text & Code Viewer/Editor.
 */
public class TextEditorActivity extends Activity {
    public static final String EXTRA_PATH = "file_path";

    private File targetFile;
    private EditText editor;
    private TextView statusText;
    private boolean isDirty = false;
    private ThemeManager theme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PrefsManager prefs = new PrefsManager(this);
        theme = ThemeManager.fromContext(this, prefs.getThemeMode());
        getWindow().setStatusBarColor(theme.bgPrimary);
        getWindow().setNavigationBarColor(theme.bgPrimary);

        String path = getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) { finish(); return; }
        targetFile = new File(path);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bgPrimary);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(theme.bgSurface);
        topBar.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 10), UiUtils.dp(this, 12), UiUtils.dp(this, 10));

        TextView backBtn = makeActionChip("← Back", theme.bgElevated, theme.textPrimary);
        backBtn.setOnClickListener(v -> onBackPressed());
        topBar.addView(backBtn);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(UiUtils.dp(this, 12), 0, UiUtils.dp(this, 12), 0);
        TextView titleTv = new TextView(this);
        titleTv.setText(targetFile.getName());
        titleTv.setTextColor(theme.textPrimary);
        titleTv.setTextSize(15f);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setSingleLine(true);
        titleCol.addView(titleTv);

        statusText = new TextView(this);
        statusText.setText(FileUtils.formatSize(targetFile.length()));
        statusText.setTextColor(theme.textSecondary);
        statusText.setTextSize(11f);
        titleCol.addView(statusText);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView saveBtn = makeActionChip("Save", theme.accent, 0xFFFFFFFF);
        saveBtn.setOnClickListener(v -> saveFile());
        topBar.addView(saveBtn);
        root.addView(topBar);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        editor = new EditText(this);
        editor.setBackgroundColor(theme.bgPrimary);
        editor.setTextColor(theme.textPrimary);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(13.5f);
        editor.setGravity(Gravity.TOP | Gravity.START);
        int pad = UiUtils.dp(this, 14);
        editor.setPadding(pad, pad, pad, pad);
        sv.addView(editor, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        loadFile();
    }

    private TextView makeActionChip(String label, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 8), UiUtils.dp(this, 14), UiUtils.dp(this, 8));
        tv.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(tv);
        return tv;
    }

    private void loadFile() {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(targetFile), StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int total = 0, read;
            while ((read = br.read(buf)) > 0 && total < 512 * 1024) {
                sb.append(buf, 0, read);
                total += read;
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error reading file: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        editor.setText(sb.toString());
        updateStats();
        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { isDirty = true; updateStats(); }
        });
    }

    private void updateStats() {
        String text = editor.getText().toString();
        int lines = text.isEmpty() ? 0 : text.split("\n", -1).length;
        statusText.setText((isDirty ? "● Modified  •  " : "") + lines + " lines  •  " + text.length() + " chars");
    }

    private void saveFile() {
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(targetFile), StandardCharsets.UTF_8))) {
            bw.write(editor.getText().toString());
            isDirty = false;
            updateStats();
            Toast.makeText(this, "Saved " + targetFile.getName(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (!isDirty) { super.onBackPressed(); return; }
        FileDialogs.showConfirmDialog(this, theme,
                "Unsaved Changes",
                "Save changes to " + targetFile.getName() + "?",
                "Save",
                () -> { saveFile(); finish(); });
    }
}
