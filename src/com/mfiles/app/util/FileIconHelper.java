package com.mfiles.app.util;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import android.widget.TextView;
import com.mfiles.app.R;
import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Draws Material 3 or Universe-themed icons (DBZ, Solo Leveling, Pokemon, Ben 10, Avengers, Harry Potter)
 * and asynchronously loads image/APK thumbnails when enabled.
 */
public class FileIconHelper {
    private static final LruCache<String, Bitmap> THUMB_CACHE = new LruCache<String, Bitmap>(64 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };
    private static final ExecutorService THUMB_EXEC = Executors.newFixedThreadPool(3);
    private static final ExecutorService SIZE_EXEC = Executors.newFixedThreadPool(2);
    private static final java.util.concurrent.ConcurrentHashMap<String, Long> FOLDER_SIZE_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final int[] DBZ_CHARS = {
            R.drawable.c_dbz_01, R.drawable.c_dbz_02, R.drawable.c_dbz_03, R.drawable.c_dbz_04,
            R.drawable.c_dbz_05, R.drawable.c_dbz_06, R.drawable.c_dbz_07, R.drawable.c_dbz_08
    };
    private static final int[] PK_CHARS = {
            R.drawable.c_pk_01, R.drawable.c_pk_02, R.drawable.c_pk_03, R.drawable.c_pk_04, R.drawable.c_pk_05,
            R.drawable.c_pk_06, R.drawable.c_pk_07, R.drawable.c_pk_08, R.drawable.c_pk_09, R.drawable.c_pk_10
    };
    private static final int[] AVG_CHARS = {
            R.drawable.c_avg_01, R.drawable.c_avg_02, R.drawable.c_avg_03, R.drawable.c_avg_04, R.drawable.c_avg_05,
            R.drawable.c_avg_06, R.drawable.c_avg_07, R.drawable.c_avg_08, R.drawable.c_avg_09, R.drawable.c_avg_10
    };
    private static final int[] HP_CHARS = {
            R.drawable.c_hp_01, R.drawable.c_hp_02, R.drawable.c_hp_03, R.drawable.c_hp_04, R.drawable.c_hp_05,
            R.drawable.c_hp_06, R.drawable.c_hp_07, R.drawable.c_hp_08, R.drawable.c_hp_09, R.drawable.c_hp_10
    };

    private static int[] charsForPack(int iconPack) {
        if (iconPack == 2) return PK_CHARS;
        if (iconPack == 3) return AVG_CHARS;
        if (iconPack == 4) return HP_CHARS;
        return DBZ_CHARS;
    }

    public static void loadIcon(Context ctx, FileItem item, ImageView target, ThemeManager theme) {
        loadIcon(ctx, item, target, theme, Math.abs(item.name.hashCode()));
    }

    public static void loadIcon(Context ctx, FileItem item, ImageView target, ThemeManager theme, int position) {
        target.setTag(item.path);
        if (item.isDirectory && theme.isAnime) {
            try {
                int[] chars = charsForPack(theme.iconPack);
                int resId = chars[Math.abs(position) % chars.length];
                target.setImageDrawable(makeCircleIcon(ctx, resId, theme.accent, theme.bgElevated, theme.iconPack == 2));
            } catch (Throwable t) {
                target.setImageDrawable(new UniverseEmblemDrawable(theme.themeId, Math.abs(position) % 10, true, theme));
            }
            return;
        }

        target.setImageDrawable(new CategoryBadgeDrawable(item.category, item.extension, theme.isDark));

        if (!new PrefsManager(ctx).isShowThumbnails()) return;
        if (item.category == FileCategory.IMAGE || item.category == FileCategory.VIDEO || item.category == FileCategory.APK) {
            Bitmap cached = THUMB_CACHE.get(item.path);
            if (cached != null) {
                target.setImageDrawable(new BitmapDrawable(ctx.getResources(), cached));
                return;
            }
            THUMB_EXEC.execute(() -> {
                Bitmap bmp = null;
                if (item.category == FileCategory.IMAGE) {
                    bmp = decodeSampledBitmap(item.path, 128, 128);
                } else if (item.category == FileCategory.VIDEO) {
                    bmp = android.media.ThumbnailUtils.createVideoThumbnail(
                            item.path, android.provider.MediaStore.Images.Thumbnails.MINI_KIND);
                } else if (item.category == FileCategory.APK) {
                    bmp = loadApkIcon(ctx, item.path);
                }
                if (bmp != null) {
                    THUMB_CACHE.put(item.path, bmp);
                    final Bitmap result = bmp;
                    MAIN.post(() -> {
                        if (item.path.equals(target.getTag())) {
                            target.setImageDrawable(new BitmapDrawable(ctx.getResources(), result));
                        }
                    });
                }
            });
        }
    }

    public static Long getCachedFolderSize(String path) {
        return FOLDER_SIZE_CACHE.get(path);
    }

    public static void loadFolderSize(java.io.File dir, TextView target, String suffix) {
        String path = dir.getAbsolutePath();
        target.setTag(path);
        Long cached = FOLDER_SIZE_CACHE.get(path);
        if (cached != null) {
            target.setText(FileUtils.formatSize(cached) + suffix);
            return;
        }
        SIZE_EXEC.execute(() -> {
            long sz = calcDirSizeShallowSafe(dir, 0);
            FOLDER_SIZE_CACHE.put(path, sz);
            MAIN.post(() -> {
                if (path.equals(target.getTag())) {
                    target.setText(FileUtils.formatSize(sz) + suffix);
                }
            });
        });
    }

    private static long calcDirSizeShallowSafe(java.io.File dir, int depth) {
        if (dir == null || depth > 8) return 0L;
        String abs = dir.getAbsolutePath();
        if (abs.endsWith("/Android/data") || abs.endsWith("/Android/obb")) return 0L;
        java.io.File[] children = dir.listFiles();
        if (children == null) return 0L;
        long total = 0L;
        for (java.io.File ch : children) {
            if (ch.isDirectory()) total += calcDirSizeShallowSafe(ch, depth + 1);
            else total += ch.length();
        }
        return total;
    }

    public static Drawable getCategoryIcon(Context ctx, FileCategory cat, ThemeManager theme) {
        return getCategoryIcon(ctx, cat, "", theme);
    }

    public static Drawable getCategoryIcon(Context ctx, FileCategory cat, String ext, ThemeManager theme) {
        if (theme.isAnime) {
            try {
                int[] chars = charsForPack(theme.iconPack);
                int resId = chars[cat.ordinal() % chars.length];
                return makeCircleIcon(ctx, resId, theme.accent, theme.bgElevated, theme.iconPack == 2);
            } catch (Throwable t) {
                return new UniverseEmblemDrawable(theme.themeId, cat.ordinal() % 10, cat == FileCategory.FOLDER, theme);
            }
        }
        return new CategoryBadgeDrawable(cat, ext, theme.isDark);
    }

    public static Drawable makeFaceCropIcon(Context ctx, int resId, int ringColor, int bgColor) {
        Bitmap bmp = BitmapFactory.decodeResource(ctx.getResources(), resId);
        if (bmp == null) return ctx.getDrawable(resId);
        int bw = bmp.getWidth();
        int bh = bmp.getHeight();
        int side = Math.max(1, Math.min(bw, bh) * 40 / 100);
        int sx = Math.max(0, Math.min(bw - side, (int) (bw * 0.13f)));
        int sy = Math.max(0, Math.min(bh - side, (int) (bh * 0.02f)));
        Bitmap head = Bitmap.createBitmap(bmp, sx, sy, side, side);
        return new CircleSpriteDrawable(head, ringColor, bgColor, false);
    }

    public static Drawable makeCircleIcon(Context ctx, int resId, int ringColor, int bgColor, boolean centerSprite) {
        Bitmap bmp = BitmapFactory.decodeResource(ctx.getResources(), resId);
        if (bmp == null) return ctx.getDrawable(resId);
        return new CircleSpriteDrawable(bmp, ringColor, bgColor, centerSprite);
    }

    public static class CircleSpriteDrawable extends Drawable {
        private final Bitmap bmp;
        private final int ringColor;
        private final boolean centerSprite;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

        public CircleSpriteDrawable(Bitmap bmp, int ringColor, int bgColor, boolean centerSprite) {
            this.bmp = bmp;
            this.ringColor = ringColor;
            this.centerSprite = centerSprite;
            bgPaint.setColor(bgColor);
            ring.setStyle(Paint.Style.STROKE);
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width(), h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            float cx = w * 0.5f, cy = h * 0.5f, r = Math.min(w, h) * 0.46f;
            float d = r * 2f;
            float bw = Math.max(1f, bmp.getWidth());
            float bh = Math.max(1f, bmp.getHeight());

            canvas.save();
            Path clip = new Path();
            clip.addCircle(cx, cy, r, Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawCircle(cx, cy, r, bgPaint);

            float scale = centerSprite ? Math.min(d / bw, d / bh) * 0.92f : Math.max(d / bw, d / bh);
            float dw = bw * scale;
            float dh = bh * scale;
            float dx = cx - dw * 0.5f;
            float dy = centerSprite
                    ? (cy - dh * 0.5f)
                    : (cy - r - Math.max(0f, dh - d) * 0.12f);
            canvas.drawBitmap(bmp, null, new RectF(dx, dy, dx + dw, dy + dh), paint);
            canvas.restore();

            ring.setColor(ringColor);
            ring.setStrokeWidth(Math.max(1.5f, w * 0.045f));
            canvas.drawCircle(cx, cy, r, ring);
        }

        @Override public void setAlpha(int a) { paint.setAlpha(a); ring.setAlpha(a); bgPaint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); ring.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    public static Bitmap decodeSampledBitmap(String path, int reqW, int reqH) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int inSampleSize = 1;
            if (opts.outHeight > reqH || opts.outWidth > reqW) {
                int halfH = opts.outHeight / 2;
                int halfW = opts.outWidth / 2;
                while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) inSampleSize *= 2;
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = inSampleSize;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap loadApkIcon(Context ctx, String apkPath) {
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo info = pm.getPackageArchiveInfo(apkPath, 0);
            if (info != null && info.applicationInfo != null) {
                info.applicationInfo.sourceDir = apkPath;
                info.applicationInfo.publicSourceDir = apkPath;
                Drawable d = info.applicationInfo.loadIcon(pm);
                if (d instanceof BitmapDrawable) return ((BitmapDrawable) d).getBitmap();
                Bitmap bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                d.setBounds(0, 0, 96, 96);
                d.draw(c);
                return bmp;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * Custom high-DPI vector/Canvas icons for DBZ, Solo Leveling, Pokemon, Ben 10, Avengers, Harry Potter.
     */
    public static class UniverseBadgeDrawable extends Drawable {
        private final int themeId;
        private final FileCategory category;
        private final String ext;
        private final ThemeManager theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public UniverseBadgeDrawable(int themeId, FileCategory category, String ext, ThemeManager theme) {
            this.themeId = themeId;
            this.category = category;
            this.ext = ext != null ? ext.toUpperCase() : "";
            this.theme = theme;
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width();
            int h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            float cx = w * 0.5f, cy = h * 0.5f;

            // Default DBZ / Universe emblem
            if (category == FileCategory.FOLDER || category == FileCategory.IMAGE) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFF7A00);
                canvas.drawCircle(cx, cy, w * 0.44f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, w * 0.05f));
                paint.setColor(0xFFFFD426);
                canvas.drawCircle(cx, cy, w * 0.44f, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFD90429);
                float sr = w * 0.065f;
                drawStar(canvas, w * 0.40f, h * 0.42f, sr);
                drawStar(canvas, w * 0.60f, h * 0.42f, sr);
                drawStar(canvas, w * 0.40f, h * 0.60f, sr);
                drawStar(canvas, w * 0.60f, h * 0.60f, sr);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.bgCard);
                canvas.drawRoundRect(new RectF(w * 0.05f, h * 0.05f, w * 0.95f, h * 0.95f), w * 0.26f, w * 0.26f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, w * 0.055f));
                paint.setColor(theme.accent);
                canvas.drawRoundRect(new RectF(w * 0.05f, h * 0.05f, w * 0.95f, h * 0.95f), w * 0.26f, w * 0.26f, paint);
                String tag = ext.length() > 4 ? ext.substring(0, 4) : (ext.isEmpty() ? "FILE" : ext);
                textPaint.setColor(theme.accentSecondary);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setFakeBoldText(true);
                textPaint.setTextSize(w * 0.21f);
                canvas.drawText(tag, cx, cy + w * 0.08f, textPaint);
            }
        }

        private void drawStar(Canvas c, float cx, float cy, float r) {
            Path star = new Path();
            for (int i = 0; i < 10; i++) {
                double ang = Math.toRadians(i * 36 - 90);
                float rad = (i % 2 == 0) ? r : r * 0.45f;
                float x = (float) (cx + rad * Math.cos(ang));
                float y = (float) (cy + rad * Math.sin(ang));
                if (i == 0) star.moveTo(x, y);
                else star.lineTo(x, y);
            }
            star.close();
            c.drawPath(star, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    public static class CategoryBadgeDrawable extends Drawable {
        private final FileCategory category;
        private final String ext;
        private final boolean isDark;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public CategoryBadgeDrawable(FileCategory category, String ext, boolean isDark) {
            this.category = category;
            this.ext = ext != null ? ext.toUpperCase() : "";
            this.isDark = isDark;
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width();
            int h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            float r = w * 0.28f;

            bgPaint.setStyle(Paint.Style.FILL);
            bgPaint.setColor(isDark ? category.tintDark : category.tintLight);
            canvas.drawRoundRect(new RectF(0, 0, w, h), r, r, bgPaint);

            fgPaint.setColor(category.accentColor);
            if (category == FileCategory.FOLDER) {
                fgPaint.setStyle(Paint.Style.FILL);
                Path p = new Path();
                float l = w * 0.22f, t = h * 0.30f, rgt = w * 0.78f, b = h * 0.74f;
                p.moveTo(l, t + h * 0.05f);
                p.lineTo(l + w * 0.18f, t + h * 0.05f);
                p.lineTo(l + w * 0.24f, t + h * 0.11f);
                p.lineTo(rgt, t + h * 0.11f);
                p.lineTo(rgt, b);
                p.lineTo(l, b);
                p.close();
                canvas.drawPath(p, fgPaint);
            } else {
                fgPaint.setStyle(Paint.Style.STROKE);
                fgPaint.setStrokeWidth(Math.max(2f, w * 0.055f));
                fgPaint.setStrokeJoin(Paint.Join.ROUND);
                float l = w * 0.28f, t = h * 0.20f, rgt = w * 0.72f, b = h * 0.80f;
                float fold = w * 0.14f;
                Path doc = new Path();
                doc.moveTo(l, t);
                doc.lineTo(rgt - fold, t);
                doc.lineTo(rgt, t + fold);
                doc.lineTo(rgt, b);
                doc.lineTo(l, b);
                doc.close();
                canvas.drawPath(doc, fgPaint);

                String tag = ext.length() > 4 ? ext.substring(0, 4) : ext;
                if (tag.isEmpty()) tag = category == FileCategory.APK ? "APK" : "FILE";
                textPaint.setColor(category.accentColor);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setFakeBoldText(true);
                textPaint.setTextSize(w * (tag.length() >= 4 ? 0.17f : 0.20f));
                canvas.drawText(tag, w * 0.5f, h * 0.62f, textPaint);
            }
        }

        @Override public void setAlpha(int alpha) { bgPaint.setAlpha(alpha); fgPaint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { bgPaint.setColorFilter(cf); fgPaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Crisp pure-vector universe icons (DBZ, Pokemon, Avengers, Harry Potter) — zero raster photos.
     * Supports 10 distinct emblems per theme so adjacent folders/files never repeat the same icon.
     */
    public static class UniverseEmblemDrawable extends Drawable {
        private final int themeId;
        private final int variant;
        private final boolean isFolder;
        private final ThemeManager theme;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

        public UniverseEmblemDrawable(int themeId, int variant, boolean isFolder, ThemeManager theme) {
            this.themeId = themeId;
            this.variant = Math.abs(variant) % 10;
            this.isFolder = isFolder;
            this.theme = theme;
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width();
            int h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            float cx = w * 0.5f, cy = h * 0.5f, r = Math.min(w, h) * 0.45f;

            // Soft badge backdrop + border
            p.setStyle(Paint.Style.FILL);
            p.setColor(theme.bgElevated);
            canvas.drawRoundRect(new RectF(w * 0.04f, h * 0.04f, w * 0.96f, h * 0.96f), w * 0.28f, w * 0.28f, p);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(1.5f, w * 0.04f));
            stroke.setColor(isFolder ? theme.accent : theme.accentSecondary);
            canvas.drawRoundRect(new RectF(w * 0.04f, h * 0.04f, w * 0.96f, h * 0.96f), w * 0.28f, w * 0.28f, stroke);

            if (themeId == ThemeManager.THEME_ANIME_POKEMON) {
                drawPokemonIcon(canvas, w, h, cx, cy, r);
            } else if (themeId == ThemeManager.THEME_ANIME_AVENGERS) {
                drawAvengersIcon(canvas, w, h, cx, cy, r);
            } else if (themeId == ThemeManager.THEME_ANIME_HP) {
                drawHarryPotterIcon(canvas, w, h, cx, cy, r);
            } else {
                drawDbzIcon(canvas, w, h, cx, cy, r);
            }
        }

        private void drawDbzIcon(Canvas c, int w, int h, float cx, float cy, float r) {
            switch (variant % 5) {
                case 0: // Dragon Ball with red stars (1..7)
                case 1:
                case 2:
                    p.setColor(0xFFFF8C00);
                    c.drawCircle(cx, cy, r * 0.82f, p);
                    p.setColor(0xFFFFD166);
                    c.drawCircle(cx - r * 0.26f, cy - r * 0.26f, r * 0.20f, p);
                    int stars = (variant % 7) + 1;
                    p.setColor(0xFFDC2626);
                    for (int i = 0; i < stars; i++) {
                        double ang = (2 * Math.PI * i) / stars - Math.PI / 2;
                        float sx = stars == 1 ? cx : cx + (float) Math.cos(ang) * r * 0.36f;
                        float sy = stars == 1 ? cy : cy + (float) Math.sin(ang) * r * 0.36f;
                        drawStar(c, sx, sy, r * 0.14f, p);
                    }
                    break;
                case 3: // Super Saiyan Ki Aura Bolt
                    p.setColor(0xFFFFD426);
                    Path bolt = new Path();
                    bolt.moveTo(cx + w * 0.08f, cy - r * 0.72f);
                    bolt.lineTo(cx - w * 0.22f, cy + h * 0.04f);
                    bolt.lineTo(cx + w * 0.02f, cy + h * 0.04f);
                    bolt.lineTo(cx - w * 0.08f, cy + r * 0.72f);
                    bolt.lineTo(cx + w * 0.24f, cy - h * 0.04f);
                    bolt.lineTo(cx, cy - h * 0.04f);
                    bolt.close();
                    c.drawPath(bolt, p);
                    break;
                case 4: // Dragon Radar / Scouter
                default:
                    p.setColor(0xFF10B981);
                    c.drawCircle(cx, cy, r * 0.76f, p);
                    stroke.setColor(0xFF064E3B);
                    stroke.setStrokeWidth(Math.max(1.5f, w * 0.03f));
                    c.drawLine(cx - r * 0.7f, cy, cx + r * 0.7f, cy, stroke);
                    c.drawLine(cx, cy - r * 0.7f, cx, cy + r * 0.7f, stroke);
                    p.setColor(0xFFFFD426);
                    c.drawCircle(cx + r * 0.22f, cy - r * 0.20f, r * 0.13f, p);
                    break;
            }
        }

        private void drawPokemonIcon(Canvas c, int w, int h, float cx, float cy, float r) {
            int topColor = (variant % 4 == 0) ? 0xFFEF233C : (variant % 4 == 1) ? 0xFF3B82F6
                    : (variant % 4 == 2) ? 0xFF1F2937 : 0xFF8B5CF6;
            if (variant == 4 || variant == 9) { // Pikachu Electric Bolt
                p.setColor(0xFFFFD60A);
                Path bolt = new Path();
                bolt.moveTo(cx + w * 0.10f, cy - r * 0.72f);
                bolt.lineTo(cx - w * 0.22f, cy + h * 0.04f);
                bolt.lineTo(cx + w * 0.04f, cy + h * 0.04f);
                bolt.lineTo(cx - w * 0.08f, cy + r * 0.72f);
                bolt.lineTo(cx + w * 0.24f, cy - h * 0.04f);
                bolt.lineTo(cx, cy - h * 0.04f);
                bolt.close();
                c.drawPath(bolt, p);
                return;
            }
            // Pokeball / Great Ball / Ultra Ball / Master Ball
            float pr = r * 0.78f;
            p.setColor(0xFFF8FAFC);
            c.drawCircle(cx, cy, pr, p);
            p.setColor(topColor);
            c.drawArc(new RectF(cx - pr, cy - pr, cx + pr, cy + pr), 180, 180, true, p);
            stroke.setColor(0xFF0F172A);
            stroke.setStrokeWidth(Math.max(2f, w * 0.07f));
            c.drawLine(cx - pr, cy, cx + pr, cy, stroke);
            p.setColor(0xFF0F172A);
            c.drawCircle(cx, cy, pr * 0.28f, p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(cx, cy, pr * 0.16f, p);
        }

        private void drawAvengersIcon(Canvas c, int w, int h, float cx, float cy, float r) {
            switch (variant % 5) {
                case 0: // Iron Man Arc Reactor
                case 5:
                    p.setColor(0xFF00E5FF);
                    c.drawCircle(cx, cy, r * 0.78f, p);
                    p.setColor(0xFF0A1128);
                    c.drawCircle(cx, cy, r * 0.56f, p);
                    p.setColor(0xFF7DD3FC);
                    Path tri = new Path();
                    tri.moveTo(cx - r * 0.42f, cy - r * 0.24f);
                    tri.lineTo(cx + r * 0.42f, cy - r * 0.24f);
                    tri.lineTo(cx, cy + r * 0.46f);
                    tri.close();
                    c.drawPath(tri, p);
                    break;
                case 1: // Captain America Vibranium Shield
                    p.setColor(0xFFD90429);
                    c.drawCircle(cx, cy, r * 0.80f, p);
                    p.setColor(0xFFF8FAFC);
                    c.drawCircle(cx, cy, r * 0.58f, p);
                    p.setColor(0xFFD90429);
                    c.drawCircle(cx, cy, r * 0.38f, p);
                    p.setColor(0xFF1D4ED8);
                    c.drawCircle(cx, cy, r * 0.22f, p);
                    p.setColor(0xFFFFFFFF);
                    drawStar(c, cx, cy, r * 0.17f, p);
                    break;
                case 2: // Thor Mjolnir / Lightning
                    p.setColor(0xFF94A3B8);
                    c.drawRoundRect(new RectF(cx - r * 0.48f, cy - r * 0.52f, cx + r * 0.48f, cy - r * 0.02f), 8f, 8f, p);
                    p.setColor(0xFF78350F);
                    c.drawRect(cx - r * 0.10f, cy - r * 0.02f, cx + r * 0.10f, cy + r * 0.68f, p);
                    break;
                case 3: // Black Widow Hourglass
                    p.setColor(0xFFD90429);
                    Path hg = new Path();
                    hg.moveTo(cx - r * 0.42f, cy - r * 0.58f);
                    hg.lineTo(cx + r * 0.42f, cy - r * 0.58f);
                    hg.lineTo(cx, cy);
                    hg.lineTo(cx + r * 0.42f, cy + r * 0.58f);
                    hg.lineTo(cx - r * 0.42f, cy + r * 0.58f);
                    hg.lineTo(cx, cy);
                    hg.close();
                    c.drawPath(hg, p);
                    break;
                default: // Avengers "A" Crest
                    stroke.setColor(0xFF00E5FF);
                    stroke.setStrokeWidth(Math.max(2f, w * 0.08f));
                    c.drawCircle(cx, cy, r * 0.72f, stroke);
                    Path a = new Path();
                    a.moveTo(cx, cy - r * 0.58f);
                    a.lineTo(cx - r * 0.42f, cy + r * 0.48f);
                    a.moveTo(cx, cy - r * 0.58f);
                    a.lineTo(cx + r * 0.42f, cy + r * 0.48f);
                    a.moveTo(cx - r * 0.28f, cy + r * 0.14f);
                    a.lineTo(cx + r * 0.34f, cy + r * 0.14f);
                    c.drawPath(a, stroke);
                    break;
            }
        }

        private void drawHarryPotterIcon(Canvas c, int w, int h, float cx, float cy, float r) {
            switch (variant % 5) {
                case 0: // Deathly Hallows
                    stroke.setColor(0xFFD4AF37);
                    stroke.setStrokeWidth(Math.max(2f, w * 0.06f));
                    Path dh = new Path();
                    dh.moveTo(cx, cy - r * 0.68f);
                    dh.lineTo(cx - r * 0.62f, cy + r * 0.52f);
                    dh.lineTo(cx + r * 0.62f, cy + r * 0.52f);
                    dh.close();
                    c.drawPath(dh, stroke);
                    c.drawCircle(cx, cy + r * 0.16f, r * 0.34f, stroke);
                    c.drawLine(cx, cy - r * 0.68f, cx, cy + r * 0.52f, stroke);
                    break;
                case 1: // Lightning Scar
                    p.setColor(0xFFFBBF24);
                    Path scar = new Path();
                    scar.moveTo(cx + r * 0.15f, cy - r * 0.72f);
                    scar.lineTo(cx - r * 0.34f, cy + r * 0.04f);
                    scar.lineTo(cx + r * 0.04f, cy + r * 0.04f);
                    scar.lineTo(cx - r * 0.15f, cy + r * 0.72f);
                    scar.lineTo(cx + r * 0.34f, cy - r * 0.04f);
                    scar.lineTo(cx - r * 0.04f, cy - r * 0.04f);
                    scar.close();
                    c.drawPath(scar, p);
                    break;
                case 2: // Round Glasses
                    stroke.setColor(0xFFD4AF37);
                    stroke.setStrokeWidth(Math.max(2f, w * 0.06f));
                    c.drawCircle(cx - r * 0.38f, cy, r * 0.28f, stroke);
                    c.drawCircle(cx + r * 0.38f, cy, r * 0.28f, stroke);
                    c.drawLine(cx - r * 0.10f, cy, cx + r * 0.10f, cy, stroke);
                    break;
                case 3: // Golden Snitch
                    p.setColor(0xFFD4AF37);
                    c.drawCircle(cx, cy, r * 0.32f, p);
                    stroke.setColor(0xFFFDE68A);
                    stroke.setStrokeWidth(Math.max(2f, w * 0.05f));
                    c.drawLine(cx - r * 0.32f, cy, cx - r * 0.80f, cy - r * 0.38f, stroke);
                    c.drawLine(cx + r * 0.32f, cy, cx + r * 0.80f, cy - r * 0.38f, stroke);
                    break;
                default: // Hogwarts Star Shield
                    p.setColor(0xFF9B1C1C);
                    Path sh = new Path();
                    sh.moveTo(cx - r * 0.56f, cy - r * 0.58f);
                    sh.lineTo(cx + r * 0.56f, cy - r * 0.58f);
                    sh.lineTo(cx + r * 0.56f, cy + r * 0.10f);
                    sh.lineTo(cx, cy + r * 0.72f);
                    sh.lineTo(cx - r * 0.56f, cy + r * 0.10f);
                    sh.close();
                    c.drawPath(sh, p);
                    p.setColor(0xFFD4AF37);
                    drawStar(c, cx, cy - r * 0.06f, r * 0.26f, p);
                    break;
            }
        }

        private void drawStar(Canvas c, float cx, float cy, float r, Paint paint) {
            Path star = new Path();
            for (int i = 0; i < 10; i++) {
                double ang = Math.PI / 5 * i - Math.PI / 2;
                float rad = (i % 2 == 0) ? r : r * 0.45f;
                float x = cx + (float) Math.cos(ang) * rad;
                float y = cy + (float) Math.sin(ang) * rad;
                if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
            }
            star.close();
            c.drawPath(star, paint);
        }

        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); stroke.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); stroke.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
