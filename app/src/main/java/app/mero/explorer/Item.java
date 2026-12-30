package app.mero.explorer;

import java.io.File;

/** One row in the browser: a real file, or a storage root with a friendly label. */
final class Item {

    final File file;
    final String label;
    final boolean root;

    /**
     * What the file was when the folder was read: whether it is a folder, its size, its date, its
     * name and its extension. They are read once, here, with a single stat call, because the sort
     * compares every row against every other and used to ask the disk again on every comparison.
     * That is what made reading a big folder slow, and refreshing it slower.
     */
    final boolean directory;
    final long size;
    final long modified;
    private final String name;
    private final String extension;

    Item(File file, String label) {
        this.file = file;
        this.label = label;
        this.root = label != null;
        long[] read = new long[3];
        read(file, read);
        this.directory = read[0] == 1;
        this.size = read[1];
        this.modified = read[2];
        this.name = nameOf(file, label);
        this.extension = extensionOf(this.name);
    }

    Item(File file) {
        this(file, null);
    }

    /** A row remembered on disk: the numbers come with it, so nothing is read again. */
    Item(File file, long size, long modified, boolean directory) {
        this.file = file;
        this.label = null;
        this.root = false;
        this.directory = directory;
        this.size = size;
        this.modified = modified;
        this.name = nameOf(file, null);
        this.extension = extensionOf(this.name);
    }

    /** One call for the three numbers. Falls back to the File calls if the stat is refused. */
    private static void read(File file, long[] out) {
        out[0] = 0;
        out[1] = 0;
        out[2] = 0;
        if (file == null) {
            return;
        }
        try {
            android.system.StructStat stat = android.system.Os.stat(file.getAbsolutePath());
            out[0] = android.system.OsConstants.S_ISDIR(stat.st_mode) ? 1 : 0;
            out[1] = out[0] == 1 ? 0 : stat.st_size;
            out[2] = stat.st_mtime * 1000L;
            return;
        } catch (Throwable ignored) {
        }
        try {
            out[0] = file.isDirectory() ? 1 : 0;
            out[1] = out[0] == 1 ? 0 : file.length();
            out[2] = file.lastModified();
        } catch (Throwable ignored) {
        }
    }

    private static String nameOf(File file, String label) {
        if (label != null) {
            return label;
        }
        if (file == null) {
            return "";
        }
        String n = file.getName();
        if (n == null || n.isEmpty()) {
            return file.getAbsolutePath();
        }
        return n;
    }

    private static String extensionOf(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
    }

    boolean isDirectory() {
        return directory;
    }

    long size() {
        return size;
    }

    long modified() {
        return modified;
    }

    String extension() {
        return extension;
    }

    String name() {
        return name;
    }

    String path() {
        return file == null ? "" : file.getAbsolutePath();
    }
}
