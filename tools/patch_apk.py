A = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Apk.java"
L = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java"

a = open(A, encoding="utf-8").read()

a = a.replace("""    final int state;

    private Apk(File file, String packageName, long versionCode, String label, Drawable icon, int state) {
        this.file = file;
        this.packageName = packageName;
        this.versionCode = versionCode;
        this.label = label;
        this.icon = icon;
        this.state = state;
    }""",
"""    final int state;
    /** False until the package inside the file has actually been read. */
    final boolean resolved;

    /** What a folder of APKs can show before a single package has been opened. */
    private static final java.util.HashMap<String, Apk> CACHE = new java.util.HashMap<>();

    private Apk(File file, String packageName, long versionCode, String label, Drawable icon,
                int state, boolean resolved) {
        this.file = file;
        this.packageName = packageName;
        this.versionCode = versionCode;
        this.label = label;
        this.icon = icon;
        this.state = state;
        this.resolved = resolved;
    }

    /** A row that can be drawn at once: the file's own name and nothing read from inside it. */
    static Apk pending(File file) {
        return new Apk(file, null, -1, file.getName(), null, NOT_INSTALLED, false);
    }

    private static String keyFor(File file) {
        return file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
    }""")

a = a.replace("""    static Apk read(Context context, File file) {
        PackageManager manager = context.getPackageManager();""",
"""    static Apk read(Context context, File file) {
        String key = keyFor(file);
        synchronized (CACHE) {
            Apk remembered = CACHE.get(key);
            if (remembered != null) {
                return remembered;
            }
        }
        PackageManager manager = context.getPackageManager();""")

a = a.replace("""        if (label == null) {
            label = file.getName();
        }
        return new Apk(file, packageName, versionCode, label, icon, state);""",
"""        if (label == null) {
            label = file.getName();
        }
        Apk made = new Apk(file, packageName, versionCode, label, icon, state, true);
        synchronized (CACHE) {
            if (CACHE.size() > 400) {
                CACHE.clear();
            }
            CACHE.put(key, made);
        }
        return made;""")
open(A, "w", encoding="utf-8").write(a)

l = open(L, encoding="utf-8").read()
start = l.index("    private void load() {")
end = l.index("    private void showMenu(View anchor) {")
new = '''    private void load() {
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.apk_reading);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> files = new ArrayList<>();
                try {
                    List<File> loaded = Index.load(ApkListActivity.this, Index.APKS, new Fs.Progress() {
                        @Override
                        public void step(final String name, long done, long total) {
                            ui.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!isFinishing()) {
                                        status.setText(name);
                                    }
                                }
                            });
                        }

                        @Override
                        public boolean cancelled() {
                            return isFinishing();
                        }
                    });
                    files.addAll(loaded.subList(0, Math.min(loaded.size(), 400)));
                } catch (Throwable ignored) {
                }

                // The list goes up first, with the file names, and the packages are read behind it.
                final List<Apk> quick = new ArrayList<>();
                for (File file : files) {
                    quick.add(Apk.pending(file));
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        status.setText(R.string.apk_reading_packages);
                        all.clear();
                        all.addAll(quick);
                        applyFilters();
                    }
                });

                for (int i = 0; i < files.size(); i++) {
                    final Apk filled = Apk.read(ApkListActivity.this, files.get(i));
                    final int done = i + 1;
                    final boolean last = i == files.size() - 1;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            for (int r = 0; r < all.size(); r++) {
                                if (all.get(r).file.getAbsolutePath()
                                        .equals(filled.file.getAbsolutePath())) {
                                    all.set(r, filled);
                                    break;
                                }
                            }
                            if (done % 12 == 0 || last) {
                                sortAll();
                                applyFilters();
                            }
                            if (last) {
                                status.setText(getString(R.string.files_count, shown.size()));
                            }
                        }
                    });
                }
            }
        }).start();
    }

'''
l = l[:start] + new + l[end:]
open(L, "w", encoding="utf-8").write(l)

EN = "/workspace/mero-explorer/app/src/main/res/values/strings.xml"
AR = "/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml"
en = open(EN, encoding="utf-8").read()
ar = open(AR, encoding="utf-8").read()
en = en.replace("\n</resources>", '\n    <string name="apk_reading_packages">Reading the packages\u2026</string>\n</resources>')
ar = ar.replace("\n</resources>", '\n    <string name="apk_reading_packages">جارٍ قراءة الحزم\u2026</string>\n</resources>')
open(EN, "w", encoding="utf-8").write(en)
open(AR, "w", encoding="utf-8").write(ar)

g = "/workspace/mero-explorer/app/build.gradle"
s = open(g, encoding="utf-8").read()
s = s.replace("versionCode 12", "versionCode 13").replace('versionName "1.3.8"', 'versionName "1.3.9"')
open(g, "w", encoding="utf-8").write(s)
print("apk speed + 1.3.9")
