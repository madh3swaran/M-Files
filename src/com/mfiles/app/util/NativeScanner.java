package com.mfiles.app.util;

import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * JNI bridge to libmfiles_native.so (compiled C99 opendir/readdir/fstatat engine).
 * Falls back gracefully to Java if the native library is unavailable on the current ABI.
 */
public class NativeScanner {
    private static final boolean LOADED;

    static {
        boolean ok = false;
        try {
            System.loadLibrary("mfiles_native");
            ok = true;
        } catch (Throwable ignored) {
        }
        LOADED = ok;
    }

    public static boolean isAvailable() {
        return LOADED;
    }

    private static native long[] nativeScanStats(String rootPath, boolean showHidden);
    private static native byte[] nativeListDir(String dirPath, boolean showHidden);
    private static native byte[] nativeCollectCategory(String rootPath, int catOrdinal, boolean showHidden, int maxResults);
    private static native byte[] nativeScanLargeFiles(String rootPath, long minBytes, int maxResults);

    public static Map<FileCategory, FileUtils.CategoryStat> scanStats(File rootDir, boolean showHidden) {
        if (!LOADED || rootDir == null) return null;
        try {
            long[] raw = nativeScanStats(rootDir.getAbsolutePath(), showHidden);
            if (raw == null || raw.length < FileCategory.values().length * 2) return null;
            Map<FileCategory, FileUtils.CategoryStat> map = new EnumMap<>(FileCategory.class);
            FileCategory[] cats = FileCategory.values();
            for (int i = 0; i < cats.length; i++) {
                FileUtils.CategoryStat st = new FileUtils.CategoryStat();
                st.count = (int) raw[i * 2];
                st.size = raw[i * 2 + 1];
                map.put(cats[i], st);
            }
            return map;
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<FileItem> listDir(String dirPath, boolean showHidden) {
        if (!LOADED || dirPath == null) return null;
        try {
            byte[] buf = nativeListDir(dirPath, showHidden);
            if (buf == null) return null;
            List<FileItem> items = new ArrayList<>();
            int start = 0;
            File parent = new File(dirPath);
            for (int i = 0; i < buf.length; i++) {
                if (buf[i] == 0) {
                    if (i > start) {
                        String rec = new String(buf, start, i - start, StandardCharsets.UTF_8);
                        int p1 = rec.indexOf('|');
                        int p2 = p1 >= 0 ? rec.indexOf('|', p1 + 1) : -1;
                        int p3 = p2 >= 0 ? rec.indexOf('|', p2 + 1) : -1;
                        if (p3 > p2) {
                            boolean isDir = rec.charAt(0) == '1';
                            long sz = Long.parseLong(rec.substring(p1 + 1, p2));
                            long mtime = Long.parseLong(rec.substring(p2 + 1, p3));
                            String name = rec.substring(p3 + 1);
                            items.add(new FileItem(new File(parent, name), isDir, sz, mtime));
                        }
                    }
                    start = i + 1;
                }
            }
            return items;
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<FileItem> collectCategory(File rootDir, FileCategory cat, boolean showHidden, int maxResults) {
        if (!LOADED || rootDir == null || cat == null) return null;
        try {
            byte[] buf = nativeCollectCategory(rootDir.getAbsolutePath(), cat.ordinal(), showHidden, maxResults);
            return parsePathRecords(buf);
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<FileItem> scanLargeFiles(File rootDir, long minBytes, int maxResults) {
        if (!LOADED || rootDir == null) return null;
        try {
            byte[] buf = nativeScanLargeFiles(rootDir.getAbsolutePath(), minBytes, maxResults);
            return parsePathRecords(buf);
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<FileItem> parsePathRecords(byte[] buf) {
        if (buf == null) return null;
        List<FileItem> items = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < buf.length; i++) {
            if (buf[i] == 0) {
                if (i > start) {
                    String rec = new String(buf, start, i - start, StandardCharsets.UTF_8);
                    int p1 = rec.indexOf('|');
                    int p2 = p1 >= 0 ? rec.indexOf('|', p1 + 1) : -1;
                    if (p2 > p1) {
                        long sz = Long.parseLong(rec.substring(0, p1));
                        long mtime = Long.parseLong(rec.substring(p1 + 1, p2));
                        String path = rec.substring(p2 + 1);
                        items.add(new FileItem(new File(path), false, sz, mtime));
                    }
                }
                start = i + 1;
            }
        }
        return items;
    }
}
