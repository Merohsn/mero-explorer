p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()

s = s.replace("    private LinearLayout selectionBar;", "    private View selectionBar;")

start = s.index("    /**\n     * The bar carries what selection is for")
end = s.index("    private void applySelectionBar() {")
new_block = '''    /**
     * The bar carries what selection is for, so none of it hides behind the overflow menu. It is
     * the same bar the category screens use: Open, Copy, Move, Delete, Share, All, Cancel.
     */
    private void buildSelectionBar() {
        if (contentView == null) {
            return;
        }
        selectionBar = SelectionBar.attach(this, contentView, new SelectionBar.Listener() {
            @Override
            public void onOpen() {
                openSelection();
            }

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
        }, R.string.selection_bar_open);
    }

'''
s = s[:start] + new_block + s[end:]

s = s.replace("""    private void applySelectionBar() {
        if (selectionBar != null) {
            selectionBar.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
        }
        if (fab != null) {""",
"""    private void applySelectionBar() {
        SelectionBar.setVisible(selectionBar, selectionMode);
        if (fab != null) {""")
open(p, 'w', encoding='utf-8').write(s)
print('browser bar shared')
