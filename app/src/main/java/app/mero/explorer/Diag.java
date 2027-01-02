package app.mero.explorer;

import android.content.Context;
import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The last handful of things the app was told to do, kept on the phone so a report about a gesture
 * that did nothing can be answered by looking instead of guessing.
 *
 * It records what arrived (a tap, a long press, a bar button, a paste) and what came of it. It is
 * deliberately tiny: the last {@link #KEEP} lines, written to preferences so they survive a restart.
 */
final class Diag {

    private static final int KEEP = 60;
    private static final List<String> LINES = new ArrayList<>();
    private static final SimpleDateFormat CLOCK = new SimpleDateFormat("HH:mm:ss", Locale.US);
    private static Context app;
    private static String build = "";

    private Diag() {
    }

    static void init(Context context) {
        if (app != null) {
            return;
        }
        app = context.getApplicationContext();
        String saved = Prefs.gestureLog(app);
        if (saved != null && saved.length() > 0) {
            for (String line : saved.split("\n")) {
                if (line.length() > 0) {
                    LINES.add(line);
                }
            }
        }
    }

    /** Which build this record came from, so a line pasted into a message proves its own origin. */
    static void setBuild(String version) {
        build = version == null ? "" : version;
    }

    static String build() {
        return build;
    }

    /** One line: what arrived, and what the app did with it. */
    static void note(String event) {
        String line = CLOCK.format(new Date()) + "  " + event;
        synchronized (LINES) {
            LINES.add(line);
            while (LINES.size() > KEEP) {
                LINES.remove(0);
            }
            if (app != null) {
                StringBuilder text = new StringBuilder();
                for (String kept : LINES) {
                    text.append(kept).append('\n');
                }
                Prefs.setGestureLog(app, text.toString());
            }
        }
    }

    /** The whole record, newest last. */
    static String dump() {
        StringBuilder text = new StringBuilder();
        synchronized (LINES) {
            for (String line : LINES) {
                text.append(line).append('\n');
            }
        }
        if (text.length() == 0) {
            return "Nothing recorded yet. Build " + build + ".";
        }
        return "Mero Explorer " + build + "\n" + text;
    }

    /**
     * The newest line about a gesture that matters: a hold, a selection, a copy or a paste. A
     * plain tap on the way to Settings is not what a report is about, so it is skipped.
     */
    static String lastGestureLine() {
        synchronized (LINES) {
            for (int i = LINES.size() - 1; i >= 0; i--) {
                String line = LINES.get(i);
                String lower = line.toLowerCase(java.util.Locale.US);
                if (lower.contains("hold") || lower.contains("selection") || lower.contains("copy")
                        || lower.contains("paste") || lower.contains("ignored")
                        || lower.contains("cancel")) {
                    return line;
                }
            }
            return LINES.isEmpty() ? "" : LINES.get(LINES.size() - 1);
        }
    }

    /** The last few lines, for the corner of a screen. */
    static String tail(int lines) {
        StringBuilder text = new StringBuilder();
        synchronized (LINES) {
            int from = Math.max(0, LINES.size() - lines);
            for (int i = from; i < LINES.size(); i++) {
                text.append(LINES.get(i)).append('\n');
            }
        }
        return text.toString();
    }

    /** Milliseconds since the phone booted, so a gap in the record can be read as a gap. */
    static long now() {
        return SystemClock.elapsedRealtime();
    }
}
