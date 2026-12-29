package com.mfiles.app.ui.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.mfiles.app.model.FileItem;
import com.mfiles.app.util.AnimUtils;
import com.mfiles.app.util.FileIconHelper;
import com.mfiles.app.util.FileUtils;
import com.mfiles.app.util.ThemeManager;
import com.mfiles.app.util.UiUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Material 3 List/Grid adapter with reliable item click/long-click and 0.25x touch animations.
 */
public class FileAdapter extends BaseAdapter {
    public interface ItemListener {
        void onClick(int position);
        boolean onLongClick(int position);
        void onActionClick(int position);
        void onCheckClick(int position);
    }

    private final Context ctx;
    private ThemeManager theme;
    private final List<FileItem> items = new ArrayList<>();
    private final Set<String> selectedPaths = new HashSet<>();
    private boolean gridMode = false;
    private boolean selectionMode = false;
    private boolean dualPaneDrag = false;
    private int longPressAction = 0;
    private ItemListener listener;

    public FileAdapter(Context ctx, ThemeManager theme) {
        this.ctx = ctx;
        this.theme = theme;
    }

    public void setDualPaneDrag(boolean enabled) {
        this.dualPaneDrag = enabled;
    }

    public void setLongPressAction(int action) {
        this.longPressAction = action;
    }

    public void setItemListener(ItemListener listener) {
        this.listener = listener;
    }

    public void setTheme(ThemeManager theme) {
        this.theme = theme;
        notifyDataSetChanged();
    }

    public void setItems(List<FileItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public void setGridMode(boolean gridMode) {
        this.gridMode = gridMode;
        notifyDataSetChanged();
    }

    public boolean isGridMode() { return gridMode; }

    public void setSelectionMode(boolean active) {
        this.selectionMode = active;
        if (!active) selectedPaths.clear();
        notifyDataSetChanged();
    }

    public boolean isSelectionMode() { return selectionMode; }

    public void toggleSelection(String path) {
        if (selectedPaths.contains(path)) selectedPaths.remove(path);
        else selectedPaths.add(path);
        notifyDataSetChanged();
    }

    public void selectAll() {
        selectedPaths.clear();
        for (FileItem item : items) selectedPaths.add(item.path);
        notifyDataSetChanged();
    }

    public int getSelectedCount() { return selectedPaths.size(); }

    public List<FileItem> getSelectedItems() {
        List<FileItem> out = new ArrayList<>();
        for (FileItem item : items) {
            if (selectedPaths.contains(item.path)) out.add(item);
        }
        return out;
    }

    @Override public int getCount() { return items.size(); }
    @Override public FileItem getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        FileItem item = items.get(position);
        boolean isSelected = selectedPaths.contains(item.path);
        View v = gridMode ? buildGridItem(item, isSelected, position) : buildListItem(item, isSelected, position);
        v.setClickable(true);
        v.setLongClickable(true);
        v.setHapticFeedbackEnabled(true);
        v.setFocusable(false);
        v.setOnClickListener(view -> {
            if (listener != null) listener.onClick(position);
        });
        v.setOnLongClickListener(view -> {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (dualPaneDrag && !selectionMode && longPressAction == 2) {
                android.content.ClipData cd = android.content.ClipData.newPlainText("mfiles_drag", item.path);
                view.startDragAndDrop(cd, new View.DragShadowBuilder(view), item.file, 0);
                return true;
            }
            return listener != null && listener.onLongClick(position);
        });
        return v;
    }

    private View buildListItem(FileItem item, boolean isSelected, int position) {
        int p12 = UiUtils.dp(ctx, 12);
        int p16 = UiUtils.dp(ctx, 16);
        int iconSize = UiUtils.dp(ctx, 36);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(p16, p12, p16, p12);
        row.setAlpha(item.isHidden ? 0.65f : 1.0f);

        int bgColor = isSelected ? theme.selectionBg : theme.bgCard;
        int stroke = isSelected ? theme.accent : theme.divider;
        row.setBackground(UiUtils.rippleCard(bgColor, theme.bgElevated, stroke, theme.accentSoft, UiUtils.dp(ctx, 18)));

        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMarginEnd(UiUtils.dp(ctx, 14));
        row.addView(icon, iconLp);
        FileIconHelper.loadIcon(ctx, item, icon, theme, position);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(ctx);
        title.setText(item.name);
        title.setTextColor(theme.textPrimary);
        title.setTextSize(15f);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        textCol.addView(title);

        TextView sub = new TextView(ctx);
        if (item.isDirectory) {
            String suffix = "  •  " + FileUtils.formatDate(item.lastModified);
            sub.setText("Folder" + suffix);
            FileIconHelper.loadFolderSize(item.file, sub, suffix);
        } else {
            sub.setText(FileUtils.formatSize(item.size) + "  •  " + FileUtils.formatDate(item.lastModified));
        }
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(12f);
        sub.setSingleLine(true);
        sub.setPadding(0, UiUtils.dp(ctx, 2), 0, 0);
        textCol.addView(sub);

        TextView check = new TextView(ctx);
        check.setGravity(Gravity.CENTER);
        check.setText(isSelected ? "✓" : "");
        check.setTextColor(0xFFFFFFFF);
        check.setTextSize(12.5f);
        check.setTypeface(null, android.graphics.Typeface.BOLD);
        int cbSize = UiUtils.dp(ctx, 22);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(cbSize, cbSize);
        cbLp.setMarginStart(UiUtils.dp(ctx, 8));
        check.setBackground(isSelected
                ? UiUtils.roundedRect(theme.accent, UiUtils.dp(ctx, 6))
                : UiUtils.roundedRectStroke(0x00000000, theme.textMuted, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 6)));
        check.setOnClickListener(v -> {
            if (listener != null) listener.onCheckClick(position);
        });
        row.addView(check, cbLp);

        if (!selectionMode) {
            TextView more = new TextView(ctx);
            more.setText("⋮");
            more.setTextColor(theme.textSecondary);
            more.setTextSize(18f);
            more.setGravity(Gravity.CENTER);
            int mSz = UiUtils.dp(ctx, 32);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(mSz, mSz);
            mLp.setMarginStart(UiUtils.dp(ctx, 6));
            more.setBackground(UiUtils.roundedRect(theme.bgElevated, mSz / 2));
            more.setOnClickListener(v -> {
                if (listener != null) listener.onActionClick(position);
            });
            row.addView(more, mLp);
        }

        return row;
    }

    private View buildGridItem(FileItem item, boolean isSelected, int position) {
        int p10 = UiUtils.dp(ctx, 10);
        int iconSize = UiUtils.dp(ctx, 42);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(p10, UiUtils.dp(ctx, 14), p10, UiUtils.dp(ctx, 12));
        card.setAlpha(item.isHidden ? 0.65f : 1.0f);

        int bgColor = isSelected ? theme.selectionBg : theme.bgCard;
        int stroke = isSelected ? theme.accent : theme.divider;
        card.setBackground(UiUtils.rippleCard(bgColor, theme.bgElevated, stroke, theme.accentSoft, UiUtils.dp(ctx, 20)));

        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.bottomMargin = UiUtils.dp(ctx, 8);
        card.addView(icon, iconLp);
        FileIconHelper.loadIcon(ctx, item, icon, theme, position);

        TextView title = new TextView(ctx);
        title.setText(item.name);
        title.setTextColor(theme.textPrimary);
        title.setTextSize(13f);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        card.addView(title);

        TextView sub = new TextView(ctx);
        if (item.isDirectory) {
            sub.setText("Folder");
            FileIconHelper.loadFolderSize(item.file, sub, "");
        } else {
            sub.setText(FileUtils.formatSize(item.size));
        }
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(11f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, UiUtils.dp(ctx, 3), 0, 0);
        card.addView(sub);

        TextView gCheck = new TextView(ctx);
        gCheck.setGravity(Gravity.CENTER);
        gCheck.setText(isSelected ? "✓ Select" : "☐ Select");
        gCheck.setTextColor(isSelected ? 0xFFFFFFFF : theme.textSecondary);
        gCheck.setTextSize(10f);
        gCheck.setPadding(UiUtils.dp(ctx, 8), UiUtils.dp(ctx, 3), UiUtils.dp(ctx, 8), UiUtils.dp(ctx, 3));
        gCheck.setBackground(isSelected
                ? UiUtils.roundedRect(theme.accent, UiUtils.dp(ctx, 6))
                : UiUtils.roundedRectStroke(0x00000000, theme.divider, UiUtils.dp(ctx, 1), UiUtils.dp(ctx, 6)));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gLp.topMargin = UiUtils.dp(ctx, 6);
        gCheck.setOnClickListener(v -> {
            if (listener != null) listener.onCheckClick(position);
        });
        card.addView(gCheck, gLp);

        return card;
    }
}
