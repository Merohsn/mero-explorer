package app.mero.explorer;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What an APK on disk actually is, and how it compares with what is installed. */
final class Apk {

    static final int INSTALLED = 0;
    static final int NOT_INSTALLED = 1;
    static final int OLDER = 2;
    static final int NEWER = 3;
    /** Nothing inside the file has been read yet. */
    static final int UNKNOWN = -1;

    private static final String CACHE_FILE = "apk-index.tsv";
    private static final int CACHE_LIMIT = 1200;

    final File file;
    String packageName;
    long versionCode = -1;
    String label;
    Bitmap icon;
    int state = UNKNOWN;
    /** False until the package inside the file has actually been read. */
    volatile boolean resolved;
    /** True while a read of this file is under way, so two threads never open it twice. */
    boolean reading;

    private Apk(File file) {
        this.file = file;
        this.label = file.getName();
    }

    /** A row that can be drawn at once: the file's own name and nothing read from inside it. */
    static Apk pending(File file) {
        return new Apk(file);
    }

    private Apk(File file, String packageName, long versionCode, String label, int state) {
        this.file = file;
        this.packageName = packageName;
        this.versionCode = versionCode;
        this.label = label;
        this.state = state;
        this.resolved = true;
    }

    /** Reads the package inside the file once: its name, version, state and icon. */
    void resolve(Context context) {
        if (resolved) {
            return;
        }
        try {
            PackageManager manager = context.getPackageManager();
            try {
                PackageInfo archive = manager.getPackageArchiveInfo(file.getAbsolutePath(), 0);
                if (archive != null) {
                    packageName = archive.packageName;
                    versionCode = archive.getLongVersionCode();
                    ApplicationInfo info = archive.applicationInfo;
                    if (info != null) {
                        info.sourceDir = file.getAbsolutePath();
                        info.publicSourceDir = file.getAbsolutePath();
                        try {
                            CharSequence loaded = info.loadLabel(manager);
                            if (loaded != null && loaded.length() > 0) {
                                label = loaded.toString();
                            }
                        } catch (Throwable ignored) {
                        }
                        Bitmap drawn = ApkIcon.fromArchive(context, file, info);
                        if (drawn != null) {
                            icon = drawn;
                            ApkIcon.writeDisk(context, ApkIcon.key(file) + "@" + ApkIcon.PX, drawn);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            if (label == null || label.length() == 0) {
                label = file.getName();
            }
            state = stateFor(context, packageName, versionCode);
            resolved = true;
        } finally {
            reading = false;
        }
    }

    /** Compares one APK with the same package on the phone, right now. */
    static int stateFor(Context context, String packageName, long versionCode) {
        if (packageName == null || packageName.isEmpty()) {
            return NOT_INSTALLED;
        }
        try {
            PackageInfo installed = context.getPackageManager().getPackageInfo(packageName, 0);
            long installedCode = installed.getLongVersionCode();
            if (installedCode == versionCode) {
                return INSTALLED;
            }
            return versionCode > installedCode ? NEWER : OLDER;
        } catch (Throwable notInstalled) {
            return NOT_INSTALLED;
        }
    }

    static int labelFor(int state) {
        switch (state) {
            case INSTALLED:
                return R.string.apk_installed;
            case OLDER:
                return R.string.apk_older;
            case NEWER:
                return R.string.apk_newer;
            case NOT_INSTALLED:
                return R.string.apk_not_installed;
            default:
                return 0;
        }
    }

    static int colourFor(int state) {
        switch (state) {
            case INSTALLED:
                return 0xFF2E9E5B;
            case OLDER:
                return 0xFFFF8F00;
            case NEWER:
                return 0xFF00A3A3;
            default:
                return 0xFF607D8B;
        }
    }

    /**
     * What the last open of the list already knew, read from a small file instead of from the
     * disk: this is what lets the list be on screen before anything has been scanned.
     */
    static List<Apk> cached(Context context) {
        List<Apk> out = new ArrayList<>();
        File file = new File(context.getFilesDir(), CACHE_FILE);
        if (!file.isFile()) {
            return out;
        }
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null && out.size() < CACHE_LIMIT) {
                String[] parts = line.split("\t", -1);
                if (parts.length < 6) {
                    continue;
                }
                File apk = new File(parts[0]);
                try {
                    if (apk.length() != Long.parseLong(parts[1])
                            || apk.lastModified() != Long.parseLong(parts[2])) {
                        continue;
                    }
                    long version = Long.parseLong(parts[4]);
                    int state = Integer.parseInt(parts[5]);
                    out.add(new Apk(apk, parts[3].length() == 0 ? null : parts[3], version,
                            parts[6].length() == 0 ? apk.getName() : parts[6], state));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    /** Writes what is now known, so the next open starts from it. */
    static void saveCache(Context context, List<Apk> all) {
        File file = new File(context.getFilesDir(), CACHE_FILE);
        File temp = new File(context.getFilesDir(), CACHE_FILE + ".tmp");
        OutputStreamWriter writer = null;
        try {
            writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8");
            int written = 0;
            for (Apk apk : all) {
                if (!apk.resolved || written >= CACHE_LIMIT) {
                    continue;
                }
                writer.write(apk.file.getAbsolutePath());
                writer.write("\t");
                writer.write(Long.toString(apk.file.length()));
                writer.write("\t");
                writer.write(Long.toString(apk.file.lastModified()));
                writer.write("\t");
                writer.write(apk.packageName == null ? "" : apk.packageName);
                writer.write("\t");
                writer.write(Long.toString(apk.versionCode));
                writer.write("\t");
                writer.write(Integer.toString(apk.state));
                writer.write("\t");
                writer.write((apk.label == null ? "" : apk.label).replace('\t', ' ').replace('\n', ' '));
                writer.write("\n");
                written++;
            }
            writer.flush();
            writer.close();
            writer = null;
            if (!temp.renameTo(file)) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        } catch (Throwable ignored) {
            if (temp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** By path, so a row found twice by two sources is only ever listed once. */
    static Map<String, Apk> byPath(List<Apk> apks) {
        Map<String, Apk> map = new HashMap<>();
        for (Apk apk : apks) {
            map.put(apk.file.getAbsolutePath(), apk);
        }
        return map;
    }
}
