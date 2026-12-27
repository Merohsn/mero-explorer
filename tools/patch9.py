a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(a, encoding='utf-8').read()

# --- field for the bar and the content frame
s = s.replace("""    private Button bannerButton;
    private ProgressBar loading;""",
"""    private Button bannerButton;
    private ProgressBar loading;
    private FrameLayout contentView;
    private LinearLayout selectionBar;""")

# --- find the content frame and build the bar
s = s.replace("""        Ui.applyBars(this, header, null, findViewById(R.id.content));
        applyColours();""",
"""        contentView = findViewById(R.id.content);
        Ui.applyBars(this, header, null, contentView);
        buildSelectionBar();
        applyColours();""")

# --- a long press starts selecting; the item's own menu stays on its own button
old_long = """    private void handleRowLongClick(Item item, View anchor) {
        if (selectionMode) {
            toggle(item);
            return;
        }
        showRowMenu(item, anchor);
    }"""
new_long = """    /**
     * A long press on a row or a tile starts selecting, with that item already ticked. Once the
     * mode is on, a single tap ticks and unticks, so nothing has to be held down twice.
     */
    private void handleRowLongClick(Item item, View anchor) {
        if (selectionMode) {
            toggle(item);
            return;
        }
        selectSingle(item);
    }"""
assert s.count(old_long) == 1
s = s.replace(old_long, new_long)

# --- the bar follows the mode
s = s.replace("""    private void setSelectionMode(boolean mode) {
        adapter.setSelectionMode(mode);
        if (gridAdapter != null) {
            gridAdapter.setSelectionMode(mode);
        }
    }""",
"""    private void setSelectionMode(boolean mode) {
        adapter.setSelectionMode(mode);
        if (gridAdapter != null) {
            gridAdapter.setSelectionMode(mode);
        }
        applySelectionBar();
    }

    /**
     * The bar carries what selection is for, so none of it hides behind the overflow menu:
     * copy, move, delete, share, select all, and the way out.
     */
    private void buildSelectionBar() {
        if (contentView == null) {
            return;
        }
        selectionBar = new LinearLayout(this);
        selectionBar.setOrientation(LinearLayout.HORIZONTAL);
        selectionBar.setGravity(Gravity.CENTER_VERTICAL);
        selectionBar.setVisibility(View.GONE);
        selectionBar.setElevation(Palette.dp(this, 8));
        int pad = Palette.dp(this, 4);
        selectionBar.setPadding(pad, pad, pad, pad);
        selectionBar.setBackground(Palette.rounded(this, Palette.surfaceStrong(this), 18f));

        selectionBar.addView(selectionAction(R.drawable.ic_copy, R.string.action_copy,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startPaste(PASTE_COPY);
                    }
                }));
        selectionBar.addView(selectionAction(R.drawable.ic_move, R.string.action_move,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        moveTo();
                    }
                }));
        selectionBar.addView(selectionAction(R.drawable.ic_delete, R.string.action_delete,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmDelete();
                    }
                }));
        selectionBar.addView(selectionAction(R.drawable.ic_share, R.string.action_share,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Actions.shareSelection(MainActivity.this, selectedFiles());
                    }
                }));
        selectionBar.addView(selectionAction(R.drawable.ic_select_all, R.string.selection_bar_all,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectAll();
                    }
                }));
        selectionBar.addView(selectionAction(R.drawable.ic_close, R.string.action_cancel,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        exitSelection();
                    }
                }));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.BOTTOM;
        int margin = Palette.dp(this, 10);
        params.setMargins(margin, margin, margin, margin);
        contentView.addView(selectionBar, params);
    }

    private View selectionAction(int iconRes, int labelRes, View.OnClickListener click) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cell.setPadding(0, Palette.dp(this, 6), 0, Palette.dp(this, 6));
        cell.setClickable(true);
        Ui.setSelectableBorderless(this, cell);

        ImageView icon = new ImageView(this);
        int size = Palette.dp(this, 22);
        icon.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        icon.setImageResource(iconRes);
        icon.setColorFilter(Palette.accent(this));
        cell.addView(icon);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(11);
        label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
        label.setTextColor(Palette.text(this));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setPadding(0, Palette.dp(this, 3), 0, 0);
        cell.addView(label);

        cell.setOnClickListener(click);
        return cell;
    }

    private void applySelectionBar() {
        if (selectionBar != null) {
            selectionBar.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
        }
        if (fab != null) {
            fab.setVisibility(selectionMode ? View.GONE : View.VISIBLE);
        }
    }""")
open(a, 'w', encoding='utf-8').write(s)
print('main patched')
