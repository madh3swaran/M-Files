package com.mfiles.app.util;

import android.content.Context;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.MediaStore;
import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.apache.commons.io.FilenameUtils;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Core file system operations, MediaStore fallback, storage volume detection,
 * category counting, archiving, and hashing.
 */
public class FileUtils {

    public interface ProgressCallback {
        void onProgress(String currentName, int processed, int total);
        boolean isCancelled();
    }

    public static class CategoryStat {
        public int count = 0;
        public long size = 0L;
    }

    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault());

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB", gb);
    }

    public static String formatDate(long millis) {
        return DATE_FMT.format(new Date(millis));
    }

    public static void notifyMediaScanner(Context ctx, File file) {
        if (file == null) return;
        try {
            MediaScannerConnection.scanFile(ctx.getApplicationContext(),
                    new String[]{file.getAbsolutePath()}, null, null);
        } catch (Exception ignored) {
        }
    }

    public static List<File> getStorageRoots(Context ctx) {
        List<File> roots = new ArrayList<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null) roots.add(primary);
        // Integrated from vivekkuvadiya/File-Manager-Android-App Utils.getStorageDirectories
        try {
            String rawSecondary = System.getenv("SECONDARY_STORAGE");
            File[] externalDirs = ctx.getExternalFilesDirs(null);
            if (externalDirs != null) {
                for (File file : externalDirs) {
                    if (file == null) continue;
                    String path = file.getPath().split("/Android")[0];
                    if (path != null && (Environment.isExternalStorageRemovable(file)
                            || (rawSecondary != null && rawSecondary.contains(path)))) {
                        File sd = new File(path);
                        if (sd.exists() && !roots.contains(sd)) roots.add(sd);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return roots;
    }

    public static void sortFiles(List<FileItem> items, int sortBy, boolean asc) {
        Collections.sort(items, new Comparator<FileItem>() {
            @Override
            public int compare(FileItem a, FileItem b) {
                if (a.isDirectory != b.isDirectory) {
                    return a.isDirectory ? -1 : 1;
                }
                int cmp;
                switch (sortBy) {
                    case PrefsManager.SORT_DATE:
                        cmp = Long.compare(a.lastModified, b.lastModified);
                        break;
                    case PrefsManager.SORT_SIZE:
                        cmp = Long.compare(a.size, b.size);
                        break;
                    case PrefsManager.SORT_TYPE:
                        cmp = a.extension.compareToIgnoreCase(b.extension);
                        if (cmp == 0) cmp = a.name.compareToIgnoreCase(b.name);
                        break;
                    case PrefsManager.SORT_NAME:
                    default:
                        cmp = a.name.compareToIgnoreCase(b.name);
                        break;
                }
                return asc ? cmp : -cmp;
            }
        });
    }

    public static long[] getStorageStats(File path) {
        try {
            File target = (path != null && path.exists()) ? path : Environment.getDataDirectory();
            StatFs stat = new StatFs(target.getAbsolutePath());
            long blockSize = stat.getBlockSizeLong();
            long total = stat.getBlockCountLong() * blockSize;
            long free = stat.getAvailableBlocksLong() * blockSize;
            if (total > 0) {
                return new long[]{total, free, total - free};
            }
        } catch (Throwable ignored) {
        }
        try {
            StatFs dataStat = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            long bs = dataStat.getBlockSizeLong();
            long tot = dataStat.getBlockCountLong() * bs;
            long fr = dataStat.getAvailableBlocksLong() * bs;
            return new long[]{tot, fr, tot - fr};
        } catch (Throwable e) {
            return new long[]{0L, 0L, 0L};
        }
    }

    public static Map<FileCategory, CategoryStat> scanCategoryStats(Context ctx, File rootDir, boolean showHidden) {
        Map<FileCategory, CategoryStat> nativeMap = NativeScanner.scanStats(rootDir, showHidden);
        if (nativeMap != null) {
            int nativeTotal = 0;
            for (CategoryStat st : nativeMap.values()) nativeTotal += st.count;
            if (nativeTotal > 0) return nativeMap;
        }
        Map<FileCategory, CategoryStat> map = new EnumMap<>(FileCategory.class);
        for (FileCategory c : FileCategory.values()) map.put(c, new CategoryStat());

        boolean hasFullAccess = android.os.Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
        if (hasFullAccess && rootDir != null && rootDir.listFiles() != null) {
            map = FastFileScanner.scanStatsParallel(rootDir, showHidden);
        }
        int totalFound = 0;
        for (CategoryStat st : map.values()) totalFound += st.count;
        if (totalFound == 0) {
            scanStatsViaMediaStore(ctx, map);
        }
        return map;
    }

    private static void scanStatsRecursive(File dir, boolean showHidden, Map<FileCategory, CategoryStat> map, int depth) {
        if (depth > 16) return;
        String abs = dir.getAbsolutePath();
        if (abs.endsWith("/Android/data") || abs.endsWith("/Android/obb")) return;

        File[] children = dir.listFiles();
        if (children == null) return;
        for (File f : children) {
            if (!showHidden && (f.isHidden() || f.getName().startsWith("."))) continue;
            if (f.isDirectory()) {
                scanStatsRecursive(f, showHidden, map, depth + 1);
            } else {
                String name = f.getName();
                int dot = name.lastIndexOf('.');
                String ext = (dot > 0 && dot < name.length() - 1) ? name.substring(dot + 1) : "";
                FileCategory cat = FileCategory.fromExtension(ext, false);
                CategoryStat st = map.get(cat);
                if (st != null) {
                    st.count++;
                    st.size += f.length();
                }
            }
        }
    }

    private static void scanStatsViaMediaStore(Context ctx, Map<FileCategory, CategoryStat> map) {
        try {
            Uri uri = MediaStore.Files.getContentUri("external");
            String[] proj = {MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.SIZE};
            try (Cursor c = ctx.getContentResolver().query(uri, proj, null, null, null)) {
                if (c == null) return;
                int dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA);
                int sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE);
                while (c.moveToNext()) {
                    String path = dataIdx >= 0 ? c.getString(dataIdx) : null;
                    long sz = sizeIdx >= 0 ? c.getLong(sizeIdx) : 0L;
                    if (path == null) continue;
                    int dot = path.lastIndexOf('.');
                    String ext = dot > 0 ? path.substring(dot + 1) : "";
                    FileCategory cat = FileCategory.fromExtension(ext, false);
                    CategoryStat st = map.get(cat);
                    if (st != null) {
                        st.count++;
                        st.size += sz;
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void collectByCategory(Context ctx, File dir, FileCategory target, boolean showHidden,
                                         List<FileItem> results, int maxResults) {
        List<FileItem> nativeItems = NativeScanner.collectCategory(dir, target, showHidden, maxResults);
        if (nativeItems != null && !nativeItems.isEmpty()) {
            results.addAll(nativeItems);
            return;
        }
        boolean hasFullAccess = android.os.Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
        if (hasFullAccess && dir != null && dir.listFiles() != null) {
            results.addAll(FastFileScanner.collectCategoryParallel(dir, target, showHidden, maxResults));
        }
        if (results.isEmpty()) {
            collectViaMediaStore(ctx, target, results, maxResults);
        }
    }

    private static void collectRecursive(File dir, FileCategory target, boolean showHidden,
                                         List<FileItem> results, int maxResults, int depth) {
        if (results.size() >= maxResults || depth > 16) return;
        String abs = dir.getAbsolutePath();
        if (abs.endsWith("/Android/data") || abs.endsWith("/Android/obb")) return;

        File[] children = dir.listFiles();
        if (children == null) return;
        for (File f : children) {
            if (results.size() >= maxResults) return;
            if (!showHidden && (f.isHidden() || f.getName().startsWith("."))) continue;
            if (f.isDirectory()) {
                collectRecursive(f, target, showHidden, results, maxResults, depth + 1);
            } else {
                FileItem item = new FileItem(f);
                if (item.category == target) results.add(item);
            }
        }
    }

    private static void collectViaMediaStore(Context ctx, FileCategory target, List<FileItem> results, int maxResults) {
        try {
            Uri uri;
            if (target == FileCategory.IMAGE) uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            else if (target == FileCategory.VIDEO) uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            else if (target == FileCategory.AUDIO) uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            else uri = MediaStore.Files.getContentUri("external");

            String[] proj = {MediaStore.MediaColumns.DATA};
            try (Cursor c = ctx.getContentResolver().query(uri, proj, null, null,
                    MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
                if (c == null) return;
                int idx = c.getColumnIndex(MediaStore.MediaColumns.DATA);
                while (c.moveToNext() && results.size() < maxResults) {
                    String path = idx >= 0 ? c.getString(idx) : null;
                    if (path == null) continue;
                    File f = new File(path);
                    if (!f.exists() || f.isDirectory()) continue;
                    FileItem item = new FileItem(f);
                    if (item.category == target) results.add(item);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static int countItems(List<File> files) {
        int count = 0;
        for (File f : files) count += countRecursive(f);
        return Math.max(1, count);
    }

    private static int countRecursive(File f) {
        if (!f.isDirectory()) return 1;
        int total = 1;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) total += countRecursive(c);
        }
        return total;
    }

    public static long calculateDirSize(File dir) {
        if (!dir.isDirectory()) return dir.length();
        long size = 0;
        File[] children = dir.listFiles();
        if (children != null) {
            for (File c : children) {
                size += c.isDirectory() ? calculateDirSize(c) : c.length();
            }
        }
        return size;
    }

    public static File resolveConflict(File target) {
        if (!target.exists()) return target;
        File parent = target.getParentFile();
        String name = target.getName();
        String base = name;
        String ext = "";
        if (!target.isDirectory()) {
            int dot = name.lastIndexOf('.');
            if (dot > 0) {
                base = name.substring(0, dot);
                ext = name.substring(dot);
            }
        }
        int idx = 1;
        File candidate;
        do {
            candidate = new File(parent, base + " (" + idx + ")" + ext);
            idx++;
        } while (candidate.exists());
        return candidate;
    }

    public static boolean copyRecursive(File src, File destDir, ProgressCallback cb, int[] counter, int total) throws IOException {
        if (cb != null && cb.isCancelled()) return false;
        File dest = resolveConflict(new File(destDir, src.getName()));
        if (src.isDirectory()) {
            if (!dest.exists() && !dest.mkdirs()) return false;
            if (cb != null) cb.onProgress(src.getName(), ++counter[0], total);
            File[] children = src.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!copyRecursive(child, dest, cb, counter, total)) return false;
                }
            }
            return true;
        } else {
            if (cb != null) cb.onProgress(src.getName(), ++counter[0], total);
            copySingleFile(src, dest);
            return true;
        }
    }

    public static void copySingleFile(File src, File dest) throws IOException {
        byte[] buf = new byte[32768];
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(src));
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(dest))) {
            int len;
            while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
        }
    }

    public static boolean moveRecursive(File src, File destDir, ProgressCallback cb, int[] counter, int total) throws IOException {
        if (cb != null && cb.isCancelled()) return false;
        File dest = resolveConflict(new File(destDir, src.getName()));
        if (src.renameTo(dest)) {
            if (cb != null) cb.onProgress(src.getName(), ++counter[0], total);
            return true;
        }
        if (copyRecursive(src, destDir, cb, counter, total)) {
            return deleteRecursive(src, null, new int[]{0}, 1);
        }
        return false;
    }

    public static class TrashItem {
        public final String trashName;
        public final String originalPath;
        public final long deletedAt;
        public final File trashFile;

        public TrashItem(String trashName, String originalPath, long deletedAt, File trashFile) {
            this.trashName = trashName;
            this.originalPath = originalPath;
            this.deletedAt = deletedAt;
            this.trashFile = trashFile;
        }
    }

    public static File getTrashDir(Context ctx) {
        File ext = Environment.getExternalStorageDirectory();
        if (ext != null && ext.canWrite()) {
            File dir = new File(ext, ".MFiles_Trash");
            if (dir.exists() || dir.mkdirs()) return dir;
        }
        File dir = new File(ctx.getExternalFilesDir(null), ".MFiles_Trash");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static File getTrashMetaFile(Context ctx) {
        return new File(getTrashDir(ctx), "trash_meta.json");
    }

    public static boolean moveToTrash(Context ctx, File target) {
        if (target == null || !target.exists()) return false;
        File trashDir = getTrashDir(ctx);
        String uniqueName = System.currentTimeMillis() + "_" + target.getName();
        File dest = new File(trashDir, uniqueName);
        boolean moved = target.renameTo(dest);
        if (!moved) {
            try {
                if (target.isDirectory()) {
                    copyDirDirect(target, dest);
                } else {
                    copySingleFile(target, dest);
                }
                if (dest.exists()) {
                    deleteNative(ctx, target, null, new int[]{0}, 1);
                    moved = true;
                }
            } catch (Throwable e) {
                return false;
            }
        }
        if (moved) {
            try {
                org.json.JSONObject meta = loadTrashMeta(ctx);
                org.json.JSONObject entry = new org.json.JSONObject();
                entry.put("orig", target.getAbsolutePath());
                entry.put("time", System.currentTimeMillis());
                meta.put(uniqueName, entry);
                saveTrashMeta(ctx, meta);
            } catch (Throwable ignored) {
            }
            notifyMediaScanner(ctx, target);
        }
        return moved;
    }

    private static void copyDirDirect(File src, File dest) throws IOException {
        if (!dest.exists() && !dest.mkdirs()) throw new IOException("Cannot create dir");
        File[] children = src.listFiles();
        if (children != null) {
            for (File c : children) {
                File d = new File(dest, c.getName());
                if (c.isDirectory()) copyDirDirect(c, d);
                else copySingleFile(c, d);
            }
        }
    }

    public static List<TrashItem> listTrashItems(Context ctx) {
        List<TrashItem> list = new ArrayList<>();
        org.json.JSONObject meta = loadTrashMeta(ctx);
        List<File> dirs = new ArrayList<>();
        dirs.add(getTrashDir(ctx));
        File appTrash = new File(ctx.getExternalFilesDir(null), ".MFiles_Trash");
        if (!dirs.get(0).equals(appTrash) && appTrash.exists()) dirs.add(appTrash);

        for (File trashDir : dirs) {
            File[] files = trashDir.listFiles();
            if (files == null) continue;
            for (File f : files) {
                if ("trash_meta.json".equals(f.getName())) continue;
                org.json.JSONObject entry = meta.optJSONObject(f.getName());
                String orig = entry != null ? entry.optString("orig", "") : "";
                long time = entry != null ? entry.optLong("time", f.lastModified()) : f.lastModified();
                list.add(new TrashItem(f.getName(), orig, time, f));
            }
        }
        Collections.sort(list, (a, b) -> Long.compare(b.deletedAt, a.deletedAt));
        return list;
    }

    public static long getTrashSize(Context ctx) {
        long total = 0;
        for (TrashItem item : listTrashItems(ctx)) {
            total += item.trashFile.isDirectory() ? calculateDirSize(item.trashFile) : item.trashFile.length();
        }
        return total;
    }

    public static boolean restoreFromTrash(Context ctx, TrashItem item) {
        if (item == null || !item.trashFile.exists()) return false;
        File origFile = (item.originalPath != null && !item.originalPath.isEmpty())
                ? new File(item.originalPath)
                : new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                item.trashName.replaceFirst("^\\d+_", ""));
        File parent = origFile.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File dest = resolveConflict(origFile);

        boolean ok = item.trashFile.renameTo(dest);
        if (!ok) {
            try {
                if (item.trashFile.isDirectory()) {
                    copyDirDirect(item.trashFile, dest);
                } else {
                    copySingleFile(item.trashFile, dest);
                }
                if (dest.exists()) {
                    deleteNative(ctx, item.trashFile, null, new int[]{0}, 1);
                    ok = true;
                }
            } catch (Throwable e) {
                return false;
            }
        }
        if (ok) {
            org.json.JSONObject meta = loadTrashMeta(ctx);
            meta.remove(item.trashName);
            saveTrashMeta(ctx, meta);
            notifyMediaScanner(ctx, dest);
        }
        return ok;
    }

    public static void emptyTrash(Context ctx) {
        for (TrashItem item : listTrashItems(ctx)) {
            deleteNative(ctx, item.trashFile, null, new int[]{0}, 1);
        }
        saveTrashMeta(ctx, new org.json.JSONObject());
    }

    private static org.json.JSONObject loadTrashMeta(Context ctx) {
        try {
            File f = getTrashMetaFile(ctx);
            if (!f.exists()) return new org.json.JSONObject();
            byte[] data = new byte[(int) f.length()];
            try (FileInputStream fis = new FileInputStream(f)) {
                int read = fis.read(data);
                if (read > 0) return new org.json.JSONObject(new String(data, 0, read, java.nio.charset.StandardCharsets.UTF_8));
            }
            return new org.json.JSONObject();
        } catch (Throwable e) {
            return new org.json.JSONObject();
        }
    }

    private static void saveTrashMeta(Context ctx, org.json.JSONObject meta) {
        try (FileOutputStream fos = new FileOutputStream(getTrashMetaFile(ctx))) {
            fos.write(meta.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    public static boolean deleteRecursive(File target, ProgressCallback cb, int[] counter, int total) {
        return deleteNative(null, target, cb, counter, total);
    }

    public static boolean deleteNative(Context ctx, File target, ProgressCallback cb, int[] counter, int total) {
        if (cb != null && cb.isCancelled()) return false;
        if (target == null || !target.exists()) return true;

        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File c : children) {
                    if (!deleteNative(ctx, c, cb, counter, total)) return false;
                }
            }
        }
        if (cb != null) cb.onProgress(target.getName(), ++counter[0], total);

        try { target.setWritable(true); } catch (Throwable ignored) {}
        boolean deleted = target.delete();
        if (deleted && ctx != null) {
            try {
                ctx.getContentResolver().delete(
                        MediaStore.Files.getContentUri("external"),
                        MediaStore.MediaColumns.DATA + "=?",
                        new String[]{target.getAbsolutePath()});
            } catch (Exception ignored) {
            }
        }
        return deleted || !target.exists();
    }

    public static void zipFiles(List<File> sources, File destZip, ProgressCallback cb) throws IOException {
        zipFiles(sources, destZip, null, cb);
    }

    public static void zipFiles(List<File> sources, File destZip, String password, ProgressCallback cb) throws IOException {
        int total = sources.size();
        int idx = 0;
        ZipFile zipFile = (password != null && !password.isEmpty())
                ? new ZipFile(destZip, password.toCharArray())
                : new ZipFile(destZip);
        ZipParameters params = new ZipParameters();
        if (password != null && !password.isEmpty()) {
            params.setEncryptFiles(true);
            params.setEncryptionMethod(EncryptionMethod.AES);
        }
        for (File src : sources) {
            if (cb != null && cb.isCancelled()) break;
            if (cb != null) cb.onProgress(src.getName(), ++idx, total);
            if (src.isDirectory()) zipFile.addFolder(src, params);
            else zipFile.addFile(src, params);
        }
    }

    public static boolean isZipEncrypted(File zipFile) {
        try {
            return new ZipFile(zipFile).isEncrypted();
        } catch (Exception e) {
            return false;
        }
    }

    public static void unzipFile(File zipFile, File destDir, ProgressCallback cb) throws IOException {
        unzipFile(zipFile, destDir, null, cb);
    }

    public static void unzipFile(File file, File destDir, String password, ProgressCallback cb) throws IOException {
        if (!destDir.exists()) destDir.mkdirs();
        if (cb != null) cb.onProgress(file.getName(), 1, 2);
        ZipFile zipFile = (password != null && !password.isEmpty())
                ? new ZipFile(file, password.toCharArray())
                : new ZipFile(file);
        zipFile.extractAll(destDir.getAbsolutePath());
        if (cb != null) cb.onProgress("Completed", 2, 2);
    }

    public static String computeHash(File file, String algorithm) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] buf = new byte[32768];
            try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(file))) {
                int len;
                while ((len = bis.read(buf)) > 0) digest.update(buf, 0, len);
            }
            byte[] hash = digest.digest();
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) hex.append(String.format("%02x", b & 0xff));
            return hex.toString();
        } catch (Exception e) {
            return "Unavailable";
        }
    }

    public static void searchRecursive(File dir, String queryLower, boolean showHidden, List<FileItem> results, int maxResults) {
        if (results.size() >= maxResults) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File f : children) {
            if (results.size() >= maxResults) return;
            if (!showHidden && (f.isHidden() || f.getName().startsWith("."))) continue;
            if (f.getName().toLowerCase(Locale.ROOT).contains(queryLower)) {
                results.add(new FileItem(f));
            }
            if (f.isDirectory()) {
                searchRecursive(f, queryLower, showHidden, results, maxResults);
            }
        }
    }

    public static List<FileItem> searchRealTime(Context ctx, File dir, String query, boolean showHidden, int maxResults) {
        List<FileItem> results = new ArrayList<>();
        String qLower = query.trim().toLowerCase(Locale.ROOT);
        if (qLower.isEmpty()) return results;

        boolean hasFullAccess = android.os.Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
        if (hasFullAccess && dir != null && dir.listFiles() != null) {
            searchRecursive(dir, qLower, showHidden, results, maxResults);
        }
        if (results.isEmpty()) {
            try {
                Uri uri = MediaStore.Files.getContentUri("external");
                String[] proj = {MediaStore.MediaColumns.DATA};
                String sel = MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?";
                String[] args = {"%" + query.trim() + "%"};
                try (Cursor c = ctx.getContentResolver().query(uri, proj, sel, args,
                        MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
                    if (c != null) {
                        int idx = c.getColumnIndex(MediaStore.MediaColumns.DATA);
                        while (c.moveToNext() && results.size() < maxResults) {
                            String path = idx >= 0 ? c.getString(idx) : null;
                            if (path == null) continue;
                            File f = new File(path);
                            if (f.exists()) results.add(new FileItem(f));
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return results;
    }
}
