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
import com.mfiles.app.ui.dialog.FileDialogs;
import com.mfiles.app.ui.view.HiTechIconDrawable;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileIndexCache;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import com.mfiles.app.util.UpdateChecker;
import java.util.List;

/**
 * Material 3 Settings screen with expandable Theme Options (including Custom Theme Create/Edit/Delete),
 * expandable Source & License section, Dual-Pane toggle, and Developer Info.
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
        } else {
            getWindow().getDecorView().setSystemUiVisibility(0);
        }
        renderUi();
    }

    private void renderUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bgPrimary);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(theme.bgSurface);
        top.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));

        TextView back = new TextView(this);
        back.setText("← Back");
        back.setTextColor(theme.textPrimary);
        back.setTextSize(14f);
        back.setTypeface(null, Typeface.BOLD);
        back.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 8), UiUtils.dp(this, 14), UiUtils.dp(this, 8));
        back.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(back);
        back.setOnClickListener(v -> finish());
        top.addView(back);

        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        ImageView setIcon = new ImageView(this);
        setIcon.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_SETTINGS, theme.accent, true));
        int sSz = UiUtils.dp(this, 22);
        LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(sSz, sSz);
        siLp.setMarginEnd(UiUtils.dp(this, 8));
        top.addView(setIcon, siLp);

        TextView title = new TextView(this);
        title.setText("SYS // SETTINGS");
        title.setTextColor(theme.textPrimary);
        title.setTextSize(16f);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        top.addView(title);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 16);
        col.setPadding(pad, pad, pad, UiUtils.dp(this, 32));
        sv.addView(col, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 1. Expandable Appearance & Themes Card (toggles in-place without recreate!)
        LinearLayout themeCard = makeCard();
        LinearLayout themeBody = new LinearLayout(this);
        themeBody.setOrientation(LinearLayout.VERTICAL);
        themeBody.setVisibility(themesExpanded ? View.VISIBLE : View.GONE);

        String activeThemeLabel = getActiveThemeLabel();
        themeCard.addView(makeExpandableHeader("Appearance & Themes", activeThemeLabel, themeBody,
                () -> { themesExpanded = !themesExpanded; return themesExpanded; }));
        populateThemesList(themeBody);
        themeCard.addView(themeBody);
        col.addView(themeCard);

        // 2. Expandable Browsing Preferences Card
        LinearLayout browseCard = makeCard();
        LinearLayout browseBody = new LinearLayout(this);
        browseBody.setOrientation(LinearLayout.VERTICAL);
        browseBody.setVisibility(browseExpanded ? View.VISIBLE : View.GONE);
        browseCard.addView(makeExpandableHeader("Browsing Preferences", "Options", browseBody,
                () -> { browseExpanded = !browseExpanded; return browseExpanded; }));

        addToggleRow(browseBody, "Show Hidden Files (.dotfiles)", prefs.isShowHidden(), val -> {
            prefs.setShowHidden(val);
            recreate();
        });
        addToggleRow(browseBody, "Grid View Mode (Off = List View)", prefs.isGridView(), val -> {
            prefs.setGridView(val);
            recreate();
        });
        addToggleRow(browseBody, "Dual-Pane Explorer (Double Panel)", prefs.isDualPane(), val -> {
            prefs.setDualPane(val);
            recreate();
        });
        addToggleRow(browseBody, "Confirm Before Delete", prefs.isConfirmDelete(), val -> {
            prefs.setConfirmDelete(val);
            recreate();
        });
        addToggleRow(browseBody, "Show File Size & Date Details", prefs.isShowDetails(), val -> {
            prefs.setShowDetails(val);
            recreate();
        });
        addToggleRow(browseBody, "Show Image & APK Thumbnails", prefs.isShowThumbnails(), val -> {
            prefs.setShowThumbnails(val);
            recreate();
        });
        addToggleRow(browseBody, "Keep Folders First", prefs.isFoldersFirst(), val -> {
            prefs.setFoldersFirst(val);
            recreate();
        });
        addToggleRow(browseBody, "Show File Extensions", prefs.isShowExtensions(), val -> {
            prefs.setShowExtensions(val);
            recreate();
        });

        TextView clearCacheBtn = new TextView(this);
        clearCacheBtn.setText("Clear File Index Cache");
        clearCacheBtn.setTextColor(theme.accent);
        clearCacheBtn.setTextSize(13.5f);
        clearCacheBtn.setTypeface(null, Typeface.BOLD);
        clearCacheBtn.setGravity(Gravity.CENTER);
        clearCacheBtn.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        clearCacheBtn.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(clearCacheBtn);
        clearCacheBtn.setOnClickListener(v -> {
            FileIndexCache.invalidate(this);
            Toast.makeText(this, "Cache cleared", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccLp.bottomMargin = UiUtils.dp(this, 8);
        browseBody.addView(clearCacheBtn, ccLp);

        LinearLayout sortRow = new LinearLayout(this);
        sortRow.setOrientation(LinearLayout.HORIZONTAL);
        sortRow.setGravity(Gravity.CENTER_VERTICAL);
        sortRow.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));
        sortRow.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(sortRow);

        TextView sortLbl = new TextView(this);
        sortLbl.setText("Sort Order");
        sortLbl.setTextColor(theme.textPrimary);
        sortLbl.setTextSize(14f);
        sortRow.addView(sortLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView sortPill = new TextView(this);
        sortPill.setText(getSortLabel());
        sortPill.setTextColor(theme.accent);
        sortPill.setTextSize(12.5f);
        sortPill.setTypeface(null, Typeface.BOLD);
        sortPill.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 5), UiUtils.dp(this, 12), UiUtils.dp(this, 5));
        sortPill.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(this, 14)));
        sortRow.addView(sortPill);

        sortRow.setOnClickListener(v -> FileDialogs.showSortDialog(
                this, theme, prefs.getSortBy(), prefs.isSortAsc(), (by, asc) -> {
                    prefs.setSortBy(by);
                    prefs.setSortAsc(asc);
                    recreate();
                }));
        browseBody.addView(sortRow);
        browseCard.addView(browseBody);
        col.addView(browseCard);

        // 3. Expandable Sync & GitHub Updates Card
        LinearLayout syncCard = makeCard();
        LinearLayout syncBody = new LinearLayout(this);
        syncBody.setOrientation(LinearLayout.VERTICAL);
        syncBody.setVisibility(syncExpanded ? View.VISIBLE : View.GONE);
        syncCard.addView(makeExpandableHeader("Sync & Updates", "GitHub", syncBody,
                () -> { syncExpanded = !syncExpanded; return syncExpanded; }));

        addToggleRow(syncBody, "Always Sync Files in Background", prefs.isAutoSync(), val -> {
            prefs.setAutoSync(val);
            recreate();
        });
        addToggleRow(syncBody, "Auto-Check Updates on Startup", prefs.isAutoUpdate(), val -> {
            prefs.setAutoUpdate(val);
            recreate();
        });

        TextView checkUpdBtn = new TextView(this);
        checkUpdBtn.setText("Check for Updates (GitHub)");
        checkUpdBtn.setTextColor(0xFFFFFFFF);
        checkUpdBtn.setTextSize(13.5f);
        checkUpdBtn.setTypeface(null, Typeface.BOLD);
        checkUpdBtn.setGravity(Gravity.CENTER);
        checkUpdBtn.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        checkUpdBtn.setBackground(UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(checkUpdBtn);
        checkUpdBtn.setOnClickListener(v -> {
            Toast.makeText(this, "Checking GitHub releases...", Toast.LENGTH_SHORT).show();
            UpdateChecker.checkForUpdates(this, theme, false);
        });
        syncBody.addView(checkUpdBtn);
        syncCard.addView(syncBody);
        col.addView(syncCard);

        // 4. Expandable Source & License Card
        LinearLayout srcCard = makeCard();
        LinearLayout srcBody = new LinearLayout(this);
        srcBody.setOrientation(LinearLayout.VERTICAL);
        srcBody.setVisibility(sourceExpanded ? View.VISIBLE : View.GONE);

        String buildVersion = getBuildVersionName();
        srcCard.addView(makeExpandableHeader("Source & License", "Build " + buildVersion, srcBody,
                () -> { sourceExpanded = !sourceExpanded; return sourceExpanded; }));

        addInfoRow(srcBody, "Build / Version", "Build " + buildVersion);
        addInfoRow(srcBody, "Source Architecture", "Pure Java + C99 Native JNI • Zip4j • Zero Kotlin");
        addInfoRow(srcBody, "License", "MIT License (Open Source)");

        LinearLayout srcBtns = new LinearLayout(this);
        srcBtns.setOrientation(LinearLayout.HORIZONTAL);
        srcBtns.setPadding(0, UiUtils.dp(this, 10), 0, 0);

        TextView viewLic = new TextView(this);
        viewLic.setText("View MIT License");
        viewLic.setTextColor(theme.accent);
        viewLic.setTextSize(12.5f);
        viewLic.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        viewLic.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 9), UiUtils.dp(this, 14), UiUtils.dp(this, 9));
        viewLic.setBackground(UiUtils.roundedRect(theme.accentSoft, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(viewLic);
        viewLic.setOnClickListener(v -> FileDialogs.showLicenseDialog(this, theme));
        srcBtns.addView(viewLic);

        TextView viewLog = new TextView(this);
        viewLog.setText("Changelog");
        viewLog.setTextColor(theme.textPrimary);
        viewLog.setTextSize(12.5f);
        viewLog.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        viewLog.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 9), UiUtils.dp(this, 14), UiUtils.dp(this, 9));
        viewLog.setBackground(UiUtils.roundedRect(theme.bgElevated, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(viewLog);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.setMarginStart(UiUtils.dp(this, 10));
        viewLog.setOnClickListener(v -> FileDialogs.showChangelogDialog(this, theme, Long.parseLong(buildVersion)));
        srcBtns.addView(viewLog, vlp);

        srcBody.addView(srcBtns);
        srcCard.addView(srcBody);
        col.addView(srcCard);

        // 5. Developer Profile Card (LAST on page): Ben 10 Omniverse Avatar -> Name -> Social Links
        LinearLayout devCard = makeCard();
        devCard.setGravity(Gravity.CENTER_HORIZONTAL);
        devCard.setPadding(UiUtils.dp(this, 20), UiUtils.dp(this, 20), UiUtils.dp(this, 20), UiUtils.dp(this, 20));
        devCard.setBackground(UiUtils.hudCard(
                theme.bgCard, theme.bgElevated, 0xFF22C55E, 0xFF22C55E, UiUtils.dp(this, 16)));

        ImageView omniverseAvatar = new ImageView(this);
        omniverseAvatar.setImageDrawable(com.mfiles.app.util.FileIconHelper.makeFaceCropIcon(
                this, com.mfiles.app.R.drawable.dev_ben10, 0xFF22C55E, theme.bgElevated));
        omniverseAvatar.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int avSz = UiUtils.dp(this, 68);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(avSz, avSz);
        avLp.gravity = Gravity.CENTER_HORIZONTAL;
        avLp.bottomMargin = UiUtils.dp(this, 10);
        devCard.addView(omniverseAvatar, avLp);

        TextView devName = new TextView(this);
        devName.setText("Mady");
        devName.setTextColor(theme.textPrimary);
        devName.setTextSize(16f);
        devName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        devName.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dnLp.gravity = Gravity.CENTER_HORIZONTAL;
        dnLp.bottomMargin = UiUtils.dp(this, 12);
        devCard.addView(devName, dnLp);

        LinearLayout socialRow = new LinearLayout(this);
        socialRow.setOrientation(LinearLayout.HORIZONTAL);
        socialRow.setGravity(Gravity.CENTER);

        LinearLayout ghBtn = new LinearLayout(this);
        ghBtn.setGravity(Gravity.CENTER);
        int ghSz = UiUtils.dp(this, 36);
        ghBtn.setBackground(UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(this, 1), ghSz / 2));
        AnimUtils.attachTouchAnim(ghBtn);
        ImageView ghIcon = new ImageView(this);
        ghIcon.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_GITHUB, theme.textPrimary, false));
        int ghIconSz = UiUtils.dp(this, 18);
        ghBtn.addView(ghIcon, new LinearLayout.LayoutParams(ghIconSz, ghIconSz));
        ghBtn.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/madh3swaran")));
            } catch (Exception e) {
                Toast.makeText(this, "GitHub", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams ghLp = new LinearLayout.LayoutParams(ghSz, ghSz);
        ghLp.setMarginEnd(UiUtils.dp(this, 12));
        socialRow.addView(ghBtn, ghLp);

        LinearLayout tgBtn = new LinearLayout(this);
        tgBtn.setGravity(Gravity.CENTER);
        int tgSz = UiUtils.dp(this, 36);
        tgBtn.setBackground(UiUtils.roundedRect(0xFF0088CC, tgSz / 2));
        AnimUtils.attachTouchAnim(tgBtn);
        ImageView tgIcon = new ImageView(this);
        tgIcon.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_TELEGRAM, 0xFFFFFFFF, true));
        int tgIconSz = UiUtils.dp(this, 16);
        tgBtn.addView(tgIcon, new LinearLayout.LayoutParams(tgIconSz, tgIconSz));
        tgBtn.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/madh3swaran")));
            } catch (Exception e) {
                Toast.makeText(this, "Telegram app not found", Toast.LENGTH_SHORT).show();
            }
        });
        socialRow.addView(tgBtn, new LinearLayout.LayoutParams(tgSz, tgSz));
        devCard.addView(socialRow);
        col.addView(devCard);

        setContentView(root);
    }

    private interface ExpandToggle { boolean toggle(); }

    private View makeExpandableHeader(String title, String badge, View body, ExpandToggle onToggle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiUtils.dp(this, 2), 0, UiUtils.dp(this, 4));
        AnimUtils.attachTouchAnim(row);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(14.5f);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean initExp = (body.getVisibility() == View.VISIBLE);
        TextView pill = new TextView(this);
        pill.setText(badge + (initExp ? "  ▲" : "  ▼"));
        pill.setTextColor(theme.accent);
        pill.setTextSize(12f);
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
        int[] stdIds = {
                ThemeManager.THEME_SYSTEM,
                ThemeManager.THEME_DARK_SLATE,
                ThemeManager.THEME_LIGHT_SAKURA,
                ThemeManager.THEME_EMERALD
        };
        int[] stdSwatches = {0xFF4F46E5, 0xFF818CF8, 0xFFDB2777, 0xFF10B981};

        int currentTheme = prefs.getThemeMode();
        for (int i = 0; i < stdIds.length; i++) {
            final int id = stdIds[i];
            addThemeRow(themeBody, ThemeManager.getThemeName(id), stdSwatches[i], id == currentTheme, null, null, () -> {
                prefs.setThemeMode(id);
                recreate();
            });
        }

        // Anime & Cartoons sub-section
        TextView animeHdr = new TextView(this);
        animeHdr.setText("Anime & Cartoons");
        animeHdr.setTextColor(theme.accent);
        animeHdr.setTextSize(12.5f);
        animeHdr.setTypeface(null, Typeface.BOLD);
        animeHdr.setPadding(UiUtils.dp(this, 4), UiUtils.dp(this, 8), 0, UiUtils.dp(this, 6));
        themeBody.addView(animeHdr);

        addToggleRow(themeBody, "Anime Theme Dark Mode (Off = Light)", prefs.isAnimeDarkMode(), val -> {
            prefs.setAnimeDarkMode(val);
            recreate();
        });

        int[] animeIds = {
                ThemeManager.THEME_ANIME_DBZ,
                ThemeManager.THEME_ANIME_POKEMON,
                ThemeManager.THEME_ANIME_AVENGERS,
                ThemeManager.THEME_ANIME_HP
        };
        int[] animeSwatches = {0xFFFF7A00, 0xFFEF233C, 0xFF00E5FF, 0xFFD4AF37};
        for (int i = 0; i < animeIds.length; i++) {
            final int id = animeIds[i];
            addThemeRow(themeBody, ThemeManager.getThemeName(id), animeSwatches[i], id == currentTheme, null, null, () -> {
                prefs.setThemeMode(id);
                recreate();
            });
        }

        // Custom Themes
        List<PrefsManager.CustomTheme> customs = prefs.getCustomThemes();
        for (PrefsManager.CustomTheme ct : customs) {
            boolean selected = (ct.id == currentTheme);
            addThemeRow(themeBody, ct.name + (ct.iconStyle == 1 ? " (DBZ)" : ""), ct.accentColor, selected,
                    () -> showCustomThemeDialog(ct),
                    () -> {
                        List<PrefsManager.CustomTheme> list = prefs.getCustomThemes();
                        list.removeIf(item -> item.id == ct.id);
                        prefs.saveCustomThemes(list);
                        if (prefs.getThemeMode() == ct.id) prefs.setThemeMode(ThemeManager.THEME_SYSTEM);
                        recreate();
                    },
                    () -> {
                        prefs.setThemeMode(ct.id);
                        recreate();
                    });
        }

        // + Create Custom Theme Button
        TextView createBtn = new TextView(this);
        createBtn.setText("+ Create Custom Theme");
        createBtn.setTextColor(0xFFFFFFFF);
        createBtn.setTextSize(13.5f);
        createBtn.setTypeface(null, Typeface.BOLD);
        createBtn.setGravity(Gravity.CENTER);
        createBtn.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        createBtn.setBackground(UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(createBtn);
        createBtn.setOnClickListener(v -> showCustomThemeDialog(null));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = UiUtils.dp(this, 4);
        themeBody.addView(createBtn, cLp);
    }

    private void addThemeRow(LinearLayout parent, String label, int swatchColor, boolean selected,
                             Runnable onEdit, Runnable onDelete, Runnable onSelect) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        row.setBackground(UiUtils.roundedRectStroke(
                selected ? theme.accentSoft : theme.bgElevated,
                selected ? theme.accent : 0x00000000,
                UiUtils.dp(this, 1),
                UiUtils.dp(this, 16)));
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
        lbl.setTextSize(14f);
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
        rlp.bottomMargin = UiUtils.dp(this, 8);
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

        final String[] iconStyles = {"Material 3", "Dragon Ball Z ★", "Pokémon", "Avengers", "Harry Potter"};
        TextView iconToggle = new TextView(this);
        iconToggle.setText("Icons: " + iconStyles[selIconStyle[0] % iconStyles.length]);
        iconToggle.setTextColor(theme.textPrimary);
        iconToggle.setTextSize(13f);
        iconToggle.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 10), UiUtils.dp(this, 12), UiUtils.dp(this, 10));
        iconToggle.setBackground(UiUtils.roundedRectStroke(theme.bgElevated, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 14)));
        iconToggle.setOnClickListener(v -> {
            selIconStyle[0] = (selIconStyle[0] + 1) % iconStyles.length;
            iconToggle.setText("Icons: " + iconStyles[selIconStyle[0]]);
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

        TextView saveBtn = new TextView(this);
        saveBtn.setText("Save & Apply");
        saveBtn.setTextColor(0xFFFFFFFF);
        saveBtn.setTextSize(13.5f);
        saveBtn.setTypeface(null, Typeface.BOLD);
        saveBtn.setPadding(UiUtils.dp(this, 18), UiUtils.dp(this, 10), UiUtils.dp(this, 18), UiUtils.dp(this, 10));
        saveBtn.setBackground(UiUtils.roundedRect(theme.accent, UiUtils.dp(this, 18)));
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
            return "2";
        }
    }

    private interface BoolCallback { void onToggle(boolean next); }

    private void addToggleRow(LinearLayout parent, String label, boolean state, BoolCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 11), UiUtils.dp(this, 14), UiUtils.dp(this, 11));
        row.setBackground(UiUtils.hudCard(
                theme.bgElevated, theme.bgCard, state ? theme.accent : theme.divider,
                state ? theme.accent : theme.divider, UiUtils.dp(this, 10)));
        AnimUtils.attachTouchAnim(row);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(12.8f);
        tv.setTypeface(Typeface.SANS_SERIF);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(this);
        pill.setText(state ? "● ON" : "○ OFF");
        pill.setTextColor(state ? 0xFFFFFFFF : theme.textSecondary);
        pill.setTextSize(10.5f);
        pill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        pill.setPadding(UiUtils.dp(this, 10), UiUtils.dp(this, 4), UiUtils.dp(this, 10), UiUtils.dp(this, 4));
        pill.setBackground(UiUtils.roundedRect(state ? theme.accent : theme.bgPrimary, UiUtils.dp(this, 10)));
        row.addView(pill);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 7);
        row.setOnClickListener(v -> cb.onToggle(!state));
        parent.addView(row, lp);
    }

    private void addInfoRow(LinearLayout parent, String label, String value) {
        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(theme.accent);
        lbl.setTextSize(11f);
        lbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        lbl.setPadding(0, UiUtils.dp(this, 6), 0, 0);
        parent.addView(lbl);

        TextView val = new TextView(this);
        val.setText(value);
        val.setTextColor(theme.textPrimary);
        val.setTextSize(13f);
        val.setTypeface(Typeface.SANS_SERIF);
        val.setPadding(0, UiUtils.dp(this, 2), 0, UiUtils.dp(this, 4));
        parent.addView(val);
    }

    private static class OmniverseAvatarDrawable extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint st = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        @Override
        public void draw(android.graphics.Canvas c) {
            int w = getBounds().width(), h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            float cx = w * 0.5f, cy = h * 0.5f, r = Math.min(w, h) * 0.46f;

            // Omniverse dark hexagonal/circular dial
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(0xFF0B1320);
            c.drawCircle(cx, cy, r, p);

            st.setStyle(android.graphics.Paint.Style.STROKE);
            st.setStrokeWidth(Math.max(3f, w * 0.06f));
            st.setColor(0xFF22C55E);
            c.drawCircle(cx, cy, r * 0.88f, st);

            // Omnitrix hourglass core
            p.setColor(0xFF22C55E);
            android.graphics.Path hg = new android.graphics.Path();
            hg.moveTo(cx - r * 0.46f, cy - r * 0.50f);
            hg.lineTo(cx + r * 0.46f, cy - r * 0.50f);
            hg.lineTo(cx + r * 0.14f, cy);
            hg.lineTo(cx + r * 0.46f, cy + r * 0.50f);
            hg.lineTo(cx - r * 0.46f, cy + r * 0.50f);
            hg.lineTo(cx - r * 0.14f, cy);
            hg.close();
            c.drawPath(hg, p);

            // Glowing white center accents
            p.setColor(0xFFDCFCE7);
            c.drawCircle(cx, cy - r * 0.68f, r * 0.07f, p);
            c.drawCircle(cx, cy + r * 0.68f, r * 0.07f, p);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); st.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); st.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private TextView makeSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(16f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, UiUtils.dp(this, 12));
        return tv;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = UiUtils.dp(this, 18);
        card.setPadding(p, p, p, p);
        card.setBackground(UiUtils.hudCard(
                theme.bgCard, theme.bgElevated, theme.divider, theme.accent, UiUtils.dp(this, 14)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 16);
        card.setLayoutParams(lp);
        return card;
    }
}
