package app.mero.explorer;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Every APK on the phone, with its own icon, its state against the installed app, and filters. */
public class ApkListActivity extends AppCompatActivity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Apk> all = new ArrayList<>();
    private final List<Apk> shown = new ArrayList<>();
    private final Set<Integer> filters = new LinkedHashSet<>();
    /** How long a disk walk's result is trusted before the list walks again. */
    private static final long WALK_FRESH_MS = 10 * 60 * 1000L;
    private final Map<String, Apk> index = new HashMap<>();
    /** Ticked APKs on this screen. A tap ticks; nothing here installs by itself. */
    private final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();
    private boolean selecting;
    private View selectionBar;
    private FrameLayout contentFrame;
    private final ExecutorService workers = Executors.newFixedThreadPool(3);
    private int finishedReads;
    private long started;
    private long listShownAt = -1;
    private long indexAt = -1;
    private long walkAt = -1;
    private boolean arrived;
    /** When the last long press was handled, so the release that follows cannot undo it. */
    private long lastHoldAt;
    /** What he has typed into this screen's search bar: it narrows the list, nothing else. */
    private String query = "";

    private LinearLayout root;
    private LinearLayout header;
    private LinearLayout chips;
    private TextView headerTitle;
    private TextView status;
    private ProgressBar progress;
    private ListView list;
    private ApkAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category);
        Ui.systemBars(this);

        root = findViewById(R.id.categoryRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        status = findViewById(R.id.categoryStatus);
        progress = findViewById(R.id.categoryProgress);
        list = findViewById(R.id.categoryList);
        SearchBar.wire(findViewById(R.id.searchBar), new SearchBar.OnQuery() {
            @Override
            public void onQuery(String text) {
                query = text == null ? "" : text;
                applyFilters();
            }
        });

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.category_apks);
        contentFrame = findViewById(R.id.categoryContent);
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
        });

        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, 0, 0, Palette.dp(this, 10));
        scroller.addView(chips);
        root.addView(scroller, 2);
        buildChips();

        ImageButton more = findViewById(R.id.btnSimpleMore);
        more.setVisibility(View.VISIBLE);
        more.setColorFilter(Palette.text(this));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });

        applyColours();
        buildSelectionBar();

        adapter = new ApkAdapter();
        list.setAdapter(adapter);
        ((LongPressList) list).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0 || position >= shown.size()) {
                    return;
                }
                Diag.note("hold selected " + shown.get(position).file.getName());
                holdApk(shown.get(position));
            }
        });
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view,
                                           int position, long id) {
                if (position < 0 || position >= shown.size()) {
                    return false;
                }
                holdApk(shown.get(position));
                return true;
            }
        });
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shown.size()) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        Diag.note("list tap ignored, it was the release of a hold");
                        return;
                    }
                    if (selecting) {
                        toggleApk(shown.get(position));
                        return;
                    }
                    askInstall(shown.get(position).file);
                }
            }
        });

        load();
    }

    private void applyColours() {
        int text = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        status.setTextColor(Palette.textDim(this));
        list.setBackgroundColor(Palette.background(this));
    }

    private void buildChips() {
        chips.removeAllViews();
        int[] labels = {R.string.filter_installed, R.string.filter_not_installed,
                R.string.filter_old, R.string.filter_new};
        int[] states = {Apk.INSTALLED, Apk.NOT_INSTALLED, Apk.OLDER, Apk.NEWER};
        for (int i = 0; i < labels.length; i++) {
            final int state = states[i];
            TextView chip = new TextView(this);
            chip.setText(labels[i]);
            chip.setTextSize(13);
            chip.setTypeface(chip.getTypeface(), Typeface.BOLD);
            chip.setPadding(Palette.dp(this, 14), Palette.dp(this, 8), Palette.dp(this, 14),
                    Palette.dp(this, 8));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.rightMargin = Palette.dp(this, 8);
            chip.setLayoutParams(params);
            boolean active = filters.contains(state);
            chip.setBackground(Palette.rounded(this, active ? Palette.accent(this)
                    : Palette.surfaceHigh(this), 18f));
            chip.setTextColor(active ? Palette.onAccent(this) : Palette.text(this));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!filters.remove(state)) {
                        filters.add(state);
                    }
                    buildChips();
                    applyFilters();
                }
            });
            chips.addView(chip);
        }
    }

    /**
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
                pruneMissing(media);

                // 2. The disk walk, filling in behind the list. It is skipped while the list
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
                }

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
                    if (!arrived) {
                        arrived = true;
                        Motion.enter(contentFrame, true);
                        Motion.cascadeWhenReady(list, true);
                    }
                }
            }
        });
    }

    /** A row for a file that has been deleted is not a row. */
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
            text.append(" \u00b7 index ").append(seconds(indexAt));
        }
        if (walkAt >= 0) {
            text.append(" \u00b7 scan ").append(seconds(walkAt));
        }
        if (finishedReads > 0 && finishedReads >= all.size()) {
            text.append(" \u00b7 read ").append(seconds(SystemClock.elapsedRealtime() - started));
        }
        text.append(" \u00b7 ").append(all.size()).append(" rows");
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
        try {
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
        } catch (Throwable stopping) {
            target.reading = false;
        }
    }

    @Override
    protected void onDestroy() {
        workers.shutdownNow();
        super.onDestroy();
    }

    private void buildSelectionBar() {
        if (contentFrame == null) {
            return;
        }
        selectionBar = SelectionBar.attach(this, contentFrame, new SelectionBar.Listener() {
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
        });
    }

    /** A long press starts selecting with that APK ticked; a tap installs, as it always did. */
    private void holdApk(Apk apk) {
        lastHoldAt = System.currentTimeMillis();
        String path = apk.file.getAbsolutePath();
        Diag.note("row long-press arrived: " + apk.file.getName());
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

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.menu_sort);
        menu.getMenu().add(0, 2, 1, R.string.menu_settings);
        menu.getMenu().add(0, 3, 2, R.string.menu_about);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        Actions.sortDialog(ApkListActivity.this, new Runnable() {
                            @Override
                            public void run() {
                                sortAll();
                                applyFilters();
                            }
                        });
                        return true;
                    case 2:
                        startActivity(new Intent(ApkListActivity.this, SettingsActivity.class));
                        return true;
                    case 3:
                        startActivity(new Intent(ApkListActivity.this, AboutActivity.class));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void sortAll() {
        final int key = Prefs.sortKey(this);
        final boolean ascending = Prefs.sortAscending(this);
        java.util.Collections.sort(all, new java.util.Comparator<Apk>() {
            @Override
            public int compare(Apk a, Apk b) {
                int result;
                switch (key) {
                    case Sorter.SIZE:
                        result = Long.compare(a.file.length(), b.file.length());
                        break;
                    case Sorter.DATE:
                        result = Long.compare(a.file.lastModified(), b.file.lastModified());
                        break;
                    default:
                        result = a.file.getName().compareToIgnoreCase(b.file.getName());
                        break;
                }
                return ascending ? result : -result;
            }
        });
    }

    private void applyFilters() {
        if (adapter == null) {
            return;
        }
        shown.clear();
        String needle = SearchBar.needle(query);
        for (Apk apk : all) {
            if (!filters.isEmpty() && !filters.contains(apk.state)) {
                continue;
            }
            if (!SearchBar.matches(apk.file.getName(), needle)) {
                continue;
            }
            shown.add(apk);
        }
        adapter.notifyDataSetChanged();
        if (all.isEmpty()) {
            status.setText(R.string.apk_none);
        } else if (shown.isEmpty()) {
            status.setText(R.string.apk_no_match);
        } else {
            status.setText(getString(R.string.items_count, shown.size()));
        }
    }

    private void askInstall(final File file) {
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setMessage(getString(R.string.install_question, file.getName()))
                .setNeutralButton(R.string.btn_cancel, null)
                .setNegativeButton(R.string.action_open_with, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.openWith(ApkListActivity.this, file);
                    }
                })
                .setPositiveButton(R.string.action_install, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.install(ApkListActivity.this, file);
                    }
                })
                .show();
    }

    private void showMenu(View anchor, final Apk apk) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.action_install);
        menu.getMenu().add(0, 4, 1, R.string.action_open_as);
        menu.getMenu().add(0, 2, 2, R.string.action_open_with);
        menu.getMenu().add(0, 5, 3, R.string.action_info);
        menu.getMenu().add(0, 3, 4, R.string.action_rename);
        menu.getMenu().add(0, 6, 5, R.string.action_share);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        Ui.install(ApkListActivity.this, apk.file);
                        return true;
                    case 2:
                        Ui.openWith(ApkListActivity.this, apk.file);
                        return true;
                    case 3:
                        startActivity(new Intent(ApkListActivity.this, MainActivity.class)
                                .putExtra("dir", apk.file.getParent()));
                        return true;
                    case 4:
                        Actions.openAs(ApkListActivity.this, apk.file);
                        return true;
                    case 5:
                        Actions.info(ApkListActivity.this, apk.file);
                        return true;
                    case 6:
                        Actions.share(ApkListActivity.this, apk.file);
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private final class ApkAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(ApkListActivity.this).inflate(R.layout.row_apk, parent, false);
            }
            final Apk apk = shown.get(position);

            ImageView icon = view.findViewById(R.id.apkIcon);
            CheckBox check = view.findViewById(R.id.apkCheck);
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
            }

            name.setText(apk.file.getName());
            name.setTextColor(Palette.text(ApkListActivity.this));

            String size = Fs.formatSize(apk.file.length());
            String date = DateUtils.formatDateTime(ApkListActivity.this, apk.file.lastModified(),
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH
                            | DateUtils.FORMAT_SHOW_TIME);
            String label = apk.label == null || apk.label.equals(apk.file.getName())
                    ? "" : apk.label + "  ·  ";
            detail.setText(label + size + "  ·  " + date);
            detail.setTextColor(Palette.textDim(ApkListActivity.this));

            boolean ticked = picked.contains(apk.file.getAbsolutePath());
            check.setChecked(ticked);
            check.setVisibility(selecting ? View.VISIBLE : View.GONE);
            check.setButtonTintList(ColorStateList.valueOf(Palette.accent(ApkListActivity.this)));
            view.setBackgroundColor(ticked ? Palette.selection(ApkListActivity.this)
                    : Color.TRANSPARENT);
            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        Diag.note("tap ignored, it was the release of a hold");
                        return;
                    }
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
            });

            menu.setColorFilter(Palette.textDim(ApkListActivity.this));
            menu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showMenu(v, apk);
                }
            });
            return view;
        }
    }
}
