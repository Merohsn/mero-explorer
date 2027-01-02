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
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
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
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_PERMISSION = 10;
    private static final int REQ_ALL_FILES = 11;
    private static final int PASTE_NONE = 0;
    /** How long a finger must stay still to select, and how far it may drift meanwhile. */
    private static final long HOLD_MS = 480;
    private static final int HOLD_SLOP_DP = 26;
    private static final int PASTE_COPY = 1;
    private static final int PASTE_MOVE = 2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    private final LinkedHashSet<String> selectedPaths = new LinkedHashSet<>();
    private final List<File> clipboard = new ArrayList<>();

    private File currentDir;
    /** The folders he walked through, in order; the last one is the folder on screen. */
    private final List<File> history = new ArrayList<>();
    /** True when a category or the home screen opened this folder directly. */
    private boolean openedFromOutside;
    private FileListAdapter adapter;
    private FileGridAdapter gridAdapter;
    private boolean selectionMode;
    private int lastFirstVisible;
    private int pasteMode = PASTE_NONE;
    private int appliedAccent = -1;
    private boolean appliedDark;
    private boolean appliedAmoled;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeList;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeGrid;

    private LinearLayout root;
    private LinearLayout header;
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
    private FrameLayout contentView;
    private View selectionBar;
    /** True when the folder on screen was opened, false when he came back out of one. */
    private boolean movingForward = true;
    /** A rescan of the folder on screen is already running behind the list. */
    private volatile boolean refreshing;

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

    private long touchDownAt;
    private float touchDownX;
    private float touchDownY;
    private int touchMoves;
    private float touchTravel;
    /** The hold is timed here, at the window, because a view can cancel the gesture before it runs. */
    private float touchDownScreenY;
    private boolean holdFired;
    private final Runnable holdCheck = new Runnable() {
        @Override
        public void run() {
            if (touchDownAt == 0 || holdFired) {
                return;
            }
            holdFired = true;
            android.widget.AbsListView view = Prefs.viewMode(MainActivity.this) == 1 ? grid : list;
            if (view == null) {
                return;
            }
            int[] where = new int[2];
            view.getLocationOnScreen(where);
            float y = touchDownScreenY - where[1];
            int position = rowAt(y, view);
            Diag.note("window hold fired, row " + position + " of " + view.getChildCount()
                    + " on screen");
            if (position < 0 || position >= items.size()) {
                return;
            }
            lastHoldAt = System.currentTimeMillis();
            selectSingle(items.get(position));
        }
    };

    /** The row of a listing whose bounds the finger is inside. */
    private static int rowAt(float y, android.widget.AbsListView view) {
        for (int i = 0; i < view.getChildCount(); i++) {
            View child = view.getChildAt(i);
            if (child != null && y >= child.getTop() && y <= child.getBottom()) {
                return view.getFirstVisiblePosition() + i;
            }
        }
        return -1;
    }
    /** When the last long press was handled, so the release that follows cannot undo it. */
    private long lastHoldAt;

    /**
     * Every touch that reaches this screen is written down before anything else sees it. If a
     * report says a long press did nothing, this line says whether the touch even arrived.
     */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            touchDownX = event.getX();
            touchDownY = event.getY();
            touchDownScreenY = event.getRawY();
            touchMoves = 0;
            touchTravel = 0f;
            holdFired = false;
            Diag.note("down code 0 at " + (int) touchDownX + "," + (int) touchDownY);
            ui.removeCallbacks(holdCheck);
            ui.postDelayed(holdCheck, HOLD_MS);
        } else if (action == android.view.MotionEvent.ACTION_MOVE) {
            touchMoves++;
            float dx = event.getX() - touchDownX;
            float dy = event.getY() - touchDownY;
            touchTravel = Math.max(touchTravel, (float) Math.sqrt(dx * dx + dy * dy));
            if (!holdFired && touchTravel > Palette.dp(this, HOLD_SLOP_DP)) {
                ui.removeCallbacks(holdCheck);
            }
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("up code 1 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel + "px");
            touchDownAt = 0;
            ui.removeCallbacks(holdCheck);
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            // A view taking the gesture away is not the finger leaving. The hold keeps its time.
            Diag.note("cancel code 3 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel
                    + "px; hold keeps running");
        }
        return super.dispatchTouchEvent(event);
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
        swipeList = findViewById(R.id.swipeList);
        swipeGrid = findViewById(R.id.swipeGrid);
        tintRefresh(swipeList);
        tintRefresh(swipeGrid);
        View.OnClickListener refresh = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshFolder();
            }
        };
        swipeList.setOnRefreshListener(new androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener() {
            @Override
            public void onRefresh() {
                refreshFolder();
            }
        });
        swipeGrid.setOnRefreshListener(new androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener() {
            @Override
            public void onRefresh() {
                refreshFolder();
            }
        });

        contentView = findViewById(R.id.content);
        restoreClipboard();
        Diag.note("browser built, build " + Diag.build());
        Ui.applyBars(this, header, null, contentView);
        buildSelectionBar();
        applyColours();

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
            public void onRowLongClick(Item item, View anchor) {
                handleRowLongClick(item, anchor);
            }
        });
        list.setAdapter(adapter);
        ((LongPressList) list).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0 || position >= items.size()) {
                    Diag.note("hold on empty space, ignored");
                    return;
                }
                Item item = items.get(position);
                lastHoldAt = System.currentTimeMillis();
                Diag.note("hold selected " + item.file.getName());
                selectSingle(item);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return false;
                }
                handleRowLongClick(items.get(position), view);
                return true;
            }
        });

        gridAdapter = new FileGridAdapter(this, items, selectedPaths);
        gridAdapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                handleRowClick(item);
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                handleRowLongClick(item, anchor);
            }
        });
        gridAdapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        grid.setAdapter(gridAdapter);
        ((LongPressGrid) grid).setOnHold(new LongPressList.OnHold() {
            @Override
            public void onHold(int position, View row) {
                if (position < 0 || position >= items.size()) {
                    Diag.note("hold on empty grid space, ignored");
                    return;
                }
                Item item = items.get(position);
                lastHoldAt = System.currentTimeMillis();
                Diag.note("hold selected " + item.file.getName());
                selectSingle(item);
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return false;
                }
                handleRowLongClick(items.get(position), view);
                return true;
            }
        });
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < items.size()) {
                    Item item = items.get(position);
                    if (selectionMode) {
                        toggle(item);
                    } else if (item.file.isDirectory()) {
                        selectedPaths.clear();
                        enter(item.file);
                    } else {
                        openItem(item.file);
                    }
                }
            }
        });
        android.widget.AbsListView.OnScrollListener scroll = new android.widget.AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(android.widget.AbsListView view, int scrollState) {
            }

            @Override
            public void onScroll(android.widget.AbsListView view, int firstVisibleItem,
                                 int visibleItemCount, int totalItemCount) {
                int delta = firstVisibleItem - lastFirstVisible;
                lastFirstVisible = firstVisibleItem;
                if (fab == null) {
                    return;
                }
                // The + is the only create button now, so it steps aside while the list scrolls
                // down and comes straight back on the way up.
                if (firstVisibleItem == 0 || delta < -1) {
                    fab.animate().cancel();
                    fab.animate().alpha(1f).setDuration(150).start();
                } else if (delta > 1) {
                    fab.animate().cancel();
                    fab.animate().alpha(0f).setDuration(150).start();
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
                    selectedPaths.clear();
                    enter(item.file);
                } else {
                    openItem(item.file);
                }
            }
        });

        // The bar follows his MiXplorer screenshot: menu, home, the place he is in with an X,
        // the magnifier and the three dots.
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });
        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent home = new Intent(MainActivity.this, HomeActivity.class);
                home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(home);
            }
        });
        findViewById(R.id.btnUp).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goUp();
            }
        });
        findViewById(R.id.btnSearchGo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSearch();
            }
        });

        // The phone's back gesture does exactly what the arrow does.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goUp();
            }
        });

        fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddMenu(v);
            }
        });

        ImageButton select = findViewById(R.id.btnSelect);
        select.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectionMode) {
                    Diag.note("select button: leaving selection");
                    exitSelection();
                    return;
                }
                selectionMode = true;
                selectedPaths.clear();
                setSelectionMode(true);
                notifyBoth();
                updateHeader();
                Diag.note("select button: selection on, nothing ticked yet");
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
            ArrayList<String> stack = savedInstanceState.getStringArrayList("history");
            if (stack != null) {
                for (String step : stack) {
                    history.add(new File(step));
                }
            }
            openedFromOutside = savedInstanceState.getBoolean("outside", false);
        } else {
            String requested = getIntent() == null ? null : getIntent().getStringExtra("dir");
            if (requested != null) {
                currentDir = new File(requested);
                openedFromOutside = currentDir != null && !isVolumeRoot(currentDir);
            }
        }
        if (history.isEmpty() && currentDir != null) {
            history.add(currentDir);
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
            history.clear();
            currentDir = new File(intent.getStringExtra("dir"));
            if (currentDir != null) {
                history.add(currentDir);
                openedFromOutside = !isVolumeRoot(currentDir);
            }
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
        ArrayList<String> stack = new ArrayList<>();
        for (File step : history) {
            stack.add(step.getAbsolutePath());
        }
        outState.putStringArrayList("history", stack);
        outState.putBoolean("outside", openedFromOutside);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appliedAccent != Prefs.accentIndex(this) || appliedDark != Palette.isDark(this)
                || appliedAmoled != Prefs.amoled(this)) {
            recreate();
            return;
        }
        if (hasAccess() && banner.getVisibility() == View.VISIBLE) {
            showCurrent();
        }
    }

    /** The contents arriving: after the rows are in the adapter, never before. */
    private void animateIn() {
        Motion.enter(contentView, movingForward);
        Motion.cascadeWhenReady(visibleList(), movingForward);
    }

    /** Whichever of the two listings is on screen right now. */
    private android.widget.AbsListView visibleList() {
        return Prefs.viewMode(this) == 1 ? grid : list;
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
        applySelectionBar();
    }

    /**
     * The bar carries what selection is for, so none of it hides behind the overflow menu. It is
     * the same bar the category screens use: Copy, Move, Delete, Share, All, Cancel.
     */
    private void buildSelectionBar() {
        if (contentView == null) {
            return;
        }
        selectionBar = SelectionBar.attach(this, contentView, new SelectionBar.Listener() {
            @Override
            public void onCopy() {
                startPaste(PASTE_COPY);
            }

            @Override
            public void onMove() {
                moveTo();
            }

            @Override
            public void onDelete() {
                confirmDelete();
            }

            @Override
            public void onShare() {
                Actions.shareSelection(MainActivity.this, selectedFiles());
            }

            @Override
            public void onSelectAll() {
                selectAll();
            }

            @Override
            public void onExit() {
                exitSelection();
            }
        });
    }

    private void applySelectionBar() {
        Diag.note("bar " + (selectionBar == null ? "not built"
                : selectionMode ? "shown" : "hidden") + ", ticks " + selectedPaths.size());
        SelectionBar.setVisible(selectionBar, selectionMode);
        if (fab != null) {
            fab.setVisibility(selectionMode ? View.GONE : View.VISIBLE);
        }
    }

    private void applyViewMode() {
        boolean gridMode = Prefs.viewMode(this) == 1;
        if (swipeGrid != null) {
            swipeGrid.setVisibility(gridMode ? View.VISIBLE : View.GONE);
        }
        if (swipeList != null) {
            swipeList.setVisibility(gridMode ? View.GONE : View.VISIBLE);
        }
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
        // The bar is drawn in the chosen accent, so it is rebuilt when the colours change.
        if (selectionBar != null && contentView != null) {
            contentView.removeView(selectionBar);
            selectionBar = null;
            buildSelectionBar();
            applySelectionBar();
        }
        int background = Palette.background(this);
        int accent = Palette.accent(this);
        int onAccent = Palette.onAccent(this);
        int textColour = Palette.text(this);

        root.setBackgroundColor(background);
        header.setBackground(Palette.rounded(this, Palette.primaryContainer(this), 20f));
        ImageView chipIcon = findViewById(R.id.chipIcon);
        chipIcon.setColorFilter(accent);
        View underline = findViewById(R.id.tabUnderline);
        underline.setBackground(Palette.rounded(this, accent, 2f));
        ((ImageButton) findViewById(R.id.btnHome)).setColorFilter(textColour);
        ((ImageButton) findViewById(R.id.btnSearchGo)).setColorFilter(textColour);
        ((ImageButton) findViewById(R.id.btnUp)).setColorFilter(Palette.textDim(this));
        txtTitle.setTextColor(textColour);
        txtSub.setTextColor(Palette.textDim(this));
        btnBack.setColorFilter(textColour);
        btnMore.setColorFilter(textColour);
        ImageButton selectButton = findViewById(R.id.btnSelect);
        if (selectButton != null) {
            selectButton.setColorFilter(selectionMode ? accent : textColour);
        }

        banner.setBackgroundColor(Palette.surfaceStrong(this));
        bannerTitle.setTextColor(textColour);
        bannerBody.setTextColor(Palette.textDim(this));
        bannerButton.setBackgroundTintList(ColorStateList.valueOf(accent));
        bannerButton.setTextColor(onAccent);

        empty.setTextColor(Palette.textDim(this));
        list.setBackgroundColor(background);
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
        appliedAmoled = Prefs.amoled(this);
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
        animateIn();
    }

    private void tintRefresh(androidx.swiperefreshlayout.widget.SwipeRefreshLayout view) {
        if (view == null) {
            return;
        }
        view.setColorSchemeColors(Palette.accent(this));
        view.setProgressBackgroundColorSchemeColor(Palette.surfaceHigh(this));
    }

    /**
     * Pull down, or Refresh. The list on screen is already right, so the pull is answered at once:
     * the spinner goes, the rows stay where they are and stay usable, and the folder is read again
     * behind them. When the read comes back the rows are updated in place, keeping the scroll
     * position and the ticks on everything that still exists.
     */
    private void refreshFolder() {
        if (!hasAccess()) {
            stopRefreshing();
            showCurrent();
            return;
        }
        if (currentDir == null) {
            loadRoots();
            stopRefreshing();
            return;
        }
        stopRefreshing();
        if (refreshing) {
            return;
        }
        final File dir = currentDir;
        final String first = firstVisiblePath();
        final int offset = firstVisibleOffset();
        refreshing = true;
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
                    Listing.put(dir.getAbsolutePath(), loaded);
                } catch (Throwable t) {
                    failure = t.getMessage();
                }
                final String error = failure;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        refreshing = false;
                        if (isFinishing() || currentDir == null || !currentDir.equals(dir)) {
                            return;
                        }
                        applyRescan(loaded, first, offset);
                        if (error != null) {
                            Ui.toast(MainActivity.this, getString(R.string.failed) + ": " + error);
                        }
                    }
                });
            }
        }).start();
    }

    /** The rows he is looking at, updated where they stand: same place, same ticks, no entrance. */
    private void applyRescan(List<Item> loaded, String first, int offset) {
        if (sameAsShown(loaded)) {
            return;
        }
        items.clear();
        items.addAll(loaded);
        pruneSelection();
        if (selectionMode && selectedPaths.isEmpty()) {
            exitSelection();
        }
        setSelectionMode(selectionMode);
        notifyBoth();
        applyViewMode();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        updateHeader();
        restoreScroll(first, offset);
    }

    /** Nothing has come or gone, and nothing has changed size or date. */
    private boolean sameAsShown(List<Item> loaded) {
        if (items.size() != loaded.size()) {
            return false;
        }
        for (int i = 0; i < items.size(); i++) {
            Item shown = items.get(i);
            Item fresh = loaded.get(i);
            if (!shown.file.equals(fresh.file)) {
                return false;
            }
            if (shown.isDirectory() != fresh.isDirectory()
                    || shown.size() != fresh.size()
                    || shown.modified() != fresh.modified()) {
                return false;
            }
        }
        return true;
    }

    /** The path of the row at the top of the screen, so a refresh can come back to it. */
    private String firstVisiblePath() {
        android.widget.AbsListView view = visibleList();
        if (view == null) {
            return null;
        }
        int position = view.getFirstVisiblePosition();
        if (position < 0 || position >= items.size()) {
            return null;
        }
        return items.get(position).path();
    }

    private int firstVisibleOffset() {
        android.widget.AbsListView view = visibleList();
        if (view == null || view.getChildCount() == 0) {
            return 0;
        }
        View top = view.getChildAt(0);
        return top == null ? 0 : top.getTop();
    }

    private void restoreScroll(String path, int offset) {
        if (path == null) {
            return;
        }
        android.widget.AbsListView view = visibleList();
        if (view == null) {
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            if (path.equals(items.get(i).path())) {
                view.setSelectionFromTop(i, offset);
                return;
            }
        }
    }

    /** A tick on something that has since gone from the folder is not a tick. */
    private void pruneSelection() {
        if (selectedPaths.isEmpty()) {
            return;
        }
        java.util.Iterator<String> walk = selectedPaths.iterator();
        while (walk.hasNext()) {
            if (!new File(walk.next()).exists()) {
                walk.remove();
            }
        }
    }

    private void stopRefreshing() {
        if (swipeList != null) {
            swipeList.setRefreshing(false);
        }
        if (swipeGrid != null) {
            swipeGrid.setRefreshing(false);
        }
    }

    private void loadDir(final File dir) {
        updateHeader();
        List<Item> remembered = Listing.get(dir.getAbsolutePath());
        if (remembered != null) {
            // Already read this session: show it at once and let the pictures fill in behind.
            stopRefreshing();
            items.clear();
            items.addAll(remembered);
            setSelectionMode(selectionMode);
            notifyBoth();
            loading.setVisibility(View.GONE);
            applyViewMode();
            empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            animateIn();
            return;
        }
        loading.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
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
                    Listing.put(dir.getAbsolutePath(), loaded);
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
                        stopRefreshing();
                        items.clear();
                        items.addAll(loaded);
                        setSelectionMode(selectionMode);
                        notifyBoth();
                        loading.setVisibility(View.GONE);
                        applyViewMode();
                        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                        updateHeader();
                        animateIn();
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
        applyPasteButton();
    }

    /** Opens a folder and remembers the step, so back walks the tree he actually walked. */
    private void enter(File dir) {
        if (dir == null) {
            return;
        }
        movingForward = true;
        if (history.isEmpty() || !history.get(history.size() - 1).getAbsolutePath()
                .equals(dir.getAbsolutePath())) {
            history.add(dir);
        }
        currentDir = dir;
        showCurrent();
    }

    private void goUp() {
        if (selectionMode) {
            exitSelection();
            return;
        }
        movingForward = false;
        if (history.size() > 1) {
            history.remove(history.size() - 1);
            currentDir = history.get(history.size() - 1);
            showCurrent();
            return;
        }
        if (history.size() == 1) {
            File only = history.get(0);
            if (openedFromOutside) {
                // He came from a category or the home screen: back returns him there, not to the root.
                finish();
                return;
            }
            if (isVolumeRoot(only)) {
                history.clear();
                currentDir = null;
                showCurrent();
                return;
            }
        }
        finish();
    }

    // ---------------------------------------------------------------- selection

    private void showAddMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.action_new_folder);
        menu.getMenu().add(0, 2, 1, R.string.action_new_file);
        if (!clipboard.isEmpty()) {
            menu.getMenu().add(0, 3, 2, R.string.action_paste_here);
        }
        if (pasteMode != PASTE_NONE) {
            menu.getMenu().add(0, 4, 3, R.string.menu_clear_clipboard);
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
                    case 4:
                        clearClipboard();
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
                        Listing.forget(currentDir.getAbsolutePath());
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

    private void openSelection() {
        List<File> files = selectedFiles();
        if (files.size() != 1) {
            Ui.toast(this, getString(files.isEmpty() ? R.string.nothing_selected : R.string.action_open));
            return;
        }
        File file = files.get(0);
        if (file.isDirectory()) {
            exitSelection();
            enter(file);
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
        Diag.note("selection on, 1 ticked, bar " + (selectionBar == null ? "missing"
                : selectionBar.getVisibility() == View.VISIBLE ? "visible" : "hidden"));
        // A moment later, say what the selection actually is: this is what shows anything that
        // clears it straight after it is made.
        final String ticked = item.file.getName();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                Diag.note("a moment later: selection " + (selectionMode ? "on" : "off")
                        + ", ticks " + selectedPaths.size() + ", was " + ticked);
            }
        }, 350);
    }

    private void showRowMenu(final Item item, View anchor) {
        final boolean dir = item.file.isDirectory();
        final String lower = item.file.getName().toLowerCase(Locale.US);
        final boolean apk = !dir && lower.endsWith(".apk");
        final boolean archive = !dir && Fs.isArchive(lower);
        PopupMenu menu = new PopupMenu(this, anchor);
        int order = 0;
        if (apk) {
            menu.getMenu().add(0, 20, order++, R.string.action_install);
        }
        if (dir) {
            menu.getMenu().add(0, 3, order++, R.string.action_open);
        } else {
            menu.getMenu().add(0, 15, order++, R.string.action_open);
            menu.getMenu().add(0, 1, order++, R.string.action_open_as);
            menu.getMenu().add(0, 2, order++, R.string.action_open_with);
        }
        menu.getMenu().add(0, 4, order++, R.string.action_info);
        menu.getMenu().add(0, 5, order++, R.string.action_rename);
        menu.getMenu().add(0, 6, order++, R.string.action_copy);
        menu.getMenu().add(0, 7, order++, R.string.action_cut);
        menu.getMenu().add(0, 14, order++, R.string.action_move);
        menu.getMenu().add(0, 8, order++, R.string.action_delete);
        menu.getMenu().add(0, 9, order++, R.string.action_zip);
        if (archive) {
            menu.getMenu().add(0, 12, order++, R.string.action_extract);
        }
        if (!dir) {
            menu.getMenu().add(0, 10, order++, R.string.action_share);
        }
        if (dir) {
            menu.getMenu().add(0, 16, order++, R.string.action_colour);
            boolean saved = Prefs.bookmarks(this).contains(item.path());
            menu.getMenu().add(0, 11, order++, saved
                    ? R.string.menu_bookmark_remove : R.string.menu_bookmark_add);
        }
        menu.getMenu().add(0, 13, order, R.string.action_select);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem choice) {
                switch (choice.getItemId()) {
                    case 1:
                        Actions.openAs(MainActivity.this, item.file);
                        return true;
                    case 2:
                        OpenWithSheet.show(MainActivity.this, item.file, true);
                        return true;
                    case 3:
                        exitSelection();
                        enter(item.file);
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
                        toggleBookmark(item.path());
                        return true;
                    case 12:
                        selectSingle(item);
                        extractSelection();
                        return true;
                    case 13:
                        selectSingle(item);
                        return true;
                    case 14:
                        selectSingle(item);
                        moveTo();
                        return true;
                    case 15:
                        openItem(item.file);
                        return true;
                    case 16:
                        showFolderColour(item);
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

    private void showFolderColour(final Item item) {
        final String path = item.path();
        final AlertDialog[] holder = new AlertDialog[1];
        int pad = Palette.dp(this, 12);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(pad, pad, pad, pad);
        LinearLayout line = null;
        for (int i = 0; i < Palette.FOLDER_COLOURS.length; i++) {
            if (i % 5 == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(line);
            }
            final int colour = Palette.FOLDER_COLOURS[i];
            FrameLayout cell = new FrameLayout(this);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, Palette.dp(this, 58), 1f));
            Ui.setSelectableBorderless(this, cell);
            cell.setClickable(true);
            View dot = new View(this);
            int size = Palette.dp(this, 44);
            dot.setLayoutParams(new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            dot.setBackground(Palette.circle(this, colour));
            cell.addView(dot);
            if (Prefs.folderColour(this, path) == colour) {
                ImageView check = new ImageView(this);
                int checkSize = Palette.dp(this, 22);
                check.setLayoutParams(new FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER));
                check.setImageResource(R.drawable.ic_check);
                check.setColorFilter(Palette.luminance(colour) > 0.6f ? 0xFF101014 : 0xFFFFFFFF);
                cell.addView(check);
            }
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setFolderColour(MainActivity.this, path, colour);
                    notifyBoth();
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }
            });
            line.addView(cell);
        }
        holder[0] = new AlertDialog.Builder(this)
                .setTitle(R.string.action_colour)
                .setView(grid)
                .setNegativeButton(R.string.btn_cancel, null)
                .setNeutralButton(R.string.colour_default, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Prefs.setFolderColour(MainActivity.this, path, 0);
                        notifyBoth();
                    }
                })
                .create();
        holder[0].show();
    }

    private void toggleBookmark(String path) {
        if (Prefs.bookmarks(this).contains(path)) {
            Prefs.removeBookmark(this, path);
        } else {
            Prefs.addBookmark(this, path);
        }
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        int order = 0;
        if (selectionMode) {
            menu.getMenu().add(0, 30, order++, R.string.action_open);
            menu.getMenu().add(0, 31, order++, R.string.action_copy);
            menu.getMenu().add(0, 32, order++, R.string.action_cut);
            menu.getMenu().add(0, 33, order++, R.string.action_move);
            menu.getMenu().add(0, 34, order++, R.string.action_delete);
            menu.getMenu().add(0, 35, order++, R.string.action_rename);
            menu.getMenu().add(0, 36, order++, R.string.action_zip);
            menu.getMenu().add(0, 37, order++, R.string.action_extract);
            menu.getMenu().add(0, 38, order++, R.string.menu_select_all);
            menu.getMenu().add(0, 39, order++, R.string.menu_clear_selection);
            menu.getMenu().add(0, 40, order, R.string.action_search);
        } else {
            menu.getMenu().add(0, 1, order++, R.string.action_new_folder);
            menu.getMenu().add(0, 2, order++, R.string.action_new_file);
            if (!clipboard.isEmpty()) {
                menu.getMenu().add(0, 3, order++, R.string.action_paste_here);
            }
            if (pasteMode != PASTE_NONE) {
                menu.getMenu().add(0, 4, order++, R.string.menu_clear_clipboard);
            }
            menu.getMenu().add(0, 5, order++, R.string.action_search);
            menu.getMenu().add(0, 6, order++, R.string.menu_select_all);
            menu.getMenu().add(0, 20, order++, Prefs.viewMode(this) == 1
                    ? R.string.menu_list : R.string.menu_grid);
            menu.getMenu().add(0, 21, order++, R.string.menu_sort);
            menu.getMenu().add(0, 7, order++, R.string.menu_refresh);
            menu.getMenu().add(0, 8, order++, Prefs.showHidden(this)
                    ? R.string.menu_hidden_hide : R.string.menu_hidden_show);
            if (currentDir != null) {
                boolean saved = Prefs.bookmarks(this).contains(currentDir.getAbsolutePath());
                menu.getMenu().add(0, 9, order++, saved
                        ? R.string.menu_bookmark_remove : R.string.menu_bookmark_add);
            }
            menu.getMenu().add(0, 10, order++, R.string.menu_settings);
            menu.getMenu().add(0, 11, order, R.string.menu_about);
        }
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem choice) {
                switch (choice.getItemId()) {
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
                    case 4:
                        clearClipboard();
                        return true;
                    case 5:
                        openSearch();
                        return true;
                    case 6:
                        selectAll();
                        return true;
                    case 7:
                        showCurrent();
                        return true;
                    case 8:
                        Prefs.setShowHidden(MainActivity.this, !Prefs.showHidden(MainActivity.this));
                        showCurrent();
                        return true;
                    case 9:
                        if (currentDir != null) {
                            toggleBookmark(currentDir.getAbsolutePath());
                        }
                        return true;
                    case 10:
                        startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        return true;
                    case 11:
                        startActivity(new Intent(MainActivity.this, AboutActivity.class));
                        return true;
                    case 20:
                        Prefs.setViewMode(MainActivity.this,
                                Prefs.viewMode(MainActivity.this) == 1 ? 0 : 1);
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
                    case 30:
                        openSelection();
                        return true;
                    case 31:
                        startPaste(PASTE_COPY);
                        return true;
                    case 32:
                        startPaste(PASTE_MOVE);
                        return true;
                    case 33:
                        moveTo();
                        return true;
                    case 34:
                        confirmDelete();
                        return true;
                    case 35:
                        rename();
                        return true;
                    case 36:
                        zipSelection();
                        return true;
                    case 37:
                        extractSelection();
                        return true;
                    case 38:
                        selectAll();
                        return true;
                    case 39:
                        exitSelection();
                        return true;
                    case 40:
                        openSearch();
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    /** Reads back what was left waiting to be pasted, if anything. */
    private void restoreClipboard() {
        clipboard.clear();
        Diag.note("screen built, clipboard had " + Prefs.clipboard(this).size() + " item(s)");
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

    private void clearClipboard() {
        pasteMode = PASTE_NONE;
        clipboard.clear();
        Prefs.clearClipboard(this);
        updateHeader();
        Ui.toast(this, getString(R.string.menu_clear_clipboard));
    }

    private void selectAll() {
        selectedPaths.clear();
        for (Item item : items) {
            selectedPaths.add(item.path());
        }
        selectionMode = !selectedPaths.isEmpty();
        setSelectionMode(selectionMode);
        notifyBoth();
        updateHeader();
    }

    // ---------------------------------------------------------------- actions

    private void openFile(File file) {
        Ui.openFile(this, file);
    }

    /**
     * A long press on a row or a tile starts selecting, with that item already ticked. Once the
     * mode is on, a single tap ticks and unticks, so nothing has to be held down twice.
     */
    private void handleRowLongClick(Item item, View anchor) {
        lastHoldAt = System.currentTimeMillis();
        Diag.note("row long-press arrived: " + item.file.getName());
        if (selectionMode) {
            toggle(item);
            return;
        }
        selectSingle(item);
    }

    private void handleRowClick(Item item) {
        if (System.currentTimeMillis() - lastHoldAt < 900) {
            // The release that ends a long press also looks like a tap. Acting on it would tick
            // the row and immediately untick it, which is a long press that appears to do nothing.
            Diag.note("tap ignored, it was the release of a hold");
            return;
        }
        if (selectionMode) {
            toggle(item);
            return;
        }
        if (item.file.isDirectory()) {
            selectedPaths.clear();
            enter(item.file);
        } else {
            openItem(item.file);
        }
    }

    private void openItem(final File file) {
        if (file.isDirectory()) {
            selectedPaths.clear();
            enter(file);
            return;
        }
        // A tap asks who opens it; it never decides for him.
        Ui.openSheet(this, file);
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
                    Listing.forget(currentDir.getAbsolutePath());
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
        Diag.note("copy asked: " + files.size() + " file(s) from " + selectedPaths.size()
                + " tick(s), selection " + (selectionMode ? "on" : "off"));
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        clipboard.clear();
        clipboard.addAll(files);
        pasteMode = mode;
        java.util.List<String> paths = new ArrayList<>();
        for (File file : files) {
            paths.add(file.getAbsolutePath());
        }
        Prefs.setClipboard(this, paths, mode);
        selectionMode = false;
        selectedPaths.clear();
        setSelectionMode(false);
        notifyBoth();
        updateHeader();
        Diag.note("copy: " + files.size() + " item(s) waiting, mode " + mode);
        Ui.toast(this, getString(mode == PASTE_MOVE ? R.string.hint_cut : R.string.hint_copied));
    }

    private void doPaste() {
        final File target = currentDir;
        Diag.note("paste asked: " + clipboard.size() + " item(s) into "
                + (target == null ? "nothing" : target.getAbsolutePath()));
        if (target == null || clipboard.isEmpty()) {
            pasteMode = PASTE_NONE;
            return;
        }
        final boolean move = pasteMode == PASTE_MOVE;
        final List<File> sources = new ArrayList<>(clipboard);
        pasteMode = PASTE_NONE;
        clipboard.clear();
        Prefs.clearClipboard(this);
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

    private void extractSelection() {
        List<File> files = selectedFiles();
        if (files.size() != 1 || currentDir == null) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        final File archive = files.get(0);
        if (!archive.isFile() || !Fs.isArchive(archive.getName())) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.action_extract)
                .setItems(new String[]{getString(R.string.extract_here),
                        getString(R.string.extract_into)}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            extractInto(archive, currentDir);
                        } else {
                            String base = archive.getName();
                            int dot = base.lastIndexOf('.');
                            if (dot > 0) {
                                base = base.substring(0, dot);
                            }
                            askName(R.string.dialog_folder_name, base, R.string.btn_create,
                                    new NameCallback() {
                                        @Override
                                        public void onName(String name) {
                                            if (!validName(name)) {
                                                return;
                                            }
                                            File target = new File(currentDir, name);
                                            if (target.exists()) {
                                                Ui.toast(MainActivity.this,
                                                        getString(R.string.name_in_use));
                                                return;
                                            }
                                            extractInto(archive, target);
                                        }
                                    });
                        }
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void extractInto(final File archive, final File target) {
        runOp(R.string.op_extract_title, new Op() {
            @Override
            public void run(Fs.Progress progress) throws Exception {
                if (!target.exists() && !target.mkdirs()) {
                    throw new Exception(getString(R.string.failed));
                }
                try {
                    Fs.extract(archive, target, progress);
                } catch (Fs.ArchiveProblem problem) {
                    throw new Exception(getString(problem.messageRes));
                }
            }
        }, new Runnable() {
            @Override
            public void run() {
                exitSelection();
            }
        });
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

    private void moveTo() {
        final List<File> files = selectedFiles();
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }
        File start = currentDir != null ? currentDir : Environment.getExternalStorageDirectory();
        if (start == null) {
            return;
        }

        final File[] here = {start};
        final List<File> shown = new ArrayList<File>();
        final ArrayAdapter<String> rows = new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_1);
        final TextView crumb = new TextView(this);
        final ListView picker = new ListView(this);
        final Runnable[] fill = new Runnable[1];
        fill[0] = new Runnable() {
            @Override
            public void run() {
                File dir = here[0];
                crumb.setText(dir.getAbsolutePath());
                shown.clear();
                rows.clear();
                File parent = dir.getParentFile();
                if (parent != null) {
                    shown.add(parent);
                    rows.add("..  " + (parent.getName() == null ? "/" : parent.getName()));
                }
                List<File> dirs = new ArrayList<File>();
                File[] children = dir.listFiles();
                if (children != null) {
                    for (File child : children) {
                        if (child.isDirectory() && (Prefs.showHidden(MainActivity.this)
                                || !child.getName().startsWith("."))) {
                            dirs.add(child);
                        }
                    }
                }
                Collections.sort(dirs, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                for (File child : dirs) {
                    shown.add(child);
                    rows.add(child.getName());
                }
                rows.notifyDataSetChanged();
            }
        };
        picker.setAdapter(rows);
        picker.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shown.size()) {
                    here[0] = shown.get(position);
                    fill[0].run();
                }
            }
        });

        int pad = Palette.dp(this, 14);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, 0);
        crumb.setTextSize(12);
        crumb.setTextColor(Palette.textDim(this));
        crumb.setSingleLine(true);
        crumb.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        box.addView(crumb);
        box.addView(picker, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Palette.dp(this, 260)));
        fill[0].run();

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_move_to)
                .setView(box)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_move_here, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final File target = here[0];
                        runOp(R.string.op_move_title, new Op() {
                            @Override
                            public void run(Fs.Progress progress) throws Exception {
                                for (File file : files) {
                                    if (progress.cancelled()) {
                                        throw new Fs.Cancelled();
                                    }
                                    File parent = file.getParentFile();
                                    if (parent != null && parent.getAbsolutePath()
                                            .equals(target.getAbsolutePath())) {
                                        continue;
                                    }
                                    if (target.getAbsolutePath().startsWith(file.getAbsolutePath() + "/")
                                            || target.getAbsolutePath().equals(file.getAbsolutePath())) {
                                        continue;
                                    }
                                    File destination = Fs.uniqueTarget(target, file.getName());
                                    Fs.moveRecursive(file, destination, progress);
                                }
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
                        // Something on disk changed: what was remembered about it is stale.
                        Listing.clear();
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
