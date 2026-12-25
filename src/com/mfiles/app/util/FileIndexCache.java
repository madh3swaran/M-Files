package com.mfiles.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import com.mfiles.app.model.FileCategory;
import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import org.json.JSONObject;

/**
 * Caches file category counts and sizes, only re-scanning when storage fingerprint changes.
 */
public class FileIndexCache {
    private static final String PREF_CACHE = "mfiles_index_cache";
    private static final String KEY_FINGERPRINT = "fingerprint";
    private static final String KEY_STATS_JSON = "stats_json";

    private static Map<FileCategory, FileUtils.CategoryStat> memoryStats = null;

    public static Map<FileCategory, FileUtils.CategoryStat> getCached(Context ctx) {
        if (memoryStats != null) return memoryStats;
        SharedPreferences sp = ctx.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_STATS_JSON, null);
        if (raw == null) return null;
        try {
            JSONObject obj = new JSONObject(raw);
            Map<FileCategory, FileUtils.CategoryStat> map = new EnumMap<>(FileCategory.class);
            for (FileCategory c : FileCategory.values()) {
                FileUtils.CategoryStat st = new FileUtils.CategoryStat();
                JSONObject o = obj.optJSONObject(c.name());
                if (o != null) {
                    st.count = o.optInt("c", 0);
                    st.size = o.optLong("s", 0L);
                }
                map.put(c, st);
            }
            memoryStats = map;
            return map;
        } catch (Exception e) {
            return null;
        }
    }

    public static String computeFingerprint(Context ctx) {
        long msCount = 0;
        try {
            Uri uri = MediaStore.Files.getContentUri("external");
            String[] proj = {MediaStore.MediaColumns._ID};
            try (Cursor c = ctx.getContentResolver().query(uri, proj, null, null, null)) {
                if (c != null) msCount = c.getCount();
            }
        } catch (Throwable ignored) {
        }
        File root = Environment.getExternalStorageDirectory();
        long dirMod = root != null ? root.lastModified() : 0L;
        File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        long dlMod = dl != null ? dl.lastModified() : 0L;
        return msCount + ":" + dirMod + ":" + dlMod;
    }

    public static boolean isCacheFresh(Context ctx) {
        if (getCached(ctx) == null) return false;
        SharedPreferences sp = ctx.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE);
        String savedFp = sp.getString(KEY_FINGERPRINT, "");
        return savedFp.equals(computeFingerprint(ctx));
    }

    public static void save(Context ctx, Map<FileCategory, FileUtils.CategoryStat> stats) {
        memoryStats = stats;
        try {
            JSONObject obj = new JSONObject();
            for (FileCategory c : FileCategory.values()) {
                FileUtils.CategoryStat st = stats.get(c);
                if (st == null) continue;
                JSONObject o = new JSONObject();
                o.put("c", st.count);
                o.put("s", st.size);
                obj.put(c.name(), o);
            }
            ctx.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE).edit()
                    .putString(KEY_STATS_JSON, obj.toString())
                    .putString(KEY_FINGERPRINT, computeFingerprint(ctx))
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public static void invalidate(Context ctx) {
        memoryStats = null;
        ctx.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE).edit().clear().apply();
    }
}
