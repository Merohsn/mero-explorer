H = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/HomeActivity.java"
L = "/workspace/mero-explorer/app/src/main/res/layout/activity_main.xml"
M = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java"

# ------------------------------------------------------------------ HomeActivity: decorate once
h = open(H, encoding="utf-8").read()
start = h.index("        // The same rounded bar as the browser: menu, home, the place, the magnifier, the dots.")
end = h.index("        homeRoot.addView(underline, homeRoot.indexOfChild(homeBar) + 1);") + len(
    "        homeRoot.addView(underline, homeRoot.indexOfChild(homeBar) + 1);")
block = h[start:end]
guarded = ("        // Once only: refresh() runs again on every resume, and the bar must not grow a\n"
           "        // second menu and home each time.\n"
           "        if (findViewById(R.id.homeHeader).getTag() == null) {\n"
           + "\n".join(("    " + line) if line.strip() else line for line in block.split("\n"))
           + "\n            findViewById(R.id.homeHeader).setTag(\"bar\");\n        }")
h = h[:start] + guarded + h[end:]
open(H, "w", encoding="utf-8").write(h)
print("home bar guarded")

# ------------------------------------------------------------------ MainActivity: no search field
x = open(L, encoding="utf-8").read()
start = x.index("    <EditText\n        android:id=\"@+id/searchBar\"")
end = x.index("    <LinearLayout\n        android:id=\"@+id/banner\"")
x = x[:start] + x[end:]
open(L, "w", encoding="utf-8").write(x)
print("search field removed from layout")

m = open(M, encoding="utf-8").read()

# the magnifier opens the search screen
m = m.replace("""        findViewById(R.id.btnSearchGo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchBar.setVisibility(View.VISIBLE);
                searchBar.requestFocus();
                showKeyboard();
            }
        });""",
"""        findViewById(R.id.btnSearchGo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSearch();
            }
        });""")

# drop the in-place search wiring
start = m.index("        searchBar = findViewById(R.id.searchBar);")
end = m.index("        swipeList = findViewById(R.id.swipeList);")
m = m[:start] + m[end:]

start = m.index("    // ---------------------------------------------------------------- search in place")
end = m.index("    // ---------------------------------------------------------------- selection")
m = m[:start] + m[end:]

m = m.replace("""        if (searchBar != null) {
            // The bar steps out of the way while rows are selected.
            searchBar.setVisibility(mode ? View.GONE : View.VISIBLE);
        }
""", "")

m = m.replace("""        if (searching) {
            txtTitle.setText(searchQuery);
            txtSub.setText(getString(R.string.search_count_inline, items.size()));
            return;
        }
""", "")

m = m.replace("""        if (searchBar != null) {
            searchBar.setTextColor(textColour);
            searchBar.setHintTextColor(Palette.textDim(this));
            searchBar.setBackground(Palette.rounded(this, Palette.surfaceHigh(this), 14f));
            searchBar.setPadding(Palette.dp(this, 14), Palette.dp(this, 8),
                    Palette.dp(this, 14), Palette.dp(this, 8));
        }
""", "")

m = m.replace("""    private EditText searchBar;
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
    };
""", "")

m = m.replace("""    private void showKeyboard() {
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

""", "")
open(M, "w", encoding="utf-8").write(m)
print("main search field removed")
