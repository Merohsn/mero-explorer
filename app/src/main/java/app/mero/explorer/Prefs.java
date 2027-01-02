package app.mero.explorer;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public final class Prefs {

    private static final String FILE = "mero_explorer";
    private static SharedPreferences prefs;

    private Prefs() {
    }

    static void init(Context context) {
        if (prefs == null) {
            prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
        }
    }

    private static SharedPreferences p(Context context) {
        if (prefs == null) {
            init(context);
        }
        return prefs;
    }

    public static int accentIndex(Context context) {
        int i = p(context).getInt("accent", 0);
        if (i < 0 || i >= Palette.ACCENTS.length) {
            i = 0;
        }
        return i;
    }

    public static void setAccentIndex(Context context, int index) {
        p(context).edit().putInt("accent", index).apply();
    }

    /** The app he told us to always use for a type: a package name, "" for install, null for ours. */
    public static String opener(Context context, String extension) {
        return p(context).getString("opener:" + extension, null);
    }

    public static void setOpener(Context context, String extension, String opener) {
        p(context).edit().putString("opener:" + extension, opener).apply();
    }

    public static boolean amoled(Context context) {
        return p(context).getBoolean("amoled", false);
    }

    public static void setAmoled(Context context, boolean on) {
        p(context).edit().putBoolean("amoled", on).apply();
    }

    /** A folder's own colour, 0 when it keeps the accent. */
    public static int folderColour(Context context, String path) {
        return p(context).getInt("folder:" + path, 0);
    }

    public static void setFolderColour(Context context, String path, int colour) {
        if (colour == 0) {
            p(context).edit().remove("folder:" + path).apply();
        } else {
            p(context).edit().putInt("folder:" + path, colour).apply();
        }
    }

    public static int nightMode(Context context) {
        return p(context).getInt("night", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void setNightMode(Context context, int mode) {
        p(context).edit().putInt("night", mode).apply();
    }

    /** Bookmarks: absolute folder paths, newest first. */
    public static java.util.List<String> bookmarks(Context context) {
        String raw = p(context).getString("bookmarks", "");
        java.util.List<String> out = new java.util.ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String line : raw.split("\n")) {
                if (!line.trim().isEmpty()) {
                    out.add(line);
                }
            }
        }
        return out;
    }

    public static void addBookmark(Context context, String path) {
        java.util.List<String> current = bookmarks(context);
        current.remove(path);
        current.add(0, path);
        StringBuilder builder = new StringBuilder();
        for (String item : current) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(item);
        }
        p(context).edit().putString("bookmarks", builder.toString()).apply();
    }

    public static void removeBookmark(Context context, String path) {
        java.util.List<String> current = bookmarks(context);
        current.remove(path);
        StringBuilder builder = new StringBuilder();
        for (String item : current) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(item);
        }
        p(context).edit().putString("bookmarks", builder.toString()).apply();
    }

    /** Recently opened files: path then a tab then the time, newest first. */
    public static java.util.List<String> recentPaths(Context context) {
        String raw = p(context).getString("recent", "");
        java.util.List<String> out = new java.util.ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String line : raw.split("\n")) {
                int tab = line.indexOf('\t');
                String path = tab > 0 ? line.substring(0, tab) : line;
                if (!path.trim().isEmpty()) {
                    out.add(path);
                }
            }
        }
        return out;
    }

    public static void addRecent(Context context, String path) {
        java.util.List<String> current = recentPaths(context);
        current.remove(path);
        current.add(0, path);
        while (current.size() > 30) {
            current.remove(current.size() - 1);
        }
        StringBuilder builder = new StringBuilder();
        for (String item : current) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(item).append('\t').append(System.currentTimeMillis());
        }
        p(context).edit().putString("recent", builder.toString()).apply();
    }

    /** When the APK list last walked the disk, so a second open can skip the walk. */
    public static void setApkWalkAt(Context context, long value) {
        p(context).edit().putLong("apkWalkAt", value).apply();
    }

    public static long apkWalkAt(Context context) {
        return p(context).getLong("apkWalkAt", 0L);
    }

    /** The timings of the last APK list open, shown in Settings so the numbers are his own. */
    public static void setApkTiming(Context context, String value) {
        p(context).edit().putString("apkTiming", value).apply();
    }

    public static String apkTiming(Context context) {
        return p(context).getString("apkTiming", "");
    }

    /** The last gestures the app received, so a report of "nothing happened" can be checked. */
    public static void setGestureLog(Context context, String value) {
        p(context).edit().putString("gestureLog", value).apply();
    }

    public static String gestureLog(Context context) {
        return p(context).getString("gestureLog", "");
    }

    /** The files waiting to be pasted, and whether the paste moves or copies them. */
    public static void setClipboard(Context context, java.util.List<String> paths, int mode) {
        StringBuilder text = new StringBuilder();
        for (String path : paths) {
            text.append(path).append('\n');
        }
        p(context).edit().putString("clipboard", text.toString())
                .putInt("clipboardMode", mode).apply();
    }

    public static java.util.List<String> clipboard(Context context) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String text = p(context).getString("clipboard", "");
        if (text == null || text.length() == 0) {
            return out;
        }
        for (String line : text.split("\n")) {
            if (line.length() > 0) {
                out.add(line);
            }
        }
        return out;
    }

    /** 0 = nothing waiting, 1 = copy, 2 = move. */
    public static int clipboardMode(Context context) {
        return p(context).getInt("clipboardMode", 0);
    }

    public static void clearClipboard(Context context) {
        p(context).edit().remove("clipboard").remove("clipboardMode").apply();
    }

    /** How things move: 0 = off, 1 = spring, 2 = stack. */
    public static int motionStyle(Context context) {
        return p(context).getInt("motion", 1);
    }

    public static void setMotionStyle(Context context, int style) {
        p(context).edit().putInt("motion", style).apply();
    }

    /** 0 = list, 1 = grid. */
    public static int viewMode(Context context) {
        return p(context).getInt("view", 0);
    }

    public static void setViewMode(Context context, int mode) {
        p(context).edit().putInt("view", mode).apply();
    }

    /**
     * The view a single screen keeps for itself, so Images and Videos can each be a grid or a
     * list without moving the browser or each other. -1 means it has never been set.
     */
    public static int ownViewMode(Context context, String screen) {
        return p(context).getInt("view_" + screen, -1);
    }

    public static void setOwnViewMode(Context context, String screen, int mode) {
        p(context).edit().putInt("view_" + screen, mode).apply();
    }

    /** The view a screen should use: its own if he has ever switched it, else the app's. */
    public static int viewModeFor(Context context, String screen) {
        int own = ownViewMode(context, screen);
        return own >= 0 ? own : viewMode(context);
    }

    public static int sortKey(Context context) {
        return p(context).getInt("sort", Sorter.NAME);
    }

    public static void setSortKey(Context context, int key) {
        p(context).edit().putInt("sort", key).apply();
    }

    public static boolean sortAscending(Context context) {
        return p(context).getBoolean("sortAsc", true);
    }

    public static void setSortAscending(Context context, boolean ascending) {
        p(context).edit().putBoolean("sortAsc", ascending).apply();
    }

    public static boolean thumbnails(Context context) {
        return p(context).getBoolean("thumbnails", true);
    }

    public static void setThumbnails(Context context, boolean show) {
        p(context).edit().putBoolean("thumbnails", show).apply();
    }

    public static boolean inAppViewers(Context context) {
        return p(context).getBoolean("viewers", true);
    }

    public static void setInAppViewers(Context context, boolean enabled) {
        p(context).edit().putBoolean("viewers", enabled).apply();
    }

    public static boolean showHidden(Context context) {
        return p(context).getBoolean("hidden", false);
    }

    public static void setShowHidden(Context context, boolean show) {
        p(context).edit().putBoolean("hidden", show).apply();
    }
}
