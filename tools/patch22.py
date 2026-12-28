p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()

# a direction flag, so a folder opening and a folder closing move the same way he walked
s = s.replace("""    private View selectionBar;""",
"""    private View selectionBar;
    /** True when the folder on screen was opened, false when he came back out of one. */
    private boolean movingForward = true;""")

# forward when entering a folder, back when leaving one
s = s.replace("""    private void enter(File dir) {
        if (dir == null) {
            return;
        }""",
"""    private void enter(File dir) {
        if (dir == null) {
            return;
        }
        movingForward = true;""")
s = s.replace("""    private void goUp() {
        if (selectionMode) {
            exitSelection();
            return;
        }""",
"""    private void goUp() {
        if (selectionMode) {
            exitSelection();
            return;
        }
        movingForward = false;""")

# the motion itself, after the rows are already in the adapter
s = s.replace("""    private void notifyBoth() {""",
"""    /** The contents arriving: after the rows are in the adapter, never before. */
    private void animateIn() {
        Motion.enter(contentView, movingForward);
    }

    private void notifyBoth() {""")

s = s.replace("""        setSelectionMode(selectionMode);
        notifyBoth();
        applyViewMode();
        loading.setVisibility(View.GONE);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        updateHeader();
    }""",
"""        setSelectionMode(selectionMode);
        notifyBoth();
        applyViewMode();
        loading.setVisibility(View.GONE);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        updateHeader();
        animateIn();
    }""")

s = s.replace("""            notifyBoth();
            loading.setVisibility(View.GONE);
            applyViewMode();
            empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            return;""",
"""            notifyBoth();
            loading.setVisibility(View.GONE);
            applyViewMode();
            empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            animateIn();
            return;""")

s = s.replace("""                        updateHeader();
                        if (error != null) {""",
"""                        updateHeader();
                        animateIn();
                        if (error != null) {""")
open(p, 'w', encoding='utf-8').write(s)

# ---- the selection bar rises wherever it is shown
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SelectionBar.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    static void setVisible(View bar, boolean visible) {
        if (bar != null) {
            bar.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }""",
"""    static void setVisible(View bar, boolean visible) {
        if (bar == null) {
            return;
        }
        boolean wasVisible = bar.getVisibility() == View.VISIBLE;
        bar.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible && !wasVisible) {
            Motion.rise(bar);
        }
    }""")
open(p, 'w', encoding='utf-8').write(s)

# ---- category screens: the contents arrive the same way
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        applyViewMode();
        applySelection();
    }""",
"""        applyViewMode();
        applySelection();
        Motion.enter(contentFrame, true);
    }""", 1)
open(p, 'w', encoding='utf-8').write(s)

# ---- the APK screen: once, when its list first appears
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    private long walkAt = -1;""",
"""    private long walkAt = -1;
    private boolean arrived;""")
s = s.replace("""                if (changed) {
                    if (all.size() > 600) {
                        all.subList(600, all.size()).clear();
                    }
                    sortAll();
                    applyFilters();
                    progress.setVisibility(View.GONE);
                    noteListShown();
                }""",
"""                if (changed) {
                    if (all.size() > 600) {
                        all.subList(600, all.size()).clear();
                    }
                    sortAll();
                    applyFilters();
                    progress.setVisibility(View.GONE);
                    noteListShown();
                    if (!arrived) {
                        arrived = true;
                        Motion.enter(contentFrame, true);
                    }
                }""")
open(p, 'w', encoding='utf-8').write(s)
print('motion hooked')
