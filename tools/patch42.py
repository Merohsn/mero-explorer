p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()

s = s.replace("""    private float touchTravel;""",
"""    private float touchTravel;
    private float touchDownScreenY;
    private boolean holdFired;
    private final Runnable holdCheck = new Runnable() {
        @Override
        public void run() {
            if (touchDownAt == 0 || holdFired) {
                return;
            }
            holdFired = true;
            android.widget.AbsListView view = Prefs.viewModeFor(CategoryActivity.this, viewKey) == 1
                    ? grid : (ListView) findViewById(R.id.categoryList);
            if (view == null) {
                return;
            }
            int[] where = new int[2];
            view.getLocationOnScreen(where);
            float y = touchDownScreenY - where[1];
            int position = -1;
            for (int i = 0; i < view.getChildCount(); i++) {
                View child = view.getChildAt(i);
                if (child != null && y >= child.getTop() && y <= child.getBottom()) {
                    position = view.getFirstVisiblePosition() + i;
                    break;
                }
            }
            Diag.note("window hold fired, row " + position);
            if (position < 0) {
                return;
            }
            if (grouped) {
                if (position < folders.size()) {
                    holdPath(folders.get(position).dir.getAbsolutePath());
                }
                return;
            }
            if (position < items.size()) {
                holdPath(items.get(position).path());
            }
        }
    };""")

s = s.replace("""        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            Diag.note("touch down at " + (int) event.getX() + "," + (int) event.getY());
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("touch up after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("touch cancelled after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        }""",
"""        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            touchDownScreenY = event.getRawY();
            holdFired = false;
            Diag.note("down code 0 at " + (int) event.getX() + "," + (int) event.getY());
            ui.removeCallbacks(holdCheck);
            ui.postDelayed(holdCheck, HOLD_MS);
        } else if (action == android.view.MotionEvent.ACTION_MOVE) {
            if (!holdFired && Math.abs(event.getY() - touchDownY) > Palette.dp(this, HOLD_SLOP_DP)) {
                ui.removeCallbacks(holdCheck);
            }
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("up code 1 after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
            ui.removeCallbacks(holdCheck);
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("cancel code 3 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms; hold keeps running");
        }""")

s = s.replace("""    private float touchTravel;""",
"""    private float touchTravel;
    private float touchDownY;
    private static final long HOLD_MS = 480;
    private static final int HOLD_SLOP_DP = 26;""")
open(p, 'w', encoding='utf-8').write(s)
print('category window hold wired')
