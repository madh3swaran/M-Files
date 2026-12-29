package com.mfiles.app.model;

import java.io.File;
import java.util.Locale;

/**
 * Metadata wrapper for a file or directory entry.
 */
public class FileItem {
    public final File file;
    public final String name;
    public final String path;
    public final boolean isDirectory;
    public final boolean isHidden;
    public final long size;
    public final long lastModified;
    public final int childCount;
    public final String extension;
    public final FileCategory category;
    public final String mimeType;
    public final String permissions;

    public FileItem(File file) {
        this.file = file;
        this.name = file.getName().isEmpty() ? file.getAbsolutePath() : file.getName();
        this.path = file.getAbsolutePath();
        this.isDirectory = file.isDirectory();
        this.isHidden = file.isHidden() || this.name.startsWith(".");
        this.lastModified = file.lastModified();

        if (this.isDirectory) {
            this.extension = "";
            this.size = 0L;
            String[] children = file.list();
            this.childCount = children != null ? children.length : 0;
        } else {
            int dot = this.name.lastIndexOf('.');
            this.extension = (dot > 0 && dot < this.name.length() - 1)
                    ? this.name.substring(dot + 1).toLowerCase(Locale.ROOT)
                    : "";
            this.size = file.length();
            this.childCount = 0;
        }

        this.category = FileCategory.fromExtension(this.extension, this.isDirectory);
        this.mimeType = this.isDirectory ? "resource/folder" : FileCategory.getMimeType(this.extension);

        StringBuilder perms = new StringBuilder(3);
        perms.append(file.canRead() ? 'r' : '-');
        perms.append(file.canWrite() ? 'w' : '-');
        perms.append(file.canExecute() ? 'x' : '-');
        this.permissions = perms.toString();
    }

    /**
     * Fast constructor populated from native C fstatat() results with zero extra syscalls.
     */
    public FileItem(File file, boolean isDirectory, long size, long lastModified) {
        this.file = file;
        this.name = file.getName().isEmpty() ? file.getAbsolutePath() : file.getName();
        this.path = file.getAbsolutePath();
        this.isDirectory = isDirectory;
        this.isHidden = this.name.startsWith(".");
        this.lastModified = lastModified;
        this.childCount = 0;

        if (isDirectory) {
            this.extension = "";
            this.size = 0L;
        } else {
            int dot = this.name.lastIndexOf('.');
            this.extension = (dot > 0 && dot < this.name.length() - 1)
                    ? this.name.substring(dot + 1).toLowerCase(Locale.ROOT)
                    : "";
            this.size = size;
        }
        this.category = FileCategory.fromExtension(this.extension, isDirectory);
        this.mimeType = isDirectory ? "resource/folder" : FileCategory.getMimeType(this.extension);
        this.permissions = "rw-";
    }
}
