p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()

# ---- the clipboard is restored when the screen is built, so it survives leaving and returning
s = s.replace("""        contentView = findViewById(R.id.content);""",
"""        contentView = findViewById(R.id.content);
        restoreClipboard();""")

s = s.replace("""    private void clearClipboard() {""",
"""    /** Reads back what was left waiting to be pasted, if anything. */
    private void restoreClipboard() {
        clipboard.clear();
        for (String path : Prefs.clipboard(this)) {
            File file = new File(path);
            if (file.exists()) {
                clipboard.add(file);
            }
        }
        int mode = Prefs.clipboardMode(this);
        pasteMode = clipboard.isEmpty() || mode == 0 ? PASTE_NONE : mode;
        if (clipboard.isEmpty()) {
            Prefs.clearClipboard(this);
        }
    }

    /** The paste button appears only while something is waiting, and pastes into this folder. */
    private void applyPasteButton() {
        ImageButton paste = findViewById(R.id.btnSimplePaste);
        if (paste == null) {
            return;
        }
        boolean waiting = !clipboard.isEmpty() && currentDir != null;
        paste.setVisibility(waiting ? View.VISIBLE : View.GONE);
        paste.setColorFilter(Palette.text(this));
        paste.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doPaste();
            }
        });
    }

    private void clearClipboard() {""")

# ---- the button follows the folder and the clipboard
s = s.replace("""        } else {
            String name = currentDir.getName();
            txtTitle.setText(name == null || name.isEmpty() ? "/" : name);
            txtSub.setText(currentDir.getAbsolutePath());
        }
    }""",
"""        } else {
            String name = currentDir.getName();
            txtTitle.setText(name == null || name.isEmpty() ? "/" : name);
            txtSub.setText(currentDir.getAbsolutePath());
        }
        applyPasteButton();
    }""")

# ---- copying writes it down; clearing and pasting wipe it
s = s.replace("""        clipboard.clear();
        clipboard.addAll(files);
        pasteMode = mode;
        selectionMode = false;""",
"""        clipboard.clear();
        clipboard.addAll(files);
        pasteMode = mode;
        java.util.List<String> paths = new ArrayList<>();
        for (File file : files) {
            paths.add(file.getAbsolutePath());
        }
        Prefs.setClipboard(this, paths, mode);
        selectionMode = false;""")

s = s.replace("""    private void clearClipboard() {
        pasteMode = PASTE_NONE;
        clipboard.clear();""",
"""    private void clearClipboard() {
        pasteMode = PASTE_NONE;
        clipboard.clear();
        Prefs.clearClipboard(this);""")

s = s.replace("""        final List<File> sources = new ArrayList<>(clipboard);
        pasteMode = PASTE_NONE;
        clipboard.clear();""",
"""        final List<File> sources = new ArrayList<>(clipboard);
        pasteMode = PASTE_NONE;
        clipboard.clear();
        Prefs.clearClipboard(this);""")

# ---- a long press also reaches the handler from the list itself, so a child view cannot eat it
s = s.replace("""        list.setAdapter(adapter);""",
"""        list.setAdapter(adapter);
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return false;
                }
                handleRowLongClick(items.get(position), view);
                return true;
            }
        });""")

s = s.replace("""        grid.setAdapter(gridAdapter);""",
"""        grid.setAdapter(gridAdapter);
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return false;
                }
                handleRowLongClick(items.get(position), view);
                return true;
            }
        });""")
open(p, 'w', encoding='utf-8').write(s)
print('browser wired')
