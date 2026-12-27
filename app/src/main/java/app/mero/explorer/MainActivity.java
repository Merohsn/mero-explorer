package app.mero.explorer;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_PERMISSION = 10;
    private static final int REQ_ALL_FILES = 11;
    private static final int PASTE_NONE = 0;
    private static final int PASTE_COPY = 1;
    private static final int PASTE_MOVE = 2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    private final LinkedHashSet<String> selectedPaths = new LinkedHashSet<>();
    private final List<File> clipboard = new ArrayList<>();

    private File currentDir;
    private FileListAdapter adapter;
    private FileGridAdapter gridAdapter;
    private boolean selectionMode;
    private boolean barHidden;
    private int lastFirstVisible;
    private int pasteMode = PASTE_NONE;
    private int appliedAccent = -1;
    private boolean appliedDark;

    private LinearLayout root;
    private LinearLayout header;
    private LinearLayout bar;
    private LinearLayout banner;
    private ListView list;
    private GridView grid;
    private TextView empty;
    private TextView txtTitle;
    private TextView txtSub;
    private TextView bannerTitle;
    private TextView bannerBody;
    private ImageButton btnBack;
    private ImageButton btnMore;
    private ImageButton fab;
    private Button bannerButton;
    private ProgressBar loading;

    private static final Comparator<Item> SORT = new Comparator<Item>() {
        @Override
        public int compare(Item a, Item b) {
            boolean dirA = a.file.isDirectory();
            boolean dirB = b.file.isDirectory();
            if (dirA != dirB) {
                return dirA ? -1 : 1;
            }
            return a.name().compareToIgnoreCase(b.name());
        }
    };

    private interface Op {
        void run(Fs.Progress progress) throws Exception;
    }

    private interface NameCallback {
        void onName(String name);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        try {
            buildUi(savedInstanceState);
        } catch (Throwable failure) {
            // The browser must never show a blank window: if anything above throws, put the trace
            // on screen so it can be copied and sent, instead of "it doesn't open".
            showFailure(failure);
        }
    }

    private void buildUi(Bundle savedInstanceState) {
        setContentView(R.layout.activity_main);

        root = findViewById(R.id.root);
        header = findViewById(R.id.header);
        bar = findViewById(R.id.bar);
        banner = findViewById(R.id.banner);
        list = findViewById(R.id.list);
        grid = findViewById(R.id.grid);
        empty = findViewById(R.id.empty);
        txtTitle = findViewById(R.id.txtTitle);
        txtSub = findViewById(R.id.txtSub);
        bannerTitle = findViewById(R.id.bannerTitle);
        bannerBody = findViewById(R.id.bannerBody);
        bannerButton = findViewById(R.id.bannerButton);
        btnBack = findViewById(R.id.btnBack);
        btnMore = findViewById(R.id.btnMore);
        fab = findViewById(R.id.fab);
        loading = findViewById(R.id.loading);

        Ui.applyBars(this, header, bar);
        applyColours();
        buildBar();

        adapter = new FileListAdapter(this, items, selectedPaths);
        adapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        adapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                handleRowClick(item);
            }

            @Override
            public void onRowLongClick(Item item) {
                handleRowLongClick(item);
            }
        });
        list.setAdapter(adapter);

        gridAdapter = new FileGridAdapter(this, items, selectedPaths);
        gridAdapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                handleRowClick(item);
            }

            @Override
            public void onRowLongClick(Item item) {
                handleRowLongClick(item);
            }
        });
        gridAdapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        grid.setAdapter(gridAdapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < items.size()) {
                    Item item = items.get(position);
                    if (selectionMode) {
                        toggle(item);
                    } else if (item.file.isDirectory()) {
                        currentDir = item.file;
                        selectedPaths.clear();
                        showCurrent();
                    } else {
                        openItem(item.file);
                    }
                }
            }
        });
        AdapterView.OnItemLongClickListener longPress = new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return false;
                }
                selectionMode = true;
                setSelectionMode(true);
                toggle(items.get(position));
                showBar();
                return true;
            }
        };
        grid.setOnItemLongClickListener(longPress);

        android.widget.AbsListView.OnScrollListener scroll = new android.widget.AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(android.widget.AbsListView view, int scrollState) {
            }

            @Override
            public void onScroll(android.widget.AbsListView view, int firstVisibleItem,
                                 int visibleItemCount, int totalItemCount) {
                int delta = firstVisibleItem - lastFirstVisible;
                lastFirstVisible = firstVisibleItem;
                if (selectionMode || pasteMode != PASTE_NONE) {
                    showBar();
                    return;
                }
                if (firstVisibleItem == 0) {
                    showBar();
                } else if (delta > 1) {
                    hideBar();
                    if (fab != null && barHidden) {
                        fab.animate().cancel();
                        fab.animate().alpha(0f).setDuration(150).start();
                    }
                } else if (delta < -1) {
                    if (fab != null && barHidden) {
                        fab.animate().cancel();
                        fab.animate().alpha(1f).setDuration(150).start();
                    }
                }
            }
        };
        grid.setOnScrollListener(scroll);
        list.setOnScrollListener(scroll);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return;
                }
                Item item = items.get(position);
                if (selectionMode) {
                    toggle(item);
                } else if (item.file.isDirectory()) {
                    currentDir = item.file;
                    selectedPaths.clear();
                    showCurrent();
                } else {
                    openItem(item.file);
                }
            }
        });

        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return false;
                }
                selectionMode = true;
                setSelectionMode(true);
                toggle(items.get(position));
                return true;
            }
        });

        View.OnClickListener toggleBar = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (barHidden) {
                    showBar();
                } else {
                    hideBar();
                }
            }
        };
        txtTitle.setOnClickListener(toggleBar);
        txtSub.setOnClickListener(toggleBar);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goUp();
            }
        });

        fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddMenu(v);
            }
        });

        btnMore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });

        bannerButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestAccess();
            }
        });

        if (savedInstanceState != null) {
            String path = savedInstanceState.getString("dir");
            if (path != null) {
                currentDir = new File(path);
            }
        } else {
            String requested = getIntent() == null ? null : getIntent().getStringExtra("dir");
            if (requested != null) {
                currentDir = new File(requested);
            }
        }
        showCurrent();
    }

    private void showFailure(Throwable failure) {
        try {
            java.io.StringWriter buffer = new java.io.StringWriter();
            failure.printStackTrace(new java.io.PrintWriter(buffer));

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(0xFFFAFAFB);
            int pad = Palette.dp(this, 18);
            box.setPadding(pad, pad * 2, pad, pad);

            TextView title = new TextView(this);
            title.setText("Mero Explorer could not start");
            title.setTextSize(18);
            title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
            title.setTextColor(0xFF14141A);
            box.addView(title);

            TextView trace = new TextView(this);
            trace.setText(buffer.toString());
            trace.setTextSize(11);
            trace.setTypeface(android.graphics.Typeface.MONOSPACE);
            trace.setTextIsSelectable(true);
            trace.setTextColor(0xFF14141A);

            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            scroll.addView(trace);
            box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            final String text = buffer.toString();
            Button copy = new Button(this);
            copy.setText(R.string.crash_copy);
            copy.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.copy(MainActivity.this, text);
                    Ui.toast(MainActivity.this, getString(R.string.crash_copied));
                }
            });
            box.addView(copy);

            setContentView(box);
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getStringExtra("dir") != null) {
            setIntent(intent);
            currentDir = new File(intent.getStringExtra("dir"));
            exitSelection();
            showCurrent();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (currentDir != null) {
            outState.putString("dir", currentDir.getAbsolutePath());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appliedAccent != Prefs.accentIndex(this) || appliedDark != Palette.isDark(this)) {
            recreate();
            return;
        }
        if (hasAccess() && banner.getVisibility() == View.VISIBLE) {
            showCurrent();
        }
    }

    private void notifyBoth() {
        adapter.notifyDataSetChanged();
        if (gridAdapter != null) {
            gridAdapter.notifyDataSetChanged();
        }
    }

    private void setSelectionMode(boolean mode) {
        adapter.setSelectionMode(mode);
        if (gridAdapter != null) {
            gridAdapter.setSelectionMode(mode);
        }
    }

    private void showBar() {
        if (!barHidden) {
            return;
        }
        barHidden = false;
        bar.animate().cancel();
        bar.setVisibility(View.VISIBLE);
        bar.animate().translationY(0f).alpha(1f).setDuration(180).start();
        if (fab != null) {
            fab.animate().cancel();
            fab.animate().alpha(0f).setDuration(150).start();
        }
    }

    private void hideBar() {
        if (barHidden || selectionMode || pasteMode != PASTE_NONE || bar.getHeight() == 0) {
            return;
        }
        barHidden = true;
        bar.animate().cancel();
        bar.animate().translationY(bar.getHeight()).alpha(0f).setDuration(180).start();
        if (fab != null) {
            fab.animate().cancel();
            fab.animate().alpha(1f).setDuration(150).start();
        }
    }

    private void applyViewMode() {
        boolean gridMode = Prefs.viewMode(this) == 1;
        grid.setVisibility(gridMode ? View.VISIBLE : View.GONE);
        list.setVisibility(gridMode ? View.GONE : View.VISIBLE);
        if (gridMode) {
            gridAdapter.setSelectionMode(selectionMode);
            gridAdapter.notifyDataSetChanged();
        }
        empty.setVisibility(items.isEmpty() && banner.getVisibility() != View.VISIBLE
                ? View.VISIBLE : View.GONE);
    }

    // ---------------------------------------------------------------- colours

    private void applyColours() {
        int background = Palette.background(this);
        int accent = Palette.accent(this);
        int onAccent = Palette.onAccent(this);
        int textColour = Palette.text(this);

        root.setBackgroundColor(background);
        header.setBackgroundColor(Palette.surface(this));
        txtTitle.setTextColor(textColour);
        txtSub.setTextColor(Palette.textDim(this));
        btnBack.setColorFilter(textColour);
        btnMore.setColorFilter(textColour);

        banner.setBackgroundColor(Palette.surfaceStrong(this));
        bannerTitle.setTextColor(textColour);
        bannerBody.setTextColor(Palette.textDim(this));
        bannerButton.setBackgroundTintList(ColorStateList.valueOf(accent));
        bannerButton.setTextColor(onAccent);

        empty.setTextColor(Palette.textDim(this));
        list.setBackgroundColor(background);
        bar.setBackgroundColor(accent);
        if (fab != null) {
            fab.setBackground(Palette.circle(this, accent));
            fab.setColorFilter(onAccent);
        }

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(!Palette.isDark(this));
        controller.setAppearanceLightNavigationBars(!Palette.isDark(this));

        appliedAccent = Prefs.accentIndex(this);
        appliedDark = Palette.isDark(this);
    }

    // ---------------------------------------------------------------- permission

    private boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, REQ_ALL_FILES);
            } catch (Exception e) {
                try {
                    startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                            REQ_ALL_FILES);
                } catch (Exception second) {
                    Ui.toast(this, getString(R.string.perm_denied));
                }
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        showCurrent();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ALL_FILES || requestCode == REQ_PERMISSION) {
            showCurrent();
        }
    }

    // ---------------------------------------------------------------- listing

    private void showCurrent() {
        if (!hasAccess()) {
            banner.setVisibility(View.VISIBLE);
            banner.setBackgroundColor(Palette.surfaceStrong(this));
            items.clear();
            notifyBoth();
            loading.setVisibility(View.GONE);
            applyViewMode();
            empty.setVisibility(View.GONE);
            updateHeader();
            return;
        }
        banner.setVisibility(View.GONE);
        if (currentDir == null) {
            loadRoots();
        } else {
            loadDir(currentDir);
        }
    }

    private void loadRoots() {
        List<Item> roots = new ArrayList<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null) {
            roots.add(new Item(primary, getString(R.string.internal_storage)));
        }
        List<File> secondary = secondaryRoots();
        for (int i = 0; i < secondary.size(); i++) {
            String label = secondary.size() > 1
                    ? getString(R.string.sd_card) + " " + (i + 1)
                    : getString(R.string.sd_card);
            roots.add(new Item(secondary.get(i), label));
        }
        items.clear();
        items.addAll(roots);
        setSelectionMode(selectionMode);
        notifyBoth();
        applyViewMode();
        loading.setVisibility(View.GONE);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        updateHeader();
    }

    private void loadDir(final File dir) {
        loading.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        updateHeader();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Item> loaded = new ArrayList<>();
                String failure = null;
                try {
                    File[] children = dir.listFiles();
                    boolean showHidden = Prefs.showHidden(MainActivity.this);
                    if (children != null) {
                        for (File child : children) {
                            if (!showHidden && child.getName().startsWith(".")) {
                                continue;
                            }
                            loaded.add(new Item(child));
                        }
                    }
                    Collections.sort(loaded, Sorter.comparator(
                            Prefs.sortKey(MainActivity.this),
                            Prefs.sortAscending(MainActivity.this)));
                } catch (Throwable t) {
                    failure = t.getMessage();
                }
                final String error = failure;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        items.clear();
                        items.addAll(loaded);
                        setSelectionMode(selectionMode);
                        notifyBoth();
                        loading.setVisibility(View.GONE);
                        applyViewMode();
                        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                        updateHeader();
                        if (error != null) {
                            Ui.toast(MainActivity.this, getString(R.string.failed) + ": " + error);
                        }
                    }
                });
            }
        }).start();
    }

    private List<File> secondaryRoots() {
        List<File> out = new ArrayList<>();
        try {
            File[] dirs = getExternalFilesDirs(null);
            for (int i = 1; i < dirs.length; i++) {
                if (dirs[i] == null) {
                    continue;
                }
                String path = dirs[i].getAbsolutePath();
                int cut = path.indexOf("/Android/");
                if (cut > 0) {
                    path = path.substring(0, cut);
                }
                File candidate = new File(path);
                if (candidate.exists() && !out.contains(candidate)) {
                    out.add(candidate);
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private boolean isVolumeRoot(File dir) {
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null && primary.getAbsolutePath().equals(dir.getAbsolutePath())) {
            return true;
        }
        for (File secondary : secondaryRoots()) {
            if (secondary.getAbsolutePath().equals(dir.getAbsolutePath())) {
                return true;
            }
        }
        return false;
    }

    private void updateHeader() {
        if (selectionMode) {
            txtTitle.setText(getString(R.string.selected_count, selectedPaths.size()));
            txtSub.setText(currentDir == null ? getString(R.string.roots_title) : currentDir.getAbsolutePath());
        } else if (currentDir == null) {
            txtTitle.setText(getString(R.string.roots_title));
            txtSub.setText(Build.MANUFACTURER + " " + Build.MODEL);
        } else {
            String name = currentDir.getName();
            txtTitle.setText(name == null || name.isEmpty() ? "/" : name);
            txtSub.setText(currentDir.getAbsolutePath());
        }
    }

    private void goUp() {
        if (selectionMode) {
            exitSelection();
            return;
        }
        if (currentDir == null) {
            finish();
            return;
        }
        if (isVolumeRoot(currentDir)) {
            currentDir = null;
            showCurrent();
            return;
        }
        File parent = currentDir.getParentFile();
        currentDir = parent;
        showCurrent();
    }

    // ---------------------------------------------------------------- selection

    private void showAddMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.action_new_folder);
        menu.getMenu().add(0, 2, 1, R.string.action_new_file);
        if (!clipboard.isEmpty()) {
            menu.getMenu().add(0, 3, 2, R.string.action_paste_here);
        }
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        newFolder();
                        return true;
                    case 2:
                        newFile();
                        return true;
                    case 3:
                        if (pasteMode == PASTE_NONE) {
                            pasteMode = PASTE_COPY;
                        }
                        doPaste();
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void newFile() {
        if (currentDir == null) {
            return;
        }
        askName(R.string.dialog_new_file, "", R.string.btn_create, new NameCallback() {
            @Override
            public void onName(String name) {
                if (!validName(name)) {
                    return;
                }
                File target = new File(currentDir, name);
                if (target.exists()) {
                    Ui.toast(MainActivity.this, getString(R.string.name_in_use));
                    return;
                }
                try {
                    if (target.createNewFile()) {
                        showCurrent();
                    } else {
                        Ui.toast(MainActivity.this, getString(R.string.failed));
                    }
                } catch (Throwable t) {
                    Ui.toast(MainActivity.this, getString(R.string.failed));
                }
            }
        });
    }

    private void toggle(Item item) {
        String path = item.path();
        if (selectedPaths.contains(path)) {
            selectedPaths.remove(path);
        } else {
            selectedPaths.add(path);
        }
        if (selectedPaths.isEmpty()) {
            selectionMode = false;
        }
        setSelectionMode(selectionMode);
        notifyBoth();
        updateHeader();
    }

    private void exitSelection() {
        selectionMode = false;
        selectedPaths.clear();
        setSelectionMode(false);
        notifyBoth();
        updateHeader();
    }

    private List<File> selectedFiles() {
        List<File> out = new ArrayList<>();
        for (Item item : items) {
            if (selectedPaths.contains(item.path())) {
                out.add(item.file);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- bottom bar

    private void buildBar() {
        bar.removeAllViews();
        int onAccent = Palette.onAccent(this);
        if (pasteMode != PASTE_NONE) {
            LinearLayout row = newRow();
            row.addView(Ui.chip(this, R.drawable.ic_check, getString(R.string.action_paste_here), onAccent,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            doPaste();
                        }
                    }));
            row.addView(Ui.chip(this, R.drawable.ic_back, getString(R.string.action_cancel), onAccent,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            pasteMode = PASTE_NONE;
                            clipboard.clear();
                            buildBar();
                            updateHeader();
                        }
                    }));
            return;
        }
        LinearLayout first = newRow();
        first.addView(Ui.chip(this, R.drawable.ic_newfolder, getString(R.string.action_new_folder), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        newFolder();
                    }
                }));
        first.addView(Ui.chip(this, R.drawable.ic_folder, getString(R.string.action_open), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openSelection();
                    }
                }));
        first.addView(Ui.chip(this, R.drawable.ic_copy, getString(R.string.action_copy), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startPaste(PASTE_COPY);
                    }
                }));
        first.addView(Ui.chip(this, R.drawable.ic_cut, getString(R.string.action_cut), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startPaste(PASTE_MOVE);
                    }
                }));
        first.addView(Ui.chip(this, R.drawable.ic_move, getString(R.string.action_move), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startPaste(PASTE_MOVE);
                    }
                }));

        LinearLayout second = newRow();
        second.addView(Ui.chip(this, R.drawable.ic_delete, getString(R.string.action_delete), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmDelete();
                    }
                }));
        second.addView(Ui.chip(this, R.drawable.ic_rename, getString(R.string.action_rename), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        rename();
                    }
                }));
        second.addView(Ui.chip(this, R.drawable.ic_zip, getString(R.string.action_zip), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        zipSelection();
                    }
                }));
        second.addView(Ui.chip(this, R.drawable.ic_unzip, getString(R.string.action_unzip), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        unzipSelection();
                    }
                }));
        second.addView(Ui.chip(this, R.drawable.ic_search, getString(R.string.action_search), onAccent,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openSearch();
                    }
                }));
    }

    private LinearLayout newRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        bar.addView(row);
        return row;
    }

    private void openSelection() {
        List<File> files = selectedFiles();
        if (files.size() != 1) {
            Ui.toast(this, getString(files.isEmpty() ? R.string.nothing_selected : R.string.action_open));
            return;
        }
        File file = files.get(0);
        if (file.isDirectory()) {
            currentDir = file;
            exitSelection();
            showCurrent();
        } else {
            Ui.openFile(this, file);
        }
    }

    private void selectSingle(Item item) {
        selectionMode = true;
        selectedPaths.clear();
        selectedPaths.add(item.path());
        setSelectionMode(true);
        notifyBoth();
        updateHeader();
    }

    private void showRowMenu(final Item item, View anchor) {
        final boolean dir = item.file.isDirectory();
        final boolean apk = !dir && item.file.getName().toLowerCase().endsWith(".apk");
        PopupMenu menu = new PopupMenu(this, anchor);
        int order = 0;
        if (apk) {
            menu.getMenu().add(0, 20, order++, R.string.action_install);
        }
        if (dir) {
            menu.getMenu().add(0, 3, order++, R.string.action_jump_to);
        } else {
            menu.getMenu().add(0, 1, order++, R.string.action_open_as);
            menu.getMenu().add(0, 2, order++, R.string.action_open_with);
        }
        menu.getMenu().add(0, 4, order++, R.string.action_info);
        if (!dir) {
            menu.getMenu().add(0, 5, order++, R.string.action_rename);
        }
        menu.getMenu().add(0, 6, order++, R.string.action_copy);
        menu.getMenu().add(0, 7, order++, R.string.action_cut);
        menu.getMenu().add(0, 8, order++, R.string.action_delete);
        if (!dir) {
            menu.getMenu().add(0, 9, order++, R.string.action_compress);
        }
        menu.getMenu().add(0, 10, order++, R.string.action_share);
        if (dir) {
            boolean saved = Prefs.bookmarks(this).contains(item.path());
            menu.getMenu().add(0, 11, order, saved
                    ? R.string.menu_bookmark_remove : R.string.menu_bookmark_add);
        }
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem choice) {
                switch (choice.getItemId()) {
                    case 1:
                        Actions.openAs(MainActivity.this, item.file);
                        return true;
                    case 2:
                        Ui.openWith(MainActivity.this, item.file);
                        return true;
                    case 3:
                        currentDir = item.file;
                        exitSelection();
                        showCurrent();
                        return true;
                    case 4:
                        Actions.info(MainActivity.this, item.file);
                        return true;
                    case 5:
                        selectSingle(item);
                        rename();
                        return true;
                    case 6:
                        selectSingle(item);
                        startPaste(PASTE_COPY);
                        return true;
                    case 7:
                        selectSingle(item);
                        startPaste(PASTE_MOVE);
                        return true;
                    case 8:
                        selectSingle(item);
                        confirmDelete();
                        return true;
                    case 9:
                        selectSingle(item);
                        zipSelection();
                        return true;
                    case 10:
                        Actions.share(MainActivity.this, item.file);
                        return true;
                    case 11:
                        if (Prefs.bookmarks(MainActivity.this).contains(item.path())) {
                            Prefs.removeBookmark(MainActivity.this, item.path());
                        } else {
                            Prefs.addBookmark(MainActivity.this, item.path());
                        }
                        return true;
                    case 20:
                        Ui.install(MainActivity.this, item.file);
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 20, 0, Prefs.viewMode(this) == 1 ? R.string.menu_list : R.string.menu_grid);
        menu.getMenu().add(0, 21, 1, R.string.menu_sort);
        menu.getMenu().add(0, 1, 2, R.string.menu_select_all);
        menu.getMenu().add(0, 2, 3, R.string.menu_refresh);
        menu.getMenu().add(0, 3, 4, Prefs.showHidden(this)
                ? R.string.menu_hidden_hide : R.string.menu_hidden_show);
        menu.getMenu().add(0, 4, 5, R.string.menu_settings);
        menu.getMenu().add(0, 5, 6, R.string.menu_about);
        if (currentDir != null) {
            boolean saved = Prefs.bookmarks(this).contains(currentDir.getAbsolutePath());
            menu.getMenu().add(0, 6, 7, saved ? R.string.menu_bookmark_remove : R.string.menu_bookmark_add);
        }
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                switch (item.getItemId()) {
                    case 20:
                        Prefs.setViewMode(MainActivity.this, Prefs.viewMode(MainActivity.this) == 1 ? 0 : 1);
                        applyViewMode();
                        return true;
                    case 21:
                        Actions.sortDialog(MainActivity.this, new Runnable() {
                            @Override
                            public void run() {
                                showCurrent();
                            }
                        });
                        return true;
                    case 1:
                        selectAll();
                        return true;
                    case 2:
                        showCurrent();
                        return true;
                    case 3:
                        Prefs.setShowHidden(MainActivity.this, !Prefs.showHidden(MainActivity.this));
                        showCurrent();
                        return true;
                    case 4:
                        startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        return true;
                    case 5:
                        startActivity(new Intent(MainActivity.this, AboutActivity.class));
                        return true;
                    case 6:
                        if (currentDir != null) {
                            String path = currentDir.getAbsolutePath();
                            if (Prefs.bookmarks(MainActivity.this).contains(path)) {
                                Prefs.removeBookmark(MainActivity.this, path);
                            } else {
                                Prefs.addBookmark(MainActivity.this, path);
                            }
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void selectAll() {
        selectedPaths.clear();
        for (Item item : items) {
            selectedPaths.add(item.path());
        }
        selectionMode = !selectedPaths.isEmpty();
        setSelectionMode(selectionMode);
        showBar();
        notifyBoth();
        updateHeader();
    }

    // ---------------------------------------------------------------- actions

    private void openFile(File file) {
        Ui.openFile(this, file);
    }

    private void handleRowLongClick(Item item) {
        selectionMode = true;
        setSelectionMode(true);
        toggle(item);
        showBar();
    }

    private void handleRowClick(Item item) {
        if (selectionMode) {
            toggle(item);
            return;
        }
        if (item.file.isDirectory()) {
            currentDir = item.file;
            selectedPaths.clear();
            showCurrent();
        } else {
            openItem(item.file);
        }
    }

    private void openItem(final File file) {
        if (file.isDirectory()) {
            currentDir = file;
            selectedPaths.clear();
            showCurrent();
            return;
        }
        if (file.getName().toLowerCase().endsWith(".apk")) {
            showApkDialog(file);
            return;
        }
        openFile(file);
    }

    private void showApkDialog(final File file) {
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setMessage(getString(R.string.install_question, file.getName()))
                .setNeutralButton(R.string.btn_cancel, null)
                .setNegativeButton(R.string.action_open_with, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.openWith(MainActivity.this, file);
                    }
                })
                .setPositiveButton(R.string.action_install, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.install(MainActivity.this, file);
                    }
                })
                .show();
    }

    private void openSearch() {
        Intent intent = new Intent(this, SearchActivity.class);
        File start = currentDir != null ? currentDir : Environment.getExternalStorageDirectory();
        intent.putExtra("root", start == null ? "/" : start.getAbsolutePath());
        startActivity(intent);
    }

    private void newFolder() {
        if (currentDir == null) {
            return;
        }
        askName(R.string.dialog_new_folder, "", R.string.btn_create, new NameCallback() {
            @Override
            public void onName(String name) {
                if (!validName(name)) {
                    return;
                }
                File target = new File(currentDir, name);
                if (target.exists()) {
                    Ui.toast(MainActivity.this, getString(R.string.name_in_use));
                    return;
                }
                if (target.mkdirs()) {
                    loadDir(currentDir);
                } else {
                    Ui.toast(MainActivity.this, getString(R.string.failed));
                }
            }
        });
    }

    private void rename() {
        List<File> files = selectedFiles();
        if (files.size() != 1) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        final File file = files.get(0);
        askName(R.string.dialog_rename, file.getName(), R.string.btn_rename, new NameCallback() {
            @Override
            public void onName(String name) {
                if (!validName(name) || name.equals(file.getName())) {
                    return;
                }
                File target = new File(file.getParentFile(), name);
                if (target.exists()) {
                    Ui.toast(MainActivity.this, getString(R.string.name_in_use));
                    return;
                }
                if (file.renameTo(target)) {
                    exitSelection();
                    showCurrent();
                } else {
                    Ui.toast(MainActivity.this, getString(R.string.failed));
                }
            }
        });
    }

    private boolean validName(String name) {
        if (name == null || name.trim().isEmpty()) {
            Ui.toast(this, getString(R.string.err_generic));
            return false;
        }
        if (name.contains("/") || name.contains("\u0000")) {
            Ui.toast(this, getString(R.string.err_generic));
            return false;
        }
        return true;
    }

    private void startPaste(int mode) {
        List<File> files = selectedFiles();
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        clipboard.clear();
        clipboard.addAll(files);
        pasteMode = mode;
        selectionMode = false;
        selectedPaths.clear();
        setSelectionMode(false);
        notifyBoth();
        buildBar();
        showBar();
        updateHeader();
        Ui.toast(this, mode == PASTE_MOVE ? getString(R.string.op_move_title)
                : getString(R.string.op_copy_title));
    }

    private void doPaste() {
        final File target = currentDir;
        if (target == null || clipboard.isEmpty()) {
            pasteMode = PASTE_NONE;
            buildBar();
            return;
        }
        final boolean move = pasteMode == PASTE_MOVE;
        final List<File> sources = new ArrayList<>(clipboard);
        pasteMode = PASTE_NONE;
        clipboard.clear();
        buildBar();
        runOp(move ? R.string.op_move_title : R.string.op_copy_title, new Op() {
            @Override
            public void run(Fs.Progress progress) throws Exception {
                for (File source : sources) {
                    if (progress.cancelled()) {
                        throw new Fs.Cancelled();
                    }
                    File parent = source.getParentFile();
                    if (parent != null && parent.getAbsolutePath().equals(target.getAbsolutePath())) {
                        continue;
                    }
                    File destination = Fs.uniqueTarget(target, source.getName());
                    if (move) {
                        Fs.moveRecursive(source, destination, progress);
                    } else {
                        Fs.copyRecursive(source, destination, progress);
                    }
                }
            }
        }, null);
    }

    private void confirmDelete() {
        final List<File> files = selectedFiles();
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(getString(R.string.confirm_delete_body, files.size()))
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        doDelete(files);
                    }
                })
                .show();
    }

    private void doDelete(final List<File> files) {
        runOp(R.string.op_delete_title, new Op() {
            @Override
            public void run(Fs.Progress progress) {
                for (File file : files) {
                    if (progress.cancelled()) {
                        throw new Fs.Cancelled();
                    }
                    if (!Trash.moveToBin(MainActivity.this, file)) {
                        throw new RuntimeException(file.getName());
                    }
                }
            }
        }, new Runnable() {
            @Override
            public void run() {
                exitSelection();
                Ui.toast(MainActivity.this, getString(R.string.moved_to_bin));
            }
        });
    }

    private void zipSelection() {
        final List<File> files = selectedFiles();
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        if (currentDir == null) {
            return;
        }
        String base;
        if (files.size() == 1) {
            String name = files.get(0).getName();
            int dot = name.lastIndexOf('.');
            base = dot > 0 ? name.substring(0, dot) : name;
        } else {
            base = currentDir.getName() == null || currentDir.getName().isEmpty()
                    ? "archive" : currentDir.getName();
        }
        askName(R.string.dialog_zip_name, base + ".zip", R.string.btn_create, new NameCallback() {
            @Override
            public void onName(String name) {
                if (!validName(name)) {
                    return;
                }
                final String archive = name.toLowerCase().endsWith(".zip") ? name : name + ".zip";
                final File dir = currentDir;
                runOp(R.string.op_zip_title, new Op() {
                    @Override
                    public void run(Fs.Progress progress) throws Exception {
                        Fs.zip(files, Fs.uniqueTarget(dir, archive), progress);
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        exitSelection();
                    }
                });
            }
        });
    }

    private void unzipSelection() {
        List<File> files = selectedFiles();
        if (files.size() != 1 || currentDir == null) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        final File archive = files.get(0);
        if (!archive.isFile() || !archive.getName().toLowerCase().endsWith(".zip")) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirm_unzip_title)
                .setMessage(getString(R.string.confirm_unzip_body, archive.getName()))
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final File dir = currentDir;
                        runOp(R.string.op_unzip_title, new Op() {
                            @Override
                            public void run(Fs.Progress progress) throws Exception {
                                Fs.unzip(archive, dir, progress);
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                exitSelection();
                            }
                        });
                    }
                })
                .show();
    }

    private void askName(int titleRes, String initial, int positiveRes, final NameCallback callback) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(initial == null ? "" : initial);
        if (initial != null) {
            input.setSelection(initial.length());
        }
        input.setTextSize(16);
        int pad = Palette.dp(this, 18);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(pad, pad / 2, pad, 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(wrapper)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(positiveRes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        callback.onName(input.getText().toString().trim());
                    }
                })
                .show();
    }

    // ---------------------------------------------------------------- operations

    private void runOp(int titleRes, final Op op, final Runnable after) {
        final View content = getLayoutInflater().inflate(R.layout.dialog_progress, null);
        final TextView text = content.findViewById(R.id.progressText);
        final ProgressBar progressBar = content.findViewById(R.id.progressBar);
        progressBar.setMax(100);
        text.setText(R.string.working);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(content)
                .setCancelable(true)
                .create();
        final boolean[] cancelFlag = {false};
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface d) {
                cancelFlag[0] = true;
            }
        });
        dialog.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                String failure = null;
                boolean cancelled = false;
                try {
                    op.run(new Fs.Progress() {
                        @Override
                        public void step(final String name, final long done, final long total) {
                            ui.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (total > 0) {
                                        int percent = (int) Math.min(100, done * 100 / total);
                                        progressBar.setProgress(percent);
                                        text.setText(getString(R.string.progress_line, name, percent));
                                    } else {
                                        text.setText(name);
                                    }
                                }
                            });
                        }

                        @Override
                        public boolean cancelled() {
                            return cancelFlag[0];
                        }
                    });
                } catch (Fs.Cancelled c) {
                    cancelled = true;
                } catch (Throwable t) {
                    failure = t.getMessage() == null ? t.toString() : t.getMessage();
                }
                final String error = failure;
                final boolean wasCancelled = cancelled;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        try {
                            dialog.dismiss();
                        } catch (Throwable ignored) {
                        }
                        if (after != null) {
                            after.run();
                        }
                        showCurrent();
                        if (wasCancelled) {
                            Ui.toast(MainActivity.this, getString(R.string.cancelled));
                        } else if (error != null) {
                            Ui.toast(MainActivity.this, getString(R.string.failed) + ": " + error);
                        }
                    }
                });
            }
        }).start();
    }
}
