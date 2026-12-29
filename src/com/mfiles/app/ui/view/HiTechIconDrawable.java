package com.mfiles.app.ui.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Crisp hi-tech vector-style Canvas icons for Bottom Navigation and Telegram.
 */
public class HiTechIconDrawable extends Drawable {
    public static final int TYPE_HOME = 0;
    public static final int TYPE_FILES = 1;
    public static final int TYPE_ANALYZER = 2;
    public static final int TYPE_SETTINGS = 3;
    public static final int TYPE_TELEGRAM = 4;
    public static final int TYPE_GITHUB = 5;
    public static final int TYPE_SEARCH = 6;
    public static final int TYPE_CAT_DOCS = 7;
    public static final int TYPE_CAT_IMAGES = 8;
    public static final int TYPE_CAT_VIDEOS = 9;
    public static final int TYPE_CAT_MUSIC = 10;
    public static final int TYPE_CLOUD = 11;
    public static final int TYPE_TOOLS = 12;
    public static final int TYPE_PALETTE = 13;
    public static final int TYPE_EXPLORE = 14;
    public static final int TYPE_SYNC = 15;
    public static final int TYPE_INFO = 16;
    public static final int TYPE_BACK = 17;

    private final int type;
    private final int color;
    private final boolean filled;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public HiTechIconDrawable(int type, int color, boolean filled) {
        this.type = type;
        this.color = color;
        this.filled = filled;
    }

    @Override
    public void draw(Canvas canvas) {
        int w = getBounds().width();
        int h = getBounds().height();
        if (w <= 0 || h <= 0) return;

        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        float sw = Math.max(2.2f, w * 0.085f);
        paint.setStrokeWidth(sw);

        if (type == TYPE_HOME) {
            paint.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
            Path p = new Path();
            p.moveTo(w * 0.5f, h * 0.16f);
            p.lineTo(w * 0.85f, h * 0.44f);
            p.lineTo(w * 0.85f, h * 0.84f);
            p.lineTo(w * 0.60f, h * 0.84f);
            p.lineTo(w * 0.60f, h * 0.58f);
            p.lineTo(w * 0.40f, h * 0.58f);
            p.lineTo(w * 0.40f, h * 0.84f);
            p.lineTo(w * 0.15f, h * 0.84f);
            p.lineTo(w * 0.15f, h * 0.44f);
            p.close();
            canvas.drawPath(p, paint);
        } else if (type == TYPE_FILES) {
            paint.setStyle(Paint.Style.STROKE);
            Path p = new Path();
            p.moveTo(w * 0.14f, h * 0.24f);
            p.lineTo(w * 0.42f, h * 0.24f);
            p.lineTo(w * 0.50f, h * 0.34f);
            p.lineTo(w * 0.86f, h * 0.34f);
            p.lineTo(w * 0.86f, h * 0.80f);
            p.lineTo(w * 0.14f, h * 0.80f);
            p.close();
            canvas.drawPath(p, paint);
            canvas.drawLine(w * 0.26f, h * 0.52f, w * 0.74f, h * 0.52f, paint);
            canvas.drawLine(w * 0.26f, h * 0.64f, w * 0.58f, h * 0.64f, paint);
        } else if (type == TYPE_ANALYZER) {
            paint.setStyle(Paint.Style.STROKE);
            RectF oval = new RectF(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.84f);
            canvas.drawArc(oval, 0f, 260f, false, paint);
            Path slice = new Path();
            slice.moveTo(w * 0.52f, h * 0.48f);
            slice.lineTo(w * 0.52f, h * 0.14f);
            slice.arcTo(new RectF(w * 0.18f, h * 0.14f, w * 0.86f, h * 0.82f), -90f, 80f, false);
            slice.close();
            paint.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
            canvas.drawPath(slice, paint);
        } else if (type == TYPE_SETTINGS) {
            paint.setStyle(Paint.Style.STROKE);
            // Precision hexagon + core ring
            Path hex = new Path();
            float cx = w * 0.5f, cy = h * 0.5f, r = w * 0.36f;
            for (int i = 0; i < 6; i++) {
                double ang = Math.toRadians(60 * i - 30);
                float x = (float) (cx + r * Math.cos(ang));
                float y = (float) (cy + r * Math.sin(ang));
                if (i == 0) hex.moveTo(x, y);
                else hex.lineTo(x, y);
            }
            hex.close();
            canvas.drawPath(hex, paint);
            paint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
            canvas.drawCircle(cx, cy, w * 0.14f, paint);
        } else if (type == TYPE_TELEGRAM) {
            paint.setStyle(Paint.Style.FILL);
            Path plane = new Path();
            plane.moveTo(w * 0.88f, h * 0.16f);
            plane.lineTo(w * 0.10f, h * 0.48f);
            plane.lineTo(w * 0.38f, h * 0.58f);
            plane.lineTo(w * 0.72f, h * 0.32f);
            plane.lineTo(w * 0.46f, h * 0.62f);
            plane.lineTo(w * 0.74f, h * 0.84f);
            plane.close();
            canvas.drawPath(plane, paint);
        } else if (type == TYPE_GITHUB) {
            paint.setStyle(Paint.Style.STROKE);
            // GitHub-style code-branch / terminal octo badge
            canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.38f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.38f, h * 0.36f, w * 0.08f, paint);
            canvas.drawCircle(w * 0.38f, h * 0.64f, w * 0.08f, paint);
            canvas.drawCircle(w * 0.64f, h * 0.46f, w * 0.08f, paint);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(w * 0.38f, h * 0.36f, w * 0.38f, h * 0.64f, paint);
            Path branch = new Path();
            branch.moveTo(w * 0.38f, h * 0.58f);
            branch.quadTo(w * 0.54f, h * 0.56f, w * 0.64f, h * 0.46f);
            canvas.drawPath(branch, paint);
        } else if (type == TYPE_SEARCH) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, w * 0.095f));
            canvas.drawCircle(w * 0.44f, h * 0.44f, w * 0.25f, paint);
            canvas.drawLine(w * 0.63f, h * 0.63f, w * 0.83f, h * 0.83f, paint);
        } else if (type == TYPE_CAT_DOCS) {
            paint.setStyle(Paint.Style.FILL);
            Path doc = new Path();
            doc.moveTo(w * 0.24f, h * 0.14f);
            doc.lineTo(w * 0.62f, h * 0.14f);
            doc.lineTo(w * 0.78f, h * 0.30f);
            doc.lineTo(w * 0.78f, h * 0.86f);
            doc.lineTo(w * 0.24f, h * 0.86f);
            doc.close();
            canvas.drawPath(doc, paint);
            Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
            cut.setColor(0xFFFFFFFF);
            cut.setStrokeCap(Paint.Cap.ROUND);
            cut.setStrokeWidth(Math.max(2.2f, w * 0.08f));
            canvas.drawLine(w * 0.36f, h * 0.44f, w * 0.66f, h * 0.44f, cut);
            canvas.drawLine(w * 0.36f, h * 0.58f, w * 0.66f, h * 0.58f, cut);
            canvas.drawLine(w * 0.36f, h * 0.72f, w * 0.54f, h * 0.72f, cut);
        } else if (type == TYPE_CAT_IMAGES) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, w * 0.09f));
            canvas.drawRoundRect(new RectF(w * 0.16f, h * 0.20f, w * 0.84f, h * 0.80f), w * 0.10f, w * 0.10f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.34f, h * 0.38f, w * 0.07f, paint);
            Path mtn = new Path();
            mtn.moveTo(w * 0.22f, h * 0.74f);
            mtn.lineTo(w * 0.44f, h * 0.52f);
            mtn.lineTo(w * 0.58f, h * 0.64f);
            mtn.lineTo(w * 0.68f, h * 0.54f);
            mtn.lineTo(w * 0.80f, h * 0.74f);
            mtn.close();
            canvas.drawPath(mtn, paint);
        } else if (type == TYPE_CAT_VIDEOS) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(new RectF(w * 0.16f, h * 0.20f, w * 0.84f, h * 0.80f), w * 0.16f, w * 0.16f, paint);
            Paint tri = new Paint(Paint.ANTI_ALIAS_FLAG);
            tri.setColor(0xFFFFFFFF);
            tri.setStyle(Paint.Style.FILL);
            Path p = new Path();
            p.moveTo(w * 0.42f, h * 0.36f);
            p.lineTo(w * 0.66f, h * 0.50f);
            p.lineTo(w * 0.42f, h * 0.64f);
            p.close();
            canvas.drawPath(p, tri);
        } else if (type == TYPE_CAT_MUSIC) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.31f, h * 0.72f, w * 0.12f, paint);
            canvas.drawCircle(w * 0.67f, h * 0.66f, w * 0.12f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.6f, w * 0.10f));
            canvas.drawLine(w * 0.41f, h * 0.72f, w * 0.41f, h * 0.26f, paint);
            canvas.drawLine(w * 0.77f, h * 0.66f, w * 0.77f, h * 0.20f, paint);
            paint.setStrokeWidth(Math.max(3.2f, w * 0.13f));
            canvas.drawLine(w * 0.41f, h * 0.26f, w * 0.77f, h * 0.20f, paint);
        } else if (type == TYPE_CLOUD) {
            paint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, w * 0.09f));
            Path c = new Path();
            c.moveTo(w * 0.26f, h * 0.74f);
            c.lineTo(w * 0.74f, h * 0.74f);
            c.cubicTo(w * 0.88f, h * 0.74f, w * 0.90f, h * 0.52f, w * 0.75f, h * 0.48f);
            c.cubicTo(w * 0.74f, h * 0.26f, w * 0.44f, h * 0.22f, w * 0.35f, h * 0.42f);
            c.cubicTo(w * 0.16f, h * 0.42f, w * 0.12f, h * 0.74f, w * 0.26f, h * 0.74f);
            c.close();
            canvas.drawPath(c, paint);
        } else if (type == TYPE_TOOLS) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, w * 0.09f));
            // Clean precision sliders (3 horizontal tracks + thumbs)
            canvas.drawLine(w * 0.16f, h * 0.28f, w * 0.84f, h * 0.28f, paint);
            canvas.drawLine(w * 0.16f, h * 0.50f, w * 0.84f, h * 0.50f, paint);
            canvas.drawLine(w * 0.16f, h * 0.72f, w * 0.84f, h * 0.72f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.36f, h * 0.28f, w * 0.095f, paint);
            canvas.drawCircle(w * 0.66f, h * 0.50f, w * 0.095f, paint);
            canvas.drawCircle(w * 0.42f, h * 0.72f, w * 0.095f, paint);
        } else if (type == TYPE_PALETTE) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.2f, w * 0.085f));
            canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.36f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.38f, h * 0.36f, w * 0.07f, paint);
            canvas.drawCircle(w * 0.62f, h * 0.36f, w * 0.07f, paint);
            canvas.drawCircle(w * 0.35f, h * 0.58f, w * 0.07f, paint);
            canvas.drawCircle(w * 0.62f, h * 0.60f, w * 0.09f, paint);
        } else if (type == TYPE_EXPLORE) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.2f, w * 0.085f));
            canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.36f, paint);
            Path needle = new Path();
            needle.moveTo(w * 0.64f, h * 0.36f);
            needle.lineTo(w * 0.54f, h * 0.54f);
            needle.lineTo(w * 0.36f, h * 0.64f);
            needle.lineTo(w * 0.46f, h * 0.46f);
            needle.close();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(needle, paint);
        } else if (type == TYPE_SYNC) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.2f, w * 0.085f));
            RectF oval = new RectF(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f);
            canvas.drawArc(oval, -50f, 130f, false, paint);
            canvas.drawArc(oval, 130f, 130f, false, paint);
            canvas.drawLine(w * 0.72f, h * 0.22f, w * 0.82f, h * 0.36f, paint);
            canvas.drawLine(w * 0.28f, h * 0.78f, w * 0.18f, h * 0.64f, paint);
        } else if (type == TYPE_INFO) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.2f, w * 0.085f));
            canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.36f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w * 0.5f, h * 0.34f, w * 0.065f, paint);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(w * 0.5f, h * 0.46f, w * 0.5f, h * 0.68f, paint);
        } else if (type == TYPE_BACK) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.4f, w * 0.095f));
            canvas.drawLine(w * 0.78f, h * 0.50f, w * 0.24f, h * 0.50f, paint);
            canvas.drawLine(w * 0.46f, h * 0.28f, w * 0.24f, h * 0.50f, paint);
            canvas.drawLine(w * 0.46f, h * 0.72f, w * 0.24f, h * 0.50f, paint);
        }
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
