#define _GNU_SOURCE
#include <jni.h>
#include <dirent.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <strings.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <unistd.h>

/*
 * Fast native C99 file scanner for M Files (Android ARM64 / API 24+).
 * Uses opendir / readdir / fstatat(AT_SYMLINK_NOFOLLOW) and packs results into
 * a single NUL-delimited UTF-8 byte[] buffer for zero per-file JNI overhead.
 */

enum {
    CAT_FOLDER   = 0,
    CAT_IMAGE    = 1,
    CAT_VIDEO    = 2,
    CAT_AUDIO    = 3,
    CAT_DOCUMENT = 4,
    CAT_ARCHIVE  = 5,
    CAT_APK      = 6,
    CAT_CODE     = 7,
    CAT_OTHER    = 8,
    CAT_COUNT    = 9
};

static int in_list(const char *ext, const char *const *list) {
    for (int i = 0; list[i] != NULL; i++) {
        if (strcasecmp(ext, list[i]) == 0) return 1;
    }
    return 0;
}

static int classify_name(const char *name) {
    const char *dot = strrchr(name, '.');
    if (!dot || dot == name || dot[1] == '\0') return CAT_OTHER;
    const char *ext = dot + 1;

    static const char *const img[] = {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "ico", "raw", "dng", NULL
    };
    static const char *const vid[] = {
        "mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "3gp", "m4v", "ts", NULL
    };
    static const char *const aud[] = {
        "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr", "mid", "midi", NULL
    };
    static const char *const doc[] = {
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "epub", "csv", NULL
    };
    static const char *const arc[] = {
        "zip", "zipx", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "zst", "iso", NULL
    };
    static const char *const code[] = {
        "txt", "md", "markdown", "json", "xml", "html", "htm", "css", "js", "ts",
        "java", "c", "cpp", "h", "hpp", "py", "sh", "bash", "zsh", "yaml", "yml",
        "toml", "ini", "conf", "cfg", "properties", "gradle", "sql", "log", "rs", "go", "dart", NULL
    };

    if (in_list(ext, img))  return CAT_IMAGE;
    if (in_list(ext, vid))  return CAT_VIDEO;
    if (in_list(ext, aud))  return CAT_AUDIO;
    if (in_list(ext, doc))  return CAT_DOCUMENT;
    if (in_list(ext, arc))  return CAT_ARCHIVE;
    if (strcasecmp(ext, "apk") == 0) return CAT_APK;
    if (in_list(ext, code)) return CAT_CODE;
    return CAT_OTHER;
}

static int is_restricted_dir(const char *path) {
    size_t len = strlen(path);
    if (len >= 13 && strcmp(path + len - 13, "/Android/data") == 0) return 1;
    if (len >= 12 && strcmp(path + len - 12, "/Android/obb") == 0) return 1;
    return 0;
}

typedef struct {
    char *path;
    int depth;
} DirNode;

typedef struct {
    DirNode *items;
    size_t count;
    size_t cap;
} DirStack;

static void stack_push(DirStack *s, const char *path, int depth) {
    if (s->count >= s->cap) {
        size_t ncap = s->cap == 0 ? 128 : s->cap * 2;
        DirNode *nitems = (DirNode *)realloc(s->items, ncap * sizeof(DirNode));
        if (!nitems) return;
        s->items = nitems;
        s->cap = ncap;
    }
    s->items[s->count].path = strdup(path);
    s->items[s->count].depth = depth;
    if (s->items[s->count].path) s->count++;
}

static void stack_free(DirStack *s) {
    for (size_t i = 0; i < s->count; i++) free(s->items[i].path);
    free(s->items);
}

typedef struct {
    char *data;
    size_t len;
    size_t cap;
} ByteBuf;

static int buf_append_record(ByteBuf *b, const char *rec, size_t rlen) {
    size_t needed = b->len + rlen + 1;
    if (needed > b->cap) {
        size_t ncap = b->cap == 0 ? 8192 : b->cap * 2;
        while (ncap < needed) ncap *= 2;
        char *ndata = (char *)realloc(b->data, ncap);
        if (!ndata) return 0;
        b->data = ndata;
        b->cap = ncap;
    }
    memcpy(b->data + b->len, rec, rlen);
    b->data[b->len + rlen] = '\0';
    b->len += rlen + 1;
    return 1;
}

static jbyteArray buf_to_jbytearray(JNIEnv *env, ByteBuf *b) {
    jbyteArray arr = (*env)->NewByteArray(env, (jsize)b->len);
    if (arr != NULL && b->len > 0) {
        (*env)->SetByteArrayRegion(env, arr, 0, (jsize)b->len, (const jbyte *)b->data);
    }
    free(b->data);
    return arr;
}

JNIEXPORT jlongArray JNICALL
Java_com_mfiles_app_util_NativeScanner_nativeScanStats(
        JNIEnv *env, jclass cls, jstring jRootPath, jboolean showHidden) {
    (void)cls;
    jlong stats[CAT_COUNT * 2];
    memset(stats, 0, sizeof(stats));

    if (jRootPath != NULL) {
        const char *root = (*env)->GetStringUTFChars(env, jRootPath, NULL);
        if (root != NULL) {
            DirStack stack = {0};
            stack_push(&stack, root, 0);
            (*env)->ReleaseStringUTFChars(env, jRootPath, root);

            char childPath[4096];
            while (stack.count > 0) {
                DirNode cur = stack.items[--stack.count];
                if (cur.depth <= 16 && !is_restricted_dir(cur.path)) {
                    DIR *d = opendir(cur.path);
                    if (d != NULL) {
                        int dfd = dirfd(d);
                        struct dirent *ent;
                        while ((ent = readdir(d)) != NULL) {
                            const char *name = ent->d_name;
                            if (name[0] == '.' && (name[1] == '\0' || (name[1] == '.' && name[2] == '\0'))) continue;
                            if (!showHidden && name[0] == '.') continue;

                            struct stat st;
                            if (fstatat(dfd, name, &st, AT_SYMLINK_NOFOLLOW) != 0) continue;
                            if (S_ISDIR(st.st_mode)) {
                                if (cur.depth < 16) {
                                    snprintf(childPath, sizeof(childPath), "%s/%s", cur.path, name);
                                    stack_push(&stack, childPath, cur.depth + 1);
                                }
                            } else if (S_ISREG(st.st_mode)) {
                                int cat = classify_name(name);
                                stats[cat * 2] += 1;
                                stats[cat * 2 + 1] += (jlong)st.st_size;
                            }
                        }
                        closedir(d);
                    }
                }
                free(cur.path);
            }
            stack_free(&stack);
        }
    }

    jlongArray out = (*env)->NewLongArray(env, CAT_COUNT * 2);
    if (out != NULL) {
        (*env)->SetLongArrayRegion(env, out, 0, CAT_COUNT * 2, stats);
    }
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_com_mfiles_app_util_NativeScanner_nativeListDir(
        JNIEnv *env, jclass cls, jstring jDirPath, jboolean showHidden) {
    (void)cls;
    if (jDirPath == NULL) return NULL;
    const char *dirPath = (*env)->GetStringUTFChars(env, jDirPath, NULL);
    if (dirPath == NULL) return NULL;

    DIR *d = opendir(dirPath);
    (*env)->ReleaseStringUTFChars(env, jDirPath, dirPath);
    if (d == NULL) return NULL;

    int dfd = dirfd(d);
    ByteBuf buf = {0};
    struct dirent *ent;
    char line[4352];
    while ((ent = readdir(d)) != NULL) {
        const char *name = ent->d_name;
        if (name[0] == '.' && (name[1] == '\0' || (name[1] == '.' && name[2] == '\0'))) continue;
        if (!showHidden && name[0] == '.') continue;

        struct stat st;
        int isDir = 0;
        long long sz = 0;
        long long mtimeMs = 0;
        if (fstatat(dfd, name, &st, 0) == 0) {
            isDir = S_ISDIR(st.st_mode) ? 1 : 0;
            sz = isDir ? 0LL : (long long)st.st_size;
            mtimeMs = (long long)st.st_mtime * 1000LL + (long long)(st.st_mtim.tv_nsec / 1000000L);
        } else {
            isDir = (ent->d_type == DT_DIR) ? 1 : 0;
        }
        int n = snprintf(line, sizeof(line), "%d|%lld|%lld|%s", isDir, sz, mtimeMs, name);
        if (n > 0 && (size_t)n < sizeof(line)) {
            if (!buf_append_record(&buf, line, (size_t)n)) break;
        }
    }
    closedir(d);
    return buf_to_jbytearray(env, &buf);
}

static jbyteArray collect_matching(JNIEnv *env, jstring jRootPath, int targetCat,
                                   jlong minBytes, jboolean showHidden, jint maxResults) {
    if (jRootPath == NULL || maxResults <= 0) return NULL;
    const char *root = (*env)->GetStringUTFChars(env, jRootPath, NULL);
    if (root == NULL) return NULL;

    DirStack stack = {0};
    stack_push(&stack, root, 0);
    (*env)->ReleaseStringUTFChars(env, jRootPath, root);

    ByteBuf buf = {0};
    jint count = 0;
    char childPath[4096];
    char line[4352];
    while (stack.count > 0 && count < maxResults) {
        DirNode cur = stack.items[--stack.count];
        if (cur.depth <= 16 && !is_restricted_dir(cur.path)) {
            DIR *d = opendir(cur.path);
            if (d != NULL) {
                int dfd = dirfd(d);
                struct dirent *ent;
                while ((ent = readdir(d)) != NULL && count < maxResults) {
                    const char *name = ent->d_name;
                    if (name[0] == '.' && (name[1] == '\0' || (name[1] == '.' && name[2] == '\0'))) continue;
                    if (!showHidden && name[0] == '.') continue;

                    struct stat st;
                    if (fstatat(dfd, name, &st, AT_SYMLINK_NOFOLLOW) != 0) continue;
                    snprintf(childPath, sizeof(childPath), "%s/%s", cur.path, name);
                    if (S_ISDIR(st.st_mode)) {
                        if (cur.depth < 16) stack_push(&stack, childPath, cur.depth + 1);
                    } else if (S_ISREG(st.st_mode)) {
                        if (minBytes > 0 && (jlong)st.st_size < minBytes) continue;
                        if (targetCat >= 0 && classify_name(name) != targetCat) continue;
                        long long mtimeMs = (long long)st.st_mtime * 1000LL + (long long)(st.st_mtim.tv_nsec / 1000000L);
                        int n = snprintf(line, sizeof(line), "%lld|%lld|%s", (long long)st.st_size, mtimeMs, childPath);
                        if (n > 0 && (size_t)n < sizeof(line)) {
                            if (buf_append_record(&buf, line, (size_t)n)) count++;
                        }
                    }
                }
                closedir(d);
            }
        }
        free(cur.path);
    }
    stack_free(&stack);
    return buf_to_jbytearray(env, &buf);
}

JNIEXPORT jbyteArray JNICALL
Java_com_mfiles_app_util_NativeScanner_nativeCollectCategory(
        JNIEnv *env, jclass cls, jstring jRootPath, jint catOrdinal,
        jboolean showHidden, jint maxResults) {
    (void)cls;
    return collect_matching(env, jRootPath, catOrdinal, 0, showHidden, maxResults);
}

JNIEXPORT jbyteArray JNICALL
Java_com_mfiles_app_util_NativeScanner_nativeScanLargeFiles(
        JNIEnv *env, jclass cls, jstring jRootPath, jlong minBytes, jint maxResults) {
    (void)cls;
    return collect_matching(env, jRootPath, -1, minBytes, JNI_FALSE, maxResults);
}
