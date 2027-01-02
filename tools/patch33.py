p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/LongPressList.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""                    if (!fired && (dx > slop || dy > slop)) {
                        host.removeCallbacks(hold);
                        Diag.note("touch moved before the hold time (" + where + ")");
                    }
                    return false;""",
"""                    if (!fired && (dx > slop || dy > slop)) {
                        host.removeCallbacks(hold);
                        Diag.note("touch moved before the hold time (" + where + ")");
                    }
                    // Once the hold has fired, take the gesture away from the row so the release
                    // does not also count as a tap and open the file.
                    return fired;""")
open(p, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private void startPaste(int mode) {
        List<File> files = selectedFiles();
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }""",
"""    private void startPaste(int mode) {
        List<File> files = selectedFiles();
        Diag.note("copy asked: " + files.size() + " file(s) from " + selectedPaths.size()
                + " tick(s), selection " + (selectionMode ? "on" : "off"));
        if (files.isEmpty()) {
            Ui.toast(this, getString(R.string.nothing_selected));
            return;
        }""")
s = s.replace("""    private void applySelectionBar() {
        SelectionBar.setVisible(selectionBar, selectionMode);""",
"""    private void applySelectionBar() {
        Diag.note("bar " + (selectionBar == null ? "not built"
                : selectionMode ? "shown" : "hidden") + ", ticks " + selectedPaths.size());
        SelectionBar.setVisible(selectionBar, selectionMode);""")
open(p, 'w', encoding='utf-8').write(s)
print('logging and interception fixed')
