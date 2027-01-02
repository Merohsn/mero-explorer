import io

# ---------- the hold resolves its row by hit-testing the children, not by raw coordinates
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/LongPressList.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""                    position = pointToPosition(host, event.getRawX(), event.getRawY());""",
"""                    position = rowUnder(host, event);""")
s = s.replace("""        /** The row under the finger, worked out from the touch's place on the screen. */
        private static int pointToPosition(View host, float rawX, float rawY) {
            if (host instanceof android.widget.AbsListView) {
                android.widget.AbsListView view = (android.widget.AbsListView) host;
                int[] location = new int[2];
                view.getLocationOnScreen(location);
                int x = (int) rawX - location[0];
                int y = (int) rawY - location[1];
                return view.pointToPosition(x, y);
            }
            return -1;
        }""",
"""        /**
         * The row under the finger. The event arrives in the host's own coordinates, so the rows
         * on screen are walked directly: no screen offsets, no insets, nothing to get wrong.
         */
        private static int rowUnder(View host, MotionEvent event) {
            if (!(host instanceof android.widget.AbsListView)) {
                return -1;
            }
            android.widget.AbsListView view = (android.widget.AbsListView) host;
            float y = event.getY();
            float x = event.getX();
            for (int i = 0; i < view.getChildCount(); i++) {
                View child = view.getChildAt(i);
                if (child == null) {
                    continue;
                }
                if (y >= child.getTop() && y <= child.getBottom()
                        && x >= child.getLeft() && x <= child.getRight()) {
                    int position = view.getFirstVisiblePosition() + i;
                    Diag.note("hold resolved to row " + position + " of " + view.getCount()
                            + " at y=" + (int) y);
                    return position;
                }
            }
            Diag.note("hold found no row at y=" + (int) y + " over " + view.getChildCount()
                    + " children");
            return -1;
        }""")

# a wider slop, so a small drift does not cancel the hold
s = s.replace("        private static final int SLOP_DP = 18;", "        private static final int SLOP_DP = 28;")
open(p, 'w', encoding='utf-8').write(s)

# ---------- after the hold, look again a moment later and say what the selection is then
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""                Diag.note("selection on, 1 ticked, bar " + (selectionBar == null ? "missing"
                : selectionBar.getVisibility() == View.VISIBLE ? "visible" : "hidden"));""",
"""                Diag.note("selection on, 1 ticked, bar " + (selectionBar == null ? "missing"
                : selectionBar.getVisibility() == View.VISIBLE ? "visible" : "hidden"));
        final String ticked = item.file.getName();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                Diag.note("a moment later: selection " + (selectionMode ? "on" : "off")
                        + ", ticks " + selectedPaths.size() + ", was " + ticked);
            }
        }, 350);""")
open(p, 'w', encoding='utf-8').write(s)
print('hold resolution hardened')
