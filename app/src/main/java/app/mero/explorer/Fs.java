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
    /** An archive the app could not open, carrying the sentence the screen should show. */
    public static class ArchiveProblem extends Exception {
        final int messageRes;

        ArchiveProblem(int messageRes, Throwable cause) {
            super(cause == null ? "" : String.valueOf(cause.getMessage()));
            this.messageRes = messageRes;
        }
    }

    /** True for the archive types Extract can open. */
    public static boolean isArchive(String name) {
        String lower = name.toLowerCase(Locale.US);
        return lower.endsWith(".zip") || lower.endsWith(".rar") || lower.endsWith(".7z")
                || lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz")
                || lower.endsWith(".gz");
    }

    /**
     * Extract, whatever the archive is: zip and gzip by the platform's own readers, rar by junrar
     * (BSD), 7z and tar by Apache Commons Compress. A locked or damaged archive comes back as an
     * ArchiveProblem with a sentence to show; it never takes the app down.
     */
    public static int extract(File archive, File destDir, Progress p)
            throws IOException, ArchiveProblem {
        String name = archive.getName().toLowerCase(Locale.US);
        if (name.endsWith(".zip")) {
            return unzip(archive, destDir, p);
        }
        if (name.endsWith(".rar")) {
            return extractRar(archive, destDir, p);
        }
        if (name.endsWith(".7z")) {
            return extractSevenZip(archive, destDir, p);
        }
        if (name.endsWith(".tar.gz") || name.endsWith(".tgz")) {
            return extractTar(archive, destDir, p, true);
        }
        if (name.endsWith(".tar")) {
            return extractTar(archive, destDir, p, false);
        }
        if (name.endsWith(".gz")) {
            return extractGzip(archive, destDir, p);
        }
        throw new ArchiveProblem(R.string.archive_unsupported, null);
    }

    private static File safeTarget(File destDir, String entryName) throws IOException {
        File target = new File(destDir, entryName);
        String root = destDir.getCanonicalPath();
        String canonical = target.getCanonicalPath();
        if (!canonical.equals(root) && !canonical.startsWith(root + File.separator)) {
            throw new IOException("unsafe path in archive: " + entryName);
        }
        return target;
    }

    private static void writeEntry(InputStream in, File target, Progress p, byte[] buffer)
            throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        OutputStream out = null;
        try {
            out = new BufferedOutputStream(new FileOutputStream(target));
            int read;
            while ((read = in.read(buffer)) > 0) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                out.write(buffer, 0, read);
            }
            out.flush();
        } finally {
            closeQuietly(out);
        }
    }

    private static int extractRar(File archive, File destDir, Progress p)
            throws IOException, ArchiveProblem {
        int written = 0;
        byte[] buffer = new byte[64 * 1024];
        com.github.junrar.Archive rar = null;
        try {
            rar = new com.github.junrar.Archive(archive);
            for (com.github.junrar.rarfile.FileHeader header : rar.getFileHeaders()) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                String entryName = header.getFileName();
                if (entryName == null) {
                    continue;
                }
                entryName = entryName.replace('\\', '/');
                File target = safeTarget(destDir, entryName);
                if (header.isDirectory()) {
                    if (!target.exists()) {
                        target.mkdirs();
                    }
                    continue;
                }
                InputStream in = null;
                try {
                    in = rar.getInputStream(header);
                    writeEntry(in, target, p, buffer);
                } finally {
                    closeQuietly(in);
                }
                written++;
                if (p != null) {
                    p.step(target.getName(), written, -1);
                }
            }
        } catch (com.github.junrar.exception.RarException e) {
            throw new ArchiveProblem(R.string.archive_damaged, e);
        } finally {
            if (rar != null) {
                try {
                    rar.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return written;
    }

    private static int extractSevenZip(File archive, File destDir, Progress p)
            throws IOException, ArchiveProblem {
        int written = 0;
        byte[] buffer = new byte[64 * 1024];
        org.apache.commons.compress.archivers.sevenz.SevenZFile sevenZ = null;
        try {
            sevenZ = new org.apache.commons.compress.archivers.sevenz.SevenZFile(archive);
            org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry entry;
            while ((entry = sevenZ.getNextEntry()) != null) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                String entryName = entry.getName();
                if (entryName == null) {
                    continue;
                }
                File target = safeTarget(destDir, entryName.replace('\\', '/'));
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
                    while ((read = sevenZ.read(buffer)) > 0) {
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
        } catch (org.apache.commons.compress.PasswordRequiredException e) {
            throw new ArchiveProblem(R.string.archive_encrypted, e);
        } catch (IOException e) {
            throw new ArchiveProblem(R.string.archive_damaged, e);
        } finally {
            if (sevenZ != null) {
                try {
                    sevenZ.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return written;
    }

    private static int extractTar(File archive, File destDir, Progress p, boolean gzip)
            throws IOException, ArchiveProblem {
        int written = 0;
        byte[] buffer = new byte[64 * 1024];
        InputStream raw = null;
        org.apache.commons.compress.archivers.tar.TarArchiveInputStream tar = null;
        try {
            raw = new BufferedInputStream(new FileInputStream(archive));
            InputStream body = gzip
                    ? new org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream(raw)
                    : raw;
            tar = new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(body);
            org.apache.commons.compress.archivers.tar.TarArchiveEntry entry;
            while ((entry = tar.getNextEntry()) != null) {
                if (p != null && p.cancelled()) {
                    throw new Cancelled();
                }
                String entryName = entry.getName();
                if (entryName == null) {
                    continue;
                }
                File target = safeTarget(destDir, entryName);
                if (entry.isDirectory()) {
                    if (!target.exists()) {
                        target.mkdirs();
                    }
                    continue;
                }
                writeEntry(tar, target, p, buffer);
                written++;
                if (p != null) {
                    p.step(target.getName(), written, -1);
                }
            }
        } catch (IOException e) {
            throw new ArchiveProblem(R.string.archive_damaged, e);
        } finally {
            closeQuietly(tar);
            if (tar == null) {
                closeQuietly(raw);
            }
        }
        return written;
    }

    private static int extractGzip(File archive, File destDir, Progress p)
            throws IOException, ArchiveProblem {
        String name = archive.getName();
        String outName = name.substring(0, Math.max(1, name.length() - 3));
        if (!outName.toLowerCase(Locale.US).endsWith(".tar")) {
            outName = outName;
        }
        InputStream gz = null;
        try {
            gz = new org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream(
                    new BufferedInputStream(new FileInputStream(archive)));
            File target = safeTarget(destDir, outName);
            writeEntry(gz, target, p, new byte[64 * 1024]);
            if (p != null) {
                p.step(target.getName(), 1, -1);
            }
            return 1;
        } catch (IOException e) {
            throw new ArchiveProblem(R.string.archive_damaged, e);
        } finally {
            closeQuietly(gz);
        }
    }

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

    /** Called for every file whose name matches, while the walk is still going. */
    public interface Hit {
        void onHit(File file);
    }

    /**
     * Walks every root given, depth first, and reports each name that contains the query anywhere,
     * ignoring case. Hidden names are skipped unless the setting says otherwise, and a folder that
     * cannot be read is stepped over rather than stopping the walk.
     */
    public static void searchAll(List<File> roots, String query, boolean includeHidden, int limit,
                                 Progress p, Hit hit) {
        String needle = query.toLowerCase(Locale.US);
        ArrayDeque<File> queue = new ArrayDeque<>();
        for (File root : roots) {
            if (root != null && root.exists()) {
                queue.add(root);
            }
        }
        int scanned = 0;
        int found = 0;
        while (!queue.isEmpty() && found < limit) {
            if (p != null && p.cancelled()) {
                throw new Cancelled();
            }
            File dir = queue.removeFirst();
            File[] kids;
            try {
                kids = dir.listFiles();
            } catch (Throwable unreadable) {
                kids = null;
            }
            if (kids == null) {
                continue;
            }
            for (File kid : kids) {
                scanned++;
                String name = kid.getName();
                if (!includeHidden && name.startsWith(".")) {
                    continue;
                }
                if (name.toLowerCase(Locale.US).contains(needle)) {
                    hit.onHit(kid);
                    found++;
                    if (found >= limit) {
                        break;
                    }
                }
                if (kid.isDirectory()) {
                    queue.add(kid);
                }
                if (p != null && scanned % 400 == 0) {
                    p.step(name, scanned, -1);
                }
            }
        }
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
