a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(a, encoding='utf-8').read()
start = s.index("                // 2. The disk walk, filling in behind the list.")
end = s.index("                ui.post(new Runnable() {\n                    @Override\n                    public void run() {\n                        if (!isFinishing()) {\n                            startReads();")
block = '''                // 2. The disk walk, filling in behind the list. It is skipped while the list
                // already knows what the last walk found, so a second open costs nothing.
                boolean fresh = !all.isEmpty()
                        && System.currentTimeMillis() - Prefs.apkWalkAt(ApkListActivity.this)
                        < WALK_FRESH_MS;
                if (fresh) {
                    walkAt = indexAt;
                } else {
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
                    Prefs.setApkWalkAt(ApkListActivity.this, System.currentTimeMillis());
                    addFiles(found);
                }

'''
s = s[:start] + block + s[end:]
open(a, 'w', encoding='utf-8').write(s)
print('walk block rewritten')
