import io

# ---------- the browser: a click that arrives with the hold must not undo it
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private long touchDownAt;""",
"""    private long touchDownAt;
    /** When the last long press was handled, so the release that follows cannot undo it. */
    private long lastHoldAt;""")

s = s.replace("""    private void handleRowClick(Item item) {
        if (selectionMode) {""",
"""    private void handleRowClick(Item item) {
        if (System.currentTimeMillis() - lastHoldAt < 900) {
            // The release that ends a long press also looks like a tap. Acting on it would tick
            // the row and immediately untick it, which is a long press that appears to do nothing.
            Diag.note("tap ignored, it was the release of a hold");
            return;
        }
        if (selectionMode) {""")

s = s.replace("""    private void handleRowLongClick(Item item, View anchor) {
        Diag.note("row long-press arrived: " + item.file.getName());""",
"""    private void handleRowLongClick(Item item, View anchor) {
        lastHoldAt = System.currentTimeMillis();
        Diag.note("row long-press arrived: " + item.file.getName());""")

s = s.replace("""                Item item = items.get(position);
                Diag.note("hold selected " + item.file.getName());
                selectSingle(item);
            }
        });""",
"""                Item item = items.get(position);
                lastHoldAt = System.currentTimeMillis();
                Diag.note("hold selected " + item.file.getName());
                selectSingle(item);
            }
        });""")

# the list's own item click is a second way the release can arrive
s = s.replace("""                if (position < 0 || position >= items.size()) {
                    return;
                }
                if (selectionMode) {""",
"""                if (position < 0 || position >= items.size()) {
                    return;
                }
                if (System.currentTimeMillis() - lastHoldAt < 900) {
                    Diag.note("list tap ignored, it was the release of a hold");
                    return;
                }
                if (selectionMode) {""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- category screens: same guard on every path a release can take
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private long touchDownAt;""",
"""    private long touchDownAt;
    /** When the last long press was handled, so the release that follows cannot undo it. */
    private long lastHoldAt;""")

s = s.replace("""    private void holdPath(String path) {
        Diag.note("hold: " + path);""",
"""    private void holdPath(String path) {
        lastHoldAt = System.currentTimeMillis();
        Diag.note("hold: " + path);""")

s = s.replace("""            @Override
            public void onRowClick(Item item) {
                if (selecting) {
                    togglePath(item.path());
                    return;
                }
                openItem(item);
            }""",
"""            @Override
            public void onRowClick(Item item) {
                if (System.currentTimeMillis() - lastHoldAt < 900) {
                    Diag.note("tap ignored, it was the release of a hold");
                    return;
                }
                if (selecting) {
                    togglePath(item.path());
                    return;
                }
                openItem(item);
            }""")

s = s.replace("""                if (selecting) {
                    togglePath(items.get(position).path());
                    return;
                }
                openItem(items.get(position));""",
"""                if (System.currentTimeMillis() - lastHoldAt < 900) {
                    Diag.note("list tap ignored, it was the release of a hold");
                    return;
                }
                if (selecting) {
                    togglePath(items.get(position).path());
                    return;
                }
                openItem(items.get(position));""")

# folder rows and tiles
s = s.replace("""                public void onClick(View v) {
                    if (selecting) {
                        togglePath(folder.dir.getAbsolutePath());
                        return;
                    }
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }""",
"""                public void onClick(View v) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        return;
                    }
                    if (selecting) {
                        togglePath(folder.dir.getAbsolutePath());
                        return;
                    }
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- the APK screen
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private boolean arrived;""",
"""    private boolean arrived;
    /** When the last long press was handled, so the release that follows cannot undo it. */
    private long lastHoldAt;""")
s = s.replace("""    private void holdApk(Apk apk) {
        String path = apk.file.getAbsolutePath();""",
"""    private void holdApk(Apk apk) {
        lastHoldAt = System.currentTimeMillis();
        String path = apk.file.getAbsolutePath();""")
s = s.replace("""                public void onClick(View v) {
                    if (selecting) {
                        toggleApk(apk);
                        return;
                    }
                    askInstall(apk.file);
                }""",
"""                public void onClick(View v) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        Diag.note("tap ignored, it was the release of a hold");
                        return;
                    }
                    if (selecting) {
                        toggleApk(apk);
                        return;
                    }
                    askInstall(apk.file);
                }""")
s = s.replace("""                if (position >= 0 && position < shown.size()) {
                    if (selecting) {""",
"""                if (position >= 0 && position < shown.size()) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        Diag.note("list tap ignored, it was the release of a hold");
                        return;
                    }
                    if (selecting) {""")
open(p, 'w', encoding='utf-8').write(s)
print('release-after-hold guard added')
