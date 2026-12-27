a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(a, encoding='utf-8').read()

# Prune rows for files that are gone, and keep the cache when the walk ends.
old = """                List<File> media = Index.apksFromMedia(ApkListActivity.this);
                indexAt = SystemClock.elapsedRealtime() - started;
                addFiles(media);"""
new = """                List<File> media = Index.apksFromMedia(ApkListActivity.this);
                indexAt = SystemClock.elapsedRealtime() - started;
                addFiles(media);
                pruneMissing(media);"""
assert s.count(old) == 1
s = s.replace(old, new)

old2 = """                    walkAt = SystemClock.elapsedRealtime() - started;
                    Prefs.setApkWalkAt(ApkListActivity.this, System.currentTimeMillis());
                    addFiles(found);
                }"""
new2 = """                    walkAt = SystemClock.elapsedRealtime() - started;
                    Prefs.setApkWalkAt(ApkListActivity.this, System.currentTimeMillis());
                    addFiles(found);
                    // The walk's result is kept even if the list is left before every archive
                    // has been read, so the next open starts from what was already found.
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                Apk.saveCache(ApkListActivity.this, new ArrayList<>(all));
                            }
                        }
                    });
                }"""
assert s.count(old2) == 1
s = s.replace(old2, new2)

# The prune itself: rows whose file is gone leave the list.
old3 = """    private void noteListShown() {"""
new3 = """    /** A row for a file that has been deleted is not a row. */
    private void pruneMissing(final List<File> media) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || all.isEmpty()) {
                    return;
                }
                boolean changed = false;
                for (int i = all.size() - 1; i >= 0; i--) {
                    File file = all.get(i).file;
                    if (file.isFile()) {
                        continue;
                    }
                    index.remove(file.getAbsolutePath());
                    all.remove(i);
                    changed = true;
                }
                if (changed) {
                    applyFilters();
                }
            }
        });
    }

    private void noteListShown() {"""
assert s.count(old3) == 1
s = s.replace(old3, new3)
open(a, 'w', encoding='utf-8').write(s)
print('final patches')
