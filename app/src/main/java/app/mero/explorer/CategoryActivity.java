package app.mero.explorer;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** One home-screen category, filled from the phone's own index or a bounded scan. */
public class CategoryActivity extends AppCompatActivity {

    public static final String EXTRA_KIND = "kind";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    /** Everything this view holds; what is shown is this, narrowed by the search bar. */
    private final List<Item> allItems = new ArrayList<>();
    private String query = "";
    private int kind = Index.IMAGES;
    private FileListAdapter adapter;
    private FileGridAdapter gridAdapter;
    private GridView grid;
    /** Images and Videos open as the folders they live in, the way the APKs screen gathers APKs. */
    private final List<FolderRow> folders = new ArrayList<>();
    private FolderAdapter folderAdapter;
    private FolderGridAdapter folderGridAdapter;
    private boolean grouped;
    /** Ticked paths on this screen. A tap ticks; nothing here opens a file by itself. */
    private final LinkedHashSet<String> picked = new LinkedHashSet<>();
    private boolean selecting;
    private View selectionBar;
    /** This screen's own grid/list memory, so it never moves the rest of the app. */
    private String viewKey = "images";
    private ImageButton viewToggle;
    private FrameLayout contentFrame;
    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private TextView status;
    private ProgressBar progress;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeList;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeGrid;
    private volatile boolean running = true;
    /** Where the listing was scrolled to, so a refresh comes back to the same place. */
    private int keepPosition = -1;
    private int keepOffset;
    /** A pull-down refresh: no centre spinner and no second entrance, the pull itself is the sign. */
    private boolean quietReload;

    private long touchDownAt;
    private float touchDownX;
    private float touchDownY;
    private int touchMoves;
    private float touchTravel;
    private static final long HOLD_MS = 480;
    private static final int HOLD_SLOP_DP = 26;
    private float touchDownScreenY;
    private boolean holdFired;
    private final Runnable holdCheck = new Runnable() {
        @Override
        public void run() {
            if (touchDownAt == 0 || holdFired) {
                return;
            }
            holdFired = true;
            android.widget.AbsListView view = Prefs.viewModeFor(CategoryActivity.this, viewKey) == 1
                    ? grid : (ListView) findViewById(R.id.categoryList);
            if (view == null) {
                return;
            }
            int[] where = new int[2];
            view.getLocationOnScreen(where);
            float y = touchDownScreenY - where[1];
            int position = -1;
            for (int i = 0; i < view.getChildCount(); i++) {
                View child = view.getChildAt(i);
                if (child != null && y >= child.getTop() && y <= child.getBottom()) {
                    position = view.getFirstVisiblePosition() + i;
                    break;
                }
            }
            Diag.note("window hold fired, row " + position);
            if (position < 0) {
                return;
            }
            if (grouped) {
                if (position < folders.size()) {
                    holdPath(folders.get(position).dir.getAbsolutePath());
                }
                return;
            }
            if (position < items.size()) {
                holdPath(items.get(position).path());
            }
        }
    };
    /** When the last long press was handled, so the release that follows cannot undo it. */
    private long lastHoldAt;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            touchDownX = event.getX();
            touchDownY = event.getY();
            touchMoves = 0;
            touchTravel = 0f;
            Diag.note("down code 0 at " + (int) touchDownX + "," + (int) touchDownY);
        } else if (action == android.view.MotionEvent.ACTION_MOVE) {
            touchMoves++;
            float dx = event.getX() - touchDownX;
            float dy = event.getY() - touchDownY;
            touchTravel = Math.max(touchTravel, (float) Math.sqrt(dx * dx + dy * dy));
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("up code 1 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel + "px");
            touchDownAt = 0;
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("cancel code 3 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel + "px");
            touchDownAt = 0;
        }
        return super.dispatchTouchEvent(event);
    }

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
        swipeList = findViewById(R.id.swipeCategoryList);
        swipeGrid = findViewById(R.id.swipeCategoryGrid);
        tintRefresh(swipeList);
        tintRefresh(swipeGrid);
        androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener pull =
                new androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener() {
                    @Override
                    public void onRefresh() {
                        reload(true);
                    }
                };
        if (swipeList != null) {
            swipeList.setOnRefreshListener(pull);
        }
        if (swipeGrid != null) {
            swipeGrid.setOnRefreshListener(pull);
        }
        SearchBar.wire(findViewById(R.id.searchBar), new SearchBar.OnQuery() {
            @Override
            public void onQuery(String text) {
                setQuery(text);
            }
        });

        kind = getIntent().getIntExtra(EXTRA_KIND, Index.IMAGES);
        viewKey = viewKeyFor(kind);

        Ui.padRoot(this, root);
        headerTitle.setText(titleFor(kind));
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

        viewToggle = findViewById(R.id.btnSimpleView);
        viewToggle.setVisibility(View.VISIBLE);
        viewToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int next = Prefs.viewModeFor(CategoryActivity.this, viewKey) == 1 ? 0 : 1;
                Prefs.setOwnViewMode(CategoryActivity.this, viewKey, next);
                applyViewMode();
            }
        });

        applyColours();

        adapter = new FileListAdapter(this, items, picked);
        adapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        adapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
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
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                holdPath(item.path());
            }
        });
        final ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);
        ((LongPressList) list).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0) {
                    Diag.note("hold on a category row with nothing behind it");
                    return;
                }
                if (grouped) {
                    // Images and Videos show folders here, not files.
                    if (position < folders.size()) {
                        Diag.note("hold selected folder " + folders.get(position).dir.getName());
                        holdPath(folders.get(position).dir.getAbsolutePath());
                    }
                    return;
                }
                if (position >= items.size()) {
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (grouped || position < 0 || position >= items.size()) {
                    return false;
                }
                holdPath(items.get(position).path());
                return true;
            }
        });

        grid = findViewById(R.id.categoryGrid);
        gridAdapter = new FileGridAdapter(this, items, picked);
        gridAdapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        gridAdapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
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
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                holdPath(item.path());
            }
        });
        grid.setAdapter(gridAdapter);
        ((LongPressGrid) grid).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0) {
                    Diag.note("hold on a category tile with nothing behind it");
                    return;
                }
                if (grouped) {
                    if (position < folders.size()) {
                        Diag.note("hold selected folder " + folders.get(position).dir.getName());
                        holdPath(folders.get(position).dir.getAbsolutePath());
                    }
                    return;
                }
                if (position >= items.size()) {
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (grouped || position < 0 || position >= items.size()) {
                    return false;
                }
                holdPath(items.get(position).path());
                return true;
            }
        });

        AdapterView.OnItemClickListener click = new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (grouped) {
                    // The folder rows carry their own click; this list shows folders, not files.
                    return;
                }
                if (position < 0 || position >= items.size()) {
                    return;
                }
                if (System.currentTimeMillis() - lastHoldAt < 900) {
                    Diag.note("list tap ignored, it was the release of a hold");
                    return;
                }
                if (selecting) {
                    togglePath(items.get(position).path());
                    return;
                }
                openItem(items.get(position));
            }
        };
        list.setOnItemClickListener(click);
        grid.setOnItemClickListener(click);

        ImageButton more = findViewById(R.id.btnSimpleMore);
        more.setVisibility(View.VISIBLE);
        more.setColorFilter(Palette.text(this));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });
        grouped = kind == Index.IMAGES || kind == Index.VIDEOS;
        folderAdapter = new FolderAdapter();
        folderGridAdapter = new FolderGridAdapter();
        buildSelectionBar();
        applyViewMode();
        load();
    }

    /** One view memory per screen: Images, Videos, Audio, Archives, Documents, APKs and the rest. */
    private static String viewKeyFor(int kind) {
        switch (kind) {
            case Index.VIDEOS:
                return "videos";
            case Index.AUDIO:
                return "audio";
            case Index.ARCHIVES:
                return "archives";
            case Index.DOCUMENTS:
                return "documents";
            case Index.APKS:
                return "apks";
            case Index.RECENT:
                return "recent";
            case Index.CLEAN:
                return "clean";
            default:
                return "images";
        }
    }

    private int titleFor(int kind) {
        switch (kind) {
            case Index.VIDEOS:
                return R.string.category_videos;
            case Index.AUDIO:
                return R.string.category_audio;
            case Index.ARCHIVES:
                return R.string.category_archives;
            case Index.DOCUMENTS:
                return R.string.category_documents;
            case Index.APKS:
                return R.string.category_apks;
            case Index.RECENT:
                return R.string.category_recent;
            case Index.CLEAN:
                return R.string.clean_title;
            default:
                return R.string.category_images;
        }
    }

    private void applyColours() {
        int text = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        ImageButton toggle = findViewById(R.id.btnSimpleView);
        if (toggle != null) {
            toggle.setColorFilter(text);
        }
        status.setTextColor(Palette.textDim(this));
        findViewById(R.id.categoryList).setBackgroundColor(Palette.background(this));
    }

    private void buildSelectionBar() {
        if (contentFrame == null) {
            return;
        }
        selectionBar = SelectionBar.attach(this, contentFrame, new SelectionBar.Listener() {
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
        });
    }

    /** A long press starts selecting with that item ticked. A tap opens, as it always did. */
    private void holdPath(String path) {
        lastHoldAt = System.currentTimeMillis();
        Diag.note("hold: " + path);
        if (selecting) {
            togglePath(path);
            return;
        }
        picked.clear();
        picked.add(path);
        selecting = true;
        applySelection();
        noteSelectionLater();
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

    private void noteSelectionLater() {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                Diag.note("a moment later: selecting " + (selecting ? "on" : "off")
                        + ", ticks " + picked.size());
            }
        }, 350);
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

    private void openItem(Item item) {
        if (item.file.isDirectory()) {
            Ui.openFolder(this, item.file);
        } else {
            Ui.openFile(this, item.file);
        }
    }

    private void applyViewMode() {
        boolean gridMode = Prefs.viewModeFor(this, viewKey) == 1;
        if (viewToggle != null) {
            viewToggle.setImageResource(gridMode ? R.drawable.ic_list : R.drawable.ic_grid);
        }
        if (grouped && !searching()) {
            ListView list = findViewById(R.id.categoryList);
            applyListingVisibility(gridMode);
            if (gridMode) {
                grid.setAdapter(folderGridAdapter);
                folderGridAdapter.notifyDataSetChanged();
            } else {
                list.setAdapter(folderAdapter);
                folderAdapter.notifyDataSetChanged();
            }
            return;
        }
        applyListingVisibility(gridMode);
        // The flat list is what shows while searching, even in a view that normally groups.
        if (gridMode) {
            if (grid.getAdapter() != gridAdapter) {
                grid.setAdapter(gridAdapter);
        ((LongPressGrid) grid).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0) {
                    Diag.note("hold on a category tile with nothing behind it");
                    return;
                }
                if (grouped) {
                    if (position < folders.size()) {
                        Diag.note("hold selected folder " + folders.get(position).dir.getName());
                        holdPath(folders.get(position).dir.getAbsolutePath());
                    }
                    return;
                }
                if (position >= items.size()) {
                    return;
                }
                Diag.note("hold selected " + items.get(position).file.getName());
                holdPath(items.get(position).path());
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (grouped || position < 0 || position >= items.size()) {
                    return false;
                }
                holdPath(items.get(position).path());
                return true;
            }
        });
            }
            gridAdapter.notifyDataSetChanged();
        } else {
            ListView flat = findViewById(R.id.categoryList);
            if (flat.getAdapter() != adapter) {
                flat.setAdapter(adapter);
            }
            adapter.notifyDataSetChanged();
        }
    }

    /** The list and the grid, and the pull-to-refresh around each of them, follow the view mode. */
    private void applyListingVisibility(boolean gridMode) {
        View list = findViewById(R.id.categoryList);
        if (list != null) {
            list.setVisibility(gridMode ? View.GONE : View.VISIBLE);
        }
        if (grid != null) {
            grid.setVisibility(gridMode ? View.VISIBLE : View.GONE);
        }
        if (swipeList != null) {
            swipeList.setVisibility(gridMode ? View.GONE : View.VISIBLE);
        }
        if (swipeGrid != null) {
            swipeGrid.setVisibility(gridMode ? View.VISIBLE : View.GONE);
        }
    }

    private void tintRefresh(androidx.swiperefreshlayout.widget.SwipeRefreshLayout view) {
        if (view == null) {
            return;
        }
        view.setColorSchemeColors(Palette.accent(this));
        view.setProgressBackgroundColorSchemeColor(Palette.surfaceHigh(this));
    }

    /** Whichever of the two listings is on screen right now. */
    private android.widget.AbsListView visibleList() {
        return Prefs.viewModeFor(this, viewKey) == 1 ? grid : (ListView) findViewById(R.id.categoryList);
    }

    private void captureScroll() {
        android.widget.AbsListView view = visibleList();
        if (view == null) {
            return;
        }
        keepPosition = view.getFirstVisiblePosition();
        View top = view.getChildAt(0);
        keepOffset = top == null ? 0 : top.getTop();
    }

    private void restoreScroll() {
        if (keepPosition < 0) {
            return;
        }
        android.widget.AbsListView view = visibleList();
        if (view == null) {
            return;
        }
        view.setSelectionFromTop(keepPosition, keepOffset);
        keepPosition = -1;
    }

    private void stopRefreshing() {
        if (swipeList != null) {
            swipeList.setRefreshing(false);
        }
        if (swipeGrid != null) {
            swipeGrid.setRefreshing(false);
        }
    }

    /** Pull down: read what is on disk again, keeping the place and the ticks. */
    private void reload(boolean quiet) {
        if (quiet) {
            captureScroll();
        }
        load(quiet);
    }

    private void notifyBoth() {
        adapter.notifyDataSetChanged();
        if (gridAdapter != null) {
            gridAdapter.notifyDataSetChanged();
        }
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, Prefs.viewModeFor(this, viewKey) == 1
                ? R.string.menu_list : R.string.menu_grid);
        menu.getMenu().add(0, 2, 1, R.string.menu_sort);
        menu.getMenu().add(0, 3, 2, R.string.menu_settings);
        if (kind == Index.IMAGES || kind == Index.VIDEOS) {
            menu.getMenu().add(0, 5, 3, grouped ? R.string.show_all_files
                    : R.string.group_by_folder);
        }
        menu.getMenu().add(0, 4, 4, R.string.menu_about);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        Prefs.setOwnViewMode(CategoryActivity.this, viewKey,
                                Prefs.viewModeFor(CategoryActivity.this, viewKey) == 1 ? 0 : 1);
                        applyViewMode();
                        return true;
                    case 2:
                        Actions.sortDialog(CategoryActivity.this, new Runnable() {
                            @Override
                            public void run() {
                                load();
                            }
                        });
                        return true;
                    case 3:
                        startActivity(new Intent(CategoryActivity.this, SettingsActivity.class));
                        return true;
                    case 5:
                        grouped = !grouped;
                        applyViewMode();
                        showResults();
                        return true;
                    case 4:
                        startActivity(new Intent(CategoryActivity.this, AboutActivity.class));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void showRowMenu(final Item item, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (item.file.isDirectory()) {
            menu.getMenu().add(0, 1, 0, R.string.action_jump_to);
            menu.getMenu().add(0, 2, 1, R.string.action_info);
            menu.getMenu().add(0, 3, 2, R.string.action_share);
        } else {
            menu.getMenu().add(0, 4, 0, R.string.action_open_as);
            menu.getMenu().add(0, 5, 1, R.string.action_open_with);
            menu.getMenu().add(0, 2, 2, R.string.action_info);
            menu.getMenu().add(0, 3, 3, R.string.action_share);
            menu.getMenu().add(0, 6, 4, R.string.action_rename);
        }
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem choice) {
                switch (choice.getItemId()) {
                    case 1:
                        Ui.openFolder(CategoryActivity.this, item.file);
                        return true;
                    case 2:
                        Actions.info(CategoryActivity.this, item.file);
                        return true;
                    case 3:
                        Actions.share(CategoryActivity.this, item.file);
                        return true;
                    case 4:
                        Actions.openAs(CategoryActivity.this, item.file);
                        return true;
                    case 5:
                        Ui.openWith(CategoryActivity.this, item.file);
                        return true;
                    case 6:
                        startActivity(new Intent(CategoryActivity.this, MainActivity.class)
                                .putExtra("dir", item.file.getParent()));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void load() {
        load(false);
    }

    private void load(final boolean quiet) {
        quietReload = quiet;
        if (!quiet) {
            progress.setVisibility(View.VISIBLE);
            status.setText(R.string.category_scanning);
        }
        final int requested = kind;
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<File> found = new ArrayList<>();
                boolean cancelled = false;
                try {
                    found = Index.load(CategoryActivity.this, requested, new Fs.Progress() {
                        @Override
                        public void step(final String name, long done, long total) {
                            ui.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!isFinishing()) {
                                        status.setText(name);
                                    }
                                }
                            });
                        }

                        @Override
                        public boolean cancelled() {
                            return !running;
                        }
                    });
                } catch (Fs.Cancelled c) {
                    cancelled = true;
                } catch (Throwable ignored) {
                }
                final List<File> result = found;
                final boolean wasCancelled = cancelled;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        stopRefreshing();
                        allItems.clear();
                        for (File file : result) {
                            allItems.add(new Item(file));
                        }
                        Collections.sort(allItems, Sorter.comparator(Prefs.sortKey(CategoryActivity.this),
                                Prefs.sortAscending(CategoryActivity.this)));
                        // Images and Videos show their folders from the first moment, with no
                        // menu trip needed.
                        applyQuery(true);
                        restoreScroll();
                        if (wasCancelled) {
                            status.setText(R.string.cancelled);
                        } else if (allItems.isEmpty()) {
                            status.setText(requested == Index.CLEAN ? R.string.clean_empty
                                    : R.string.category_empty);
                        }
                    }
                });
            }
        }).start();
    }

    /** One row per folder the pictures or videos live in, newest folder first, with a count. */
    private void groupIntoFolders() {
        folders.clear();
        java.util.LinkedHashMap<String, FolderRow> byPath = new java.util.LinkedHashMap<>();
        for (Item item : items) {
            File parent = item.file.getParentFile();
            if (parent == null) {
                continue;
            }
            String path = parent.getAbsolutePath();
            FolderRow row = byPath.get(path);
            if (row == null) {
                row = new FolderRow(parent, item.file);
                byPath.put(path, row);
                folders.add(row);
            }
            row.count++;
            if (row.candidates.size() < 6) {
                row.candidates.add(item.file);
            }
        }
        for (FolderRow row : folders) {
            row.sample = firstDecodable(row.candidates);
        }
        java.util.Collections.sort(folders, new java.util.Comparator<FolderRow>() {
            @Override
            public int compare(FolderRow a, FolderRow b) {
                return b.dir.lastModified() == a.dir.lastModified()
                        ? a.dir.getName().compareToIgnoreCase(b.dir.getName())
                        : Long.compare(b.dir.lastModified(), a.dir.lastModified());
            }
        });
    }

    private void showResults() {
        showResults(true);
    }

    private void showResults(boolean animate) {
        if (grouped && !searching()) {
            ((ListView) findViewById(R.id.categoryList)).setAdapter(folderAdapter);
            folderAdapter.notifyDataSetChanged();
            status.setText(getString(R.string.folder_count, folders.size(), items.size()));
        } else {
            ((ListView) findViewById(R.id.categoryList)).setAdapter(adapter);
            adapter.notifyDataSetChanged();
            status.setText(searching()
                    ? getString(R.string.search_count_inline, items.size())
                    : getString(R.string.items_count, items.size()));
        }
        applyViewMode();
        applySelection();
        boolean quiet = quietReload;
        quietReload = false;
        if (!animate || quiet) {
            Motion.settle(visibleList());
            return;
        }
        Motion.enter(contentFrame, true);
        Motion.cascadeWhenReady(visibleList(), true);
    }

    private boolean searching() {
        return query != null && !query.isEmpty();
    }

    /** Typing narrows what is on screen; it does not go looking anywhere else. */
    private void setQuery(String text) {
        String next = text == null ? "" : text;
        if (next.equals(query)) {
            return;
        }
        query = next;
        applyQuery(false);
    }

    /** Rebuild what is shown from everything this view holds, narrowed by the search bar. */
    private void applyQuery(boolean animate) {
        if (adapter == null) {
            return;
        }
        items.clear();
        if (searching()) {
            String needle = SearchBar.needle(query);
            for (Item item : allItems) {
                if (SearchBar.matches(item.name(), needle)) {
                    items.add(item);
                }
            }
            folders.clear();
        } else {
            items.addAll(allItems);
            groupIntoFolders();
        }
        notifyBoth();
        showResults(animate);
        if (searching() && items.isEmpty()) {
            status.setText(R.string.search_empty);
        }
    }

    private static final class FolderRow {
        final File dir;
        final List<File> candidates = new ArrayList<>();
        File sample;
        int count;

        FolderRow(File dir, File sample) {
            this.dir = dir;
            this.candidates.add(sample);
        }
    }

    /** The first of these the phone can really open, so a cover is never blank or a glyph. */
    private static File firstDecodable(List<File> candidates) {
        File fallback = null;
        for (File file : candidates) {
            String name = file.getName().toLowerCase(java.util.Locale.US);
            boolean picture = Thumbnails.isImage(name) || Thumbnails.isVideo(name);
            if (!picture) {
                continue;
            }
            if (fallback == null) {
                fallback = file;
            }
            if (Thumbnails.isVideo(name)) {
                return file;
            }
            android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try {
                android.graphics.BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            } catch (Throwable ignored) {
            }
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                return file;
            }
        }
        return fallback;
    }

    /** The same folder rows as tiles, for grid view. */
    private final class FolderGridAdapter extends android.widget.BaseAdapter {

        @Override
        public int getCount() {
            return folders.size();
        }

        @Override
        public Object getItem(int position) {
            return folders.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout tile = convertView instanceof LinearLayout ? (LinearLayout) convertView
                    : new LinearLayout(CategoryActivity.this);
            tile.removeAllViews();
            tile.setOrientation(LinearLayout.VERTICAL);
            int pad = Palette.dp(CategoryActivity.this, 4);
            tile.setPadding(pad, pad, pad, pad);
            tile.setClickable(true);

            final FolderRow folder = folders.get(position);

            FrameLayout frame = new FrameLayout(CategoryActivity.this);
            frame.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Palette.dp(CategoryActivity.this, 104)));
            frame.setBackground(Palette.rounded(CategoryActivity.this,
                    Palette.surfaceHigh(CategoryActivity.this), 12f));
            frame.setClipToOutline(true);
            ImageView image = new ImageView(CategoryActivity.this);
            image.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (folder.sample != null) {
                Thumbnails.load(CategoryActivity.this, folder.sample,
                        Palette.dp(CategoryActivity.this, 220), image);
            }
            frame.addView(image);

            ImageView tick = new ImageView(CategoryActivity.this);
            int tickSize = Palette.dp(CategoryActivity.this, 26);
            FrameLayout.LayoutParams tickParams = new FrameLayout.LayoutParams(tickSize, tickSize);
            tickParams.gravity = Gravity.TOP | Gravity.END;
            tickParams.setMargins(0, Palette.dp(CategoryActivity.this, 6),
                    Palette.dp(CategoryActivity.this, 6), 0);
            tick.setLayoutParams(tickParams);
            tick.setImageResource(R.drawable.ic_check);
            tick.setColorFilter(0xFFFFFFFF);
            tick.setBackground(Palette.rounded(CategoryActivity.this,
                    Palette.accent(CategoryActivity.this), 13f));
            int tickPad = Palette.dp(CategoryActivity.this, 5);
            tick.setPadding(tickPad, tickPad, tickPad, tickPad);
            boolean ticked = picked.contains(folder.dir.getAbsolutePath());
            tick.setVisibility(selecting && ticked ? View.VISIBLE : View.GONE);
            frame.addView(tick);

            tile.addView(frame);

            TextView name = new TextView(CategoryActivity.this);
            name.setText(folder.dir.getName());
            name.setTextSize(13);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setTextColor(Palette.text(CategoryActivity.this));
            name.setMaxLines(2);
            name.setPadding(0, Palette.dp(CategoryActivity.this, 4), 0, 0);
            tile.addView(name);

            TextView detail = new TextView(CategoryActivity.this);
            detail.setText(getString(R.string.items_count, folder.count));
            detail.setTextSize(11);
            detail.setTextColor(Palette.textDim(CategoryActivity.this));
            tile.addView(detail);

            tile.setBackgroundColor(ticked ? Palette.selection(CategoryActivity.this)
                    : Color.TRANSPARENT);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        return;
                    }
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
            });
            return tile;
        }
    }

    private final class FolderAdapter extends android.widget.BaseAdapter {

        @Override
        public int getCount() {
            return folders.size();
        }

        @Override
        public Object getItem(int position) {
            return folders.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row = convertView instanceof LinearLayout ? (LinearLayout) convertView
                    : new LinearLayout(CategoryActivity.this);
            row.removeAllViews();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int pad = Palette.dp(CategoryActivity.this, 14);
            row.setPadding(pad, Palette.dp(CategoryActivity.this, 10), pad,
                    Palette.dp(CategoryActivity.this, 10));
            row.setClickable(true);

            final FolderRow folder = folders.get(position);

            FrameLayout frame = new FrameLayout(CategoryActivity.this);
            int size = Palette.dp(CategoryActivity.this, 56);
            frame.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            frame.setBackground(Palette.rounded(CategoryActivity.this,
                    Palette.surfaceHigh(CategoryActivity.this), 12f));
            frame.setClipToOutline(true);
            ImageView image = new ImageView(CategoryActivity.this);
            image.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            // A picture from that folder, always: never a folder glyph in a collection of pictures.
            image.setImageDrawable(null);
            image.setColorFilter(null);
            if (folder.sample != null) {
                Thumbnails.load(CategoryActivity.this, folder.sample, size, image);
            }
            frame.addView(image);
            row.addView(frame);

            LinearLayout texts = new LinearLayout(CategoryActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textParams.leftMargin = Palette.dp(CategoryActivity.this, 14);
            texts.setLayoutParams(textParams);

            TextView name = new TextView(CategoryActivity.this);
            name.setText(folder.dir.getName());
            name.setTextSize(16);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setTextColor(Palette.text(CategoryActivity.this));
            name.setMaxLines(2);
            texts.addView(name);

            TextView detail = new TextView(CategoryActivity.this);
            detail.setText(getString(R.string.items_count, folder.count));
            detail.setTextSize(12);
            detail.setTextColor(Palette.textDim(CategoryActivity.this));
            texts.addView(detail);
            row.addView(texts);

            CheckBox check = new CheckBox(CategoryActivity.this);
            boolean ticked = picked.contains(folder.dir.getAbsolutePath());
            check.setChecked(ticked);
            check.setClickable(false);
            check.setFocusable(false);
            check.setButtonTintList(ColorStateList.valueOf(Palette.accent(CategoryActivity.this)));
            check.setVisibility(selecting ? View.VISIBLE : View.GONE);
            row.addView(check);
            row.setBackgroundColor(ticked ? Palette.selection(CategoryActivity.this)
                    : Color.TRANSPARENT);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (System.currentTimeMillis() - lastHoldAt < 900) {
                        return;
                    }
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
            });
            return row;
        }
    }

    @Override
    protected void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
