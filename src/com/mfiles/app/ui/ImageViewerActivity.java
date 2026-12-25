package com.mfiles.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.mfiles.app.provider.LocalFileProvider;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileIconHelper;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.UiUtils;
import java.io.File;

/**
 * Built-in full-screen Image Viewer with pinch-to-zoom.
 */
public class ImageViewerActivity extends Activity {
    public static final String EXTRA_PATH = "image_path";

    private float scaleFactor = 1.0f;
    private ScaleGestureDetector scaleDetector;
    private ImageView imageView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);

        String path = getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) { finish(); return; }
        File file = new File(path);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        imageView = new ImageView(this);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap bmp = FileIconHelper.decodeSampledBitmap(path, 1600, 1600);
        if (bmp != null) imageView.setImageBitmap(bmp);
        root.addView(imageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        scaleDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                scaleFactor *= detector.getScaleFactor();
                scaleFactor = Math.max(0.8f, Math.min(scaleFactor, 5.0f));
                imageView.setScaleX(scaleFactor);
                imageView.setScaleY(scaleFactor);
                return true;
            }
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0x88000000);
        top.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 12), UiUtils.dp(this, 14), UiUtils.dp(this, 12));

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextColor(0xFFFFFFFF);
        back.setTextSize(20f);
        back.setPadding(UiUtils.dp(this, 6), 0, UiUtils.dp(this, 14), 0);
        AnimUtils.attachTouchAnim(back);
        back.setOnClickListener(v -> finish());
        top.addView(back);

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        TextView nameTv = new TextView(this);
        nameTv.setText(file.getName());
        nameTv.setTextColor(0xFFFFFFFF);
        nameTv.setTextSize(15f);
        nameTv.setSingleLine(true);
        infoCol.addView(nameTv);

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        TextView metaTv = new TextView(this);
        metaTv.setText(bounds.outWidth + "×" + bounds.outHeight + "  •  " + FileUtils.formatSize(file.length()));
        metaTv.setTextColor(0xFFCBD5E1);
        metaTv.setTextSize(12f);
        infoCol.addView(metaTv);
        top.addView(infoCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView share = new TextView(this);
        share.setText("Share");
        share.setTextColor(0xFFFFFFFF);
        share.setTextSize(13f);
        share.setPadding(UiUtils.dp(this, 14), UiUtils.dp(this, 7), UiUtils.dp(this, 14), UiUtils.dp(this, 7));
        share.setBackground(UiUtils.roundedRect(0xFF4F46E5, UiUtils.dp(this, 16)));
        AnimUtils.attachTouchAnim(share);
        share.setOnClickListener(v -> {
            Uri uri = LocalFileProvider.getUriForFile(file);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/*");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share Image"));
        });
        top.addView(share);

        root.addView(top, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        setContentView(root);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        return super.onTouchEvent(event);
    }
}
