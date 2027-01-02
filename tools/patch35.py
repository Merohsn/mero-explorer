import io

# ---------- the record carries the build it came from
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Diag.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private static Context app;""",
"""    private static Context app;
    private static String build = "";""")
s = s.replace("""    /** One line: what arrived, and what the app did with it. */""",
"""    /** Which build this record came from, so a line pasted into a message proves its own origin. */
    static void setBuild(String version) {
        build = version == null ? "" : version;
    }

    static String build() {
        return build;
    }

    /** One line: what arrived, and what the app did with it. */""")
s = s.replace("""        if (text.length() == 0) {
            return "Nothing recorded yet.";
        }
        return text.toString();""",
"""        if (text.length() == 0) {
            return "Nothing recorded yet. Build " + build + ".";
        }
        return "Mero Explorer " + build + "\\n" + text;""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- the app knows its own version
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MeroApp.java'
s = open(p, encoding='utf-8').read()
if 'Diag.setBuild' not in s:
    s = s.replace("""        Diag.init(this);""",
"""        Diag.init(this);
        try {
            Diag.setBuild(getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (Throwable ignored) {
        }""", 1)
    open(p, 'w', encoding='utf-8').write(s)

# ---------- every touch that reaches the window is recorded, so a missing one is visible
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    @Override
    protected void onCreate(Bundle savedInstanceState) {""",
"""    private long touchDownAt;

    /**
     * Every touch that reaches this screen is written down before anything else sees it. If a
     * report says a long press did nothing, this line says whether the touch even arrived.
     */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            Diag.note("touch down at " + (int) event.getX() + "," + (int) event.getY());
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("touch up after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("touch cancelled after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {""", 1)
s = s.replace("""        restoreClipboard();""",
"""        restoreClipboard();
        Diag.note("browser built, build " + Diag.build());""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- category screens: same window record, and the hold works for folder rows too
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    @Override
    protected void onCreate(Bundle savedInstanceState) {""",
"""    private long touchDownAt;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            Diag.note("touch down at " + (int) event.getX() + "," + (int) event.getY());
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("touch up after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("touch cancelled after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {""", 1)

s = s.replace("""                if (grouped || position < 0 || position >= items.size()) {
                    Diag.note("hold on a category row with nothing behind it");
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());""",
"""                if (position < 0) {
                    Diag.note("hold on a category row with nothing behind it");
                    return;
                }
                if (grouped) {
                    // Images and Videos show folders here, not files.
                    if (position < folders.size()) {
                        Diag.note("hold selected folder " + folders.get(position).dir.getName());
                        holdPath(folders.get(position).dir.getAbsolutePath());
                    }
                    return;
                }
                if (position >= items.size()) {
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());""")

s = s.replace("""                if (grouped || position < 0 || position >= items.size()) {
                    Diag.note("hold on a category tile with nothing behind it");
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());""",
"""                if (position < 0) {
                    Diag.note("hold on a category tile with nothing behind it");
                    return;
                }
                if (grouped) {
                    if (position < folders.size()) {
                        Diag.note("hold selected folder " + folders.get(position).dir.getName());
                        holdPath(folders.get(position).dir.getAbsolutePath());
                    }
                    return;
                }
                if (position >= items.size()) {
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- the Settings line shows the build too
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SettingsActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""            gesture.setText(last.trim());""",
"""            gesture.setText((Diag.build().length() == 0 ? "" : "v" + Diag.build() + "  ")
                    + last.trim());""")
open(p, 'w', encoding='utf-8').write(s)
print('window touches, build tag and grouped hold fixed')
