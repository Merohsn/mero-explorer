package app.mero.explorer;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

/**
 * Writes an uncaught exception to a text file in the app's own files directory before letting the
 * process die, so the next report is text instead of "it doesn't open".
 */
public final class CrashHandler implements Thread.UncaughtExceptionHandler {

    private static final String FOLDER = "crashes";
    private static final String PREFIX = "crash-";
    private static final String SUFFIX = ".txt";

    private static Context appContext;
    private final Thread.UncaughtExceptionHandler previous;

    private CrashHandler(Context context, Thread.UncaughtExceptionHandler previous) {
        appContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        this.previous = previous;
    }

    public static void install(Context context) {
        Thread.UncaughtExceptionHandler current = Thread.getDefaultUncaughtExceptionHandler();
        if (current instanceof CrashHandler) {
            return;
        }
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(context, current));
    }

    @Override
    public void uncaughtException(Thread thread, Throwable error) {
        try {
            writeReport(thread, error);
        } catch (Throwable ignored) {
        }
        if (previous != null) {
            previous.uncaughtException(thread, error);
        } else {
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }
    }

    private void writeReport(Thread thread, Throwable error) {
        Context context = appContext;
        if (context == null) {
            return;
        }
        File dir = folder(context);
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        File out = new File(dir, PREFIX + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + SUFFIX);

        StringBuilder head = new StringBuilder();
        head.append("Mero Explorer crash report\n");
        head.append("Time: ").append(stamp).append('\n');
        head.append("Version: ").append(versionName(context)).append(" (").append(versionCode(context)).append(")\n");
        head.append("Android: ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        head.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        head.append("Thread: ").append(thread != null ? thread.getName() : "?").append('\n');
        head.append('\n');

        StringWriter trace = new StringWriter();
        PrintWriter printer = new PrintWriter(trace);
        if (error != null) {
            error.printStackTrace(printer);
        } else {
            printer.println("(no exception object)");
        }
        printer.flush();

        String body = head.toString() + trace.toString();
        writeTo(out, body);
        // A second copy where a file manager can reach it, so a report survives the app not opening.
        try {
            File external = context.getExternalFilesDir(null);
            if (external != null) {
                writeTo(new File(external, out.getName()), body);
            }
        } catch (Throwable ignored) {
        }
        try {
            File downloads = android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_DOWNLOADS);
            if (downloads != null && downloads.exists()) {
                writeTo(new File(downloads, "MeroExplorer-" + out.getName()), body);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void writeTo(File target, String body) {
        FileOutputStream stream = null;
        Writer writer = null;
        try {
            stream = new FileOutputStream(target);
            writer = new OutputStreamWriter(stream, "UTF-8");
            writer.write(body);
            writer.flush();
        } catch (Throwable ignored) {
            // Best effort: nothing useful can be done from inside a crash.
        } finally {
            try {
                if (writer != null) writer.close();
            } catch (Throwable ignored) {
            }
            try {
                if (stream != null) stream.close();
            } catch (Throwable ignored) {
            }
        }
    }

    static File folder(Context context) {
        File dir = new File(context.getFilesDir(), FOLDER);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    /** Newest first. Never returns null. */
    static File[] list(Context context) {
        File[] files = folder(context).listFiles();
        if (files == null) {
            return new File[0];
        }
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return b.getName().compareTo(a.getName());
            }
        });
        return files;
    }

    private static String versionName(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName == null ? "?" : info.versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    private static long versionCode(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) {
                return info.getLongVersionCode();
            }
            return info.versionCode;
        } catch (Throwable t) {
            return -1;
        }
    }
}
