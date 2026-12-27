C = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java"
s = open(C, encoding="utf-8").read()

def one(old, new, label):
    global s
    n = s.count(old)
    if n != 1:
        raise SystemExit("FAIL %s: %d" % (label, n))
    s = s.replace(old, new)
    print("ok", label)

one("""    private GridView grid;""",
"""    private GridView grid;
    /** Images and Videos open as the folders they live in, the way the APKs screen gathers APKs. */
    private final List<FolderRow> folders = new ArrayList<>();
    private FolderAdapter folderAdapter;
    private boolean grouped;""", "fields")

one("""        applyViewMode();
        load();""",
"""        grouped = kind == Index.IMAGES || kind == Index.VIDEOS;
        folderAdapter = new FolderAdapter();
        applyViewMode();
        load();""", "grouped flag")

one("""    private void applyViewMode() {
        boolean gridMode = Prefs.viewMode(this) == 1;""",
"""    private void applyViewMode() {
        if (grouped) {
            grid.setVisibility(View.GONE);
            findViewById(R.id.categoryList).setVisibility(View.VISIBLE);
            return;
        }
        boolean gridMode = Prefs.viewMode(this) == 1;""", "view mode")

# menu entry to switch between folders and files
one("""        menu.getMenu().add(0, 4, 3, R.string.menu_about);""",
"""        if (kind == Index.IMAGES || kind == Index.VIDEOS) {
            menu.getMenu().add(0, 5, 3, grouped ? R.string.show_all_files
                    : R.string.group_by_folder);
        }
        menu.getMenu().add(0, 4, 4, R.string.menu_about);""", "menu entry")

one("""                    case 3:
                        startActivity(new Intent(CategoryActivity.this, SettingsActivity.class));
                        return true;""",
"""                    case 3:
                        startActivity(new Intent(CategoryActivity.this, SettingsActivity.class));
                        return true;
                    case 5:
                        grouped = !grouped;
                        applyViewMode();
                        showResults();
                        return true;""", "menu case")

# split the display of results so it can be rebuilt
one("""                        progress.setVisibility(View.GONE);
                        items.clear();
                        for (File file : result) {
                            items.add(new Item(file));
                        }
                        Collections.sort(items, Sorter.comparator(Prefs.sortKey(CategoryActivity.this),
                                Prefs.sortAscending(CategoryActivity.this)));
                        notifyBoth();""",
"""                        progress.setVisibility(View.GONE);
                        items.clear();
                        for (File file : result) {
                            items.add(new Item(file));
                        }
                        Collections.sort(items, Sorter.comparator(Prefs.sortKey(CategoryActivity.this),
                                Prefs.sortAscending(CategoryActivity.this)));
                        groupIntoFolders();
                        notifyBoth();""", "group call")

one("""    @Override
    protected void onDestroy() {""",
"""    /** One row per folder the pictures or videos live in, newest folder first, with a count. */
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
        if (grouped) {
            ((ListView) findViewById(R.id.categoryList)).setAdapter(folderAdapter);
            folderAdapter.notifyDataSetChanged();
            status.setText(getString(R.string.folder_count, folders.size(), items.size()));
        } else {
            ((ListView) findViewById(R.id.categoryList)).setAdapter(adapter);
            adapter.notifyDataSetChanged();
            status.setText(getString(R.string.items_count, items.size()));
        }
        applyViewMode();
    }

    private static final class FolderRow {
        final File dir;
        final File sample;
        int count;

        FolderRow(File dir, File sample) {
            this.dir = dir;
            this.sample = sample;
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
            if (Prefs.thumbnails(CategoryActivity.this)) {
                Thumbnails.load(CategoryActivity.this, folder.sample, size, image);
            } else {
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setColorFilter(Palette.accent(CategoryActivity.this));
                image.setImageResource(R.drawable.ic_folder);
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

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }
            });
            return row;
        }
    }

    @Override
    protected void onDestroy() {""", "folder adapter")

open(C, "w", encoding="utf-8").write(s)

EN = "/workspace/mero-explorer/app/src/main/res/values/strings.xml"
AR = "/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml"
en = open(EN, encoding="utf-8").read()
ar = open(AR, encoding="utf-8").read()
en = en.replace("\n</resources>", '''
    <string name="group_by_folder">Group by folder</string>
    <string name="show_all_files">Show all files</string>
    <string name="folder_count">%1$d folders  ·  %2$d files</string>
</resources>''')
ar = ar.replace("\n</resources>", '''
    <string name="group_by_folder">تجميع حسب المجلد</string>
    <string name="show_all_files">عرض كل الملفات</string>
    <string name="folder_count">%1$d مجلد  ·  %2$d ملف</string>
</resources>''')
open(EN, "w", encoding="utf-8").write(en)
open(AR, "w", encoding="utf-8").write(ar)
print("strings")
