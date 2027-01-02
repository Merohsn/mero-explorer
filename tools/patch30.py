p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()

# the list and the grid answer a hold themselves, whatever a row does with it
s = s.replace("""        list.setAdapter(adapter);""",
"""        list.setAdapter(adapter);
        ((LongPressList) list).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0 || position >= items.size()) {
                    Diag.note("hold on empty space, ignored");
                    return;
                }
                Item item = items.get(position);
                Diag.note("hold selected " + item.file.getName());
                selectSingle(item);
            }
        });""")

s = s.replace("""        grid.setAdapter(gridAdapter);""",
"""        grid.setAdapter(gridAdapter);
        ((LongPressGrid) grid).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0 || position >= items.size()) {
                    Diag.note("hold on empty grid space, ignored");
                    return;
                }
                Item item = items.get(position);
                Diag.note("hold selected " + item.file.getName());
                selectSingle(item);
            }
        });""")

# what the row-level path does, and what a tap does
s = s.replace("""    private void handleRowLongClick(Item item, View anchor) {
        if (selectionMode) {
            toggle(item);
            return;
        }
        selectSingle(item);
    }""",
"""    private void handleRowLongClick(Item item, View anchor) {
        Diag.note("row long-press arrived: " + item.file.getName());
        if (selectionMode) {
            toggle(item);
            return;
        }
        selectSingle(item);
    }""")

s = s.replace("""    private void selectSingle(Item item) {
        selectionMode = true;
        selectedPaths.clear();
        selectedPaths.add(item.path());
        setSelectionMode(true);
        notifyBoth();
        updateHeader();
    }""",
"""    private void selectSingle(Item item) {
        selectionMode = true;
        selectedPaths.clear();
        selectedPaths.add(item.path());
        setSelectionMode(true);
        notifyBoth();
        updateHeader();
        Diag.note("selection on, 1 ticked, bar " + (selectionBar == null ? "missing"
                : selectionBar.getVisibility() == View.VISIBLE ? "visible" : "hidden"));
    }""")

# copy, paste and the paste button say what they did
s = s.replace("""        Ui.toast(this, getString(mode == PASTE_MOVE ? R.string.hint_cut : R.string.hint_copied));""",
"""        Diag.note("copy: " + files.size() + " item(s) waiting, mode " + mode);
        Ui.toast(this, getString(mode == PASTE_MOVE ? R.string.hint_cut : R.string.hint_copied));""")

s = s.replace("""    private void doPaste() {
        final File target = currentDir;
        if (target == null || clipboard.isEmpty()) {""",
"""    private void doPaste() {
        final File target = currentDir;
        Diag.note("paste asked: " + clipboard.size() + " item(s) into "
                + (target == null ? "nothing" : target.getAbsolutePath()));
        if (target == null || clipboard.isEmpty()) {""")

s = s.replace("""    private void restoreClipboard() {
        clipboard.clear();""",
"""    private void restoreClipboard() {
        clipboard.clear();
        Diag.note("screen built, clipboard had " + Prefs.clipboard(this).size() + " item(s)");""")
open(p, 'w', encoding='utf-8').write(s)

# ---- category screens: the same fallback and the same record
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        final ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);""",
"""        final ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);
        ((LongPressList) list).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (grouped || position < 0 || position >= items.size()) {
                    Diag.note("hold on a category row with nothing behind it");
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());
            }
        });""")
s = s.replace("""        grid.setAdapter(gridAdapter);""",
"""        grid.setAdapter(gridAdapter);
        ((LongPressGrid) grid).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (grouped || position < 0 || position >= items.size()) {
                    Diag.note("hold on a category tile with nothing behind it");
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());
            }
        });""")
s = s.replace("""    private void holdPath(String path) {
        if (selecting) {""",
"""    private void holdPath(String path) {
        Diag.note("hold: " + path);
        if (selecting) {""")
open(p, 'w', encoding='utf-8').write(s)

# ---- the APK screen
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {""",
"""        ((LongPressList) list).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0 || position >= shown.size()) {
                    return;
                }
                Diag.note("hold selected " + shown.get(position).file.getName());
                holdApk(shown.get(position));
            }
        });
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {""")
s = s.replace("""    private void holdApk(Apk apk) {
        String path = apk.file.getAbsolutePath();""",
"""    private void holdApk(Apk apk) {
        String path = apk.file.getAbsolutePath();
        Diag.note("row long-press arrived: " + apk.file.getName());""")
open(p, 'w', encoding='utf-8').write(s)
print('hold fallbacks and records wired')
