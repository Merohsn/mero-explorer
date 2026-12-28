import re

# ---------- 1. the bar loses its Open cell: opening is the tap again
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SelectionBar.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    interface Listener {
        /** One ticked item: open it, or install it on the APK screens. */
        void onOpen();

        void onCopy();""",
"""    interface Listener {
        void onCopy();""")
s = s.replace(""" * Open, Copy, Move, Delete, Share, All, Cancel. Open carries the item's own verb, so on the APK
 * screens it reads Install.""",
""" * Copy, Move, Delete, Share, All, Cancel. Opening is the single tap, on every screen, so the bar
 * carries only what selection exists for.""")
s = s.replace("""    static View attach(final Activity activity, FrameLayout content, final Listener listener,
                       int openLabelRes) {""",
"""    static View attach(final Activity activity, FrameLayout content, final Listener listener) {""")
s = s.replace("""        cells.addView(cell(activity, R.drawable.ic_eye, openLabelRes, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpen();
            }
        }));
""", "")
open(p, 'w', encoding='utf-8').write(s)

# ---------- 2. the browser's bar wiring
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""            @Override
            public void onOpen() {
                openSelection();
            }

""", "")
s = s.replace("""        }, R.string.selection_bar_open);""", """        });""")
s = s.replace("""     * the same bar the category screens use: Open, Copy, Move, Delete, Share, All, Cancel.""",
"""     * the same bar the category screens use: Copy, Move, Delete, Share, All, Cancel.""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- 3. category screens: a tap opens again, a long press selects
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""            @Override
            public void onOpen() {
                openTicked();
            }

""", "")
s = s.replace("""        }, kind == Index.APKS ? R.string.action_install : R.string.selection_bar_open);""",
"""        });""")

# the file rows: tap opens, long press selects
s = s.replace("""            @Override
            public void onRowClick(Item item) {
                tapItem(item.path());
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                tapItem(item.path());
            }""",
"""            @Override
            public void onRowClick(Item item) {
                if (selecting) {
                    togglePath(item.path());
                    return;
                }
                openItem(item);
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                holdPath(item.path());
            }""")

# the list's own click listener opens again
s = s.replace("""                tapItem(items.get(position).path());""",
"""                if (selecting) {
                    togglePath(items.get(position).path());
                    return;
                }
                openItem(items.get(position));""")

# the tap/hold helpers
s = s.replace("""    /** A tap ticks an item and starts the mode; a second tap unticks it. Nothing opens by a tap. */
    private void tapItem(String path) {
        if (selecting) {
            if (!picked.remove(path)) {
                picked.add(path);
            }
            if (picked.isEmpty()) {
                selecting = false;
            }
            applySelection();
            return;
        }
        picked.clear();
        picked.add(path);
        selecting = true;
        applySelection();
    }""",
"""    /** A long press starts selecting with that item ticked. A tap opens, as it always did. */
    private void holdPath(String path) {
        if (selecting) {
            togglePath(path);
            return;
        }
        picked.clear();
        picked.add(path);
        selecting = true;
        applySelection();
    }

    /** Inside the mode a single tap ticks and unticks. */
    private void togglePath(String path) {
        if (!picked.remove(path)) {
            picked.add(path);
        }
        if (picked.isEmpty()) {
            selecting = false;
        }
        applySelection();
    }""")

# the folder rows and tiles: tap opens the folder, long press selects it
s = s.replace("""            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                    return true;
                }
            });""",
"""            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selecting) {
                        togglePath(folder.dir.getAbsolutePath());
                        return;
                    }
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    holdPath(folder.dir.getAbsolutePath());
                    return true;
                }
            });""")

s = s.replace("""            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                    return true;
                }
            });""",
"""            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selecting) {
                        togglePath(folder.dir.getAbsolutePath());
                        return;
                    }
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    holdPath(folder.dir.getAbsolutePath());
                    return true;
                }
            });""")

# openTicked is gone with the bar's Open cell
start = s.index("    /** Opens the one ticked item, which is the clear route to opening now that a tap ticks. */")
end = s.index("    private void openItem(Item item) {")
s = s[:start] + s[end:]
open(p, 'w', encoding='utf-8').write(s)

# ---------- 4. the APK screen: a tap installs again, a long press selects
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""            @Override
            public void onOpen() {
                openTicked();
            }

""", "")
s = s.replace("""        }, R.string.action_install);""", """        });""")
s = s.replace("""                if (position >= 0 && position < shown.size()) {
                    tapApk(shown.get(position));
                }""",
"""                if (position >= 0 && position < shown.size()) {
                    if (selecting) {
                        toggleApk(shown.get(position));
                        return;
                    }
                    askInstall(shown.get(position).file);
                }""")
s = s.replace("""    /** A tap ticks an APK and starts the mode; a second tap unticks it. */
    private void tapApk(Apk apk) {
        String path = apk.file.getAbsolutePath();
        if (selecting) {
            if (!picked.remove(path)) {
                picked.add(path);
            }
            if (picked.isEmpty()) {
                selecting = false;
            }
            applySelection();
            return;
        }
        picked.clear();
        picked.add(path);
        selecting = true;
        applySelection();
    }""",
"""    /** A long press starts selecting with that APK ticked; a tap installs, as it always did. */
    private void holdApk(Apk apk) {
        String path = apk.file.getAbsolutePath();
        if (selecting) {
            toggleApk(apk);
            return;
        }
        picked.clear();
        picked.add(path);
        selecting = true;
        applySelection();
    }

    /** Inside the mode a single tap ticks and unticks. */
    private void toggleApk(Apk apk) {
        String path = apk.file.getAbsolutePath();
        if (!picked.remove(path)) {
            picked.add(path);
        }
        if (picked.isEmpty()) {
            selecting = false;
        }
        applySelection();
    }""")

s = s.replace("""            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapApk(apk);
                }
            });
            view.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    tapApk(apk);
                    return true;
                }
            });""",
"""            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selecting) {
                        toggleApk(apk);
                        return;
                    }
                    askInstall(apk.file);
                }
            });
            view.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    holdApk(apk);
                    return true;
                }
            });""")

start = s.index("    /** Installs the one ticked APK: the clear route to installing now that a tap ticks. */")
end = s.index("    private void showMenu(View anchor) {")
s = s[:start] + s[end:]
open(p, 'w', encoding='utf-8').write(s)
print('gesture reverted everywhere')
