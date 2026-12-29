package com.mfiles.app.model;

import android.webkit.MimeTypeMap;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Categorizes files by extension and provides MIME type resolution.
 */
public enum FileCategory {
    FOLDER("Folder", 0xFFF59E0B, 0xFFFEF3C7, 0xFF451A03),
    IMAGE("Images", 0xFFEC4899, 0xFFFCE7F3, 0xFF500724),
    VIDEO("Videos", 0xFF8B5CF6, 0xFFEDE9FE, 0xFF2E1065),
    AUDIO("Audio", 0xFF06B6D4, 0xFFCFFAFE, 0xFF083344),
    DOCUMENT("Documents", 0xFF3B82F6, 0xFFDBEAFE, 0xFF172554),
    ARCHIVE("ZIPs", 0xFFF97316, 0xFFFFEDD5, 0xFF431407),
    APK("Apps", 0xFF10B981, 0xFFD1FAE5, 0xFF022C22),
    CODE("Code & Text", 0xFF6366F1, 0xFFE0E7FF, 0xFF1E1B4B),
    OTHER("Other", 0xFF64748B, 0xFFF1F5F9, 0xFF1E293B);

    public final String label;
    public final int accentColor;
    public final int tintLight;
    public final int tintDark;

    FileCategory(String label, int accentColor, int tintLight, int tintDark) {
        this.label = label;
        this.accentColor = accentColor;
        this.tintLight = tintLight;
        this.tintDark = tintDark;
    }

    private static final Set<String> IMAGE_EXTS = new HashSet<>(Arrays.asList(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "ico", "raw", "dng"
    ));
    private static final Set<String> VIDEO_EXTS = new HashSet<>(Arrays.asList(
            "mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "3gp", "m4v", "ts"
    ));
    private static final Set<String> AUDIO_EXTS = new HashSet<>(Arrays.asList(
            "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr", "mid", "midi"
    ));
    private static final Set<String> DOC_EXTS = new HashSet<>(Arrays.asList(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "epub", "csv"
    ));
    private static final Set<String> ARCHIVE_EXTS = new HashSet<>(Arrays.asList(
            "zip", "zipx", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "zst", "iso"
    ));
    private static final Set<String> CODE_EXTS = new HashSet<>(Arrays.asList(
            "txt", "md", "markdown", "json", "xml", "html", "htm", "css", "js", "ts",
            "java", "c", "cpp", "h", "hpp", "py", "sh", "bash", "zsh", "yaml", "yml",
            "toml", "ini", "conf", "cfg", "properties", "gradle", "sql", "log", "csv", "rs", "go", "dart"
    ));

    public static FileCategory fromExtension(String ext, boolean isDirectory) {
        if (isDirectory) return FOLDER;
        if (ext == null || ext.isEmpty()) return OTHER;
        String lower = ext.toLowerCase(Locale.ROOT);
        if (IMAGE_EXTS.contains(lower)) return IMAGE;
        if (VIDEO_EXTS.contains(lower)) return VIDEO;
        if (AUDIO_EXTS.contains(lower)) return AUDIO;
        if (DOC_EXTS.contains(lower)) return DOCUMENT;
        if (ARCHIVE_EXTS.contains(lower)) return ARCHIVE;
        if ("apk".equals(lower)) return APK;
        if (CODE_EXTS.contains(lower)) return CODE;
        return OTHER;
    }

    public static boolean isEditableText(String ext) {
        if (ext == null || ext.isEmpty()) return false;
        return CODE_EXTS.contains(ext.toLowerCase(Locale.ROOT));
    }

    public static String getMimeType(String ext) {
        if (ext == null || ext.isEmpty()) return "application/octet-stream";
        String lower = ext.toLowerCase(Locale.ROOT);
        if ("apk".equals(lower)) return "application/vnd.android.package-archive";
        if ("md".equals(lower) || "log".equals(lower) || "conf".equals(lower)) return "text/plain";
        if ("json".equals(lower)) return "application/json";
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(lower);
        return mime != null ? mime : "application/octet-stream";
    }
}
