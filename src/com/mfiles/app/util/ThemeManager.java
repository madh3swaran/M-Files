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

    private ThemeManager(int themeId, boolean isDark, boolean isAnime, int iconPack,
                         int bgPrimary, int bgSurface, int bgCard, int bgElevated,
                         int accent, int accentSoft, int accentSecondary,
                         int textPrimary, int textSecondary, int textMuted,
                         int divider, int selectionBg) {
        this.themeId = themeId;
        this.isDark = isDark;
        this.isAnime = isAnime;
        this.iconPack = iconPack;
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

    public static ThemeManager fromContext(Context ctx, int themePref) {
        if (themePref >= 100) {
            PrefsManager.CustomTheme ct = new PrefsManager(ctx).findCustomTheme(themePref);
            if (ct != null) return fromCustomTheme(ct);
        }
        boolean animeDark = new PrefsManager(ctx).isAnimeDarkMode();
        switch (themePref) {
            case THEME_DARK_SLATE:
                return new ThemeManager(THEME_DARK_SLATE, true, false, 0,
                        0xFF0F131C, 0xFF161B26, 0xFF1E2433, 0xFF283044,
                        0xFF818CF8, 0xFF2E2B5F, 0xFF38BDF8,
                        0xFFF1F5F9, 0xFF94A3B8, 0xFF64748B,
                        0xFF2A3244, 0xFF312E81);
            case THEME_LIGHT_SAKURA:
                return new ThemeManager(THEME_LIGHT_SAKURA, false, false, 0,
                        0xFFFFF8FA, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFCE7F3,
                        0xFFDB2777, 0xFFFCE7F3, 0xFF9333EA,
                        0xFF1F122B, 0xFF6B4C7A, 0xFFA78BFA,
                        0xFFFBCFE8, 0xFFFCE7F3);
            case THEME_EMERALD:
                return new ThemeManager(THEME_EMERALD, true, false, 0,
                        0xFF071712, 0xFF0C221B, 0xFF122E25, 0xFF193D31,
                        0xFF10B981, 0xFF064E3B, 0xFF34D399,
                        0xFFECFDF5, 0xFFA7F3D0, 0xFF6EE7B7,
                        0xFF1E4D3D, 0xFF065F46);
            case THEME_ANIME_DBZ:
                if (!animeDark) {
                    return new ThemeManager(THEME_ANIME_DBZ, false, true, 1,
                            0xFFFFF9F2, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFEDD5,
                            0xFFEA580C, 0xFFFFEDD5, 0xFFD97706,
                            0xFF1C1917, 0xFF57534E, 0xFFA8A29E,
                            0xFFFED7AA, 0xFFFFEDD5);
                }
                return new ThemeManager(THEME_ANIME_DBZ, true, true, 1,
                        0xFF0B0D18, 0xFF131629, 0xFF1B203A, 0xFF252C4E,
                        0xFFFF7A00, 0xFF422106, 0xFFFFD426,
                        0xFFF8FAFC, 0xFFCBD5E1, 0xFF94A3B8,
                        0xFF384275, 0xFF5A2D0C);
            case THEME_ANIME_POKEMON:
                if (!animeDark) {
                    return new ThemeManager(THEME_ANIME_POKEMON, false, true, 2,
                            0xFFF8FAFC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFEE2E2,
                            0xFFDC2626, 0xFFFEE2E2, 0xFFEAB308,
                            0xFF0F172A, 0xFF475569, 0xFF94A3B8,
                            0xFFFECACA, 0xFFFEE2E2);
                }
                return new ThemeManager(THEME_ANIME_POKEMON, true, true, 2,
                        0xFF101524, 0xFF182036, 0xFF202B47, 0xFF2B395E,
                        0xFFEF233C, 0xFF4A0D18, 0xFFFFD60A,
                        0xFFF8FAFC, 0xFFCBD5E1, 0xFF94A3B8,
                        0xFF384770, 0xFF5E1420);
            case THEME_ANIME_AVENGERS:
                if (!animeDark) {
                    return new ThemeManager(THEME_ANIME_AVENGERS, false, true, 3,
                            0xFFF0F9FF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE0F2FE,
                            0xFF0284C7, 0xFFE0F2FE, 0xFFDC2626,
                            0xFF0F172A, 0xFF334155, 0xFF94A3B8,
                            0xFFBAE6FD, 0xFFE0F2FE);
                }
                return new ThemeManager(THEME_ANIME_AVENGERS, true, true, 3,
                        0xFF0A1128, 0xFF101B3D, 0xFF172554, 0xFF1E326E,
                        0xFF00E5FF, 0xFF083A4A, 0xFFD90429,
                        0xFFF8FAFC, 0xFFBFDBFE, 0xFF93C5FD,
                        0xFF2B438A, 0xFF153E75);
            case THEME_ANIME_HP:
                if (!animeDark) {
                    return new ThemeManager(THEME_ANIME_HP, false, true, 4,
                            0xFFFFFBEB, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFEF3C7,
                            0xFFB45309, 0xFFFEF3C7, 0xFF991B1B,
                            0xFF1C1917, 0xFF57534E, 0xFFA8A29E,
                            0xFFFDE68A, 0xFFFEF3C7);
                }
                return new ThemeManager(THEME_ANIME_HP, true, true, 4,
                        0xFF120B18, 0xFF1E1226, 0xFF2A1933, 0xFF3A2347,
                        0xFFD4AF37, 0xFF42320B, 0xFF9B1C1C,
                        0xFFFFFBEB, 0xFFE9D5FF, 0xFFBFA6D9,
                        0xFF523363, 0xFF5C1919);
            case THEME_SYSTEM:
            default:
                int nightFlags = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                boolean sysDark = (nightFlags == Configuration.UI_MODE_NIGHT_YES);
                if (sysDark) {
                    return new ThemeManager(THEME_SYSTEM, true, false, 0,
                            0xFF0F131C, 0xFF161B26, 0xFF1E2433, 0xFF283044,
                            0xFF818CF8, 0xFF2E2B5F, 0xFF38BDF8,
                            0xFFF1F5F9, 0xFF94A3B8, 0xFF64748B,
                            0xFF2A3244, 0xFF312E81);
                } else {
                    return new ThemeManager(THEME_SYSTEM, false, false, 0,
                            0xFFF5F7FB, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFEEF2F9,
                            0xFF4F46E5, 0xFFE0E7FF, 0xFF0284C7,
                            0xFF0F172A, 0xFF475569, 0xFF94A3B8,
                            0xFFE2E8F0, 0xFFE0E7FF);
                }
        }
    }

    private static ThemeManager fromCustomTheme(PrefsManager.CustomTheme ct) {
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
        return new ThemeManager(ct.id, dark, ct.iconStyle > 0, ct.iconStyle,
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
            case THEME_DARK_SLATE: return "Midnight Slate";
            case THEME_LIGHT_SAKURA: return "Sakura Light";
            case THEME_EMERALD: return "Emerald Forest";
            case THEME_ANIME_DBZ: return "Dragon Ball Z ★";
            case THEME_ANIME_POKEMON: return "Pokemon ★";
            case THEME_ANIME_AVENGERS: return "Avengers ★";
            case THEME_ANIME_HP: return "Harry Potter ★";
            default: return "Material Dynamic (System)";
        }
    }
}
