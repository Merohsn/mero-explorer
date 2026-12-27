p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()

# ---- imports
s = s.replace("""import android.content.res.ColorStateList;""",
"""import android.content.res.ColorStateList;
import android.graphics.Color;""")
s = s.replace("""import androidx.appcompat.app.AlertDialog;""",
"""import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;""")
s = s.replace("""import android.widget.BaseAdapter;""",
"""import android.widget.BaseAdapter;
import android.widget.CheckBox;""")

# ---- fields
s = s.replace("""    private final Map<String, Apk> index = new HashMap<>();""",
"""    private final Map<String, Apk> index = new HashMap<>();
    /** Ticked APKs on this screen. A tap ticks; nothing here installs by itself. */
    private final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();
    private boolean selecting;
    private View selectionBar;
    private FrameLayout contentFrame;""")

s = s.replace("""import android.widget.HorizontalScrollView;""",
"""import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;""")

# ---- the back arrow leaves the selection first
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

# ---- the bar
s = s.replace("""        applyColours();

        adapter = new ApkAdapter();""",
"""        applyColours();
        buildSelectionBar();

        adapter = new ApkAdapter();""")

# ---- the row's own tap ticks; the list no longer installs on a tap
s = s.replace("""        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shown.size()) {
                    askInstall(shown.get(position).file);
                }
            }
        });""",
"""        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shown.size()) {
                    tapApk(shown.get(position));
                }
            }
        });""")

# ---- selection plumbing before showMenu(View)
s = s.replace("""    private void showMenu(View anchor) {""",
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
                SelectionActions.copyTo(ApkListActivity.this, selectedFiles(), here(), null);
            }

            @Override
            public void onMove() {
                SelectionActions.moveTo(ApkListActivity.this, selectedFiles(), here(),
                        new Runnable() {
                            @Override
                            public void run() {
                                exitSelection();
                                pruneMissing(new ArrayList<File>());
                            }
                        });
            }

            @Override
            public void onDelete() {
                SelectionActions.delete(ApkListActivity.this, selectedFiles(), new Runnable() {
                    @Override
                    public void run() {
                        exitSelection();
                        pruneMissing(new ArrayList<File>());
                    }
                });
            }

            @Override
            public void onShare() {
                Actions.shareSelection(ApkListActivity.this, selectedFiles());
            }

            @Override
            public void onSelectAll() {
                picked.clear();
                for (Apk apk : shown) {
                    picked.add(apk.file.getAbsolutePath());
                }
                selecting = !picked.isEmpty();
                applySelection();
            }

            @Override
            public void onExit() {
                exitSelection();
            }
        }, R.string.action_install);
    }

    /** A tap ticks an APK and starts the mode; a second tap unticks it. */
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
    }

    private void exitSelection() {
        selecting = false;
        picked.clear();
        applySelection();
    }

    private void applySelection() {
        SelectionBar.setVisible(selectionBar, selecting);
        headerTitle.setText(selecting
                ? getString(R.string.selected_count, picked.size())
                : getString(R.string.category_apks));
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    private List<File> selectedFiles() {
        List<File> out = new ArrayList<>();
        for (String path : picked) {
            out.add(new File(path));
        }
        return out;
    }

    private File here() {
        for (String path : picked) {
            File parent = new File(path).getParentFile();
            if (parent != null) {
                return parent;
            }
        }
        return android.os.Environment.getExternalStorageDirectory();
    }

    /** Installs the one ticked APK: the clear route to installing now that a tap ticks. */
    private void openTicked() {
        List<File> files = selectedFiles();
        if (files.size() != 1) {
            Ui.toast(this, getString(files.isEmpty() ? R.string.nothing_selected
                    : R.string.selection_open_one));
            return;
        }
        File file = files.get(0);
        exitSelection();
        askInstall(file);
    }

    private void showMenu(View anchor) {""")

# ---- the row: tick box, wash, and its own tap
s = s.replace("""            ImageView icon = view.findViewById(R.id.apkIcon);
            TextView badge = view.findViewById(R.id.apkBadge);""",
"""            ImageView icon = view.findViewById(R.id.apkIcon);
            CheckBox check = view.findViewById(R.id.apkCheck);
            TextView badge = view.findViewById(R.id.apkBadge);""")

s = s.replace("""            menu.setColorFilter(Palette.textDim(ApkListActivity.this));""",
"""            boolean ticked = picked.contains(apk.file.getAbsolutePath());
            check.setChecked(ticked);
            check.setVisibility(selecting ? View.VISIBLE : View.GONE);
            check.setButtonTintList(ColorStateList.valueOf(Palette.accent(ApkListActivity.this)));
            view.setBackgroundColor(ticked ? Palette.selection(ApkListActivity.this)
                    : Color.TRANSPARENT);
            view.setOnClickListener(new View.OnClickListener() {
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
            });

            menu.setColorFilter(Palette.textDim(ApkListActivity.this));""")
open(p, 'w', encoding='utf-8').write(s)
print('apk list patched')
