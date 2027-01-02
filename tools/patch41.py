import io

p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()

# fields for the window-level hold
s = s.replace("""    private float touchTravel;""",
"""    private float touchTravel;
    /** The hold is timed here, at the window, because a view can cancel the gesture before it runs. */
    private float touchDownScreenY;
    private boolean holdFired;
    private final Runnable holdCheck = new Runnable() {
        @Override
        public void run() {
            if (touchDownAt == 0 || holdFired) {
                return;
            }
            holdFired = true;
            android.widget.AbsListView view = Prefs.viewMode(MainActivity.this) == 1 ? grid : list;
            if (view == null) {
                return;
            }
            int[] where = new int[2];
            view.getLocationOnScreen(where);
            float y = touchDownScreenY - where[1];
            int position = rowAt(y, view);
            Diag.note("window hold fired, row " + position + " of " + view.getChildCount()
                    + " on screen");
            if (position < 0 || position >= items.size()) {
                return;
            }
            lastHoldAt = System.currentTimeMillis();
            selectSingle(items.get(position));
        }
    };

    /** The row of a listing whose bounds the finger is inside. */
    private static int rowAt(float y, android.widget.AbsListView view) {
        for (int i = 0; i < view.getChildCount(); i++) {
            View child = view.getChildAt(i);
            if (child != null && y >= child.getTop() && y <= child.getBottom()) {
                return view.getFirstVisiblePosition() + i;
            }
        }
        return -1;
    }""")

# the window record also times the hold, and a cancel no longer ends it
s = s.replace("""        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            touchDownX = event.getX();
            touchDownY = event.getY();
            touchMoves = 0;
            touchTravel = 0f;
            Diag.note("down code 0 at " + (int) touchDownX + "," + (int) touchDownY);
        } else if (action == android.view.MotionEvent.ACTION_MOVE) {
            touchMoves++;
            float dx = event.getX() - touchDownX;
            float dy = event.getY() - touchDownY;
            touchTravel = Math.max(touchTravel, (float) Math.sqrt(dx * dx + dy * dy));
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("up code 1 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel + "px");
            touchDownAt = 0;
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("cancel code 3 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel + "px");
            touchDownAt = 0;
        }""",
"""        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            touchDownX = event.getX();
            touchDownY = event.getY();
            touchDownScreenY = event.getRawY();
            touchMoves = 0;
            touchTravel = 0f;
            holdFired = false;
            Diag.note("down code 0 at " + (int) touchDownX + "," + (int) touchDownY);
            ui.removeCallbacks(holdCheck);
            ui.postDelayed(holdCheck, HOLD_MS);
        } else if (action == android.view.MotionEvent.ACTION_MOVE) {
            touchMoves++;
            float dx = event.getX() - touchDownX;
            float dy = event.getY() - touchDownY;
            touchTravel = Math.max(touchTravel, (float) Math.sqrt(dx * dx + dy * dy));
            if (!holdFired && touchTravel > Palette.dp(this, HOLD_SLOP_DP)) {
                ui.removeCallbacks(holdCheck);
            }
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("up code 1 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel + "px");
            touchDownAt = 0;
            ui.removeCallbacks(holdCheck);
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            // A view taking the gesture away is not the finger leaving. The hold keeps its time.
            Diag.note("cancel code 3 after " + (System.currentTimeMillis() - touchDownAt)
                    + "ms, " + touchMoves + " moves, travelled " + (int) touchTravel
                    + "px; hold keeps running");
        }""")

s = s.replace("""    private static final int PASTE_NONE = 0;""",
"""    private static final int PASTE_NONE = 0;
    /** How long a finger must stay still to select, and how far it may drift meanwhile. */
    private static final long HOLD_MS = 480;
    private static final int HOLD_SLOP_DP = 26;""")
open(p, 'w', encoding='utf-8').write(s)
print('window hold wired')
