package com.mfiles.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import com.mfiles.app.model.TabState;
import com.mfiles.app.provider.LocalFileProvider;
import com.mfiles.app.service.FileOperationService;
import com.mfiles.app.ui.HiddenVaultActivity;
import com.mfiles.app.ui.ImageViewerActivity;
import com.mfiles.app.ui.RecycleBinActivity;
import com.mfiles.app.ui.SettingsActivity;
import com.mfiles.app.ui.ToolsActivity;
import com.mfiles.app.ui.TextEditorActivity;
import com.mfiles.app.ui.adapter.FileAdapter;
import com.mfiles.app.ui.dialog.FileDialogs;
import com.mfiles.app.ui.view.HiTechIconDrawable;
import com.mfiles.app.ui.view.StorageBarView;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileIconHelper;
import com.mfiles.app.util.FileIndexCache;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import com.mfiles.app.util.UpdateChecker;
import com.mfiles.app.util.VaultCrypto;
import com.mfiles.app.util.WebShareServer;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * M Files MainActivity: Material 3 Expressive interface with Bottom Navigation,
 * live Dashboard category counts & sizes, Half-Screen Bottom Intro, Changelog,
 * Multi-tab Explorer, and Anime Theme support.
 */
public class MainActivity extends Activity {

    private static final int REQ_STORAGE_PERM = 101;
    private static final int REQ_MANAGE_STORAGE = 102;
    private static final int NAV_DASHBOARD = 0;
    private static final int NAV_EXPLORER = 1;

    private PrefsManager prefs;
    private ThemeManager theme;
    private FileAdapter adapter;
    private int lastThemeId = -1;
    private int activeNav = NAV_DASHBOARD;

    private final List<TabState> tabs = new ArrayList<>();
    private int activeTabIndex = 0;

    private final List<File> clipboardFiles = new ArrayList<>();
    private boolean clipboardIsCut = false;

    private final List<FileItem> currentItems = new ArrayList<>();
    private final List<FileItem> pane2Items = new ArrayList<>();
    private String pane2Path;
    private FileAdapter pane2Adapter;
    private int activePane = 0; // 0 = primary, 1 = secondary
    private String activeCategoryTitle = null;
    private FileCategory activeCategoryFilter = null;
    private Map<FileCategory, FileUtils.CategoryStat> cachedStats = new EnumMap<>(FileCategory.class);
    private long[] cachedStorageStats = new long[]{0L, 0L, 0L};
    private List<File> cachedRoots = new ArrayList<>();
    private int cachedTrashCount = 0;
    private long cachedTrashSize = 0L;
    private boolean firstResume = true;
    private Runnable pendingSearch;
    private FileObserver dirObserver;
    private Runnable pendingObserverRefresh;
    private ContentObserver mediaSyncObserver;
    private Runnable pendingMediaSync;

    private final ExecutorService ioExec = Executors.newFixedThreadPool(3);
    private final ExecutorService statsExec = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger loadGen = new AtomicInteger(0);

    // Views
    private LinearLayout rootLayout;
    private LinearLayout tabBarLayout;
    private HorizontalScrollView tabScroll;
    private LinearLayout searchBarLayout;
    private EditText searchInput;
    private HorizontalScrollView breadcrumbScroll;
    private LinearLayout breadcrumbLayout;
    private ScrollView dashboardScroll;
    private FrameLayout explorerContainer;
    private LinearLayout dualSplitLayout;
    private LinearLayout pane2Container;
    private TextView pane2Header;
    private ListView pane2ListView;
    private ListView listView;
    private GridView gridView;
    private ImageView topLogoIcon;
    private LinearLayout emptyContainer;
    private com.mfiles.app.ui.view.LoadingSpinnerView loadingSpinner;
    private TextView emptyText;
    private TextView emptyGrantBtn;
    private LinearLayout clipboardBar;
    private TextView clipboardLabel;
    private LinearLayout selectionBar;
    private TextView selectionTitle;
    private TextView fabBtn;
    private TextView appTitle;
    private LinearLayout bottomNavBar;

    private boolean lastThemeDark = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsManager(this);
        theme = ThemeManager.fromContext(this, prefs.getThemeMode());
        lastThemeId = theme.themeId;
        lastThemeDark = theme.isDark;
        applySystemBars();

        String rootPath = Environment.getExternalStorageDirectory().getAbsolutePath();
        tabs.add(new TabState(rootPath, "Internal"));
        activeTabIndex = 0;
        pane2Path = rootPath;
        cachedStorageStats = FileUtils.getStorageStats(Environment.getDataDirectory());

        adapter = new FileAdapter(this, theme);
        adapter.setGridMode(prefs.isGridView());
        adapter.setItemListener(new FileAdapter.ItemListener() {
            @Override public void onClick(int position) { activePane = 0; onFileClicked(position); }
            @Override public boolean onLongClick(int position) { activePane = 0; return onFileLongClicked(position); }
            @Override public void onActionClick(int position) { activePane = 0; showSingleFileActions(adapter.getItem(position)); }
        });

        pane2Adapter = new FileAdapter(this, theme);
        pane2Adapter.setItemListener(new FileAdapter.ItemListener() {
            @Override public void onClick(int position) { activePane = 1; onPane2Clicked(position); }
            @Override public boolean onLongClick(int position) { activePane = 1; return true; }
            @Override public void onActionClick(int position) { activePane = 1; showSingleFileActions(pane2Adapter.getItem(position)); }
        });

        buildUi();
        registerBackgroundMediaSync();
        refreshAll();
        rootLayout.post(() -> {
            try {
                if (!isFinishing() && !isDestroyed()) handleStartupFlows();
            } catch (Throwable ignored) {
            }
        });
    }

    private void registerBackgroundMediaSync() {
        try {
            mediaSyncObserver = new ContentObserver(mainHandler) {
                @Override
                public void onChange(boolean selfChange) {
                    if (pendingMediaSync != null) mainHandler.removeCallbacks(pendingMediaSync);
                    pendingMediaSync = () -> {
                        FileIndexCache.invalidate(MainActivity.this);
                        scanDashboardCountsAsync();
                        if (activeNav == NAV_EXPLORER && activeCategoryFilter == null) {
                            loadDirectory(tabs.get(activeTabIndex).path, true);
                        }
                    };
                    mainHandler.postDelayed(pendingMediaSync, 800);
                }
            };
            getContentResolver().registerContentObserver(
                    MediaStore.Files.getContentUri("external"), true, mediaSyncObserver);
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        ThemeManager latest = ThemeManager.fromContext(this, prefs.getThemeMode());
        if (latest.themeId != lastThemeId || latest.isDark != lastThemeDark) {
            theme = latest;
            lastThemeId = theme.themeId;
            lastThemeDark = theme.isDark;
            applySystemBars();
            adapter = new FileAdapter(this, theme);
            adapter.setGridMode(prefs.isGridView());
            adapter.setItemListener(new FileAdapter.ItemListener() {
                @Override public void onClick(int position) { activePane = 0; onFileClicked(position); }
                @Override public boolean onLongClick(int position) { activePane = 0; return onFileLongClicked(position); }
                @Override public void onActionClick(int position) { activePane = 0; showSingleFileActions(adapter.getItem(position)); }
            });
            pane2Adapter = new FileAdapter(this, theme);
            pane2Adapter.setItemListener(new FileAdapter.ItemListener() {
                @Override public void onClick(int position) { activePane = 1; onPane2Clicked(position); }
                @Override public boolean onLongClick(int position) { activePane = 1; return true; }
                @Override public void onActionClick(int position) { activePane = 1; showSingleFileActions(pane2Adapter.getItem(position)); }
            });
            buildUi();
        }
        refreshAll();
    }

    private void handleStartupFlows() {
        long currentVer = getCurrentVersionCode();
        long lastSeen = prefs.getLastSeenVersion();

        if (!prefs.isIntroShown() || lastSeen < currentVer) {
            prefs.setIntroShown(true);
            prefs.setLastSeenVersion(currentVer);
            FileDialogs.showHalfScreenIntro(this, theme, !hasAllFilesAccess(), () -> {
                requestAllPermissionsOnStart();
                refreshAll();
            });
            if (prefs.isAutoUpdate()) UpdateChecker.checkForUpdates(this, theme, true);
            return;
        }
        requestAllPermissionsOnStart();
        if (prefs.isAutoUpdate()) UpdateChecker.checkForUpdates(this, theme, true);
    }

    private long getCurrentVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 2L;
        }
    }

    private void applySystemBars() {
        getWindow().setStatusBarColor(theme.bgPrimary);
        getWindow().setNavigationBarColor(theme.bgSurface);
        int flags = getWindow().getDecorView().getSystemUiVisibility();
        if (!theme.isDark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void buildUi() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(theme.bgPrimary);

        // 1. Top Bar: M Files Icon on LEFT, Search on RIGHT (interchanged)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(theme.bgPrimary);
        topBar.setPadding(UiUtils.dp(this, 16), UiUtils.dp(this, 12), UiUtils.dp(this, 16), UiUtils.dp(this, 8));

        topLogoIcon = new ImageView(this);
        topLogoIcon.setImageResource(R.mipmap.ic_launcher);
        int logoSz = UiUtils.dp(this, 36);
        AnimUtils.attachTouchAnim(topLogoIcon);
        topBar.addView(topLogoIcon, new LinearLayout.LayoutParams(logoSz, logoSz));

        appTitle = new TextView(this);
        appTitle.setText("M FILES // OS");
        appTitle.setTextColor(theme.accent);
        appTitle.setTextSize(12.5f);
        appTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        appTitle.setPadding(UiUtils.dp(this, 10), 0, 0, 0);
        topBar.addView(appTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        topBar.addView(makeIconBtn(theme.isAnime ? "🔎" : "🔍", v -> toggleSearchBar()));

        ImageView topSettingsBtn = new ImageView(this);
        topSettingsBtn.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_SETTINGS, theme.accent, false));
        int setBtnSz = UiUtils.dp(this, 40);
        int setPad = UiUtils.dp(this, 9);
        topSettingsBtn.setPadding(setPad, setPad, setPad, setPad);
        topSettingsBtn.setBackground(UiUtils.hudCard(theme.bgCard, theme.bgElevated, theme.divider, theme.accent, UiUtils.dp(this, 8)));
        AnimUtils.attachTouchAnim(topSettingsBtn);
        topSettingsBtn.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(setBtnSz, setBtnSz);
        slp.setMarginStart(UiUtils.dp(this, 8));
        topBar.addView(topSettingsBtn, slp);

        rootLayout.addView(topBar);

        // 2. Search Bar (collapsible)
        searchBarLayout = new LinearLayout(this);
        searchBarLayout.setOrientation(LinearLayout.HORIZONTAL);
        searchBarLayout.setGravity(Gravity.CENTER_VERTICAL);
        searchBarLayout.setVisibility(View.GONE);
        searchBarLayout.setBackgroundColor(theme.bgElevated);
        searchBarLayout.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 6), UiUtils.dp(this, 10), UiUtils.dp(this, 6));

        searchInput = new EditText(this);
        searchInput.setHint("Search files...");
        searchInput.setHintTextColor(theme.textMuted);
        searchInput.setTextColor(theme.textPrimary);
        searchInput.setBackground(null);
        searchInput.setTextSize(14f);
        searchInput.setSingleLine(true);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (pendingSearch != null) mainHandler.removeCallbacks(pendingSearch);
                String q = s.toString().trim();
                pendingSearch = () -> {
                    if (q.isEmpty()) refreshAll();
                    else runRealTimeSearch(q);
                };
                mainHandler.postDelayed(pendingSearch, 150);
            }
        });
        searchBarLayout.addView(searchInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView deepSearchBtn = makeChip(theme.isAnime ? "⚡ Deep" : "Deep", theme.accent, 0xFFFFFFFF);
        deepSearchBtn.setOnClickListener(v -> runDeepSearch(searchInput.getText().toString().trim()));
        searchBarLayout.addView(deepSearchBtn);

        searchBarLayout.addView(makeIconBtn("✕", v -> {
            searchInput.setText("");
            AnimUtils.popOut(searchBarLayout);
            refreshAll();
        }));
        rootLayout.addView(searchBarLayout);

        // 3. Tab Strip (for Explorer)
        tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackgroundColor(theme.bgPrimary);
        tabBarLayout = new LinearLayout(this);
        tabBarLayout.setOrientation(LinearLayout.HORIZONTAL);
        tabBarLayout.setPadding(UiUtils.dp(this, 14), 0, UiUtils.dp(this, 14), UiUtils.dp(this, 6));
        tabScroll.addView(tabBarLayout);
        rootLayout.addView(tabScroll);

        // 4. Breadcrumb Bar (for Explorer)
        breadcrumbScroll = new HorizontalScrollView(this);
        breadcrumbScroll.setHorizontalScrollBarEnabled(false);
        breadcrumbScroll.setBackgroundColor(theme.bgPrimary);
        breadcrumbLayout = new LinearLayout(this);
        breadcrumbLayout.setOrientation(LinearLayout.HORIZONTAL);
        breadcrumbLayout.setGravity(Gravity.CENTER_VERTICAL);
        breadcrumbLayout.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 4), UiUtils.dp(this, 14), UiUtils.dp(this, 8));
        breadcrumbScroll.addView(breadcrumbLayout);
        rootLayout.addView(breadcrumbScroll);

        // 5. Main Content Area
        FrameLayout mainFrame = new FrameLayout(this);
        rootLayout.addView(mainFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dashboardScroll = new ScrollView(this);
        mainFrame.addView(dashboardScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        explorerContainer = new FrameLayout(this);
        mainFrame.addView(explorerContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dualSplitLayout = new LinearLayout(this);
        dualSplitLayout.setOrientation(LinearLayout.VERTICAL);
        explorerContainer.addView(dualSplitLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout primaryPane = new FrameLayout(this);
        dualSplitLayout.addView(primaryPane, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        int p8 = UiUtils.dp(this, 8);
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(UiUtils.dp(this, 6));
        listView.setPadding(UiUtils.dp(this, 14), p8, UiUtils.dp(this, 14), UiUtils.dp(this, 84));
        listView.setClipToPadding(false);
        listView.setAdapter(adapter);
        primaryPane.addView(listView);

        gridView = new GridView(this);
        gridView.setNumColumns(3);
        gridView.setHorizontalSpacing(UiUtils.dp(this, 10));
        gridView.setVerticalSpacing(UiUtils.dp(this, 10));
        gridView.setPadding(UiUtils.dp(this, 14), p8, UiUtils.dp(this, 14), UiUtils.dp(this, 84));
        gridView.setClipToPadding(false);
        gridView.setAdapter(adapter);
        primaryPane.addView(gridView);

        pane2Container = new LinearLayout(this);
        pane2Container.setOrientation(LinearLayout.VERTICAL);
        pane2Container.setVisibility(View.GONE);
        pane2Container.setBackground(UiUtils.roundedRectStroke(
                theme.bgSurface, theme.accent, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
        LinearLayout.LayoutParams p2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        p2Lp.setMargins(UiUtils.dp(this, 12), UiUtils.dp(this, 4), UiUtils.dp(this, 12), UiUtils.dp(this, 8));

        pane2Header = new TextView(this);
        pane2Header.setTextColor(theme.accent);
        pane2Header.setTextSize(12.5f);
        pane2Header.setTypeface(null, Typeface.BOLD);
        pane2Header.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 8), UiUtils.dp(this, 14), UiUtils.dp(this, 6));
        pane2Header.setOnClickListener(v -> {
            activePane = 1;
            File parent = new File(pane2Path).getParentFile();
            if (parent != null && parent.canRead()) {
                pane2Path = parent.getAbsolutePath();
                loadPane2Directory(pane2Path);
            }
        });
        pane2Container.addView(pane2Header);

        pane2ListView = new ListView(this);
        pane2ListView.setDivider(null);
        pane2ListView.setDividerHeight(UiUtils.dp(this, 4));
        pane2ListView.setPadding(UiUtils.dp(this, 8), 0, UiUtils.dp(this, 8), UiUtils.dp(this, 12));
        pane2ListView.setAdapter(pane2Adapter);
        pane2Container.addView(pane2ListView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        dualSplitLayout.addView(pane2Container, p2Lp);

        emptyContainer = new LinearLayout(this);
        emptyContainer.setOrientation(LinearLayout.VERTICAL);
        emptyContainer.setGravity(Gravity.CENTER);
        emptyContainer.setPadding(UiUtils.dp(this, 24), 0, UiUtils.dp(this, 24), 0);
        emptyContainer.setVisibility(View.GONE);

        loadingSpinner = new com.mfiles.app.ui.view.LoadingSpinnerView(this);
        loadingSpinner.setColors(theme.accent, theme.accentSecondary);
        loadingSpinner.setVisibility(View.GONE);
        int spSz = UiUtils.dp(this, 36);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(spSz, spSz);
        spLp.bottomMargin = UiUtils.dp(this, 10);
        emptyContainer.addView(loadingSpinner, spLp);

        emptyText = new TextView(this);
        emptyText.setText("This folder is empty");
        emptyText.setTextColor(theme.textSecondary);
        emptyText.setTextSize(15f);
        emptyText.setGravity(Gravity.CENTER);
        emptyContainer.addView(emptyText);

        emptyGrantBtn = makeChip("Grant Storage Permission", theme.accent, 0xFFFFFFFF);
        emptyGrantBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams egLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        egLp.topMargin = UiUtils.dp(this, 12);
        emptyGrantBtn.setOnClickListener(v -> requestAllFilesAccess());
        emptyContainer.addView(emptyGrantBtn, egLp);
        explorerContainer.addView(emptyContainer);

        // Text pill button for Create New File / Folder
        fabBtn = new TextView(this);
        fabBtn.setText("+ New File / Folder");
        fabBtn.setTextColor(0xFFFFFFFF);
        fabBtn.setTextSize(13.5f);
        fabBtn.setTypeface(null, Typeface.BOLD);
        fabBtn.setGravity(Gravity.CENTER);
        fabBtn.setPadding(UiUtils.dp(this, 18), UiUtils.dp(this, 12), UiUtils.dp(this, 18), UiUtils.dp(this, 12));
        fabBtn.setBackground(UiUtils.rippleRounded(theme.accent, 0x33FFFFFF, UiUtils.dp(this, 22)));
        fabBtn.setElevation(UiUtils.dp(this, 6));
        AnimUtils.attachTouchAnim(fabBtn);
        fabBtn.setOnClickListener(v -> showCreateDialog());
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        fabLp.setMargins(0, 0, UiUtils.dp(this, 18), UiUtils.dp(this, 18));
        mainFrame.addView(fabBtn, fabLp);

        // 6. Clipboard Bar
        clipboardBar = new LinearLayout(this);
        clipboardBar.setOrientation(LinearLayout.HORIZONTAL);
        clipboardBar.setGravity(Gravity.CENTER_VERTICAL);
        clipboardBar.setBackgroundColor(theme.accentSoft);
        clipboardBar.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 10), UiUtils.dp(this, 14), UiUtils.dp(this, 10));
        clipboardBar.setVisibility(View.GONE);

        clipboardLabel = new TextView(this);
        clipboardLabel.setTextColor(theme.textPrimary);
        clipboardLabel.setTextSize(13f);
        clipboardBar.addView(clipboardLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pasteBtn = makeChip(theme.isAnime ? "✨ Paste" : "Paste Here", theme.accent, 0xFFFFFFFF);
        pasteBtn.setOnClickListener(v -> pasteClipboardHere());
        clipboardBar.addView(pasteBtn);

        TextView cancelClip = makeChip("Cancel", theme.bgCard, theme.textPrimary);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMarginStart(UiUtils.dp(this, 8));
        cancelClip.setOnClickListener(v -> {
            clipboardFiles.clear();
            updateClipboardBar();
        });
        clipboardBar.addView(cancelClip, clp);
        rootLayout.addView(clipboardBar);

        // 7. Selection Bottom Action Bar
        selectionBar = new LinearLayout(this);
        selectionBar.setOrientation(LinearLayout.VERTICAL);
        selectionBar.setBackgroundColor(theme.bgSurface);
        selectionBar.setPadding(UiUtils.dp(this, 12), UiUtils.dp(this, 10), UiUtils.dp(this, 12), UiUtils.dp(this, 12));
        selectionBar.setVisibility(View.GONE);

        LinearLayout selHeader = new LinearLayout(this);
        selHeader.setOrientation(LinearLayout.HORIZONTAL);
        selHeader.setGravity(Gravity.CENTER_VERTICAL);
        selectionTitle = new TextView(this);
        selectionTitle.setTextColor(theme.textPrimary);
        selectionTitle.setTextSize(13.5f);
        selectionTitle.setTypeface(null, Typeface.BOLD);
        selHeader.addView(selectionTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView selAll = makeChip("Select All", theme.bgElevated, theme.textPrimary);
        selAll.setOnClickListener(v -> { adapter.selectAll(); updateSelectionBar(); });
        selHeader.addView(selAll);

        TextView selDone = makeChip("Done", theme.bgElevated, theme.textPrimary);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(UiUtils.dp(this, 6));
        selDone.setOnClickListener(v -> exitSelectionMode());
        selHeader.addView(selDone, dlp);
        selectionBar.addView(selHeader);

        HorizontalScrollView actScroll = new HorizontalScrollView(this);
        actScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        actRow.setPadding(0, UiUtils.dp(this, 8), 0, 0);

        actRow.addView(makeActionPill("Copy", v -> copySelected(false)));
        actRow.addView(makeActionPill("Move", v -> copySelected(true)));
        actRow.addView(makeActionPill("Rename", v -> renameSelected()));
        actRow.addView(makeActionPill("Hide in Vault", v -> hideSelectedInVault()));
        actRow.addView(makeActionPill("Wi-Fi Share", v -> webShareSelected()));
        actRow.addView(makeActionPill("Share", v -> shareSelected()));
        actRow.addView(makeActionPill("Delete", v -> deleteSelected()));

        actScroll.addView(actRow);
        selectionBar.addView(actScroll);
        rootLayout.addView(selectionBar);

        // 8. Futuristic Hi-Tech Floating HUD Dock
        bottomNavBar = new LinearLayout(this);
        bottomNavBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomNavBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomNavBar.setBackground(UiUtils.hudCard(
                theme.bgSurface, theme.bgCard, theme.divider, theme.accent, UiUtils.dp(this, 14)));
        bottomNavBar.setElevation(UiUtils.dp(this, 8));
        bottomNavBar.setPadding(UiUtils.dp(this, 8), UiUtils.dp(this, 4), UiUtils.dp(this, 8), UiUtils.dp(this, 4));
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(this, 66));
        navLp.setMargins(UiUtils.dp(this, 12), UiUtils.dp(this, 4), UiUtils.dp(this, 12), UiUtils.dp(this, 10));
        rootLayout.addView(bottomNavBar, navLp);

        setContentView(rootLayout);
    }

    private void renderBottomNav() {
        bottomNavBar.removeAllViews();
        Object[][] navItems = {
                {HiTechIconDrawable.TYPE_HOME, "Home", activeNav == NAV_DASHBOARD, (Runnable) () -> {
                    activeNav = NAV_DASHBOARD;
                    activeCategoryFilter = null;
                    exitSelectionMode();
                    refreshAll();
                }},
                {HiTechIconDrawable.TYPE_FILES, "Files", activeNav == NAV_EXPLORER, (Runnable) () -> {
                    activeNav = NAV_EXPLORER;
                    activeCategoryFilter = null;
                    exitSelectionMode();
                    refreshAll();
                }},
                {HiTechIconDrawable.TYPE_ANALYZER, "Tools", false, (Runnable) () ->
                        startActivity(new Intent(this, com.mfiles.app.ui.ToolsActivity.class))}
        };
        bottomNavBar.setWeightSum(navItems.length);
        for (Object[] item : navItems) {
            addBottomNavItem((Integer) item[0], (String) item[1], (Boolean) item[2], (Runnable) item[3]);
        }
    }

    private void addBottomNavItem(int iconType, String label, boolean selected, Runnable onClick) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        AnimUtils.attachTouchAnim(item);
        item.setOnClickListener(v -> onClick.run());

        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(selected
                ? UiUtils.roundedRectStroke(theme.accentSoft, theme.accent, UiUtils.dp(this, 1), UiUtils.dp(this, 16))
                : UiUtils.roundedRect(0x00000000, UiUtils.dp(this, 16)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new HiTechIconDrawable(iconType, selected ? theme.accent : theme.textSecondary, selected));
        int iSz = UiUtils.dp(this, 20);
        pill.addView(iv, new LinearLayout.LayoutParams(iSz, iSz));
        item.addView(pill, new LinearLayout.LayoutParams(UiUtils.dp(this, 54), UiUtils.dp(this, 30)));

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextSize(11f);
        lbl.setGravity(Gravity.CENTER);
        lbl.setSingleLine(true);
        lbl.setTypeface(Typeface.SANS_SERIF, selected ? Typeface.BOLD : Typeface.NORMAL);
        lbl.setTextColor(selected ? theme.accent : theme.textSecondary);
        lbl.setPadding(0, UiUtils.dp(this, 3), 0, 0);
        item.addView(lbl, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bottomNavBar.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    }

    private TextView makeIconBtn(String icon, View.OnClickListener onClick) {
        TextView tv = new TextView(this);
        tv.setText(icon);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(17f);
        tv.setGravity(Gravity.CENTER);
        int sz = UiUtils.dp(this, 40);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.setMarginStart(UiUtils.dp(this, 6));
        tv.setLayoutParams(lp);
        tv.setBackground(UiUtils.roundedRect(theme.bgElevated, sz / 2));
        AnimUtils.attachTouchAnim(tv);
        tv.setOnClickListener(onClick);
        return tv;
    }

    private TextView makeChip(String label, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 7), UiUtils.dp(this, 14), UiUtils.dp(this, 7));
        tv.setBackground(UiUtils.roundedRect(bg, UiUtils.dp(this, 18)));
        AnimUtils.attachTouchAnim(tv);
        return tv;
    }

    private TextView makeActionPill(String label, View.OnClickListener onClick) {
        TextView tv = makeChip(label, theme.bgElevated, theme.textPrimary);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(UiUtils.dp(this, 8));
        tv.setLayoutParams(lp);
        tv.setOnClickListener(onClick);
        return tv;
    }

    private void refreshAll() {
        renderBottomNav();
        if (activeNav == NAV_DASHBOARD && activeCategoryFilter == null) {
            appTitle.setText("");
            topLogoIcon.setVisibility(View.VISIBLE);
            tabScroll.setVisibility(View.GONE);
            breadcrumbScroll.setVisibility(View.GONE);
            explorerContainer.setVisibility(View.GONE);
            dashboardScroll.setVisibility(View.VISIBLE);
            fabBtn.setVisibility(View.GONE);
            renderDashboard();
            scanDashboardCountsAsync();
        } else {
            topLogoIcon.setVisibility(View.GONE);
            appTitle.setText(activeCategoryFilter != null ? activeCategoryTitle : "Explorer");
            dashboardScroll.setVisibility(View.GONE);
            explorerContainer.setVisibility(View.VISIBLE);
            tabScroll.setVisibility(activeCategoryFilter == null ? View.VISIBLE : View.GONE);
            breadcrumbScroll.setVisibility(View.VISIBLE);
            renderTabs();
            if (activeCategoryFilter == null) AnimUtils.popIn(fabBtn);
            else fabBtn.setVisibility(View.GONE);

            boolean dual = prefs.isDualPane() && activeCategoryFilter == null;
            adapter.setDualPaneDrag(dual);
            pane2Adapter.setDualPaneDrag(dual);
            pane2Container.setVisibility(dual ? View.VISIBLE : View.GONE);
            if (dual) {
                setupDualPaneDragDrop();
                loadPane2Directory(pane2Path);
            }

            if (activeCategoryFilter != null) {
                loadCategoryFiles(activeCategoryFilter, activeCategoryTitle);
            } else {
                loadDirectory(tabs.get(activeTabIndex).path, false);
            }
        }
        updateClipboardBar();
    }

    private void scanDashboardCountsAsync() {
        Map<FileCategory, FileUtils.CategoryStat> cached = FileIndexCache.getCached(this);
        if (cached != null) {
            cachedStats = cached;
        }
        boolean showHidden = prefs.isShowHidden();
        statsExec.execute(() -> {
            File rootDir = Environment.getExternalStorageDirectory();
            long[] st = FileUtils.getStorageStats(rootDir);
            List<File> roots = FileUtils.getStorageRoots(this);
            int tCount = FileUtils.listTrashItems(this).size();
            long tSize = FileUtils.getTrashSize(this);

            Map<FileCategory, FileUtils.CategoryStat> stats = null;
            if (FileIndexCache.isCacheFresh(this)) {
                Map<FileCategory, FileUtils.CategoryStat> c = FileIndexCache.getCached(this);
                int cSum = 0;
                if (c != null) for (FileUtils.CategoryStat cs : c.values()) cSum += cs.count;
                if (cSum > 0) stats = c;
            }
            if (stats == null) {
                stats = FileUtils.scanCategoryStats(this, rootDir, showHidden);
                FileIndexCache.save(this, stats);
            }

            final Map<FileCategory, FileUtils.CategoryStat> finalStats = stats;
            mainHandler.post(() -> {
                cachedStorageStats = st;
                cachedRoots = roots;
                cachedTrashCount = tCount;
                cachedTrashSize = tSize;
                if (finalStats != null) cachedStats = finalStats;
                if (activeNav == NAV_DASHBOARD && activeCategoryFilter == null) {
                    renderDashboard();
                }
            });
        });
    }

    private void renderDashboard() {
        dashboardScroll.removeAllViews();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 16);
        col.setPadding(pad, UiUtils.dp(this, 6), pad, UiUtils.dp(this, 24));
        dashboardScroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!hasAllFilesAccess()) {
            LinearLayout permCard = makeCard(theme.accentSoft, theme.accent);
            TextView pt = new TextView(this);
            pt.setText(theme.isAnime ? "🔐 Storage Permission Needed" : "Allow All Files Access");
            pt.setTextColor(theme.textPrimary);
            pt.setTextSize(16f);
            pt.setTypeface(null, Typeface.BOLD);
            permCard.addView(pt);

            TextView ps = new TextView(this);
            ps.setText("Tap below to grant file permission so M Files can show all folders and files.");
            ps.setTextColor(theme.textSecondary);
            ps.setTextSize(13f);
            ps.setPadding(0, UiUtils.dp(this, 4), 0, UiUtils.dp(this, 12));
            permCard.addView(ps);

            TextView grantBtn = makeChip("Grant Permission", theme.accent, 0xFFFFFFFF);
            grantBtn.setOnClickListener(v -> requestAllFilesAccess());
            permCard.addView(grantBtn, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            col.addView(permCard);
        }

        // Hero Internal Storage Card (Modern Hi-Tech Gradient + Telemetry)
        File rootDir = Environment.getExternalStorageDirectory();
        long[] stats = cachedStorageStats;
        LinearLayout storageCard = new LinearLayout(this);
        storageCard.setOrientation(LinearLayout.VERTICAL);
        int sp = UiUtils.dp(this, 18);
        storageCard.setPadding(sp, sp, sp, sp);
        storageCard.setBackground(UiUtils.hudCard(
                theme.bgCard, theme.bgElevated, theme.accent, theme.accentSecondary, UiUtils.dp(this, 16)));
        storageCard.setElevation(UiUtils.dp(this, 6));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.bottomMargin = UiUtils.dp(this, 14);
        storageCard.setLayoutParams(scLp);
        AnimUtils.attachTouchAnim(storageCard);
        storageCard.setOnClickListener(v -> {
            activeNav = NAV_EXPLORER;
            openPathInTab(rootDir.getAbsolutePath());
        });

        LinearLayout sHeader = new LinearLayout(this);
        sHeader.setOrientation(LinearLayout.HORIZONTAL);
        sHeader.setGravity(Gravity.CENTER_VERTICAL);
        ImageView sIcon = new ImageView(this);
        sIcon.setImageDrawable(new HiTechIconDrawable(HiTechIconDrawable.TYPE_FILES, theme.accent, true));
        int sIcoSz = UiUtils.dp(this, 22);
        LinearLayout.LayoutParams sIcoLp = new LinearLayout.LayoutParams(sIcoSz, sIcoSz);
        sIcoLp.setMarginEnd(UiUtils.dp(this, 10));
        sHeader.addView(sIcon, sIcoLp);
        TextView sTitle = new TextView(this);
        sTitle.setText("Internal Storage");
        sTitle.setTextColor(theme.textPrimary);
        sTitle.setTextSize(17.5f);
        sTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        sHeader.addView(sTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int usedPct = stats[0] > 0 ? (int) ((stats[2] * 100L) / stats[0]) : 0;
        TextView pctBadge = makeChip(usedPct + "% USED", theme.accentSoft, theme.accent);
        pctBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        pctBadge.setOnClickListener(v -> {
            activeNav = NAV_EXPLORER;
            openPathInTab(rootDir.getAbsolutePath());
        });
        sHeader.addView(pctBadge);
        storageCard.addView(sHeader);

        TextView sMeta = new TextView(this);
        sMeta.setText(FileUtils.formatSize(stats[2]) + " used  •  " + FileUtils.formatSize(stats[1]) + " free of " + FileUtils.formatSize(stats[0]));
        sMeta.setTextColor(theme.textSecondary);
        sMeta.setTextSize(12.5f);
        sMeta.setTypeface(Typeface.MONOSPACE);
        sMeta.setPadding(0, UiUtils.dp(this, 8), 0, UiUtils.dp(this, 12));
        storageCard.addView(sMeta);

        StorageBarView bar = new StorageBarView(this);
        bar.setColors(theme.bgPrimary, theme.accent);
        bar.setProgress(stats[0] > 0 ? (float) stats[2] / stats[0] : 0f);
        storageCard.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(this, 18)));
        col.addView(storageCard);

        // SD Card Card (if present)
        for (int i = 1; i < cachedRoots.size(); i++) {
            File sdDir = cachedRoots.get(i);
            long[] sdStats = FileUtils.getStorageStats(sdDir);
            LinearLayout sdCard = makeCard(theme.bgCard, theme.divider);
            AnimUtils.attachTouchAnim(sdCard);
            sdCard.setOnClickListener(v -> {
                activeNav = NAV_EXPLORER;
                openPathInTab(sdDir.getAbsolutePath());
            });
            TextView sdTitle = new TextView(this);
            sdTitle.setText(theme.isAnime ? "💾 SD Card ★" : "SD Card (" + sdDir.getName() + ")");
            sdTitle.setTextColor(theme.textPrimary);
            sdTitle.setTextSize(17f);
            sdTitle.setTypeface(null, Typeface.BOLD);
            sdCard.addView(sdTitle);

            TextView sdMeta = new TextView(this);
            sdMeta.setText(FileUtils.formatSize(sdStats[2]) + " used  •  " + FileUtils.formatSize(sdStats[1]) + " free");
            sdMeta.setTextColor(theme.textSecondary);
            sdMeta.setTextSize(12.5f);
            sdMeta.setPadding(0, UiUtils.dp(this, 4), 0, UiUtils.dp(this, 10));
            sdCard.addView(sdMeta);

            StorageBarView sdBar = new StorageBarView(this);
            sdBar.setColors(theme.bgElevated, theme.accentSecondary);
            sdBar.setProgress(sdStats[0] > 0 ? (float) sdStats[2] / sdStats[0] : 0f);
            sdCard.addView(sdBar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(this, 8)));
            col.addView(sdCard);
        }

        // Categories with live count & size
        TextView catHeader = new TextView(this);
        catHeader.setText(theme.isAnime ? "✨ Library & Categories" : "Library & Categories");
        catHeader.setTextColor(theme.textSecondary);
        catHeader.setTextSize(13.5f);
        catHeader.setTypeface(null, Typeface.BOLD);
        catHeader.setPadding(UiUtils.dp(this, 4), UiUtils.dp(this, 4), 0, UiUtils.dp(this, 10));
        col.addView(catHeader);

        FileCategory[] cats = {
                FileCategory.IMAGE, FileCategory.VIDEO,
                FileCategory.APK, FileCategory.ARCHIVE,
                FileCategory.DOCUMENT, FileCategory.AUDIO
        };
        for (int i = 0; i < cats.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(makeCategoryCard(cats[i]), makeWeightedLp(0, UiUtils.dp(this, 5)));
            row.addView(makeCategoryCard(cats[i + 1]), makeWeightedLp(UiUtils.dp(this, 5), 0));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiUtils.dp(this, 10);
            col.addView(row, rlp);
        }

        // Recycle Bin Section (Original Bin on Dashboard; Hidden Storage lives inside Tools)
        TextView binHeader = new TextView(this);
        binHeader.setText("🗑 Recycle Bin");
        binHeader.setTextColor(theme.textSecondary);
        binHeader.setTextSize(13.5f);
        binHeader.setTypeface(null, Typeface.BOLD);
        binHeader.setPadding(UiUtils.dp(this, 4), UiUtils.dp(this, 4), 0, UiUtils.dp(this, 8));
        col.addView(binHeader);

        LinearLayout binCard = makeCard(theme.bgCard, theme.divider);
        AnimUtils.attachTouchAnim(binCard);
        binCard.setOnClickListener(v -> openRecycleBin());
        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        bRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout bText = new LinearLayout(this);
        bText.setOrientation(LinearLayout.VERTICAL);
        TextView binTitle = new TextView(this);
        binTitle.setText("🗑 Bin");
        binTitle.setTextColor(theme.textPrimary);
        binTitle.setTextSize(15.5f);
        binTitle.setTypeface(null, Typeface.BOLD);
        bText.addView(binTitle);
        TextView binSub = new TextView(this);
        binSub.setText(cachedTrashCount == 0
                ? "Empty"
                : cachedTrashCount + " item(s) • " + FileUtils.formatSize(cachedTrashSize));
        binSub.setTextColor(theme.textSecondary);
        binSub.setTextSize(12f);
        binSub.setPadding(0, UiUtils.dp(this, 2), 0, 0);
        bText.addView(binSub);
        bRow.addView(bText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bRow.addView(makeChip("Open", theme.accentSoft, theme.accent));
        binCard.addView(bRow);
        col.addView(binCard);

        dashboardScroll.post(() -> dashboardScroll.scrollTo(0, 0));
    }

    private View makeCategoryCard(FileCategory cat) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = UiUtils.dp(this, 16);
        card.setPadding(p, p, p, p);
        card.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.divider, UiUtils.dp(this, 1), UiUtils.dp(this, 22)));
        AnimUtils.attachTouchAnim(card);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        if (theme.isAnime) {
            ImageView animeIcon = new ImageView(this);
            animeIcon.setImageDrawable(FileIconHelper.getCategoryIcon(this, cat, theme));
            int iSz = UiUtils.dp(this, 20);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iSz, iSz);
            ilp.setMarginEnd(UiUtils.dp(this, 8));
            top.addView(animeIcon, ilp);
        } else {
            View dot = new View(this);
            int dSz = UiUtils.dp(this, 12);
            dot.setBackground(UiUtils.roundedRect(cat.accentColor, dSz / 2));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dSz, dSz);
            dlp.setMarginEnd(UiUtils.dp(this, 8));
            top.addView(dot, dlp);
        }

        TextView title = new TextView(this);
        title.setText(cat.label);
        title.setTextColor(theme.textPrimary);
        title.setTextSize(15f);
        title.setTypeface(null, Typeface.BOLD);
        top.addView(title);
        card.addView(top);

        FileUtils.CategoryStat st = cachedStats.get(cat);
        String countStr = (st != null ? st.count + " files" : "Scanning...");
        String sizeStr = (st != null ? FileUtils.formatSize(st.size) : "—");

        TextView meta = new TextView(this);
        meta.setText(countStr + "  •  " + sizeStr);
        meta.setTextColor(theme.textSecondary);
        meta.setTextSize(12f);
        meta.setPadding(0, UiUtils.dp(this, 6), 0, 0);
        card.addView(meta);

        card.setOnClickListener(v -> {
            activeNav = NAV_EXPLORER;
            activeCategoryFilter = cat;
            activeCategoryTitle = cat.label;
            refreshAll();
        });
        return card;
    }

    private LinearLayout makeCard(int bg, int stroke) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = UiUtils.dp(this, 18);
        card.setPadding(p, p, p, p);
        card.setBackground(UiUtils.hudCard(bg, theme.bgElevated, stroke, theme.accent, UiUtils.dp(this, 14)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiUtils.dp(this, 14);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout.LayoutParams makeWeightedLp(int startMargin, int endMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(startMargin);
        lp.setMarginEnd(endMargin);
        return lp;
    }

    private void renderTabs() {
        tabBarLayout.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            TabState t = tabs.get(i);
            boolean active = (i == activeTabIndex);
            TextView chip = new TextView(this);
            chip.setText((theme.isAnime ? "📂 " : "📁 ") + t.title);
            chip.setTextColor(active ? 0xFFFFFFFF : theme.textSecondary);
            chip.setTextSize(12.5f);
            chip.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            chip.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 7), UiUtils.dp(this, 14), UiUtils.dp(this, 7));
            chip.setBackground(UiUtils.roundedRect(active ? theme.accent : theme.bgElevated, UiUtils.dp(this, 20)));
            AnimUtils.attachTouchAnim(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(UiUtils.dp(this, 8));
            chip.setOnClickListener(v -> {
                activeTabIndex = idx;
                activeCategoryFilter = null;
                exitSelectionMode();
                refreshAll();
            });
            chip.setOnLongClickListener(v -> {
                if (tabs.size() > 1) {
                    String tabTitle = tabs.get(idx).title;
                    FileDialogs.showConfirmDialog(this, theme, "Close Tab?",
                            "Close \"" + tabTitle + "\" tab?", "Close", () -> {
                                if (idx < tabs.size()) {
                                    tabs.remove(idx);
                                    if (activeTabIndex >= tabs.size()) activeTabIndex = tabs.size() - 1;
                                    refreshAll();
                                }
                            });
                }
                return true;
            });
            tabBarLayout.addView(chip, lp);
        }

        TextView addTab = makeChip(theme.isAnime ? "+ ✦" : "+ Tab", theme.bgElevated, theme.accent);
        addTab.setOnClickListener(v -> {
            String rootPath = Environment.getExternalStorageDirectory().getAbsolutePath();
            tabs.add(new TabState(rootPath, "Internal"));
            activeTabIndex = tabs.size() - 1;
            activeCategoryFilter = null;
            refreshAll();
        });
        LinearLayout.LayoutParams atLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        atLp.setMarginEnd(UiUtils.dp(this, 8));
        tabBarLayout.addView(addTab, atLp);

        boolean dual = prefs.isDualPane();
        TextView dualBtn = makeChip("◫", dual ? theme.accent : theme.bgElevated, dual ? 0xFFFFFFFF : theme.textSecondary);
        dualBtn.setOnClickListener(v -> {
            prefs.setDualPane(!prefs.isDualPane());
            refreshAll();
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.setMarginEnd(UiUtils.dp(this, 8));
        tabBarLayout.addView(dualBtn, dLp);

        boolean isGrid = prefs.isGridView();
        TextView viewPill = makeChip(isGrid ? "☰ List" : "⊞ Grid", theme.bgElevated, theme.textPrimary);
        viewPill.setOnClickListener(v -> {
            prefs.setGridView(!prefs.isGridView());
            refreshAll();
        });
        tabBarLayout.addView(viewPill);
    }

    private void openPathInTab(String path) {
        activeCategoryFilter = null;
        activeCategoryTitle = null;
        TabState t = tabs.get(activeTabIndex);
        t.path = path;
        t.title = new File(path).getName();
        if (t.title.isEmpty()) t.title = "Internal";
        refreshAll();
    }

    private void loadDirectory(String path, boolean silent) {
        final int gen = loadGen.incrementAndGet();
        watchDirectory(path);
        if (!silent) {
            renderBreadcrumbs(path);
            currentItems.clear();
            adapter.setItems(currentItems);
            listView.setVisibility(View.GONE);
            gridView.setVisibility(View.GONE);
            emptyContainer.setVisibility(View.VISIBLE);
            if (loadingSpinner != null) loadingSpinner.setVisibility(View.VISIBLE);
            emptyText.setText("Loading...");
            emptyGrantBtn.setVisibility(View.GONE);
        }

        boolean showHidden = prefs.isShowHidden();
        int sortBy = prefs.getSortBy();
        boolean asc = prefs.isSortAsc();

        ioExec.execute(() -> {
            List<FileItem> list = com.mfiles.app.util.NativeScanner.listDir(path, showHidden);
            boolean noAccess = false;
            if (list == null) {
                File dir = new File(path);
                File[] children = dir.listFiles();
                noAccess = (children == null && !hasAllFilesAccess());
                list = new ArrayList<>();
                if (children != null) {
                    for (File f : children) {
                        if (!showHidden && (f.isHidden() || f.getName().startsWith("."))) continue;
                        boolean isDir = f.isDirectory();
                        list.add(new FileItem(f, isDir, isDir ? 0L : f.length(), f.lastModified()));
                    }
                }
            }
            FileUtils.sortFiles(list, sortBy, asc);
            final List<FileItem> finalList = list;
            final boolean finalNoAccess = noAccess;
            mainHandler.post(() -> {
                if (gen != loadGen.get()) return;
                currentItems.clear();
                currentItems.addAll(finalList);
                applyGridOrListVisibility();
                adapter.setItems(currentItems);
                if (!silent) {
                    listView.setSelection(0);
                    gridView.setSelection(0);
                    AnimUtils.fadeSlideIn(prefs.isGridView() ? gridView : listView);
                }
                updateEmptyState(currentItems.isEmpty(), finalNoAccess);
            });
        });
    }

    private void watchDirectory(String path) {
        if (dirObserver != null) {
            try { dirObserver.stopWatching(); } catch (Throwable ignored) {}
            dirObserver = null;
        }
        try {
            dirObserver = new FileObserver(path,
                    FileObserver.CREATE | FileObserver.DELETE | FileObserver.MOVED_TO | FileObserver.MOVED_FROM) {
                @Override
                public void onEvent(int event, String filePath) {
                    if (filePath != null && filePath.startsWith(".") && !prefs.isShowHidden()) return;
                    if (pendingObserverRefresh != null) mainHandler.removeCallbacks(pendingObserverRefresh);
                    pendingObserverRefresh = () -> {
                        if (activeNav == NAV_EXPLORER && activeCategoryFilter == null) {
                            loadDirectory(tabs.get(activeTabIndex).path, true);
                        }
                    };
                    mainHandler.postDelayed(pendingObserverRefresh, 600);
                }
            };
            dirObserver.startWatching();
        } catch (Throwable ignored) {
        }
    }

    private void loadCategoryFiles(FileCategory cat, String title) {
        final int gen = loadGen.incrementAndGet();
        breadcrumbLayout.removeAllViews();
        TextView chip = makeChip(title + "  ✕", theme.accentSoft, theme.accent);
        chip.setOnClickListener(v -> {
            activeCategoryFilter = null;
            activeNav = NAV_DASHBOARD;
            refreshAll();
        });
        breadcrumbLayout.addView(chip);

        currentItems.clear();
        adapter.setItems(currentItems);
        listView.setVisibility(View.GONE);
        gridView.setVisibility(View.GONE);
        emptyContainer.setVisibility(View.VISIBLE);
        if (loadingSpinner != null) loadingSpinner.setVisibility(View.VISIBLE);
        emptyText.setText("Scanning " + title + "...");
        emptyGrantBtn.setVisibility(View.GONE);

        boolean showHidden = prefs.isShowHidden();
        ioExec.execute(() -> {
            List<FileItem> results = new ArrayList<>();
            File rootDir = Environment.getExternalStorageDirectory();
            FileUtils.collectByCategory(this, rootDir, cat, showHidden, results, 500);
            FileUtils.sortFiles(results, PrefsManager.SORT_DATE, false);
            mainHandler.post(() -> {
                if (gen != loadGen.get()) return;
                currentItems.clear();
                currentItems.addAll(results);
                applyGridOrListVisibility();
                adapter.setItems(currentItems);
                listView.setSelection(0);
                gridView.setSelection(0);
                updateEmptyState(currentItems.isEmpty(), results.isEmpty() && !hasAllFilesAccess());
            });
        });
    }

    private void updateEmptyState(boolean isEmpty, boolean noAccess) {
        if (loadingSpinner != null) loadingSpinner.setVisibility(View.GONE);
        if (!isEmpty) {
            emptyContainer.setVisibility(View.GONE);
            return;
        }
        emptyContainer.setVisibility(View.VISIBLE);
        if (noAccess) {
            emptyText.setText("Storage permission is required to view files.");
            emptyGrantBtn.setVisibility(View.VISIBLE);
        } else {
            emptyText.setText(theme.isAnime ? "✨ Nothing here yet~" : "This folder is empty");
            emptyGrantBtn.setVisibility(View.GONE);
        }
    }

    private void applyGridOrListVisibility() {
        boolean isGrid = prefs.isGridView();
        adapter.setGridMode(isGrid);
        gridView.setVisibility(isGrid ? View.VISIBLE : View.GONE);
        listView.setVisibility(isGrid ? View.GONE : View.VISIBLE);
    }

    private void renderBreadcrumbs(String path) {
        breadcrumbLayout.removeAllViews();
        String rootPath = Environment.getExternalStorageDirectory().getAbsolutePath();
        String displayPath = path.startsWith(rootPath) ? path.substring(rootPath.length()) : path;

        addBreadcrumbChip("Internal", rootPath, displayPath.isEmpty());
        if (!displayPath.isEmpty()) {
            String[] parts = displayPath.split("/");
            StringBuilder acc = new StringBuilder(rootPath);
            for (int i = 0; i < parts.length; i++) {
                if (parts[i].isEmpty()) continue;
                acc.append("/").append(parts[i]);
                addBreadcrumbChip(parts[i], acc.toString(), i == parts.length - 1);
            }
        }
        breadcrumbScroll.post(() -> breadcrumbScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private void addBreadcrumbChip(String label, String targetPath, boolean isLast) {
        if (breadcrumbLayout.getChildCount() > 0) {
            TextView sep = new TextView(this);
            sep.setText(" › ");
            sep.setTextColor(theme.textMuted);
            sep.setTextSize(14f);
            breadcrumbLayout.addView(sep);
        }
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextColor(isLast ? theme.accent : theme.textSecondary);
        chip.setTextSize(13f);
        chip.setTypeface(null, isLast ? Typeface.BOLD : Typeface.NORMAL);
        chip.setPadding(UiUtils.dp(this, 10), UiUtils.dp(this, 5), UiUtils.dp(this, 10), UiUtils.dp(this, 5));
        chip.setBackground(UiUtils.roundedRect(isLast ? theme.accentSoft : theme.bgElevated, UiUtils.dp(this, 14)));
        AnimUtils.attachTouchAnim(chip);
        chip.setOnClickListener(v -> openPathInTab(targetPath));
        breadcrumbLayout.addView(chip);
    }

    private void onFileClicked(int pos) {
        FileItem item = adapter.getItem(pos);
        if (adapter.isSelectionMode()) {
            adapter.toggleSelection(item.path);
            updateSelectionBar();
            return;
        }
        if (item.isDirectory) {
            openPathInTab(item.path);
            return;
        }
        if (item.category == FileCategory.IMAGE) {
            Intent i = new Intent(this, ImageViewerActivity.class);
            i.putExtra(ImageViewerActivity.EXTRA_PATH, item.path);
            startActivity(i);
        } else if (FileCategory.isEditableText(item.extension)) {
            Intent i = new Intent(this, TextEditorActivity.class);
            i.putExtra(TextEditorActivity.EXTRA_PATH, item.path);
            startActivity(i);
        } else if ("zip".equals(item.extension)) {
            promptZipAction(item);
        } else if (item.category == FileCategory.APK) {
            FileDialogs.showApkDialog(this, item.file, theme);
        } else {
            openWithSystem(item);
        }
    }

    private boolean onFileLongClicked(int pos) {
        FileItem item = adapter.getItem(pos);
        if (!adapter.isSelectionMode()) adapter.setSelectionMode(true);
        adapter.toggleSelection(item.path);
        updateSelectionBar();
        return true;
    }

    private void updateSelectionBar() {
        int count = adapter.getSelectedCount();
        if (count == 0) exitSelectionMode();
        else {
            AnimUtils.popIn(selectionBar);
            selectionTitle.setText(count + " selected");
        }
    }

    private void exitSelectionMode() {
        adapter.setSelectionMode(false);
        AnimUtils.popOut(selectionBar);
    }

    private void copySelected(boolean isCut) {
        clipboardFiles.clear();
        for (FileItem item : adapter.getSelectedItems()) clipboardFiles.add(item.file);
        clipboardIsCut = isCut;
        exitSelectionMode();
        updateClipboardBar();
    }

    private void updateClipboardBar() {
        if (clipboardFiles.isEmpty() || activeNav != NAV_EXPLORER || activeCategoryFilter != null) {
            AnimUtils.popOut(clipboardBar);
        } else {
            AnimUtils.popIn(clipboardBar);
            clipboardLabel.setText(clipboardFiles.size() + (clipboardIsCut ? " item(s) to move" : " item(s) copied"));
        }
    }

    private void setupDualPaneDragDrop() {
        View.OnDragListener pane2Drop = (v, event) -> {
            switch (event.getAction()) {
                case android.view.DragEvent.ACTION_DRAG_ENTERED:
                    pane2Container.setBackground(UiUtils.roundedRectStroke(
                            theme.accentSoft, theme.accentSecondary, UiUtils.dp(this, 2), UiUtils.dp(this, 18)));
                    return true;
                case android.view.DragEvent.ACTION_DRAG_EXITED:
                case android.view.DragEvent.ACTION_DRAG_ENDED:
                    pane2Container.setBackground(UiUtils.roundedRectStroke(
                            theme.bgSurface, theme.accent, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
                    return true;
                case android.view.DragEvent.ACTION_DROP:
                    Object local = event.getLocalState();
                    if (local instanceof File) {
                        handlePaneDrop((File) local, pane2Path);
                    }
                    return true;
            }
            return true;
        };
        pane2Container.setOnDragListener(pane2Drop);

        View.OnDragListener pane1Drop = (v, event) -> {
            if (event.getAction() == android.view.DragEvent.ACTION_DROP) {
                Object local = event.getLocalState();
                if (local instanceof File) {
                    handlePaneDrop((File) local, tabs.get(activeTabIndex).path);
                }
            }
            return true;
        };
        listView.setOnDragListener(pane1Drop);
        gridView.setOnDragListener(pane1Drop);
    }

    private void handlePaneDrop(File droppedFile, String destDirPath) {
        if (droppedFile.getParent() != null && droppedFile.getParent().equals(destDirPath)) return;
        FileDialogs.showChoiceDialog(this, theme, "Drop: " + droppedFile.getName(),
                new String[]{"Copy to " + new File(destDirPath).getName(), "Move to " + new File(destDirPath).getName()},
                which -> {
                    List<File> list = new ArrayList<>();
                    list.add(droppedFile);
                    String op = (which == 0) ? FileOperationService.OP_COPY : FileOperationService.OP_MOVE;
                    FileOperationService.setLiveListener(new FileOperationService.LiveListener() {
                        @Override public void onProgress(String o, String n, int p, int t) {}
                        @Override public void onFinished(String o, int count) {
                            FileOperationService.setLiveListener(null);
                            Toast.makeText(MainActivity.this, (which == 0 ? "Copied " : "Moved ") + droppedFile.getName(), Toast.LENGTH_SHORT).show();
                            refreshAll();
                        }
                    });
                    FileOperationService.startOperation(this, op, list, destDirPath);
                });
    }

    private void openWifiSharingFromHome() {
        File rootDir = Environment.getExternalStorageDirectory();
        File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        List<File> candidates = new ArrayList<>();
        if (rootDir != null && rootDir.listFiles() != null) {
            for (File f : rootDir.listFiles()) {
                if (!f.isHidden()) candidates.add(f);
            }
        }
        if (candidates.isEmpty() && dlDir != null && dlDir.listFiles() != null) {
            for (File f : dlDir.listFiles()) {
                if (!f.isHidden()) candidates.add(f);
            }
        }
        if (candidates.isEmpty()) {
            Toast.makeText(this, "Long-press or tap ⋮ on any file or folder in Explorer to Wi-Fi Share!", Toast.LENGTH_LONG).show();
            activeNav = NAV_EXPLORER;
            refreshAll();
            return;
        }
        int limit = Math.min(12, candidates.size());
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
            launchWebShareConfig(toShare);
        });
    }

    private void launchWebShareConfig(List<File> items) {
        FileDialogs.showInputDialog(this, theme, "📡 Wi-Fi Sharing Config",
                "Optional Password (leave blank for open access)", "", password -> {
                    WebShareServer server = new WebShareServer(items, password);
                    try {
                        String url = server.start(this);
                        String pwNote = server.getPassword().isEmpty()
                                ? "Password: None (Open)"
                                : "Password: " + server.getPassword();
                        FileDialogs.showConfirmDialog(this, theme, "Wi-Fi Sharing Active",
                                "Open in any browser on the same Wi-Fi:\n\n" + url
                                        + "\n\n" + pwNote
                                        + "\nSharing " + items.size() + " item(s) (files & folders).",
                                "Copy URL", () -> {
                                    android.content.ClipboardManager cm =
                                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                                    if (cm != null) {
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("WebShare", url));
                                        Toast.makeText(this, "URL copied!", Toast.LENGTH_SHORT).show();
                                    }
                                });
                    } catch (IOException e) {
                        server.stop();
                        Toast.makeText(this, "Wi-Fi Sharing failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadPane2Directory(String path) {
        pane2Header.setText("Pane 2: " + path + "  (Tap to go up)");
        boolean showHidden = prefs.isShowHidden();
        int sortBy = prefs.getSortBy();
        boolean asc = prefs.isSortAsc();
        ioExec.execute(() -> {
            File dir = new File(path);
            File[] children = dir.listFiles();
            List<FileItem> list = new ArrayList<>();
            if (children != null) {
                for (File f : children) {
                    if (!showHidden && (f.isHidden() || f.getName().startsWith("."))) continue;
                    list.add(new FileItem(f));
                }
            }
            FileUtils.sortFiles(list, sortBy, asc);
            mainHandler.post(() -> {
                pane2Items.clear();
                pane2Items.addAll(list);
                pane2Adapter.setItems(pane2Items);
                pane2ListView.setSelection(0);
            });
        });
    }

    private void onPane2Clicked(int pos) {
        FileItem item = pane2Adapter.getItem(pos);
        if (item.isDirectory) {
            pane2Path = item.path;
            loadPane2Directory(pane2Path);
        } else if (item.category == FileCategory.IMAGE) {
            Intent i = new Intent(this, ImageViewerActivity.class);
            i.putExtra(ImageViewerActivity.EXTRA_PATH, item.path);
            startActivity(i);
        } else if (FileCategory.isEditableText(item.extension)) {
            Intent i = new Intent(this, TextEditorActivity.class);
            i.putExtra(TextEditorActivity.EXTRA_PATH, item.path);
            startActivity(i);
        } else if ("zip".equals(item.extension) || "zipx".equals(item.extension)) {
            promptZipAction(item);
        } else if (item.category == FileCategory.APK) {
            FileDialogs.showApkDialog(this, item.file, theme);
        } else {
            openWithSystem(item);
        }
    }

    private void pasteClipboardHere() {
        String targetPath = (prefs.isDualPane() && activePane == 1) ? pane2Path : tabs.get(activeTabIndex).path;
        List<File> sources = new ArrayList<>(clipboardFiles);
        boolean isCut = clipboardIsCut;
        clipboardFiles.clear();
        updateClipboardBar();

        FileDialogs.ProgressDialogController prog = new FileDialogs.ProgressDialogController(
                this, theme, isCut ? "Moving files..." : "Copying files...");
        FileOperationService.setLiveListener(new FileOperationService.LiveListener() {
            @Override
            public void onProgress(String op, String name, int processed, int total) {
                prog.update(name + " (" + processed + "/" + total + ")", processed, total);
            }
            @Override
            public void onFinished(String op, int successCount) {
                FileOperationService.setLiveListener(null);
                prog.dismiss();
                Toast.makeText(MainActivity.this,
                        (isCut ? "Moved " : "Copied ") + successCount + " item(s)", Toast.LENGTH_SHORT).show();
                refreshAll();
            }
        });
        FileOperationService.startOperation(
                this,
                isCut ? FileOperationService.OP_MOVE : FileOperationService.OP_COPY,
                sources,
                targetPath);
    }

    private void renameSelected() {
        List<FileItem> sel = adapter.getSelectedItems();
        if (sel.isEmpty()) return;
        if (sel.size() == 1) {
            FileItem item = sel.get(0);
            FileDialogs.showInputDialog(this, theme, "Rename", "New name", item.name, newName -> {
                File target = new File(item.file.getParentFile(), newName);
                if (item.file.renameTo(target)) {
                    FileUtils.notifyMediaScanner(this, target);
                    exitSelectionMode();
                    refreshAll();
                } else {
                    Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            // Batch Rename universal tool
            FileDialogs.showInputDialog(this, theme, "Batch Rename (" + sel.size() + " items)",
                    "Base name (e.g. Photo)", "File", base -> {
                        int idx = 1;
                        int ok = 0;
                        for (FileItem item : sel) {
                            String ext = item.extension.isEmpty() ? "" : ("." + item.extension);
                            File target = FileUtils.resolveConflict(
                                    new File(item.file.getParentFile(), base + "_" + idx + ext));
                            if (item.file.renameTo(target)) {
                                FileUtils.notifyMediaScanner(this, target);
                                ok++;
                            }
                            idx++;
                        }
                        exitSelectionMode();
                        Toast.makeText(this, "Renamed " + ok + " item(s)", Toast.LENGTH_SHORT).show();
                        refreshAll();
                    });
        }
    }

    private void deleteSelected() {
        List<FileItem> sel = adapter.getSelectedItems();
        if (sel.isEmpty()) return;
        FileDialogs.showChoiceDialog(this, theme, "Delete " + sel.size() + " item(s)",
                new String[]{"Move to Recycle Bin (Recoverable)", "Delete Permanently"},
                choice -> {
                    boolean toTrash = (choice == 0);
                    List<File> targets = new ArrayList<>();
                    for (FileItem item : sel) targets.add(item.file);
                    exitSelectionMode();
                    FileDialogs.ProgressDialogController prog = new FileDialogs.ProgressDialogController(
                            this, theme, toTrash ? "Moving to Recycle Bin..." : "Deleting...");
                    FileOperationService.setLiveListener(new FileOperationService.LiveListener() {
                        @Override
                        public void onProgress(String op, String name, int processed, int total) {
                            prog.update(name + " (" + processed + "/" + total + ")", processed, total);
                        }
                        @Override
                        public void onFinished(String op, int successCount) {
                            FileOperationService.setLiveListener(null);
                            prog.dismiss();
                            Toast.makeText(MainActivity.this,
                                    (toTrash ? "Moved " : "Deleted ") + successCount + " item(s)",
                                    Toast.LENGTH_SHORT).show();
                            refreshAll();
                        }
                    });
                    FileOperationService.startOperation(
                            this,
                            toTrash ? FileOperationService.OP_TRASH : FileOperationService.OP_DELETE,
                            targets,
                            null);
                });
    }

    private void hideSelectedInVault() {
        List<FileItem> sel = adapter.getSelectedItems();
        if (sel.isEmpty()) return;
        if (!VaultCrypto.isUnlocked()) {
            Toast.makeText(this, "Unlock Hidden Storage in Tools first", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, HiddenVaultActivity.class));
            return;
        }
        exitSelectionMode();
        ioExec.execute(() -> {
            int ok = 0;
            for (FileItem fi : sel) {
                if (!fi.isDirectory && VaultCrypto.encryptFileToVault(this, fi.file)) ok++;
            }
            FileIndexCache.invalidate(this);
            final int moved = ok;
            mainHandler.post(() -> {
                Toast.makeText(this, "Moved " + moved + " file(s) to Hidden Storage", Toast.LENGTH_SHORT).show();
                refreshAll();
            });
        });
    }

    private void webShareSelected() {
        List<FileItem> sel = adapter.getSelectedItems();
        List<File> files = new ArrayList<>();
        for (FileItem item : sel) {
            files.add(item.file);
        }
        if (files.isEmpty()) {
            Toast.makeText(this, "Select at least one file or folder for Wi-Fi Share", Toast.LENGTH_SHORT).show();
            return;
        }
        exitSelectionMode();
        launchWebShareConfig(files);
    }

    private void openRecycleBin() {
        startActivity(new Intent(this, RecycleBinActivity.class));
    }

    private void showSingleFileActions(FileItem item) {
        String[] actions = item.isDirectory
                ? new String[]{"Open", "Copy", "Move", "Rename", "Compress to ZIP", "Send via Wi-Fi Share", "Properties", "Move to Recycle Bin"}
                : new String[]{"Open", "Copy", "Move", "Rename", "Compress to ZIP", "Send via Wi-Fi Share", "Hide in Vault (E2EE)", "Share", "Properties", "Move to Recycle Bin"};
        FileDialogs.showChoiceDialog(this, theme, item.name, actions, idx -> {
            if (idx == 0) {
                if (item.isDirectory) openPathInTab(item.path);
                else openWithSystem(item);
            } else if (idx == 1 || idx == 2) {
                clipboardFiles.clear();
                clipboardFiles.add(item.file);
                clipboardIsCut = (idx == 2);
                updateClipboardBar();
            } else if (idx == 3) {
                FileDialogs.showInputDialog(this, theme, "Rename", "New name", item.name, newName -> {
                    File target = new File(item.file.getParentFile(), newName);
                    if (item.file.renameTo(target)) {
                        FileUtils.notifyMediaScanner(this, target);
                        refreshAll();
                    } else {
                        Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show();
                    }
                });
            } else if (idx == 4) {
                File destZip = FileUtils.resolveConflict(new File(item.file.getParentFile(), item.name + ".zip"));
                List<File> src = new ArrayList<>();
                src.add(item.file);
                ioExec.execute(() -> {
                    try {
                        FileUtils.zipFiles(src, destZip, null);
                        mainHandler.post(() -> {
                            Toast.makeText(this, "Created " + destZip.getName(), Toast.LENGTH_SHORT).show();
                            refreshAll();
                        });
                    } catch (IOException e) {
                        mainHandler.post(() -> Toast.makeText(this, "Zip failed", Toast.LENGTH_SHORT).show());
                    }
                });
            } else if (idx == 5) {
                List<File> f = new ArrayList<>();
                f.add(item.file);
                launchWebShareConfig(f);
            } else if (!item.isDirectory && idx == 6) {
                if (!VaultCrypto.isUnlocked()) {
                    Toast.makeText(this, "Unlock Hidden Storage first", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(this, HiddenVaultActivity.class));
                } else {
                    ioExec.execute(() -> {
                        boolean ok = VaultCrypto.encryptFileToVault(this, item.file);
                        FileIndexCache.invalidate(this);
                        mainHandler.post(() -> {
                            Toast.makeText(this, ok ? "Encrypted & Hidden!" : "Failed to hide", Toast.LENGTH_SHORT).show();
                            refreshAll();
                        });
                    });
                }
            } else if (!item.isDirectory && idx == 7) {
                Uri uri = LocalFileProvider.getUriForFile(item.file);
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_STREAM, uri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "Share"));
            } else if ((item.isDirectory && idx == 6) || (!item.isDirectory && idx == 8)) {
                FileDialogs.showPropertiesDialog(this, item, theme);
            } else {
                List<File> targets = new ArrayList<>();
                targets.add(item.file);
                FileDialogs.ProgressDialogController prog = new FileDialogs.ProgressDialogController(
                        this, theme, "Moving to Recycle Bin...");
                FileOperationService.setLiveListener(new FileOperationService.LiveListener() {
                    @Override
                    public void onProgress(String op, String name, int processed, int total) {
                        prog.update(name + " (" + processed + "/" + total + ")", processed, total);
                    }
                    @Override
                    public void onFinished(String op, int successCount) {
                        FileOperationService.setLiveListener(null);
                        prog.dismiss();
                        Toast.makeText(MainActivity.this, "Moved " + successCount + " item(s) to Bin", Toast.LENGTH_SHORT).show();
                        refreshAll();
                    }
                });
                FileOperationService.startOperation(this, FileOperationService.OP_TRASH, targets, null);
            }
        });
    }

    private void zipSelected() {
        List<FileItem> sel = adapter.getSelectedItems();
        if (sel.isEmpty()) return;
        String defaultName = sel.size() == 1 ? sel.get(0).name + ".zip" : "Archive.zip";
        FileDialogs.showInputDialog(this, theme, "Compress to ZIP", "Archive name", defaultName, name -> {
            if (!name.toLowerCase(Locale.ROOT).endsWith(".zip")) name += ".zip";
            File destZip = FileUtils.resolveConflict(new File(tabs.get(activeTabIndex).path, name));
            List<File> sources = new ArrayList<>();
            for (FileItem item : sel) sources.add(item.file);
            exitSelectionMode();

            FileDialogs.ProgressDialogController prog = new FileDialogs.ProgressDialogController(this, theme, "Compressing...");
            ioExec.execute(() -> {
                try {
                    FileUtils.zipFiles(sources, destZip, new FileUtils.ProgressCallback() {
                        @Override public void onProgress(String n, int p, int t) { mainHandler.post(() -> prog.update(n, p, t)); }
                        @Override public boolean isCancelled() { return prog.cancelled.get(); }
                    });
                    mainHandler.post(() -> {
                        prog.dismiss();
                        Toast.makeText(this, "Created " + destZip.getName(), Toast.LENGTH_SHORT).show();
                        refreshAll();
                    });
                } catch (IOException e) {
                    mainHandler.post(() -> {
                        prog.dismiss();
                        Toast.makeText(this, "Zip failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
                }
            });
        });
    }

    private void promptZipAction(FileItem item) {
        String baseName = item.name.replaceFirst("(?i)\\.zipx?$", "");
        FileDialogs.showChoiceDialog(this, theme, item.name,
                new String[]{"Extract to \"" + baseName + "/\"", "Extract Here", "Open Externally"},
                which -> {
                    if (which == 2) { openWithSystem(item); return; }
                    File destDir = (which == 0)
                            ? FileUtils.resolveConflict(new File(item.file.getParentFile(), baseName))
                            : item.file.getParentFile();
                    if (FileUtils.isZipEncrypted(item.file)) {
                        FileDialogs.showInputDialog(this, theme, "Encrypted Archive", "Enter password", "",
                                pwd -> runUnzip(item.file, destDir, pwd));
                    } else {
                        runUnzip(item.file, destDir, null);
                    }
                });
    }

    private void runUnzip(File zipFile, File destDir, String password) {
        FileDialogs.ProgressDialogController prog = new FileDialogs.ProgressDialogController(this, theme, "Extracting...");
        ioExec.execute(() -> {
            try {
                FileUtils.unzipFile(zipFile, destDir, password, new FileUtils.ProgressCallback() {
                    @Override public void onProgress(String n, int p, int t) { mainHandler.post(() -> prog.update(n, p, t)); }
                    @Override public boolean isCancelled() { return prog.cancelled.get(); }
                });
                FileUtils.notifyMediaScanner(this, destDir);
                mainHandler.post(() -> {
                    prog.dismiss();
                    Toast.makeText(this, "Extracted!", Toast.LENGTH_SHORT).show();
                    refreshAll();
                });
            } catch (IOException e) {
                mainHandler.post(() -> {
                    prog.dismiss();
                    Toast.makeText(this, "Extract failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void shareSelected() {
        List<FileItem> sel = adapter.getSelectedItems();
        ArrayList<Uri> uris = new ArrayList<>();
        for (FileItem item : sel) {
            if (!item.isDirectory) uris.add(LocalFileProvider.getUriForFile(item.file));
        }
        if (uris.isEmpty()) {
            Toast.makeText(this, "Select at least one file to share", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(uris.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE);
        intent.setType("*/*");
        if (uris.size() == 1) intent.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Share via"));
        exitSelectionMode();
    }

    private void infoSelected() {
        List<FileItem> sel = adapter.getSelectedItems();
        if (sel.size() == 1) {
            FileDialogs.showPropertiesDialog(this, sel.get(0), theme);
        } else {
            long total = 0;
            for (FileItem item : sel) total += item.size;
            Toast.makeText(this, sel.size() + " items • " + FileUtils.formatSize(total), Toast.LENGTH_SHORT).show();
        }
    }

    private void showCreateDialog() {
        LinearLayout pop = new LinearLayout(this);
        pop.setOrientation(LinearLayout.VERTICAL);
        pop.setPadding(UiUtils.dp(this, 10), UiUtils.dp(this, 10), UiUtils.dp(this, 10), UiUtils.dp(this, 10));
        pop.setBackground(UiUtils.roundedRectStroke(theme.bgCard, theme.accent, UiUtils.dp(this, 1), UiUtils.dp(this, 18)));
        pop.setElevation(UiUtils.dp(this, 10));

        android.widget.PopupWindow pw = new android.widget.PopupWindow(
                pop, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        pw.setOutsideTouchable(true);

        TextView optFolder = makeChip(theme.isAnime ? "📂 New Folder" : "📁 New Folder", theme.bgElevated, theme.textPrimary);
        optFolder.setOnClickListener(v -> {
            pw.dismiss();
            promptCreateItem(0);
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.bottomMargin = UiUtils.dp(this, 6);
        pop.addView(optFolder, flp);

        TextView optFile = makeChip(theme.isAnime ? "📝 New File" : "📄 New File", theme.accentSoft, theme.accent);
        optFile.setOnClickListener(v -> {
            pw.dismiss();
            promptCreateItem(1);
        });
        pop.addView(optFile, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        pop.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int xOff = fabBtn.getWidth() - pop.getMeasuredWidth();
        int yOff = -(fabBtn.getHeight() + pop.getMeasuredHeight() + UiUtils.dp(this, 10));
        pw.showAsDropDown(fabBtn, xOff, yOff);
    }

    private void promptCreateItem(int which) {
        String title = which == 0 ? "New Folder" : "New File";
        String hint = which == 0 ? "Folder name" : "File name (e.g. notes.txt)";
        FileDialogs.showInputDialog(this, theme, title, hint, "", name -> {
            File target = new File(tabs.get(activeTabIndex).path, name);
            try {
                boolean ok = which == 0 ? target.mkdirs() : target.createNewFile();
                if (ok) refreshAll();
                else Toast.makeText(this, "Already exists or failed", Toast.LENGTH_SHORT).show();
            } catch (IOException e) {
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openWithSystem(FileItem item) {
        if (item.category == FileCategory.IMAGE) {
            Intent i = new Intent(this, ImageViewerActivity.class);
            i.putExtra(ImageViewerActivity.EXTRA_PATH, item.path);
            startActivity(i);
            return;
        }
        if (FileCategory.isEditableText(item.extension)) {
            Intent i = new Intent(this, TextEditorActivity.class);
            i.putExtra(TextEditorActivity.EXTRA_PATH, item.path);
            startActivity(i);
            return;
        }
        try {
            Uri uri = LocalFileProvider.getUriForFile(item.file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, item.mimeType);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(Intent.createChooser(intent, "Preview " + item.name));
        } catch (Exception e) {
            FileDialogs.showPropertiesDialog(this, item, theme);
        }
    }

    private void toggleSearchBar() {
        if (activeNav != NAV_EXPLORER) {
            activeNav = NAV_EXPLORER;
            refreshAll();
        }
        if (searchBarLayout.getVisibility() != View.VISIBLE) {
            AnimUtils.popIn(searchBarLayout);
            searchInput.requestFocus();
        } else {
            AnimUtils.popOut(searchBarLayout);
        }
    }

    private void filterCurrentDirectory(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            adapter.setItems(currentItems);
            return;
        }
        List<FileItem> filtered = new ArrayList<>();
        for (FileItem item : currentItems) {
            if (item.name.toLowerCase(Locale.ROOT).contains(q)) filtered.add(item);
        }
        adapter.setItems(filtered);
    }

    private void runRealTimeSearch(String query) {
        File baseDir = Environment.getExternalStorageDirectory();
        boolean showHidden = prefs.isShowHidden();
        final int gen = loadGen.incrementAndGet();
        ioExec.execute(() -> {
            List<FileItem> results = FileUtils.searchRealTime(this, baseDir, query, showHidden, 250);
            mainHandler.post(() -> {
                if (gen != loadGen.get()) return;
                currentItems.clear();
                currentItems.addAll(results);
                applyGridOrListVisibility();
                adapter.setItems(currentItems);
                updateEmptyState(results.isEmpty(), false);
            });
        });
    }

    private void runDeepSearch(String query) {
        runRealTimeSearch(query);
    }

    private boolean hasAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAllPermissionsOnStart() {
        List<String> perms = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            perms.add("android.permission.POST_NOTIFICATIONS");
        }
        if (!perms.isEmpty()) {
            requestPermissions(perms.toArray(new String[0]), REQ_STORAGE_PERM);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            requestAllFilesAccess();
        }
    }

    private void requestAllFilesAccess() {
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_STORAGE_PERM);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.addCategory("android.intent.category.DEFAULT");
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQ_MANAGE_STORAGE);
            } catch (Exception e) {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION), REQ_MANAGE_STORAGE);
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_MANAGE_STORAGE) {
            refreshAll();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE_PERM) refreshAll();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dirObserver != null) {
            try { dirObserver.stopWatching(); } catch (Throwable ignored) {}
        }
        if (mediaSyncObserver != null) {
            try { getContentResolver().unregisterContentObserver(mediaSyncObserver); } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onBackPressed() {
        if (adapter.isSelectionMode()) { exitSelectionMode(); return; }
        if (activeCategoryFilter != null) {
            activeCategoryFilter = null;
            activeCategoryTitle = null;
            activeNav = NAV_DASHBOARD;
            refreshAll();
            return;
        }
        if (activeNav == NAV_EXPLORER) {
            TabState cur = tabs.get(activeTabIndex);
            String rootPath = Environment.getExternalStorageDirectory().getAbsolutePath();
            if (!cur.path.equals(rootPath)) {
                File parent = new File(cur.path).getParentFile();
                if (parent != null && parent.canRead()) {
                    openPathInTab(parent.getAbsolutePath());
                    return;
                }
            }
            activeNav = NAV_DASHBOARD;
            refreshAll();
            return;
        }
        super.onBackPressed();
    }
}
