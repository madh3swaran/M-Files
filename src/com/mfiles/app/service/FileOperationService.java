package com.mfiles.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import com.mfiles.app.R;
import com.mfiles.app.util.FileIndexCache;
import com.mfiles.app.util.FileUtils;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ForegroundService for Copy, Move, Delete, and Trash operations.
 * Continues running when the user leaves the app and shows live progress in both
 * the Android notification panel and the in-app progress listener.
 */
public class FileOperationService extends Service {
    public static final String CHANNEL_ID = "mfiles_ops";
    public static final int NOTIF_ID = 7001;
    public static final int DONE_NOTIF_ID = 7002;

    public static final String OP_COPY = "copy";
    public static final String OP_MOVE = "move";
    public static final String OP_DELETE = "delete";
    public static final String OP_TRASH = "trash";

    public static final String EXTRA_OP = "op";
    public static final String EXTRA_PATHS = "paths";
    public static final String EXTRA_DEST = "dest";

    public interface LiveListener {
        void onProgress(String op, String fileName, int processed, int total);
        void onFinished(String op, int successCount);
    }

    private static LiveListener liveListener;
    private static volatile boolean isRunning = false;
    private static volatile boolean cancelRequested = false;
    public static volatile boolean appInForeground = true;

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private NotificationManager nm;

    public static void setLiveListener(LiveListener listener) {
        liveListener = listener;
    }

    public static void requestCancel() {
        cancelRequested = true;
    }

    public static boolean isBusy() {
        return isRunning;
    }

    public static void startOperation(Context ctx, String op, List<File> files, String destDir) {
        ArrayList<String> paths = new ArrayList<>();
        for (File f : files) paths.add(f.getAbsolutePath());
        Intent i = new Intent(ctx, FileOperationService.class);
        i.putExtra(EXTRA_OP, op);
        i.putStringArrayListExtra(EXTRA_PATHS, paths);
        if (destDir != null) i.putExtra(EXTRA_DEST, destDir);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "File Operations", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        String op = intent.getStringExtra(EXTRA_OP);
        ArrayList<String> paths = intent.getStringArrayListExtra(EXTRA_PATHS);
        String destPath = intent.getStringExtra(EXTRA_DEST);
        if (op == null || paths == null || paths.isEmpty()) { stopSelf(); return START_NOT_STICKY; }

        cancelRequested = false;
        isRunning = true;
        try {
            startForeground(NOTIF_ID, buildProgressNotif(getOpTitle(op), "Starting...", 0, paths.size()));
        } catch (Throwable ignored) {
        }

        exec.execute(() -> {
            PowerManager.WakeLock wl = null;
            try {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) {
                    wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MFiles::FileOpWakeLock");
                    wl.acquire(10 * 60 * 1000L);
                }
            } catch (Exception ignored) {
            }

            List<File> files = new ArrayList<>();
            for (String p : paths) files.add(new File(p));
            int total = OP_TRASH.equals(op) ? files.size() : FileUtils.countItems(files);
            int[] counter = {0};
            int okCount = 0;

            FileUtils.ProgressCallback cb = new FileUtils.ProgressCallback() {
                @Override
                public void onProgress(String name, int processed, int t) {
                    updateProgress(op, name, processed, t);
                }
                @Override
                public boolean isCancelled() {
                    return cancelRequested;
                }
            };

            try {
                File destDir = destPath != null ? new File(destPath) : null;
                for (File f : files) {
                    if (cancelRequested) break;
                    boolean ok = false;
                    if (OP_COPY.equals(op) && destDir != null) {
                        ok = FileUtils.copyRecursive(f, destDir, cb, counter, total);
                    } else if (OP_MOVE.equals(op) && destDir != null) {
                        ok = FileUtils.moveRecursive(f, destDir, cb, counter, total);
                    } else if (OP_DELETE.equals(op)) {
                        ok = FileUtils.deleteNative(this, f, cb, counter, total);
                    } else if (OP_TRASH.equals(op)) {
                        ok = FileUtils.moveToTrash(this, f);
                        cb.onProgress(f.getName(), ++counter[0], total);
                    }
                    if (ok) okCount++;
                }
                FileIndexCache.invalidate(this);
            } catch (Throwable ignored) {
            } finally {
                if (wl != null && wl.isHeld()) {
                    try { wl.release(); } catch (Throwable ignored) {}
                }
            }

            final int doneCount = okCount;
            isRunning = false;
            main.post(() -> {
                if (liveListener != null) liveListener.onFinished(op, doneCount);
                try {
                    if (!appInForeground) {
                        showDoneNotif(getOpTitle(op) + " Complete", doneCount + " item(s) processed");
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE);
                } catch (Throwable ignored) {
                }
                stopSelf();
            });
        });

        return START_NOT_STICKY;
    }

    private void updateProgress(String op, String fileName, int processed, int total) {
        if (!appInForeground) {
            try {
                if (nm != null) {
                    nm.notify(NOTIF_ID, buildProgressNotif(getOpTitle(op), fileName, processed, total));
                }
            } catch (Throwable ignored) {
            }
        }
        main.post(() -> {
            if (liveListener != null) liveListener.onProgress(op, fileName, processed, total);
        });
    }

    private String getOpTitle(String op) {
        if (OP_COPY.equals(op)) return "Copying";
        if (OP_MOVE.equals(op)) return "Moving";
        if (OP_TRASH.equals(op)) return "Moving to Recycle Bin";
        return "Deleting";
    }

    private Notification buildProgressNotif(String title, String content, int processed, int total) {
        Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.mipmap.ic_launcher)
         .setContentTitle(title + " (" + processed + "/" + Math.max(1, total) + ")")
         .setContentText(content)
         .setOngoing(true)
         .setOnlyAlertOnce(true)
         .setProgress(Math.max(1, total), Math.min(processed, total), false);
        return b.build();
    }

    private void showDoneNotif(String title, String text) {
        if (nm == null) return;
        Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.mipmap.ic_launcher)
         .setContentTitle(title)
         .setContentText(text)
         .setAutoCancel(true);
        nm.notify(DONE_NOTIF_ID, b.build());
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
