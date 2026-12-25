package com.mfiles.app.util;

import com.mfiles.app.model.FileCategory;
import com.mfiles.app.model.FileItem;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Multi-core parallel ForkJoin file scanner compatible with Android 7 (API 24) through Android 17.
 */
public class FastFileScanner {

    private static final ForkJoinPool SCAN_POOL = new ForkJoinPool(
            Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())));

    public static Map<FileCategory, FileUtils.CategoryStat> scanStatsParallel(File rootDir, boolean showHidden) {
        Map<FileCategory, AtomicInteger> counts = new ConcurrentHashMap<>();
        Map<FileCategory, AtomicLong> sizes = new ConcurrentHashMap<>();
        for (FileCategory c : FileCategory.values()) {
            counts.put(c, new AtomicInteger(0));
            sizes.put(c, new AtomicLong(0L));
        }

        if (rootDir != null && rootDir.exists()) {
            SCAN_POOL.invoke(new StatsTask(rootDir, showHidden, counts, sizes, 0));
        }

        Map<FileCategory, FileUtils.CategoryStat> out = new EnumMap<>(FileCategory.class);
        for (FileCategory c : FileCategory.values()) {
            FileUtils.CategoryStat st = new FileUtils.CategoryStat();
            st.count = counts.get(c).get();
            st.size = sizes.get(c).get();
            out.put(c, st);
        }
        return out;
    }

    public static List<FileItem> collectCategoryParallel(File rootDir, FileCategory target, boolean showHidden, int maxResults) {
        List<FileItem> results = Collections.synchronizedList(new ArrayList<>());
        if (rootDir != null && rootDir.exists()) {
            SCAN_POOL.invoke(new CollectTask(rootDir, target, showHidden, results, maxResults, 0));
        }
        return new ArrayList<>(results);
    }

    private static boolean isRestricted(File f) {
        String s = f.getAbsolutePath();
        return s.endsWith("/Android/data") || s.endsWith("/Android/obb");
    }

    private static class StatsTask extends RecursiveAction {
        private final File dir;
        private final boolean showHidden;
        private final Map<FileCategory, AtomicInteger> counts;
        private final Map<FileCategory, AtomicLong> sizes;
        private final int depth;

        StatsTask(File dir, boolean showHidden, Map<FileCategory, AtomicInteger> counts,
                  Map<FileCategory, AtomicLong> sizes, int depth) {
            this.dir = dir;
            this.showHidden = showHidden;
            this.counts = counts;
            this.sizes = sizes;
            this.depth = depth;
        }

        @Override
        protected void compute() {
            if (depth > 16 || isRestricted(dir)) return;
            File[] children = dir.listFiles();
            if (children == null) return;
            List<StatsTask> subTasks = new ArrayList<>();
            for (File entry : children) {
                String name = entry.getName();
                if (!showHidden && name.startsWith(".")) continue;
                if (entry.isDirectory()) {
                    subTasks.add(new StatsTask(entry, showHidden, counts, sizes, depth + 1));
                } else {
                    int dot = name.lastIndexOf('.');
                    String ext = (dot > 0 && dot < name.length() - 1) ? name.substring(dot + 1) : "";
                    FileCategory cat = FileCategory.fromExtension(ext, false);
                    counts.get(cat).incrementAndGet();
                    sizes.get(cat).addAndGet(entry.length());
                }
            }
            if (!subTasks.isEmpty()) invokeAll(subTasks);
        }
    }

    private static class CollectTask extends RecursiveAction {
        private final File dir;
        private final FileCategory target;
        private final boolean showHidden;
        private final List<FileItem> results;
        private final int maxResults;
        private final int depth;

        CollectTask(File dir, FileCategory target, boolean showHidden,
                    List<FileItem> results, int maxResults, int depth) {
            this.dir = dir;
            this.target = target;
            this.showHidden = showHidden;
            this.results = results;
            this.maxResults = maxResults;
            this.depth = depth;
        }

        @Override
        protected void compute() {
            if (depth > 16 || results.size() >= maxResults || isRestricted(dir)) return;
            File[] children = dir.listFiles();
            if (children == null) return;
            List<CollectTask> subTasks = new ArrayList<>();
            for (File entry : children) {
                if (results.size() >= maxResults) break;
                String name = entry.getName();
                if (!showHidden && name.startsWith(".")) continue;
                if (entry.isDirectory()) {
                    subTasks.add(new CollectTask(entry, target, showHidden, results, maxResults, depth + 1));
                } else {
                    int dot = name.lastIndexOf('.');
                    String ext = (dot > 0 && dot < name.length() - 1) ? name.substring(dot + 1) : "";
                    if (FileCategory.fromExtension(ext, false) == target) {
                        results.add(new FileItem(entry));
                    }
                }
            }
            if (!subTasks.isEmpty() && results.size() < maxResults) invokeAll(subTasks);
        }
    }
}
