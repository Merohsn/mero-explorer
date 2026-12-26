package app.mero.explorer;

import android.webkit.MimeTypeMap;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** File work, all of it off the main thread. */
public final class Fs {

    public interface Progress {
        void step(String name, long done, long total);

        boolean cancelled();
    }

    /** Thrown when the user cancels; not an error, so it is never reported as a failure. */
    public static class Cancelled extends RuntimeException {
        public Cancelled() {
            super("cancelled");
        }
    }

    private Fs() {
    }

    public static String mimeOf(File f) {
        if (f != null && f.isDirectory()) {
            return "resource/folder";
        }
        String name = f == null ? "" : f.getName();
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.US) : "";
        switch (ext) {
            case "apk":
                return "application/vnd.android.package-archive";
            case "zip":
                return "application/zip";
            case "rar":
                return "application/x-rar-compressed";
            case "7z":
                return "application/x-7z-compressed";
            case "tar":
                return "application/x-tar";
            case "gz":
                return "application/gzip";
            case "txt":
            case "log":
            case "md":
            case "json":
            case "xml":
                return "text/plain";
            case "pdf":
                return "application/pdf";
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "mp3":
                return "audio/mpeg";
            case "mp4":
                return "video/mp4";
            default:
                break;
        }
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return mime == null ? "application/octet-stream" : mime;
    }

    public static long size(File f) {
        if (f == null) {
            return 0;
        }
        if (f.isFile()) {
            return f.length();
        }
        File[] kids = f.listFiles();
        long total = 0;
        if (kids != null) {
            for (File kid : kids) {
                total += size(kid);
            }
        }
        return total;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double value = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int unit = -1;
        while (value >= 1024 && unit < units.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format(Locale.US, "%.1f %s", value, units[unit]);
    }

    public static boolean deleteRecursive(File f) {
        if (f == null) {
            return false;
        }
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File kid : kids) {
                    if (!deleteRecursive(kid)) {
                        return false;
                    }
                }
            }
        }
        return f.delete();
    }

    public static void copyRecursive(File src, File dst, Progress p) throws IOException {
        if (p != null && p.cancelled()) {
            throw new Cancelled();
        }
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) {
                throw new IOException("could not create " + dst.getAbsolutePath());
            }
            File[] kids = src.listFiles();
            if (kids != null) {
                for (File kid : kids) {
                    copyRecursive(kid, new File(dst, kid.getName()), p);
                }
            }
            return;
        }
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("could not create " + parent.getAbsolutePath());
        }
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new BufferedInputStream(new FileInputStream(src));
            out = new BufferedOutputStream(new FileOutputStream(dst));
            byte[] buffer = new byte[64 * 1024];
            long done = 0;
            int read;
            while ((read = in.read(buffer)) > 0) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                out.write(buffer, 0, read);
                done += read;
                if (p != null) {
                    p.step(src.getName(), done, Math.max(1, src.length()));
                }
            }
            out.flush();
        } finally {
            closeQuietly(in);
            closeQuietly(out);
        }
        dst.setLastModified(src.lastModified());
    }

    public static void moveRecursive(File src, File dst, Progress p) throws IOException {
        if (src.renameTo(dst)) {
            return;
        }
        copyRecursive(src, dst, p);
        if (!deleteRecursive(src)) {
            throw new IOException("copied but could not remove " + src.getAbsolutePath());
        }
    }

    public static void zip(List<File> items, File outFile, Progress p) throws IOException {
        long total = 0;
        for (File f : items) {
            total += Math.max(1, size(f));
        }
        long[] done = {0};
        FileOutputStream stream = null;
        ZipOutputStream zip = null;
        try {
            stream = new FileOutputStream(outFile);
            zip = new ZipOutputStream(new BufferedOutputStream(stream));
            zip.setLevel(Deflater.DEFAULT_COMPRESSION);
            for (File f : items) {
                addToZip(zip, f, f.getName(), p, done, total);
            }
        } finally {
            closeQuietly(zip);
            closeQuietly(stream);
        }
    }

    private static void addToZip(ZipOutputStream zip, File f, String entryName, Progress p, long[] done,
                                 long total) throws IOException {
        if (p != null && p.cancelled()) {
            throw new Cancelled();
        }
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids == null || kids.length == 0) {
                zip.putNextEntry(new ZipEntry(entryName + "/"));
                zip.closeEntry();
                return;
            }
            for (File kid : kids) {
                addToZip(zip, kid, entryName + "/" + kid.getName(), p, done, total);
            }
            return;
        }
        ZipEntry entry = new ZipEntry(entryName);
        entry.setTime(f.lastModified());
        zip.putNextEntry(entry);
        InputStream in = null;
        try {
            in = new BufferedInputStream(new FileInputStream(f));
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                zip.write(buffer, 0, read);
                done[0] += read;
                if (p != null) {
                    p.step(f.getName(), done[0], total);
                }
            }
        } finally {
            closeQuietly(in);
        }
        zip.closeEntry();
    }

    /** Returns the number of entries written. Refuses entries that would escape the folder. */
    public static int unzip(File zipFile, File destDir, Progress p) throws IOException {
        int written = 0;
        ZipInputStream zip = null;
        try {
            zip = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)));
            String root = destDir.getCanonicalPath();
            byte[] buffer = new byte[64 * 1024];
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                File target = new File(destDir, entry.getName());
                String canonical = target.getCanonicalPath();
                if (!canonical.equals(root) && !canonical.startsWith(root + File.separator)) {
                    throw new IOException("unsafe path in archive: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    if (!target.exists()) {
                        target.mkdirs();
                    }
                    continue;
                }
                File parent = target.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                OutputStream out = null;
                try {
                    out = new BufferedOutputStream(new FileOutputStream(target));
                    int read;
                    while ((read = zip.read(buffer)) > 0) {
                        if (p != null && p.cancelled()) {
                            throw new Cancelled();
                        }
                        out.write(buffer, 0, read);
                    }
                    out.flush();
                } finally {
                    closeQuietly(out);
                }
                written++;
                if (p != null) {
                    p.step(target.getName(), written, -1);
                }
            }
        } finally {
            closeQuietly(zip);
        }
        return written;
    }

    public static List<File> search(File root, String query, int limit, Progress p) {
        List<File> found = new ArrayList<>();
        String needle = query.toLowerCase(Locale.US);
        ArrayDeque<File> queue = new ArrayDeque<>();
        queue.add(root);
        int scanned = 0;
        while (!queue.isEmpty() && found.size() < limit) {
            if (p != null && p.cancelled()) {
                throw new Cancelled();
            }
            File dir = queue.removeFirst();
            File[] kids = dir.listFiles();
            if (kids == null) {
                continue;
            }
            for (File kid : kids) {
                scanned++;
                if (kid.getName().toLowerCase(Locale.US).contains(needle)) {
                    found.add(kid);
                }
                if (kid.isDirectory()) {
                    queue.add(kid);
                }
                if (found.size() >= limit) {
                    break;
                }
                if (p != null && scanned % 250 == 0) {
                    p.step(dir.getName(), scanned, -1);
                }
            }
        }
        return found;
    }

    /** A name that does not collide inside {@code dir}. */
    public static File uniqueTarget(File dir, String name) {
        File target = new File(dir, name);
        if (!target.exists()) {
            return target;
        }
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        for (int i = 2; i < 10000; i++) {
            File candidate = new File(dir, base + " (" + i + ")" + ext);
            if (!candidate.exists()) {
                return candidate;
            }
        }
        return new File(dir, base + "-" + System.currentTimeMillis() + ext);
    }

    public static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
            }
        }
    }
}
