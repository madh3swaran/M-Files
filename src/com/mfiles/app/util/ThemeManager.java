package com.mfiles.app.util;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;

/**
 * Material 3 color token system supporting System, Midnight Slate, Sakura Light,
 * Emerald Forest, 6 Anime/Pop-Culture universes (DBZ, Solo Leveling, Pokemon, Ben 10,
 * Avengers, Harry Potter), and user-created custom themes.
 */
public class ThemeManager {
    public static final int THEME_SYSTEM = 0;
    public static final int THEME_DARK_SLATE = 1;
    public static final int THEME_LIGHT_SAKURA = 2;
    public static final int THEME_EMERALD = 3;

    // Anime & Cartoon Themes
    public static final int THEME_ANIME_DBZ = 4;
    public static final int THEME_ANIME_POKEMON = 6;
    public static final int THEME_ANIME_AVENGERS = 8;
    public static final int THEME_ANIME_HP = 9;

    public final int themeId;
    public final boolean isDark;
    public final boolean isAnime;
    public final boolean isWp10;
    public final int iconPack; // 0=Material, 1=DBZ, 2=Pokemon, 3=Avengers, 4=HP

    public final int bgPrimary;
    public final int bgSurface;
    public final int bgCard;
    public final int bgElevated;
    public final int accent;
    public final int accentSoft;
    public final int accentSecondary;
    public final int textPrimary;
    public final int textSecondary;
    public final int textMuted;
    public final int divider;
    public final int selectionBg;
    public final int danger;
    public final int success;
    public final int warning;

    public static boolean isWp10App(Context ctx) {
        return ctx != null && ctx.getPackageName() != null && ctx.getPackageName().endsWith(".wp10");
    }

    private ThemeManager(int themeId, boolean isDark, boolean isAnime, int iconPack, boolean isWp10,
                         int bgPrimary, int bgSurface, int bgCard, int bgElevated,
                         int accent, int accentSoft, int accentSecondary,
                         int textPrimary, int textSecondary, int textMuted,
                         int divider, int selectionBg) {
        this.themeId = themeId;
        this.isDark = isDark;
        this.isAnime = isAnime;
        this.iconPack = iconPack;
        this.isWp10 = isWp10;
        this.bgPrimary = bgPrimary;
        this.bgSurface = bgSurface;
        this.bgCard = bgCard;
        this.bgElevated = bgElevated;
        this.accent = accent;
        this.accentSoft = accentSoft;
        this.accentSecondary = accentSecondary;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textMuted = textMuted;
        this.divider = divider;
        this.selectionBg = selectionBg;
        this.danger = 0xFFFF4D6D;
        this.success = 0xFF10B981;
        this.warning = 0xFFFBBF24;
    }

    public ThemeManager withAccent(int overrideAccent) {
        if (overrideAccent == 0) return this;
        int soft = Color.argb(44, Color.red(overrideAccent), Color.green(overrideAccent), Color.blue(overrideAccent));
        int sel = Color.argb(56, Color.red(overrideAccent), Color.green(overrideAccent), Color.blue(overrideAccent));
        return new ThemeManager(themeId, isDark, isAnime, iconPack, isWp10,
                bgPrimary, bgSurface, bgCard, bgElevated,
                overrideAccent, soft, overrideAccent,
                textPrimary, textSecondary, textMuted, divider, sel);
    }

    public static ThemeManager fromContext(Context ctx, int themePref) {
        ThemeManager base = buildBaseTheme(ctx, themePref);
        int override = new PrefsManager(ctx).getAccentOverride();
        return override != 0 ? base.withAccent(override) : base;
    }

    private static ThemeManager buildBaseTheme(Context ctx, int themePref) {
        if (themePref == THEME_SYSTEM) {
            int uiMode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            themePref = (uiMode == Configuration.UI_MODE_NIGHT_YES) ? THEME_DARK_SLATE : THEME_LIGHT_SAKURA;
        }
        boolean wp10 = false;
        if (themePref >= 100) {
            PrefsManager.CustomTheme ct = new PrefsManager(ctx).findCustomTheme(themePref);
            if (ct != null) return fromCustomTheme(ct, wp10);
        }
        boolean animeDark = new PrefsManager(ctx).isAnimeDarkMode();
        if (wp10 && themePref != THEME_ANIME_POKEMON && themePref != THEME_ANIME_AVENGERS) {
            if (themePref == THEME_LIGHT_SAKURA) {
                return new ThemeManager(THEME_LIGHT_SAKURA, false, false, 0, true,
                        0xFFFFFFFF, 0xFFF2F2F2, 0xFFF2F2F2, 0xFFE6E6E6,
                        0xFF0078D7, 0x330078D7, 0xFF005A9E,
                        0xFF000000, 0xFF4A4A4A, 0xFF767676,
                        0xFFCCCCCC, 0x330078D7);
            }
            return new ThemeManager(THEME_DARK_SLATE, true, false, 0, true,
                    0xFF000000, 0xFF111111, 0xFF1A1A1A, 0xFF262626,
                    0xFF0078D7, 0x440078D7, 0xFF2997FF,
                    0xFFFFFFFF, 0xFFB3B3B3, 0xFF767676,
                    0xFF333333, 0xFF004C8C);
        }
        switch (themePref) {
            case THEME_LIGHT_SAKURA:
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    try {
                        int bg = ctx.getResources().getColor(android.R.color.system_neutral1_10, null);
                        int surf = ctx.getResources().getColor(android.R.color.system_neutral1_0, null);
                        int card = ctx.getResources().getColor(android.R.color.system_neutral1_50, null);
                        int elev = ctx.getResources().getColor(android.R.color.system_neutral2_100, null);
                        int acc = ctx.getResources().getColor(android.R.color.system_accent1_600, null);
                        int accSoft = ctx.getResources().getColor(android.R.color.system_accent1_100, null);
                        int acc2 = ctx.getResources().getColor(android.R.color.system_accent2_600, null);
                        int div = ctx.getResources().getColor(android.R.color.system_neutral2_200, null);
                        return new ThemeManager(THEME_LIGHT_SAKURA, false, false, 0, wp10,
                                bg, surf, card, elev, acc, accSoft, acc2,
                                0xFF0F172A, 0xFF475569, 0xFF94A3B8, div, accSoft);
                    } catch (Throwable ignored) {
                    }
                }
                return new ThemeManager(THEME_LIGHT_SAKURA, false, false, 0, wp10,
                        0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF1F5F9,
                        0xFF4F46E5, 0xFFE0E7FF, 0xFF0284C7,
                        0xFF0F172A, 0xFF475569, 0xFF94A3B8,
                        0xFFE2E8F0, 0xFFE0E7FF);
            case THEME_ANIME_POKEMON:
                if (!animeDark) {
                    return new ThemeManager(THEME_ANIME_POKEMON, false, true, 2, wp10,
                            0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFEE2E2,
                            0xFFDC2626, 0xFFFEE2E2, 0xFFEAB308,
                            0xFF0F172A, 0xFF475569, 0xFF94A3B8,
                            0xFFFECACA, 0xFFFEE2E2);
                }
                return new ThemeManager(THEME_ANIME_POKEMON, true, true, 2, wp10,
                        0xFF101524, 0xFF182036, 0xFF202B47, 0xFF2B395E,
                        0xFFEF233C, 0xFF4A0D18, 0xFFFFD60A,
                        0xFFF8FAFC, 0xFFCBD5E1, 0xFF94A3B8,
                        0xFF384770, 0xFF5E1420);
            case THEME_ANIME_AVENGERS:
                if (!animeDark) {
                    return new ThemeManager(THEME_ANIME_AVENGERS, false, true, 3, wp10,
                            0xFFF0F9FF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE0F2FE,
                            0xFF0284C7, 0xFFE0F2FE, 0xFFDC2626,
                            0xFF0F172A, 0xFF334155, 0xFF94A3B8,
                            0xFFBAE6FD, 0xFFE0F2FE);
                }
                return new ThemeManager(THEME_ANIME_AVENGERS, true, true, 3, wp10,
                        0xFF0A1128, 0xFF101B3D, 0xFF172554, 0xFF1E326E,
                        0xFF00E5FF, 0xFF083A4A, 0xFFD90429,
                        0xFFF8FAFC, 0xFFBFDBFE, 0xFF93C5FD,
                        0xFF2B438A, 0xFF153E75);
            case THEME_DARK_SLATE:
            default:
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    try {
                        int bg = ctx.getResources().getColor(android.R.color.system_neutral1_900, null);
                        int surf = ctx.getResources().getColor(android.R.color.system_neutral1_800, null);
                        int card = ctx.getResources().getColor(android.R.color.system_neutral1_800, null);
                        int elev = ctx.getResources().getColor(android.R.color.system_neutral2_700, null);
                        int acc = ctx.getResources().getColor(android.R.color.system_accent1_200, null);
                        int accSoft = ctx.getResources().getColor(android.R.color.system_accent1_700, null);
                        int acc2 = ctx.getResources().getColor(android.R.color.system_accent2_300, null);
                        int div = ctx.getResources().getColor(android.R.color.system_neutral2_700, null);
                        return new ThemeManager(THEME_DARK_SLATE, true, false, 0, wp10,
                                bg, surf, card, elev, acc, accSoft, acc2,
                                0xFFF1F5F9, 0xFFCBD5E1, 0xFF64748B, div, accSoft);
                    } catch (Throwable ignored) {
                    }
                }
                return new ThemeManager(THEME_DARK_SLATE, true, false, 0, wp10,
                        0xFF0F131C, 0xFF161B26, 0xFF1E2433, 0xFF283044,
                        0xFF818CF8, 0xFF2E2B5F, 0xFF38BDF8,
                        0xFFF1F5F9, 0xFF94A3B8, 0xFF64748B,
                        0xFF2A3244, 0xFF312E81);
        }
    }

    private static ThemeManager fromCustomTheme(PrefsManager.CustomTheme ct, boolean wp10) {
        boolean dark = ct.isDark;
        int bg = ct.bgColor;
        int surf = shiftColor(bg, dark ? 1.15f : 0.96f);
        int card = shiftColor(bg, dark ? 1.28f : 0.99f);
        int elev = shiftColor(bg, dark ? 1.45f : 0.92f);
        int accent = ct.accentColor;
        int accentSoft = Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent));
        int textP = dark ? 0xFFF8FAFC : 0xFF0F172A;
        int textS = dark ? 0xFFCBD5E1 : 0xFF475569;
        int div = dark ? shiftColor(bg, 1.65f) : 0xFFE2E8F0;
        return new ThemeManager(ct.id, dark, ct.iconStyle > 0, ct.iconStyle, wp10,
                bg, surf, card, elev, accent, accentSoft, accent,
                textP, textS, 0xFF94A3B8, div, accentSoft);
    }

    private static int shiftColor(int color, float factor) {
        int r = Math.min(255, Math.max(0, Math.round(Color.red(color) * factor)));
        int g = Math.min(255, Math.max(0, Math.round(Color.green(color) * factor)));
        int b = Math.min(255, Math.max(0, Math.round(Color.blue(color) * factor)));
        return Color.rgb(r, g, b);
    }

    public static String getThemeName(int themePref) {
        switch (themePref) {
            case THEME_SYSTEM: return "System Auto";
            case THEME_LIGHT_SAKURA: return "Light";
            case THEME_ANIME_POKEMON: return "Pokemon ★";
            case THEME_ANIME_AVENGERS: return "Avengers ★";
            case THEME_DARK_SLATE:
            default: return "Dark";
        }
    }
}
