a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(a, encoding='utf-8').read()
old = """    private void applyColours() {
        int background = Palette.background(this);"""
new = """    private void applyColours() {
        // The bar is drawn in the chosen accent, so it is rebuilt when the colours change.
        if (selectionBar != null && contentView != null) {
            contentView.removeView(selectionBar);
            selectionBar = null;
            buildSelectionBar();
            applySelectionBar();
        }
        int background = Palette.background(this);"""
assert s.count(old) == 1
s = s.replace(old, new)
open(a, 'w', encoding='utf-8').write(s)
print('colours patched')
