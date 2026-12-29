package com.mfiles.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.R;
import com.mfiles.app.ui.dialog.FileDialogs;
import com.mfiles.app.ui.view.HiTechIconDrawable;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileIconHelper;
import com.mfiles.app.util.FileIndexCache;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import com.mfiles.app.util.UpdateChecker;
import java.util.List;

/**
 * Material You UI3 Expressive Settings: dynamic tonal surfaces, sliding M3 switches,
 * grouped preference cards, custom theme builder, and Ben 10 Omniverse developer profile.
 */
public class SettingsActivity extends Activity {
    private PrefsManager prefs;
    private ThemeManager theme;
    private boolean themesExpanded = false;
    private boolean browseExpanded = false;
    private boolean syncExpanded = false;
    private boolean sourceExpanded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsManager(this);
        theme = ThemeManager.fromContext(this, prefs.getThemeMode());
        getWindow().setStatusBarColor(theme.bgPrimary);
        getWindow().setNavigationBarColor(theme.bgPrimary);
        if (!theme.isDark) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bgPrimary);

        String buildVersion = getBuildVersionName();

        // Expressive Top Header
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 14), UiUtils.dp(this, 16), UiUtils.dp(this, 10));

        LinearLayout back = new LinearLayout(this);
        back.setGravity(Gravity.CENTER);
        int bSz = UiUtils.dp(this, 42);
        back.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 14)));
        AnimUtils.attachTouchAnim(back);
        back.setOnClickListener(v -> finish());
        ImageView backIco = new ImageView(this);
        backIco.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_BACK, theme.textPrimary, false));
        int biSz = UiUtils.dp(this, 20);
        back.addView(backIco, new LinearLayout.LayoutParams(biSz, biSz));
        top.addView(back, new LinearLayout.LayoutParams(bSz, bSz));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(UiUtils.dp(this, 14), 0, 0, 0);
        TextView title = new TextView(this);
        title.setText("Settings");
        title.setTextColor(theme.textPrimary);
        title.setTextSize(22f);
        title.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        titleCol.addView(title);

        TextView subTitle = new TextView(this);
        subTitle.setText("M Files  •  Build " + buildVersion);
        subTitle.setTextColor(theme.textSecondary);
        subTitle.setTextSize(12f);
        titleCol.addView(subTitle);
        top.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView setIcon = new ImageView(this);
        setIcon.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_SETTINGS, theme.accent, true));
        int sSz = UiUtils.dp(this, 24);
        top.addView(setIcon, new LinearLayout.LayoutParams(sSz, sSz));
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 16);
        col.setPadding(pad, UiUtils.dp(this, 6), pad, UiUtils.dp(this, 32));
        sv.addView(col, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 1. Appearance & Material You
        LinearLayout themeCard = makeExpressiveGroup();
        LinearLayout themeBody = new LinearLayout(this);
        themeBody.setOrientation(LinearLayout.VERTICAL);
        themeBody.setVisibility(themesExpanded ? View.VISIBLE : View.GONE);
        themeCard.addView(makeGroupHeader(HiTechIconDrawable.TYPE_PALETTE, "Appearance & Theme", getActiveThemeLabel(), themeBody,
                () -> { themesExpanded = !themesExpanded; return themesExpanded; }));
        populateThemesList(themeBody);
        themeCard.addView(themeBody);
        col.addView(themeCard);

        // 2. Explorer & Gestures
        LinearLayout browseCard = makeExpressiveGroup();
        LinearLayout browseBody = new LinearLayout(this);
        browseBody.setOrientation(LinearLayout.VERTICAL);
        browseBody.setVisibility(browseExpanded ? View.VISIBLE : View.GONE);
        browseCard.addView(makeGroupHeader(HiTechIconDrawable.TYPE_EXPLORE, "Explorer & Gestures", "Customize", browseBody,
                () -> { browseExpanded = !browseExpanded; return browseExpanded; }));

        String[] lpNames = {"Multi-Select", "Action Menu", "Drag & Drop"};
        addActionRow(browseBody, "Long-Press Action", lpNames[prefs.getLongPressAction() % 3], () ->
                FileDialogs.showChoiceDialog(this, theme, "Long-Press Action", lpNames, which -> {
                    prefs.setLongPressAction(which);
                    recreate();
                }));
        addActionRow(browseBody, "Sort Order", getSortLabel(), () ->
                FileDialogs.showSortDialog(this, theme, prefs.getSortBy(), prefs.isSortAsc(), (by, asc) -> {
                    prefs.setSortBy(by);
                    prefs.setSortAsc(asc);
                    recreate();
                }));

        addSwitchRow(browseBody, "Grid View Mode", "Use 3-column grid instead of list", prefs.isGridView(), val -> {
            prefs.setGridView(val);
            recreate();
        });
        addSwitchRow(browseBody, "Dual-Pane Explorer", "Split screen side-by-side panels", prefs.isDualPane(), val -> {
            prefs.setDualPane(val);
            recreate();
        });
        addSwitchRow(browseBody, "Show Hidden Files", "Reveal .dotfiles and hidden folders", prefs.isShowHidden(), val -> {
            prefs.setShowHidden(val);
            recreate();
        });
        addSwitchRow(browseBody, "Show File Extensions", "Always display .ext on filenames", prefs.isShowExtensions(), val -> {
            prefs.setShowExtensions(val);
            recreate();
        });
        addSwitchRow(browseBody, "Image, Video & APK Previews", "Render live media thumbnails", prefs.isShowThumbnails(), val -> {
            prefs.setShowThumbnails(val);
            recreate();
        });
        addSwitchRow(browseBody, "Keep Folders First", "Pin directories above files", prefs.isFoldersFirst(), val -> {
            prefs.setFoldersFirst(val);
            recreate();
        });
        addSwitchRow(browseBody, "Confirm Before Delete", "Prompt before moving to Recycle Bin", prefs.isConfirmDelete(), val -> {
            prefs.setConfirmDelete(val);
            recreate();
        });

        addActionRow(browseBody, "File Index Cache", "Clear", () -> {
            FileIndexCache.invalidate(this);
            Toast.makeText(this, "Cache cleared", Toast.LENGTH_SHORT).show();
        });
        browseCard.addView(browseBody);
        col.addView(browseCard);

        // 3. Updates & Sync
        LinearLayout syncCard = makeExpressiveGroup();
        LinearLayout syncBody = new LinearLayout(this);
        syncBody.setOrientation(LinearLayout.VERTICAL);
        syncBody.setVisibility(syncExpanded ? View.VISIBLE : View.GONE);
        syncCard.addView(makeGroupHeader(HiTechIconDrawable.TYPE_SYNC, "Updates & Sync", "GitHub", syncBody,
                () -> { syncExpanded = !syncExpanded; return syncExpanded; }));

        addSwitchRow(syncBody, "Background File Sync", "Auto-refresh when storage changes", prefs.isAutoSync(), val -> {
            prefs.setAutoSync(val);
            recreate();
        });
        addSwitchRow(syncBody, "Auto-Check Updates", "Check GitHub Releases on startup & background", prefs.isAutoUpdate(), val -> {
            prefs.setAutoUpdate(val);
            if (val) UpdateChecker.scheduleBackgroundCheck(this);
            else UpdateChecker.cancelBackgroundCheck(this);
            recreate();
        });

        TextView checkUpdBtn = makePrimaryButton("Check for Updates on GitHub");
        checkUpdBtn.setOnClickListener(v -> {
            Toast.makeText(this, "Checking GitHub releases...", Toast.LENGTH_SHORT).show();
            UpdateChecker.checkForUpdates(this, theme, false);
        });
        syncBody.addView(checkUpdBtn);
        syncCard.addView(syncBody);
        col.addView(syncCard);

        // 4. About & License
        LinearLayout srcCard = makeExpressiveGroup();
        LinearLayout srcBody = new LinearLayout(this);
        srcBody.setOrientation(LinearLayout.VERTICAL);
        srcBody.setVisibility(sourceExpanded ? View.VISIBLE : View.GONE);
        srcCard.addView(makeGroupHeader(HiTechIconDrawable.TYPE_INFO, "About & License", "Build " + buildVersion, srcBody,
                () -> { sourceExpanded = !sourceExpanded; return sourceExpanded; }));

        addInfoTile(srcBody, "BUILD VERSION", "M Files — Build " + buildVersion);
        addInfoTile(srcBody, "ENGINE", "Pure Java + C99 JNI (libmfiles_native.so) • Zero Kotlin");
        addInfoTile(srcBody, "LICENSE", "MIT Open Source License");
        addActionRow(srcBody, "Thanks", "UI inspiration: @designbyrendy (Figma)",
                () -> FileDialogs.showThanksDialog(this, theme));

        LinearLayout srcBtns = new LinearLayout(this);
        srcBtns.setOrientation(LinearLayout.HORIZONTAL);
        srcBtns.setPadding(0, UiUtils.dp(this, 8), 0, 0);

        TextView viewLic = makePillButton("MIT License", theme.accentSoft, theme.accent);
        viewLic.setOnClickListener(v -> FileDialogs.showLicenseDialog(this, theme));
        srcBtns.addView(viewLic, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView viewLog = makePillButton("Changelog", theme.bgElevated, theme.textPrimary);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vlp.setMarginStart(UiUtils.dp(this, 8));
        viewLog.setOnClickListener(v -> FileDialogs.showChangelogDialog(this, theme, Long.parseLong(buildVersion)));
        srcBtns.addView(viewLog, vlp);

        TextView viewThanks = makePillButton("Thanks", theme.bgElevated, theme.accent);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(UiUtils.dp(this, 8));
        viewThanks.setOnClickListener(v -> FileDialogs.showThanksDialog(this, theme));
        srcBtns.addView(viewThanks, tlp);

        srcBody.addView(srcBtns);
        srcCard.addView(srcBody);
        col.addView(srcCard);

        // 5. Expressive Developer Profile Card (Bottom)
        LinearLayout devCard = new LinearLayout(this);
        devCard.setOrientation(LinearLayout.VERTICAL);
        devCard.setGravity(Gravity.CENTER_HORIZONTAL);
        devCard.setPadding(UiUtils.dp(this, 22), UiUtils.dp(this, 22), UiUtils.dp(this, 22), UiUtils.dp(this, 22));
        devCard.setBackground(UiUtils.hiTechCard(
                theme.bgCard, theme.bgElevated, 0xFF22C55E, UiUtils.dp(this, 1), UiUtils.dp(this, 28)));

        ImageView omniverseAvatar = new ImageView(this);
        omniverseAvatar.setImageDrawable(FileIconHelper.makeFaceCropIcon(
                this, R.drawable.dev_ben10, 0xFF22C55E, theme.bgElevated));
        omniverseAvatar.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int avSz = UiUtils.dp(this, 74);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(avSz, avSz);
        avLp.bottomMargin = UiUtils.dp(this, 10);
        devCard.addView(omniverseAvatar, avLp);

        TextView devName = new TextView(this);
        devName.setText("Mady");
        devName.setTextColor(theme.textPrimary);
        devName.setTextSize(17.5f);
        devName.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams dnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dnLp.bottomMargin = UiUtils.dp(this, 12);
        devCard.addView(devName, dnLp);

        LinearLayout socialRow = new LinearLayout(this);
        socialRow.setOrientation(LinearLayout.HORIZONTAL);
        socialRow.setGravity(Gravity.CENTER);

        socialRow.addView(makeSocialCircle(HiTechIconDrawable.TYPE_GITHUB, theme.bgCard, theme.textPrimary, () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/madh3swaran"))); }
            catch (Exception e) { Toast.makeText(this, "GitHub", Toast.LENGTH_SHORT).show(); }
        }), makeMarginEndLp(UiUtils.dp(this, 12)));

        socialRow.addView(makeSocialCircle(HiTechIconDrawable.TYPE_TELEGRAM, 0xFF0088CC, 0xFFFFFFFF, () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/madh3swaran"))); }
            catch (Exception e) { Toast.makeText(this, "Telegram app not found", Toast.LENGTH_SHORT).show(); }
        }));

        devCard.addView(socialRow);
        col.addView(devCard);

        setContentView(root);
    }

    private LinearLayout.LayoutParams makeMarginEndLp(int marginEnd) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(marginEnd);
        return lp;
    }

    private View makeSocialCircle(int iconType, int bg, int fg, Runnable onClick) {
        LinearLayout btn = new LinearLayout(this);
        btn.setGravity(Gravity.CENTER);
        int sz = UiUtils.dp(this, 40);
        btn.setBackground(UiUtils.roundedRectStroke(bg, theme.divider, UiUtils.dp(this, 1), sz / 2));
        AnimUtils.attachTouchAnim(btn);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new HiTechIconDrawable(iconType, fg, true));
        int iSz = UiUtils.dp(this, 18);
        btn.addView(iv, new LinearLayout.LayoutParams(iSz, iSz));
        btn.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    private interface ExpandToggle { boolean toggle(); }

    private View makeGroupHeader(int iconType, String title, String badge, View body, ExpandToggle onToggle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 2), UiUtils.dp(this, 2), UiUtils.dp(this, 2), UiUtils.dp(this, 2));
        AnimUtils.attachTouchAnim(row);

        LinearLayout icoBox = new LinearLayout(this);
        icoBox.setGravity(Gravity.CENTER);
        icoBox.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(this, 12)));
        ImageView ico = new ImageView(this);
        ico.setImageDrawable(new HiTechIconDrawable(iconType, theme.accent, true));
        int icoSz = UiUtils.dp(this, 19);
        icoBox.addView(ico, new LinearLayout.LayoutParams(icoSz, icoSz));
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(UiUtils.dp(this, 38), UiUtils.dp(this, 38));
        iLp.setMarginEnd(UiUtils.dp(this, 12));
        row.addView(icoBox, iLp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(15f);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(this);
        pill.setText(badge + (body.getVisibility() == View.VISIBLE ? "  ▲" : "  ▼"));
        pill.setTextColor(theme.accent);
        pill.setTextSize(11.5f);
        pill.setTypeface(null, Typeface.BOLD);
        pill.setPadding(UiUtils.dp(this, 10), UiUtils.dp(this, 5), UiUtils.dp(this, 10), UiUtils.dp(this, 5));
        pill.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(this, 14)));
        row.addView(pill);

        row.setOnClickListener(v -> {
            boolean nowExpanded = onToggle.toggle();
            body.setVisibility(nowExpanded ? View.VISIBLE : View.GONE);
            pill.setText(badge + (nowExpanded ? "  ▲" : "  ▼"));
            if (nowExpanded) AnimUtils.popIn(body);
        });
        return row;
    }

    private void populateThemesList(LinearLayout themeBody) {
        themeBody.setPadding(0, UiUtils.dp(this, 10), 0, 0);
        int[] stdIds = {ThemeManager.THEME_SYSTEM, ThemeManager.THEME_DARK_SLATE, ThemeManager.THEME_LIGHT_SAKURA};
        int[] stdSwatches = {theme.accent, 0xFF818CF8, 0xFF4F46E5};

        int currentTheme = prefs.getThemeMode();
        for (int i = 0; i < stdIds.length; i++) {
            final int id = stdIds[i];
            addThemeRow(themeBody, ThemeManager.getThemeName(id), stdSwatches[i], id == currentTheme, null, null, () -> {
                prefs.setThemeMode(id);
                recreate();
            });
        }

        TextView palHdr = new TextView(this);
        palHdr.setText("PALETTE COLOR (ALL THEMES)");
        palHdr.setTextColor(theme.accent);
        palHdr.setTextSize(11f);
        palHdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        palHdr.setPadding(UiUtils.dp(this, 4), UiUtils.dp(this, 8), 0, UiUtils.dp(this, 8));
        themeBody.addView(palHdr);

        android.widget.HorizontalScrollView palScroll = new android.widget.HorizontalScrollView(this);
        palScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout palRow = new LinearLayout(this);
        palRow.setOrientation(LinearLayout.HORIZONTAL);
        palRow.setGravity(Gravity.CENTER_VERTICAL);
        palRow.setPadding(UiUtils.dp(this, 2), UiUtils.dp(this, 2), UiUtils.dp(this, 2), UiUtils.dp(this, 8));

        int curAccent = prefs.getAccentOverride();
        TextView defSwatch = new TextView(this);
        defSwatch.setText("Auto");
        defSwatch.setTextSize(11.5f);
        defSwatch.setTypeface(null, Typeface.BOLD);
        defSwatch.setGravity(Gravity.CENTER);
        defSwatch.setTextColor(curAccent == 0 ? 0xFFFFFFFF : theme.textPrimary);
        defSwatch.setBackground(curAccent == 0
                ? UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 16))
                : UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 16)));
        defSwatch.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 8), UiUtils.dp(this, 12), UiUtils.dp(this, 8));
        AnimUtils.attachTouchAnim(defSwatch);
        defSwatch.setOnClickListener(v -> {
            prefs.setAccentOverride(0);
            recreate();
        });
        palRow.addView(defSwatch, makeMarginEndLp(UiUtils.dp(this, 8)));

        int[] palColors = {
                0xFF6366F1, 0xFF7C5CFF, 0xFF0EA5E9, 0xFF10B981,
                0xFFF43F5E, 0xFFF59E0B, 0xFFEC4899, 0xFF14B8A6
        };
        int swSz = UiUtils.dp(this, 34);
        for (int c : palColors) {
            TextView dot = new TextView(this);
            dot.setGravity(Gravity.CENTER);
            dot.setText(curAccent == c ? "✓" : "");
            dot.setTextColor(0xFFFFFFFF);
            dot.setTextSize(14f);
            dot.setTypeface(null, Typeface.BOLD);
            dot.setBackground(curAccent == c
                    ? UiUtils.roundedRectStroke(c, theme.textPrimary, UiUtils.dp(this, 2), swSz / 2)
                    : UiUtils.roundedRect(c, swSz / 2));
            AnimUtils.attachTouchAnim(dot);
            dot.setOnClickListener(v -> {
                prefs.setAccentOverride(c);
                recreate();
            });
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(swSz, swSz);
            dLp.setMarginEnd(UiUtils.dp(this, 8));
            palRow.addView(dot, dLp);
        }
        palScroll.addView(palRow);
        themeBody.addView(palScroll);

        TextView animeHdr = new TextView(this);
        animeHdr.setText("ANIME THEMES");
        animeHdr.setTextColor(theme.accent);
        animeHdr.setTextSize(11f);
        animeHdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        animeHdr.setPadding(UiUtils.dp(this, 4), UiUtils.dp(this, 8), 0, UiUtils.dp(this, 6));
        themeBody.addView(animeHdr);

        addSwitchRow(themeBody, "Anime Theme Dark Mode", "Turn off for Light Anime UI", prefs.isAnimeDarkMode(), val -> {
            prefs.setAnimeDarkMode(val);
            recreate();
        });

        int[] animeIds = {ThemeManager.THEME_ANIME_AVENGERS, ThemeManager.THEME_ANIME_POKEMON};
        int[] animeSwatches = {0xFF00E5FF, 0xFFEF233C};
        for (int i = 0; i < animeIds.length; i++) {
            final int id = animeIds[i];
            addThemeRow(themeBody, ThemeManager.getThemeName(id), animeSwatches[i], id == currentTheme, null, null, () -> {
                prefs.setThemeMode(id);
                recreate();
            });
        }

        for (PrefsManager.CustomTheme ct : prefs.getCustomThemes()) {
            boolean selected = (ct.id == currentTheme);
            addThemeRow(themeBody, ct.name, ct.accentColor, selected,
                    () -> showCustomThemeDialog(ct),
                    () -> {
                        List<PrefsManager.CustomTheme> list = prefs.getCustomThemes();
                        list.removeIf(item -> item.id == ct.id);
                        prefs.saveCustomThemes(list);
                        if (prefs.getThemeMode() == ct.id) prefs.setThemeMode(ThemeManager.THEME_DARK_SLATE);
                        recreate();
                    },
                    () -> {
                        prefs.setThemeMode(ct.id);
                        recreate();
                    });
        }

        TextView createBtn = makePrimaryButton("+ Create Custom Theme");
        createBtn.setOnClickListener(v -> showCustomThemeDialog(null));
        themeBody.addView(createBtn);
    }

    private void addThemeRow(LinearLayout parent, String label, int swatchColor, boolean selected,
                             Runnable onEdit, Runnable onDelete, Runnable onSelect) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        row.setBackground(UiUtils.roundedRectStroke(
                selected ? theme.accentSoft : theme.bgElevated,
                selected ? theme.accent : theme.divider,
                UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
        AnimUtils.attachTouchAnim(row);

        View swatch = new View(this);
        int sw = UiUtils.dp(this, 18);
        swatch.setBackground(UiUtils.roundedRect(swatchColor, sw / 2));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(sw, sw);
        slp.setMarginEnd(UiUtils.dp(this, 12));
        row.addView(swatch, slp);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(selected ? theme.accent : theme.textPrimary);
        lbl.setTextSize(13.5f);
        lbl.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (onEdit != null) {
            TextView editBtn = new TextView(this);
            editBtn.setText("Edit");
            editBtn.setTextColor(theme.accent);
            editBtn.setTextSize(12f);
            editBtn.setPadding(UiUtils.dp(this, 8), UiUtils.dp(this, 4), UiUtils.dp(this, 8), UiUtils.dp(this, 4));
            editBtn.setOnClickListener(v -> onEdit.run());
            row.addView(editBtn);
        }
        if (onDelete != null) {
            TextView delBtn = new TextView(this);
            delBtn.setText("Del");
            delBtn.setTextColor(theme.danger);
            delBtn.setTextSize(12f);
            delBtn.setPadding(UiUtils.dp(this, 8), UiUtils.dp(this, 4), UiUtils.dp(this, 8), UiUtils.dp(this, 4));
            delBtn.setOnClickListener(v -> onDelete.run());
            row.addView(delBtn);
        }
        if (selected) {
            TextView check = new TextView(this);
            check.setText("✓");
            check.setTextColor(theme.accent);
            check.setTextSize(14f);
            check.setTypeface(null, Typeface.BOLD);
            row.addView(check);
        }

        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = UiUtils.dp(this, 6);
        row.setOnClickListener(v -> onSelect.run());
        parent.addView(row, rlp);
    }

    private void showCustomThemeDialog(PrefsManager.CustomTheme existing) {
        int pad = UiUtils.dp(this, 22);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        TextView hdr = new TextView(this);
        hdr.setText(existing == null ? "Create Custom Theme" : "Edit Custom Theme");
        hdr.setTextColor(theme.textPrimary);
        hdr.setTextSize(18f);
        hdr.setTypeface(null, Typeface.BOLD);
        box.addView(hdr);

        EditText nameEt = new EditText(this);
        nameEt.setHint("Theme name");
        nameEt.setHintTextColor(theme.textMuted);
        nameEt.setTextColor(theme.textPrimary);
        nameEt.setText(existing != null ? existing.name : "My Theme");
        nameEt.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 10), UiUtils.dp(this, 12), UiUtils.dp(this, 10));
        nameEt.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(this, 14)));
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nLp.topMargin = UiUtils.dp(this, 12);
        box.addView(nameEt, nLp);

        int[] bgOptions = {0xFF0F131C, 0xFF080A12, 0xFF000000, 0xFF071712, 0xFF1A0B0E, 0xFF13091F, 0xFFF5F7FB, 0xFFFFF8FA};
        boolean[] bgDark = {true, true, true, true, true, true, false, false};
        int[] accentOptions = {0xFF6366F1, 0xFF22C55E, 0xFFFF7A00, 0xFFFF5FA2, 0xFF00E5FF, 0xFFD4AF37, 0xFFEF4444, 0xFF8B5CF6};

        final int[] selBgIdx = {0};
        final int[] selAccIdx = {0};
        final int[] selIconStyle = {existing != null ? existing.iconStyle : 0};
        if (existing != null) {
            for (int i = 0; i < bgOptions.length; i++) if (bgOptions[i] == existing.bgColor) selBgIdx[0] = i;
            for (int i = 0; i < accentOptions.length; i++) if (accentOptions[i] == existing.accentColor) selAccIdx[0] = i;
        }

        TextView bgLbl = new TextView(this);
        bgLbl.setText("Background Color");
        bgLbl.setTextColor(theme.textSecondary);
        bgLbl.setTextSize(12.5f);
        bgLbl.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 6));
        box.addView(bgLbl);

        LinearLayout bgRow = new LinearLayout(this);
        bgRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < bgOptions.length; i++) {
            final int idx = i;
            View dot = new View(this);
            int dSz = UiUtils.dp(this, 24);
            dot.setBackground(UiUtils.roundedRectStroke(bgOptions[i], theme.accent, UiUtils.dp(this, 2), dSz / 2));
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dSz, dSz);
            dLp.setMarginEnd(UiUtils.dp(this, 6));
            dot.setOnClickListener(v -> {
                selBgIdx[0] = idx;
                Toast.makeText(this, "Background selected", Toast.LENGTH_SHORT).show();
            });
            bgRow.addView(dot, dLp);
        }
        box.addView(bgRow);

        TextView accLbl = new TextView(this);
        accLbl.setText("Accent Color");
        accLbl.setTextColor(theme.textSecondary);
        accLbl.setTextSize(12.5f);
        accLbl.setPadding(0, UiUtils.dp(this, 12), 0, UiUtils.dp(this, 6));
        box.addView(accLbl);

        LinearLayout accRow = new LinearLayout(this);
        accRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < accentOptions.length; i++) {
            final int idx = i;
            View dot = new View(this);
            int dSz = UiUtils.dp(this, 24);
            dot.setBackground(UiUtils.roundedRect(accentOptions[i], dSz / 2));
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dSz, dSz);
            dLp.setMarginEnd(UiUtils.dp(this, 6));
            dot.setOnClickListener(v -> {
                selAccIdx[0] = idx;
                Toast.makeText(this, "Accent selected", Toast.LENGTH_SHORT).show();
            });
            accRow.addView(dot, dLp);
        }
        box.addView(accRow);

        final String[] iconStyles = {"Material 3", "Avengers", "Pokémon"};
        final int[] iconPackIds = {0, 3, 2};
        TextView iconToggle = new TextView(this);
        int curPos = 0;
        for (int k = 0; k < iconPackIds.length; k++) if (iconPackIds[k] == selIconStyle[0]) curPos = k;
        final int[] stylePos = {curPos};
        iconToggle.setText("Folder Icons: " + iconStyles[stylePos[0]]);
        iconToggle.setTextColor(theme.textPrimary);
        iconToggle.setTextSize(13f);
        iconToggle.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 10), UiUtils.dp(this, 12), UiUtils.dp(this, 10));
        iconToggle.setBackground(UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 14)));
        iconToggle.setOnClickListener(v -> {
            stylePos[0] = (stylePos[0] + 1) % iconStyles.length;
            selIconStyle[0] = iconPackIds[stylePos[0]];
            iconToggle.setText("Folder Icons: " + iconStyles[stylePos[0]]);
        });
        LinearLayout.LayoutParams itLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itLp.topMargin = UiUtils.dp(this, 14);
        box.addView(iconToggle, itLp);

        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        btnRow.setPadding(0, UiUtils.dp(this, 16), 0, 0);

        TextView saveBtn = makePillButton("Save & Apply", theme.accent, 0xFFFFFFFF);
        saveBtn.setOnClickListener(v -> {
            String nm = nameEt.getText().toString().trim();
            if (nm.isEmpty()) nm = "Custom Theme";
            List<PrefsManager.CustomTheme> list = prefs.getCustomThemes();
            int id = (existing != null) ? existing.id : (int) (100 + (System.currentTimeMillis() % 100000));
            if (existing != null) list.removeIf(item -> item.id == existing.id);
            PrefsManager.CustomTheme ct = new PrefsManager.CustomTheme(
                    id, nm, bgOptions[selBgIdx[0]], accentOptions[selAccIdx[0]], bgDark[selBgIdx[0]], selIconStyle[0]);
            list.add(ct);
            prefs.saveCustomThemes(list);
            prefs.setThemeMode(id);
            if (holder[0] != null) holder[0].dismiss();
            recreate();
        });
        btnRow.addView(saveBtn);
        box.addView(btnRow);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(UiUtils.roundedRectStroke(
                    theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 24)));
        }
        holder[0] = dialog;
        dialog.show();
    }

    private String getActiveThemeLabel() {
        int mode = prefs.getThemeMode();
        if (mode >= 100) {
            PrefsManager.CustomTheme ct = prefs.findCustomTheme(mode);
            if (ct != null) return ct.name;
        }
        return ThemeManager.getThemeName(mode);
    }

    private String getSortLabel() {
        int by = prefs.getSortBy();
        boolean asc = prefs.isSortAsc();
        switch (by) {
            case PrefsManager.SORT_DATE: return asc ? "Date (Oldest)" : "Date (Newest)";
            case PrefsManager.SORT_SIZE: return asc ? "Size (Smallest)" : "Size (Largest)";
            case PrefsManager.SORT_TYPE: return "Type";
            default: return asc ? "Name (A → Z)" : "Name (Z → A)";
        }
    }

    private String getBuildVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            long vc = android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            return String.valueOf(vc);
        } catch (Exception e) {
            return "7";
        }
    }

    private interface BoolCallback { void onToggle(boolean next); }

    private void addSwitchRow(LinearLayout parent, String title, String subtitle, boolean state, BoolCallback cb) {
        if (parent.getChildCount() == 0) parent.setPadding(0, UiUtils.dp(this, 10), 0, 0);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        row.setBackground(UiUtils.roundedRectStroke(
                theme.bgElevated, state ? theme.accent : theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
        AnimUtils.attachTouchAnim(row);

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(13.5f);
        tv.setTypeface(null, Typeface.BOLD);
        txt.addView(tv);

        TextView sub = new TextView(this);
        sub.setText(subtitle);
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(11f);
        txt.addView(sub);
        row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Material 3 Expressive sliding switch track + thumb
        LinearLayout track = new LinearLayout(this);
        track.setGravity(state ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.START | Gravity.CENTER_VERTICAL);
        int trW = UiUtils.dp(this, 44);
        int trH = UiUtils.dp(this, 26);
        int trPad = UiUtils.dp(this, 3);
        track.setPadding(trPad, trPad, trPad, trPad);
        track.setBackground(UiUtils.roundedRectStroke(
                state ? theme.accent : theme.bgCard,
                state ? theme.accent : theme.textMuted,
                UiUtils.dp(this, 1), trH / 2));

        View thumb = new View(this);
        int thSz = UiUtils.dp(this, state ? 18 : 16);
        thumb.setBackground(UiUtils.roundedRect(state ? 0xFFFFFFFF : theme.textSecondary, thSz / 2));
        track.addView(thumb, new LinearLayout.LayoutParams(thSz, thSz));
        row.addView(track, new LinearLayout.LayoutParams(trW, trH));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 6);
        row.setOnClickListener(v -> cb.onToggle(!state));
        parent.addView(row, lp);
    }

    private void addActionRow(LinearLayout parent, String label, String valueBadge, Runnable onClick) {
        if (parent.getChildCount() == 0) parent.setPadding(0, UiUtils.dp(this, 10), 0, 0);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
        row.setBackground(UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
        AnimUtils.attachTouchAnim(row);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(theme.textPrimary);
        lbl.setTextSize(13.5f);
        lbl.setTypeface(null, Typeface.BOLD);
        row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(this);
        pill.setText(valueBadge);
        pill.setTextColor(theme.accent);
        pill.setTextSize(11.5f);
        pill.setTypeface(null, Typeface.BOLD);
        pill.setPadding(UiUtils.dp(this, 10), UiUtils.dp(this, 4), UiUtils.dp(this, 10), UiUtils.dp(this, 4));
        pill.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(this, 12)));
        row.addView(pill);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 6);
        row.setOnClickListener(v -> onClick.run());
        parent.addView(row, lp);
    }

    private void addInfoTile(LinearLayout parent, String label, String value) {
        if (parent.getChildCount() == 0) parent.setPadding(0, UiUtils.dp(this, 10), 0, 0);
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 10), UiUtils.dp(this, 14), UiUtils.dp(this, 10));
        tile.setBackground(UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 16)));

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(theme.accent);
        lbl.setTextSize(10.5f);
        lbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tile.addView(lbl);

        TextView val = new TextView(this);
        val.setText(value);
        val.setTextColor(theme.textPrimary);
        val.setTextSize(13f);
        val.setPadding(0, UiUtils.dp(this, 2), 0, 0);
        tile.addView(val);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 6);
        parent.addView(tile, lp);
    }

    private TextView makePrimaryButton(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(0xFFFFFFFF);
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
        btn.setBackground(UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 18)));
        AnimUtils.attachTouchAnim(btn);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiUtils.dp(this, 4);
        btn.setLayoutParams(lp);
        return btn;
    }

    private TextView makePillButton(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(fg);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 10), UiUtils.dp(this, 14), UiUtils.dp(this, 10));
        tv.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(tv);
        return tv;
    }

    private LinearLayout makeExpressiveGroup() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = UiUtils.dp(this, 16);
        card.setPadding(p, p, p, p);
        card.setBackground(UiUtils.hiTechCard(
                theme.bgCard, theme.bgElevated, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 26)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 14);
        card.setLayoutParams(lp);
        return card;
    }
}
