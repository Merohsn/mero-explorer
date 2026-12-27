p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()

# ---- imports
s = s.replace("""import android.content.Intent;
import android.os.Bundle;""",
"""import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;""")
s = s.replace("""import androidx.appcompat.app.AppCompatActivity;""",
"""import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;""")
s = s.replace("""import android.widget.AdapterView;""",
"""import android.widget.AdapterView;
import android.widget.CheckBox;""")

# ---- fields
s = s.replace("""    private boolean grouped;""",
"""    private boolean grouped;
    /** Ticked paths on this screen. A tap ticks; nothing here opens a file by itself. */
    private final LinkedHashSet<String> picked = new LinkedHashSet<>();
    private boolean selecting;
    private View selectionBar;
    private FrameLayout contentFrame;""")

# ---- back leaves the selection first
s = s.replace("""        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });""",
"""        contentFrame = findViewById(R.id.categoryContent);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selecting) {
                    exitSelection();
                    return;
                }
                finish();
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (selecting) {
                    exitSelection();
                    return;
                }
                finish();
            }
        });""")

# ---- adapters share the ticked set, and a tap ticks
s = s.replace("""        adapter = new FileListAdapter(this, items, new LinkedHashSet<String>());""",
"""        adapter = new FileListAdapter(this, items, picked);""")
s = s.replace("""        gridAdapter = new FileGridAdapter(this, items, new LinkedHashSet<String>());""",
"""        gridAdapter = new FileGridAdapter(this, items, picked);""")

s = s.replace("""        adapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                openItem(item);
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                openItem(item);
            }
        });""",
"""        adapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                tapItem(item.path());
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                tapItem(item.path());
            }
        });""")

s = s.replace("""        gridAdapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                openItem(item);
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                openItem(item);
            }
        });""",
"""        gridAdapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                tapItem(item.path());
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                tapItem(item.path());
            }
        });""")

# ---- the list's own click listener must not open anything any more
s = s.replace("""                File file = items.get(position).file;
                if (file.isDirectory()) {
                    Ui.openFolder(CategoryActivity.this, file);
                } else {
                    Ui.openSheet(CategoryActivity.this, file);
                }""",
"""                tapItem(items.get(position).path());""")

# ---- the bar, built once the views exist
s = s.replace("""        grouped = kind == Index.IMAGES || kind == Index.VIDEOS;
        folderAdapter = new FolderAdapter();
        folderGridAdapter = new FolderGridAdapter();
        applyViewMode();
        load();""",
"""        grouped = kind == Index.IMAGES || kind == Index.VIDEOS;
        folderAdapter = new FolderAdapter();
        folderGridAdapter = new FolderGridAdapter();
        buildSelectionBar();
        applyViewMode();
        load();""")

# ---- selection plumbing, added before openItem
s = s.replace("""    private void openItem(Item item) {""",
"""    private void buildSelectionBar() {
        if (contentFrame == null) {
            return;
        }
        selectionBar = SelectionBar.attach(this, contentFrame, new SelectionBar.Listener() {
            @Override
            public void onOpen() {
                openTicked();
            }

            @Override
            public void onCopy() {
                SelectionActions.copyTo(CategoryActivity.this, selectedFiles(), here(), null);
            }

            @Override
            public void onMove() {
                SelectionActions.moveTo(CategoryActivity.this, selectedFiles(), here(),
                        new Runnable() {
                            @Override
                            public void run() {
                                exitSelection();
                                load();
                            }
                        });
            }

            @Override
            public void onDelete() {
                SelectionActions.delete(CategoryActivity.this, selectedFiles(), new Runnable() {
                    @Override
                    public void run() {
                        exitSelection();
                        load();
                    }
                });
            }

            @Override
            public void onShare() {
                Actions.shareSelection(CategoryActivity.this, selectedFiles());
            }

            @Override
            public void onSelectAll() {
                pickAll();
            }

            @Override
            public void onExit() {
                exitSelection();
            }
        }, kind == Index.APKS ? R.string.action_install : R.string.selection_bar_open);
    }

    /** A tap ticks an item and starts the mode; a second tap unticks it. Nothing opens by a tap. */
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
    }

    private void pickAll() {
        picked.clear();
        if (grouped) {
            for (FolderRow row : folders) {
                picked.add(row.dir.getAbsolutePath());
            }
        }
        for (Item item : items) {
            picked.add(item.path());
        }
        selecting = !picked.isEmpty();
        applySelection();
    }

    private void exitSelection() {
        selecting = false;
        picked.clear();
        applySelection();
    }

    private void applySelection() {
        adapter.setSelectionMode(selecting);
        gridAdapter.setSelectionMode(selecting);
        folderAdapter.notifyDataSetChanged();
        folderGridAdapter.notifyDataSetChanged();
        SelectionBar.setVisible(selectionBar, selecting);
        headerTitle.setText(selecting
                ? getString(R.string.selected_count, picked.size())
                : getString(titleFor(kind)));
    }

    private List<File> selectedFiles() {
        List<File> out = new ArrayList<>();
        for (String path : picked) {
            out.add(new File(path));
        }
        return out;
    }

    /** Where the folder picker starts: the folder the ticked items live in. */
    private File here() {
        for (String path : picked) {
            File parent = new File(path).getParentFile();
            if (parent != null) {
                return parent;
            }
        }
        return android.os.Environment.getExternalStorageDirectory();
    }

    /** Opens the one ticked item, which is the clear route to opening now that a tap ticks. */
    private void openTicked() {
        List<File> files = selectedFiles();
        if (files.size() != 1) {
            Ui.toast(this, getString(files.isEmpty() ? R.string.nothing_selected
                    : R.string.selection_open_one));
            return;
        }
        File file = files.get(0);
        exitSelection();
        if (file.isDirectory()) {
            Ui.openFolder(this, file);
        } else {
            Ui.openFile(this, file);
        }
    }

    private void openItem(Item item) {""")
open(p, 'w', encoding='utf-8').write(s)
print('category patched')
