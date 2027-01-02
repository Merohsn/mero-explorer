package app.mero.explorer;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.GridView;

/** The grid's half of {@link LongPressList}: same watch, same fallback. */
final class LongPressGrid extends GridView {

    private final LongPressList.HoldWatch watch = new LongPressList.HoldWatch();

    public LongPressGrid(Context context) {
        super(context);
    }

    public LongPressGrid(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public LongPressGrid(Context context, AttributeSet attrs, int style) {
        super(context, attrs, style);
    }

    void setOnHold(LongPressList.OnHold listener) {
        watch.listener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        boolean swallow = watch.watch(this, event, "grid");
        return swallow || super.onInterceptTouchEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        watch.watch(this, event, "grid");
        return super.onTouchEvent(event);
    }
}
