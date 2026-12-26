package app.mero.explorer;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** A real bin: a delete moves the item here, and it can be put back. */
final class Trash {

    private static final String META = "where.txt";

    static final class Entry {
        final File folder;
        final String name;
        final String original;

        Entry(File folder, String name, String original) {
            this.folder = folder;
            this.name = name;
            this.original = original;
        }

        File payload() {
            return new File(folder, name);
        }
    }

    private Trash() {
    }

    static File root(Context context) {
        File base = context.getExternalFilesDir(null);
        if (base == null) {
            base = context.getFilesDir();
        }
        File dir = new File(base, "trash");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    static boolean moveToBin(Context context, File file) {
        try {
            File entry = new File(root(context), System.currentTimeMillis() + "-" + file.getName());
            if (!entry.mkdirs()) {
                return false;
            }
            File target = new File(entry, file.getName());
            boolean moved = file.renameTo(target);
            if (!moved) {
                Fs.copyRecursive(file, target, null);
                moved = Fs.deleteRecursive(file);
            }
            if (!moved) {
                Fs.deleteRecursive(entry);
                return false;
            }
            writeMeta(entry, file.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void writeMeta(File entry, String original) {
        Writer writer = null;
        try {
            writer = new FileWriter(new File(entry, META));
            writer.write(original);
        } catch (Throwable ignored) {
        } finally {
            Fs.closeQuietly(writer);
        }
    }

    private static String readMeta(File entry) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(new File(entry, META)));
            String line = reader.readLine();
            return line == null ? "" : line.trim();
        } catch (Throwable t) {
            return "";
        } finally {
            Fs.closeQuietly(reader);
        }
    }

    static List<Entry> list(Context context) {
        List<Entry> out = new ArrayList<>();
        File[] folders = root(context).listFiles();
        if (folders == null) {
            return out;
        }
        Arrays.sort(folders, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return b.getName().compareTo(a.getName());
            }
        });
        for (File folder : folders) {
            if (!folder.isDirectory()) {
                continue;
            }
            String raw = folder.getName();
            int dash = raw.indexOf('-');
            String name = dash > 0 ? raw.substring(dash + 1) : raw;
            String original = readMeta(folder);
            if (original.isEmpty()) {
                original = name;
            }
            out.add(new Entry(folder, name, original));
        }
        return out;
    }

    static boolean restore(Entry entry) {
        try {
            File original = new File(entry.original);
            File parent = original.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            File target = original;
            if (target.exists() && parent != null) {
                target = Fs.uniqueTarget(parent, entry.name);
            }
            File source = entry.payload();
            boolean ok = source.renameTo(target);
            if (!ok) {
                Fs.copyRecursive(source, target, null);
                ok = true;
            }
            if (ok) {
                Fs.deleteRecursive(entry.folder);
            }
            return ok;
        } catch (Throwable t) {
            return false;
        }
    }

    static void deleteForGood(Entry entry) {
        Fs.deleteRecursive(entry.folder);
    }

    static void clear(Context context) {
        File[] folders = root(context).listFiles();
        if (folders == null) {
            return;
        }
        for (File folder : folders) {
            Fs.deleteRecursive(folder);
        }
    }
}
