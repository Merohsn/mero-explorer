import io

# ---------- the record keeps more, and can name the last line that matters
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Diag.java'
s = open(p, encoding='utf-8').read()
s = s.replace("    private static final int KEEP = 24;", "    private static final int KEEP = 60;")
s = s.replace("""    /** The last few lines, for the corner of a screen. */""",
"""    /**
     * The newest line about a gesture that matters: a hold, a selection, a copy or a paste. A
     * plain tap on the way to Settings is not what a report is about, so it is skipped.
     */
    static String lastGestureLine() {
        synchronized (LINES) {
            for (int i = LINES.size() - 1; i >= 0; i--) {
                String line = LINES.get(i);
                String lower = line.toLowerCase(java.util.Locale.US);
                if (lower.contains("hold") || lower.contains("selection") || lower.contains("copy")
                        || lower.contains("paste") || lower.contains("ignored")
                        || lower.contains("cancel")) {
                    return line;
                }
            }
            return LINES.isEmpty() ? "" : LINES.get(LINES.size() - 1);
        }
    }

    /** The last few lines, for the corner of a screen. */""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- the window record carries the action code, the moves and the distance
for path, marker in (
        ('/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java', 'browser'),
        ('/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java', 'category')):
    s = open(path, encoding='utf-8').read()
    s = s.replace("""        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAt = System.currentTimeMillis();
            Diag.note("touch down at " + (int) event.getX() + "," + (int) event.getY());
        } else if (action == android.view.MotionEvent.ACTION_UP) {
            Diag.note("touch up after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        } else if (action == android.view.MotionEvent.ACTION_CANCEL) {
            Diag.note("touch cancelled after " + (System.currentTimeMillis() - touchDownAt) + "ms");
            touchDownAt = 0;
        }
        return super.dispatchTouchEvent(event);""",
"""        int action = event.getActionMasked();
        if (action == android.view.MotionEvent.ACTION_DOWN) {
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
        }
        return super.dispatchTouchEvent(event);""")
    s = s.replace("""    private long touchDownAt;""",
"""    private long touchDownAt;
    private float touchDownX;
    private float touchDownY;
    private int touchMoves;
    private float touchTravel;""")
    open(path, 'w', encoding='utf-8').write(s)

# ---------- the one line on Settings is now the last line that matters
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SettingsActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("        String last = Diag.tail(1);", "        String last = Diag.lastGestureLine();")
open(p, 'w', encoding='utf-8').write(s)
print('action codes, travel and the one-line summary done')
