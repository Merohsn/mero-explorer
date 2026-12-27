p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()

s = s.replace("""import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;""",
"""import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;""")
s = s.replace("import android.os.Looper;", "import android.os.Looper;\nimport android.os.SystemClock;")

s = s.replace("""    private final Set<Integer> filters = new LinkedHashSet<>();""",
"""    private final Set<Integer> filters = new LinkedHashSet<>();
    private final Map<String, Apk> index = new HashMap<>();
    private final ExecutorService workers = Executors.newFixedThreadPool(3);
    private int finishedReads;
    private long started;
    private long listShownAt = -1;
    private long indexAt = -1;
    private long walkAt = -1;""")

start = s.index("    private void load() {")
end = s.index("    private void showMenu(View anchor) {")
new_load = '''    /**
     * The list is drawn from what the last open already knew, before anything is scanned. The
     * phone's own index of APKs follows within a moment, and the disk walk fills in behind the
     * list instead of holding it back. The packages inside the files are read after that, a few
     * at a time, so a row is on screen long before its archive has been opened.
     */
    private void load() {
        started = SystemClock.elapsedRealtime();
        List<Apk> known = Apk.cached(this);
        if (!known.isEmpty()) {
            all.clear();
            all.addAll(known);
            index.clear();
            index.putAll(Apk.byPath(known));
            sortAll();
            applyFilters();
            progress.setVisibility(View.GONE);
            noteListShown();
        } else {
            progress.setVisibility(View.VISIBLE);
            status.setText(R.string.apk_reading);
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                // 1. The phone's own index: every APK it knows about, in milliseconds.
                List<File> media = Index.apksFromMedia(ApkListActivity.this);
                indexAt = SystemClock.elapsedRealtime() - started;
                addFiles(media);

                // 2. The disk walk, filling in behind the list.
                List<File> found = new ArrayList<>();
                try {
                    found = Index.scanApks(ApkListActivity.this, new Fs.Progress() {
                        @Override
                        public void step(final String name, long done, long total) {
                            ui.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!isFinishing() && all.isEmpty()) {
                                        status.setText(name);
                                    }
                                }
                            });
                        }

                        @Override
                        public boolean cancelled() {
                            return isFinishing();
                        }
                    }, new Index.Sink() {
                        @Override
                        public void found(File file) {
                            addFiles(java.util.Collections.singletonList(file));
                        }
                    });
                } catch (Throwable ignored) {
                }
                walkAt = SystemClock.elapsedRealtime() - started;
                addFiles(found);

                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            startReads();
                        }
                    }
                });
            }
        }).start();
    }

    /** Rows for files the list does not already carry, on the UI thread. */
    private void addFiles(final List<File> files) {
        if (files == null || files.isEmpty()) {
            return;
        }
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) {
                    return;
                }
                boolean changed = false;
                for (File file : files) {
                    String path = file.getAbsolutePath();
                    if (index.containsKey(path)) {
                        continue;
                    }
                    Apk apk = Apk.pending(file);
                    index.put(path, apk);
                    all.add(apk);
                    changed = true;
                }
                if (changed) {
                    if (all.size() > 600) {
                        all.subList(600, all.size()).clear();
                    }
                    sortAll();
                    applyFilters();
                    progress.setVisibility(View.GONE);
                    noteListShown();
                }
            }
        });
    }

    private void noteListShown() {
        if (listShownAt >= 0) {
            return;
        }
        listShownAt = SystemClock.elapsedRealtime() - started;
        list.post(new Runnable() {
            @Override
            public void run() {
                noteTimings();
            }
        });
    }

    private void noteTimings() {
        StringBuilder text = new StringBuilder();
        text.append("list ").append(seconds(listShownAt));
        if (indexAt >= 0) {
            text.append(" \\u00b7 index ").append(seconds(indexAt));
        }
        if (walkAt >= 0) {
            text.append(" \\u00b7 scan ").append(seconds(walkAt));
        }
        if (finishedReads > 0 && finishedReads >= all.size()) {
            text.append(" \\u00b7 read ").append(seconds(SystemClock.elapsedRealtime() - started));
        }
        text.append(" \\u00b7 ").append(all.size()).append(" rows");
        Prefs.setApkTiming(this, text.toString());
    }

    private static String seconds(long millis) {
        if (millis < 0) {
            return "?";
        }
        return String.format(java.util.Locale.US, "%.2fs", millis / 1000.0);
    }

    /** Reads the package inside each row's file once, three at a time, behind the list. */
    private void startReads() {
        finishedReads = 0;
        pump();
    }

    private void pump() {
        if (isFinishing()) {
            return;
        }
        Apk next = null;
        for (Apk apk : all) {
            if (!apk.resolved && !apk.reading) {
                next = apk;
                break;
            }
        }
        if (next == null) {
            Apk.saveCache(ApkListActivity.this, new ArrayList<>(all));
            applyFilters();
            noteTimings();
            return;
        }
        final Apk target = next;
        target.reading = true;
        workers.execute(new Runnable() {
            @Override
            public void run() {
                target.resolve(ApkListActivity.this);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        finishedReads++;
                        if (finishedReads % 6 == 0 || finishedReads >= all.size()) {
                            adapter.notifyDataSetChanged();
                        }
                        pump();
                    }
                });
            }
        });
    }

'''
s = s[:start] + new_load + s[end:]

old_view = """            final Apk apk = shown.get(position);
            int state = Apk.stateFor(ApkListActivity.this, apk.packageName, apk.versionCode);

            ImageView icon = view.findViewById(R.id.apkIcon);
            TextView badge = view.findViewById(R.id.apkBadge);
            TextView name = view.findViewById(R.id.apkName);
            TextView detail = view.findViewById(R.id.apkDetail);
            ImageButton menu = view.findViewById(R.id.apkMenu);

            if (apk.icon != null) {
                icon.setImageDrawable(apk.icon);
            } else {
                icon.setImageResource(R.drawable.ic_apk);
                icon.setColorFilter(Palette.textDim(ApkListActivity.this));
            }
            badge.setText(Apk.labelFor(state));
            badge.setBackground(Palette.rounded(ApkListActivity.this, Apk.colourFor(state), 6f));"""
new_view = """            final Apk apk = shown.get(position);

            ImageView icon = view.findViewById(R.id.apkIcon);
            TextView badge = view.findViewById(R.id.apkBadge);
            TextView name = view.findViewById(R.id.apkName);
            TextView detail = view.findViewById(R.id.apkDetail);
            ImageButton menu = view.findViewById(R.id.apkMenu);

            icon.setColorFilter(null);
            ApkIcon.bind(ApkListActivity.this, apk, icon);
            int state = apk.state;
            int badgeLabel = Apk.labelFor(state);
            if (badgeLabel == 0) {
                badge.setText("");
                badge.setVisibility(View.INVISIBLE);
            } else {
                badge.setVisibility(View.VISIBLE);
                badge.setText(badgeLabel);
                badge.setBackground(Palette.rounded(ApkListActivity.this, Apk.colourFor(state), 6f));
            }"""
assert s.count(old_view) == 1
s = s.replace(old_view, new_view)

s = s.replace("""    private void showMenu(View anchor) {""",
"""    @Override
    protected void onDestroy() {
        workers.shutdownNow();
        super.onDestroy();
    }

    private void showMenu(View anchor) {""", 1)

open(p, 'w', encoding='utf-8').write(s)
print('activity patched')
