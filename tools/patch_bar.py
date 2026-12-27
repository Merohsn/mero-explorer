P = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java"
L = "/workspace/mero-explorer/app/src/main/res/layout/activity_main.xml"

s = open(P, encoding="utf-8").read()

def one(old, new, label):
    global s
    n = s.count(old)
    if n != 1:
        raise SystemExit("FAIL %s: %d" % (label, n))
    s = s.replace(old, new)
    print("ok", label)

one("""import android.text.InputType;""",
    """import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;""", "imports")

one("""    private boolean appliedAmoled;""",
"""    private boolean appliedAmoled;
    private EditText searchBar;
    private boolean searching;
    private String searchQuery = "";
    private int searchToken;
    private final Runnable searchTick = new Runnable() {
        @Override
        public void run() {
            if (!searchQuery.isEmpty()) {
                runSearch(searchQuery);
            }
        }
    };""", "fields")

one("""        swipeList = findViewById(R.id.swipeList);""",
"""        searchBar = findViewById(R.id.searchBar);
        searchBar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                String query = text.toString().trim();
                ui.removeCallbacks(searchTick);
                if (query.isEmpty()) {
                    if (searching) {
                        exitSearch();
                    }
                    return;
                }
                searchQuery = query;
                ui.postDelayed(searchTick, 350);
            }
        });
        searchBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showKeyboard();
            }
        });
        searchBar.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    showKeyboard();
                }
            }
        });
        swipeList = findViewById(R.id.swipeList);""", "search bar wiring")

one("""    private void setSelectionMode(boolean mode) {
        adapter.setSelectionMode(mode);""",
"""    private void setSelectionMode(boolean mode) {
        if (searchBar != null) {
            // The bar steps out of the way while rows are selected.
            searchBar.setVisibility(mode ? View.GONE : View.VISIBLE);
        }
        adapter.setSelectionMode(mode);""", "hide in selection")

one("""    private void updateHeader() {
        if (selectionMode) {""",
"""    private void updateHeader() {
        if (searching) {
            txtTitle.setText(searchQuery);
            txtSub.setText(getString(R.string.search_count_inline, items.size()));
            return;
        }
        if (selectionMode) {""", "header while searching")

# colour the bar
one("""        empty.setTextColor(Palette.textDim(this));""",
"""        empty.setTextColor(Palette.textDim(this));
        if (searchBar != null) {
            searchBar.setTextColor(textColour);
            searchBar.setHintTextColor(Palette.textDim(this));
            searchBar.setBackground(Palette.rounded(this, Palette.surfaceHigh(this), 14f));
            searchBar.setPadding(Palette.dp(this, 14), Palette.dp(this, 8),
                    Palette.dp(this, 14), Palette.dp(this, 8));
        }""", "bar colours")

# search implementation before "// ---------------------------------------------------------------- selection"
one("""    // ---------------------------------------------------------------- selection""",
"""    // ---------------------------------------------------------------- search in place

    private void showKeyboard() {
        try {
            android.view.inputmethod.InputMethodManager keyboard =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
            if (keyboard != null) {
                keyboard.showSoftInput(searchBar, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Throwable ignored) {
        }
    }

    private List<File> searchRoots() {
        List<File> out = new ArrayList<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null) {
            out.add(primary);
        }
        for (File secondary : secondaryRoots()) {
            if (!out.contains(secondary)) {
                out.add(secondary);
            }
        }
        return out;
    }

    /** The results take the place of the folder while there is something in the bar. */
    private void runSearch(final String query) {
        final int token = ++searchToken;
        searching = true;
        adapter.setShowPaths(true);
        if (gridAdapter != null) {
            gridAdapter.setShowPaths(true);
        }
        items.clear();
        notifyBoth();
        updateHeader();
        final List<Item> hits = new ArrayList<>();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Fs.searchAll(searchRoots(), query, Prefs.showHidden(MainActivity.this), 400,
                            new Fs.Progress() {
                                @Override
                                public void step(String name, long done, long total) {
                                }

                                @Override
                                public boolean cancelled() {
                                    return token != searchToken;
                                }
                            }, new Fs.Hit() {
                                @Override
                                public void onHit(File file) {
                                    synchronized (hits) {
                                        hits.add(new Item(file));
                                    }
                                }
                            });
                } catch (Throwable ignored) {
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (token != searchToken || isFinishing()) {
                            return;
                        }
                        items.clear();
                        synchronized (hits) {
                            items.addAll(hits);
                        }
                        Collections.sort(items, Sorter.comparator(Sorter.NAME, true));
                        notifyBoth();
                        applyViewMode();
                        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                        updateHeader();
                    }
                });
            }
        }).start();
    }

    private void exitSearch() {
        searching = false;
        searchToken++;
        adapter.setShowPaths(false);
        if (gridAdapter != null) {
            gridAdapter.setShowPaths(false);
        }
        showCurrent();
    }

    // ---------------------------------------------------------------- selection""", "search impl")

open(P, "w", encoding="utf-8").write(s)

x = open(L, encoding="utf-8").read()
old = """    <LinearLayout
        android:id="@+id/banner\""""
new = """    <EditText
        android:id="@+id/searchBar"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginStart="14dp"
        android:layout_marginEnd="14dp"
        android:layout_marginBottom="6dp"
        android:hint="@string/search_bar_hint"
        android:imeOptions="actionSearch"
        android:inputType="text"
        android:maxLines="1"
        android:textSize="15sp" />

    <LinearLayout
        android:id="@+id/banner\""""
assert x.count(old) == 1
open(L, "w", encoding="utf-8").write(x.replace(old, new))
print("layout done")
