package com.mfiles.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Persists user preferences, custom themes, dual-pane mode, sort settings, and changelog version.
 */
public class PrefsManager {
    private static final String PREF_NAME = "mfiles_prefs";
    private static final String KEY_SHOW_HIDDEN = "show_hidden";
    private static final String KEY_GRID_VIEW = "grid_view";
    private static final String KEY_SORT_BY = "sort_by";
    private static final String KEY_SORT_ASC = "sort_asc";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_CUSTOM_THEMES = "custom_themes_json";
    private static final String KEY_LAST_VERSION = "last_seen_version";
    private static final String KEY_INTRO_SHOWN = "intro_shown";
    private static final String KEY_DUAL_PANE = "dual_pane";
    private static final String KEY_CONFIRM_DELETE = "confirm_delete";
    private static final String KEY_SHOW_DETAILS = "show_details";
    private static final String KEY_SHOW_THUMBS = "show_thumbs";
    private static final String KEY_FOLDERS_FIRST = "folders_first";
    private static final String KEY_AUTO_SYNC = "auto_sync";
    private static final String KEY_AUTO_UPDATE = "auto_update";
    private static final String KEY_SHOW_EXT = "show_ext";
    private static final String KEY_ANIME_DARK = "anime_dark";
    private static final String KEY_LONG_PRESS_ACTION = "long_press_action";
    private static final String KEY_TOOLS_SIZE = "tools_size";
    private static final String KEY_ACCENT_OVERRIDE = "accent_override";

    public static final int SORT_NAME = 0;
    public static final int SORT_DATE = 1;
    public static final int SORT_SIZE = 2;
    public static final int SORT_TYPE = 3;

    public static class CustomTheme {
        public int id;
        public String name;
        public int bgColor;
        public int accentColor;
        public boolean isDark;
        public int iconStyle; // 0=Material, 1=DBZ Anime

        public CustomTheme(int id, String name, int bgColor, int accentColor, boolean isDark, int iconStyle) {
            this.id = id;
            this.name = name;
            this.bgColor = bgColor;
            this.accentColor = accentColor;
            this.isDark = isDark;
            this.iconStyle = iconStyle;
        }
    }

    private final SharedPreferences prefs;

    public PrefsManager(Context ctx) {
        this.prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isShowHidden() { return prefs.getBoolean(KEY_SHOW_HIDDEN, false); }
    public void setShowHidden(boolean show) { prefs.edit().putBoolean(KEY_SHOW_HIDDEN, show).apply(); }

    public boolean isGridView() { return prefs.getBoolean(KEY_GRID_VIEW, false); }
    public void setGridView(boolean grid) { prefs.edit().putBoolean(KEY_GRID_VIEW, grid).apply(); }

    public int getSortBy() { return prefs.getInt(KEY_SORT_BY, SORT_NAME); }
    public void setSortBy(int sortBy) { prefs.edit().putInt(KEY_SORT_BY, sortBy).apply(); }

    public boolean isSortAsc() { return prefs.getBoolean(KEY_SORT_ASC, true); }
    public void setSortAsc(boolean asc) { prefs.edit().putBoolean(KEY_SORT_ASC, asc).apply(); }

    public int getThemeMode() { return prefs.getInt(KEY_THEME_MODE, ThemeManager.THEME_SYSTEM); }
    public void setThemeMode(int mode) { prefs.edit().putInt(KEY_THEME_MODE, mode).apply(); }

    public int getLongPressAction() { return prefs.getInt(KEY_LONG_PRESS_ACTION, 0); }
    public void setLongPressAction(int action) { prefs.edit().putInt(KEY_LONG_PRESS_ACTION, action).apply(); }

    public int getToolsSize() { return prefs.getInt(KEY_TOOLS_SIZE, 1); }
    public void setToolsSize(int sz) { prefs.edit().putInt(KEY_TOOLS_SIZE, sz).apply(); }

    public int getAccentOverride() { return prefs.getInt(KEY_ACCENT_OVERRIDE, 0); }
    public void setAccentOverride(int color) { prefs.edit().putInt(KEY_ACCENT_OVERRIDE, color).apply(); }

    public boolean isAnimeDarkMode() { return prefs.getBoolean(KEY_ANIME_DARK, true); }
    public void setAnimeDarkMode(boolean dark) { prefs.edit().putBoolean(KEY_ANIME_DARK, dark).apply(); }

    public long getLastSeenVersion() { return prefs.getLong(KEY_LAST_VERSION, 0L); }
    public void setLastSeenVersion(long v) { prefs.edit().putLong(KEY_LAST_VERSION, v).apply(); }

    public boolean isIntroShown() { return prefs.getBoolean(KEY_INTRO_SHOWN, false); }
    public void setIntroShown(boolean shown) { prefs.edit().putBoolean(KEY_INTRO_SHOWN, shown).apply(); }

    public boolean isDualPane() { return prefs.getBoolean(KEY_DUAL_PANE, false); }
    public void setDualPane(boolean dual) { prefs.edit().putBoolean(KEY_DUAL_PANE, dual).apply(); }

    public boolean isConfirmDelete() { return prefs.getBoolean(KEY_CONFIRM_DELETE, true); }
    public void setConfirmDelete(boolean confirm) { prefs.edit().putBoolean(KEY_CONFIRM_DELETE, confirm).apply(); }

    public boolean isShowDetails() { return prefs.getBoolean(KEY_SHOW_DETAILS, true); }
    public void setShowDetails(boolean show) { prefs.edit().putBoolean(KEY_SHOW_DETAILS, show).apply(); }

    public boolean isShowThumbnails() { return prefs.getBoolean(KEY_SHOW_THUMBS, true); }
    public void setShowThumbnails(boolean show) { prefs.edit().putBoolean(KEY_SHOW_THUMBS, show).apply(); }

    public boolean isFoldersFirst() { return prefs.getBoolean(KEY_FOLDERS_FIRST, true); }
    public void setFoldersFirst(boolean first) { prefs.edit().putBoolean(KEY_FOLDERS_FIRST, first).apply(); }

    public boolean isAutoSync() { return prefs.getBoolean(KEY_AUTO_SYNC, true); }
    public void setAutoSync(boolean sync) { prefs.edit().putBoolean(KEY_AUTO_SYNC, sync).apply(); }

    public boolean isAutoUpdate() { return prefs.getBoolean(KEY_AUTO_UPDATE, true); }
    public void setAutoUpdate(boolean auto) { prefs.edit().putBoolean(KEY_AUTO_UPDATE, auto).apply(); }

    public boolean isShowExtensions() { return prefs.getBoolean(KEY_SHOW_EXT, true); }
    public void setShowExtensions(boolean ext) { prefs.edit().putBoolean(KEY_SHOW_EXT, ext).apply(); }

    public List<CustomTheme> getCustomThemes() {
        List<CustomTheme> list = new ArrayList<>();
        String raw = prefs.getString(KEY_CUSTOM_THEMES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new CustomTheme(
                        o.getInt("id"),
                        o.getString("name"),
                        o.getInt("bg"),
                        o.getInt("accent"),
                        o.optBoolean("dark", true),
                        o.optInt("iconStyle", 0)
                ));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void saveCustomThemes(List<CustomTheme> list) {
        JSONArray arr = new JSONArray();
        try {
            for (CustomTheme t : list) {
                JSONObject o = new JSONObject();
                o.put("id", t.id);
                o.put("name", t.name);
                o.put("bg", t.bgColor);
                o.put("accent", t.accentColor);
                o.put("dark", t.isDark);
                o.put("iconStyle", t.iconStyle);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        prefs.edit().putString(KEY_CUSTOM_THEMES, arr.toString()).apply();
    }

    public CustomTheme findCustomTheme(int id) {
        for (CustomTheme t : getCustomThemes()) {
            if (t.id == id) return t;
        }
        return null;
    }
}
