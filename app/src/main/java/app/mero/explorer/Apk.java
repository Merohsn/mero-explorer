package app.mero.explorer;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

import java.io.File;

/** What an APK on disk actually is, and how it compares with what is installed. */
final class Apk {

    static final int INSTALLED = 0;
    static final int NOT_INSTALLED = 1;
    static final int OLDER = 2;
    static final int NEWER = 3;

    final File file;
    final String packageName;
    final long versionCode;
    final String label;
    final Drawable icon;
    final int state;

    private Apk(File file, String packageName, long versionCode, String label, Drawable icon, int state) {
        this.file = file;
        this.packageName = packageName;
        this.versionCode = versionCode;
        this.label = label;
        this.icon = icon;
        this.state = state;
    }

    static Apk read(Context context, File file) {
        PackageManager manager = context.getPackageManager();
        String packageName = null;
        long versionCode = -1;
        String label = null;
        Drawable icon = null;
        int state = NOT_INSTALLED;
        try {
            PackageInfo archive = manager.getPackageArchiveInfo(file.getAbsolutePath(), 0);
            if (archive != null) {
                packageName = archive.packageName;
                versionCode = archive.getLongVersionCode();
                ApplicationInfo info = archive.applicationInfo;
                if (info != null) {
                    info.sourceDir = file.getAbsolutePath();
                    info.publicSourceDir = file.getAbsolutePath();
                    CharSequence loaded = info.loadLabel(manager);
                    label = loaded == null ? packageName : loaded.toString();
                    icon = info.loadIcon(manager);
                }
            }
        } catch (Throwable ignored) {
        }
        if (packageName != null) {
            state = stateFor(context, packageName, versionCode);
        }
        if (label == null) {
            label = file.getName();
        }
        return new Apk(file, packageName, versionCode, label, icon, state);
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
            default:
                return R.string.apk_not_installed;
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
}
