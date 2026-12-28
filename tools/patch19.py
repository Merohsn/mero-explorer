p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()

# --- field for this screen's own view key
s = s.replace("""    private View selectionBar;""",
"""    private View selectionBar;
    /** This screen's own grid/list memory, so it never moves the rest of the app. */
    private String viewKey = "images";
    private ImageButton viewToggle;""")

# --- the key follows the category
s = s.replace("""        kind = getIntent().getIntExtra(EXTRA_KIND, Index.IMAGES);""",
"""        kind = getIntent().getIntExtra(EXTRA_KIND, Index.IMAGES);
        viewKey = viewKeyFor(kind);""")

# --- a visible switch in the header, so it is one tap and not a menu trip
s = s.replace("""        applyColours();""",
"""        viewToggle = findViewById(R.id.btnSimpleView);
        viewToggle.setVisibility(View.VISIBLE);
        viewToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int next = Prefs.viewModeFor(CategoryActivity.this, viewKey) == 1 ? 0 : 1;
                Prefs.setOwnViewMode(CategoryActivity.this, viewKey, next);
                applyViewMode();
            }
        });

        applyColours();""")

# --- the switch keeps the accent colour like the rest of the header
s = s.replace("""        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);""",
"""        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        ImageButton toggle = findViewById(R.id.btnSimpleView);
        if (toggle != null) {
            toggle.setColorFilter(text);
        }""")

# --- this screen's mode, not the app's
s = s.replace("""    private void applyViewMode() {
        boolean gridMode = Prefs.viewMode(this) == 1;""",
"""    private void applyViewMode() {
        boolean gridMode = Prefs.viewModeFor(this, viewKey) == 1;
        if (viewToggle != null) {
            viewToggle.setImageResource(gridMode ? R.drawable.ic_list : R.drawable.ic_grid);
        }""")

# --- the overflow item flips this screen only
s = s.replace("""        menu.getMenu().add(0, 1, 0, Prefs.viewMode(this) == 1 ? R.string.menu_list : R.string.menu_grid);""",
"""        menu.getMenu().add(0, 1, 0, Prefs.viewModeFor(this, viewKey) == 1
                ? R.string.menu_list : R.string.menu_grid);""")

s = s.replace("""                    case 1:
                        Prefs.setViewMode(CategoryActivity.this,
                                Prefs.viewMode(CategoryActivity.this) == 1 ? 0 : 1);
                        applyViewMode();
                        return true;""",
"""                    case 1:
                        Prefs.setOwnViewMode(CategoryActivity.this, viewKey,
                                Prefs.viewModeFor(CategoryActivity.this, viewKey) == 1 ? 0 : 1);
                        applyViewMode();
                        return true;""")

# --- the key for each category
s = s.replace("""    private int titleFor(int kind) {""",
"""    /** One view memory per screen: Images, Videos, Audio, Archives, Documents, APKs and the rest. */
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

    private int titleFor(int kind) {""")
open(p, 'w', encoding='utf-8').write(s)
print('category view mode patched')
