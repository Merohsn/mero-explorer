package app.mero.explorer;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.GridView;
import android.widget.ListView;

/**
 * A list that answers a long press itself, whatever the rows do with the touch.
 *
 * The rows carry their own long-press listener, and that is what has always been there. If a child
 * of a row ever takes the gesture first, the row never hears about it and a long press does
 * nothing at all. This watches the touch at the list's level and, when a finger has stayed put for
 * the long-press time, takes the gesture and reports it. When a row has already handled it, this
 * never fires, so nothing happens twice.
 */
final class LongPressList extends ListView {

    interface OnHold {
        /** position -1 when the finger is not on a row. */
        void onHold(int position, View row);
    }

    private final HoldWatch watch = new HoldWatch();

    public LongPressList(Context context) {
        super(context);
    }

    public LongPressList(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public LongPressList(Context context, AttributeSet attrs, int style) {
        super(context, attrs, style);
    }

    void setOnHold(OnHold listener) {
        watch.listener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        boolean swallow = watch.watch(this, event, "list");
        return swallow || super.onInterceptTouchEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        watch.watch(this, event, "list");
        return super.onTouchEvent(event);
    }

    /** The same watch, shared by the list and the grid so both behave identically. */
    static final class HoldWatch {

        private static final long HOLD_MS = 480;
        private static final int SLOP_DP = 28;

        OnHold listener;
        private float downX;
        private float downY;
        private long downAt;
        private boolean fired;
        private int position = -1;
        private final Runnable hold = new Runnable() {
            @Override
            public void run() {
                if (fired || listener == null) {
                    return;
                }
                fired = true;
                Diag.note("hold fired at the list level, row " + position);
                listener.onHold(position, null);
            }
        };

        /**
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
        }

        boolean watch(final View host, MotionEvent event, String where) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    downAt = System.currentTimeMillis();
                    fired = false;
                    position = rowUnder(host, event);
                    host.postDelayed(hold, HOLD_MS);
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(event.getX() - downX);
                    float dy = Math.abs(event.getY() - downY);
                    int slop = (int) (SLOP_DP * host.getResources().getDisplayMetrics().density);
                    if (!fired && (dx > slop || dy > slop)) {
                        host.removeCallbacks(hold);
                        Diag.note("touch moved before the hold time (" + where + ")");
                    }
                    // Once the hold has fired, take the gesture away from the row so the release
                    // does not also count as a tap and open the file.
                    return fired;
                case MotionEvent.ACTION_UP:
                    host.removeCallbacks(hold);
                    long held = System.currentTimeMillis() - downAt;
                    if (!fired) {
                        Diag.note("tap up after " + held + "ms on row " + position + " (" + where + ")");
                    } else {
                        Diag.note("hold consumed the release (" + where + ")");
                    }
                    return fired;
                case MotionEvent.ACTION_CANCEL:
                    host.removeCallbacks(hold);
                    return false;
                default:
                    return false;
            }
        }
    }
}
