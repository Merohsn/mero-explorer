package app.mero.explorer;

import android.content.Context;
import android.database.Cursor;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Where the home-screen categories get their contents. Nothing here is invented. */
final class Index {

    static final int IMAGES = 0;
    static final int VIDEOS = 1;
    static final int AUDIO = 2;
    static final int ARCHIVES = 3;
    static final int DOCUMENTS = 4;
    static final int APKS = 5;
    static final int RECENT = 6;
    static final int CLEAN = 7;

    private static final int RESULT_LIMIT = 1500;
    private static final int VISIT_LIMIT = 60000;

    private Index() {
    }

    static List<File> load(Context context, int kind, Fs.Progress progress) {
        switch (kind) {
            case IMAGES:
                return media(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            case VIDEOS:
                return media(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
            case AUDIO:
                return media(context, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
            case ARCHIVES:
                return scan(context, ARCHIVES, progress);
            case DOCUMENTS:
                return scan(context, DOCUMENTS, progress);
            case APKS:
                return scan(context, APKS, progress);
            case RECENT:
                return recent(context);
            case CLEAN:
                return emptyFolders(context, progress);
            default:
                return new ArrayList<>();
        }
    }

    /** The phone's own media index, so a category opens at once instead of walking the disk. */
    private static List<File> media(Context context, android.net.Uri uri) {
        List<File> out = new ArrayList<>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(uri,
                    new String[]{MediaStore.MediaColumns.DATA}, null, null,
                    MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
            if (cursor != null) {
                int column = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
                while (cursor.moveToNext() && out.size() < RESULT_LIMIT) {
                    String path = column >= 0 ? cursor.getString(column) : null;
                    if (path == null || path.isEmpty()) {
                        continue;
                    }
                    File file = new File(path);
                    if (file.exists() && file.isFile()) {
                        out.add(file);
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    private static boolean matches(int kind, String name) {
        String lower = name.toLowerCase(Locale.US);
        switch (kind) {
            case ARCHIVES:
                return lower.endsWith(".zip") || lower.endsWith(".rar") || lower.endsWith(".7z")
                        || lower.endsWith(".tar") || lower.endsWith(".gz") || lower.endsWith(".bz2");
            case DOCUMENTS:
                return lower.endsWith(".pdf") || lower.endsWith(".doc") || lower.endsWith(".docx")
                        || lower.endsWith(".xls") || lower.endsWith(".xlsx") || lower.endsWith(".ppt")
                        || lower.endsWith(".pptx") || lower.endsWith(".txt") || lower.endsWith(".rtf")
                        || lower.endsWith(".epub") || lower.endsWith(".csv");
            case APKS:
                return lower.endsWith(".apk") || lower.endsWith(".apks") || lower.endsWith(".xapk");
            default:
                return false;
        }
    }

    /** Called for each file the walk finds, so the list can fill in while the walk is running. */
    interface Sink {
        void found(File file);
    }

    /** The disk walk for APKs, reporting each file as it is found. */
    static List<File> scanApks(Context context, Fs.Progress progress, Sink sink) {
        return scan(context, APKS, progress, sink);
    }

    private static List<File> scan(Context context, int kind, Fs.Progress progress) {
        return scan(context, kind, progress, null);
    }

    /**
     * The phone's own index of every APK it knows about, which answers in milliseconds instead of
     * walking the disk. This is what puts the APK list on screen; the walk only fills in behind it.
     */
    static List<File> apksFromMedia(Context context) {
        List<File> out = new ArrayList<>();
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    MediaStore.Files.getContentUri("external"),
                    new String[]{MediaStore.Files.FileColumns.DATA},
                    MediaStore.Files.FileColumns.DISPLAY_NAME + " LIKE ? OR "
                            + MediaStore.Files.FileColumns.DISPLAY_NAME + " LIKE ? OR "
                            + MediaStore.Files.FileColumns.DISPLAY_NAME + " LIKE ?",
                    new String[]{"%.apk", "%.apks", "%.xapk"},
                    MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC");
            if (cursor != null) {
                int column = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA);
                while (cursor.moveToNext() && out.size() < RESULT_LIMIT) {
                    String path = column >= 0 ? cursor.getString(column) : null;
                    if (path == null || path.isEmpty()) {
                        continue;
                    }
                    File file = new File(path);
                    if (file.isFile()) {
                        out.add(file);
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    private static List<File> scan(Context context, int kind, Fs.Progress progress, Sink sink) {
        List<File> out = new ArrayList<>();
        List<File> roots = new ArrayList<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null) {
            roots.add(primary);
        }
        File[] external = context.getExternalFilesDirs(null);
        for (int i = 1; i < external.length; i++) {
            if (external[i] == null) {
                continue;
            }
            String path = external[i].getAbsolutePath();
            int cut = path.indexOf("/Android/");
            if (cut > 0) {
                roots.add(new File(path.substring(0, cut)));
            }
        }

        ArrayDeque<File> queue = new ArrayDeque<>(roots);
        int visited = 0;
        while (!queue.isEmpty() && out.size() < RESULT_LIMIT && visited < VISIT_LIMIT) {
            if (progress != null && progress.cancelled()) {
                throw new Fs.Cancelled();
            }
            File dir = queue.removeFirst();
            File[] children = dir.listFiles();
            if (children == null) {
                continue;
            }
            for (File child : children) {
                visited++;
                String name = child.getName();
                if (name.startsWith(".")) {
                    continue;
                }
                if (child.isDirectory()) {
                    // Android's own app folders cannot be read without root, and walking them is
                    // most of the cost of the scan on a phone full of apps.
                    if (kind == APKS && name.equals("Android")) {
                        continue;
                    }
                    queue.add(child);
                } else if (matches(kind, name)) {
                    out.add(child);
                    if (sink != null) {
                        sink.found(child);
                    }
                }
                if (out.size() >= RESULT_LIMIT || visited >= VISIT_LIMIT) {
                    break;
                }
            }
            if (progress != null && visited % 2000 < children.length) {
                progress.step(dir.getName(), visited, VISIT_LIMIT);
            }
        }
        sortByModified(out);
        return out;
    }

    private static List<File> recent(Context context) {
        List<File> out = new ArrayList<>();
        for (String path : Prefs.recentPaths(context)) {
            File file = new File(path);
            if (file.exists()) {
                out.add(file);
            }
        }
        return out;
    }

    private static List<File> emptyFolders(Context context, Fs.Progress progress) {
        List<File> out = new ArrayList<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary == null) {
            return out;
        }
        ArrayDeque<File> queue = new ArrayDeque<>();
        queue.add(primary);
        int visited = 0;
        while (!queue.isEmpty() && out.size() < 300 && visited < VISIT_LIMIT) {
            if (progress != null && progress.cancelled()) {
                throw new Fs.Cancelled();
            }
            File dir = queue.removeFirst();
            File[] children = dir.listFiles();
            if (children == null) {
                continue;
            }
            visited++;
            int realChildren = 0;
            for (File child : children) {
                String name = child.getName();
                if (name.startsWith(".") || name.equals("Android")) {
                    continue;
                }
                realChildren++;
                if (child.isDirectory()) {
                    queue.add(child);
                }
            }
            if (realChildren == 0 && !dir.equals(primary)) {
                out.add(dir);
            }
        }
        return out;
    }

    private static void sortByModified(List<File> files) {
        Collections.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
    }
}
