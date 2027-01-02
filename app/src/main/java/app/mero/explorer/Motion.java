package app.mero.explorer;

import android.content.Context;
import android.provider.Settings;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.AbsListView;

/**
 * The app's motion, in one place and always short.
 *
 * Spring: what arrives comes with a little bounce, overshooting its place and settling.
 * Stack: what arrives comes forward as a stack, each row a touch further back and smaller than
 * the one before, settling into place from top to bottom.
 * Off: nothing moves, everything is simply there.
 *
 * The rows of a listing arrive one after another, the way a folder fills in file by file, and the
 * whole screen is settled inside about half a second. Nothing here ever delays data: the rows are
 * already in the adapter and already laid out before any of this runs, and a row that is scrolled
 * away or rebound is put back to normal by the adapters themselves.
 */
final class Motion {

    static final int OFF = 0;
    static final int SPRING = 1;
    static final int STACK = 2;

    private static final long ENTER_MS = 260;
    private static final long BAR_MS = 260;
    /** How many rows take part: the ones on screen, up to a screenful and a bit. */
    private static final int ROWS_MAX = 12;
    /** The gap between one row arriving and the next. Fast, but you can see the order. */
    private static final long STEP_MS = 26;
    private static final long ROW_MS = 190;

    private Motion() {
    }

    static int style(Context context) {
        if (context == null || systemAnimationsOff(context)) {
            return OFF;
        }
        return Prefs.motionStyle(context);
    }

    /** His phone's own setting: "Remove animations" means the app respects it and stays still. */
    private static boolean systemAnimationsOff(Context context) {
        try {
            return Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * A screen's contents arriving: forward into a folder, or back out of one. Only position and
     * size move here. The rows carry the fade, in {@link #cascade(AbsListView, boolean)}, so the
     * container's own fade never hides them arriving one by one.
     */
    static void enter(View content, boolean forward) {
        if (content == null) {
            return;
        }
        content.animate().cancel();
        int style = style(content.getContext());
        content.setAlpha(1f);
        if (style == OFF) {
            content.setTranslationY(0f);
            content.setScaleX(1f);
            content.setScaleY(1f);
            return;
        }
        Context context = content.getContext();
        if (style == SPRING) {
            content.setTranslationY(Palette.dp(context, forward ? 18 : -18));
            content.setScaleX(1f);
            content.setScaleY(1f);
            content.animate().translationY(0f)
                    .setDuration(ENTER_MS)
                    .setInterpolator(new OvershootInterpolator(0.7f))
                    .start();
            return;
        }
        float from = forward ? 1.04f : 0.96f;
        content.setTranslationY(Palette.dp(context, forward ? 22 : -22));
        content.setScaleX(from);
        content.setScaleY(from);
        content.animate().translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(ENTER_MS)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
    }

    /**
     * Run the rows' arrival once the list has actually laid them out. The rows are set from the
     * adapter a moment before this is called, so animating straight away would animate the
     * children of the screen before it, and the new rows would simply appear.
     */
    static void cascadeWhenReady(final AbsListView list, final boolean forward) {
        if (list == null) {
            return;
        }
        if (style(list.getContext()) == OFF) {
            settle(list);
            return;
        }
        final ViewTreeObserver observer = list.getViewTreeObserver();
        if (observer == null || !observer.isAlive()) {
            return;
        }
        observer.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                ViewTreeObserver now = list.getViewTreeObserver();
                if (now != null && now.isAlive()) {
                    now.removeOnPreDrawListener(this);
                }
                cascade(list, forward);
                return true;
            }
        });
    }

    /** The rows settling in, one after another: the folder filling in file by file, fast. */
    static void cascade(AbsListView list, boolean forward) {
        if (list == null) {
            return;
        }
        Context context = list.getContext();
        int style = style(context);
        if (style == OFF) {
            settle(list);
            return;
        }
        final int rows = Math.min(list.getChildCount(), ROWS_MAX);
        if (rows <= 0) {
            return;
        }
        int direction = forward ? 1 : -1;
        for (int i = 0; i < rows; i++) {
            final View row = list.getChildAt(i);
            if (row == null) {
                continue;
            }
            row.animate().cancel();
            long delay = i * STEP_MS;
            row.setAlpha(0f);
            row.setTranslationY(Palette.dp(context, direction * (style == SPRING ? 16 : 26)));
            if (style == SPRING) {
                row.setScaleX(1f);
                row.setScaleY(1f);
                row.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(delay)
                        .setDuration(ROW_MS)
                        .setInterpolator(new OvershootInterpolator(0.5f))
                        .withEndAction(settleRow(row))
                        .start();
            } else {
                // Each row arrives a little further back and smaller, and settles forward.
                float from = 0.92f + Math.min(i, 6) * 0.008f;
                row.setScaleX(from);
                row.setScaleY(from);
                row.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setStartDelay(delay)
                        .setDuration(ROW_MS)
                        .setInterpolator(new AccelerateDecelerateInterpolator())
                        .withEndAction(settleRow(row))
                        .start();
            }
        }
        // Whatever happened in between, every row is fully there once the last one has landed.
        list.postDelayed(new Runnable() {
            @Override
            public void run() {
                settle(list);
            }
        }, rows * STEP_MS + ROW_MS + 80);
    }

    /**
     * The same arrival for the screens that build their rows by hand instead of from an adapter:
     * the cards and the lists on the home screen.
     */
    static void cascadeChildren(final android.view.ViewGroup group, final boolean forward) {
        if (group == null) {
            return;
        }
        final Context context = group.getContext();
        int style = style(context);
        if (style == OFF) {
            return;
        }
        final int rows = Math.min(group.getChildCount(), ROWS_MAX);
        if (rows <= 0) {
            return;
        }
        int direction = forward ? 1 : -1;
        for (int i = 0; i < rows; i++) {
            final View child = group.getChildAt(i);
            if (child == null) {
                continue;
            }
            child.animate().cancel();
            child.setAlpha(0f);
            child.setTranslationY(Palette.dp(context, direction * (style == SPRING ? 14 : 22)));
            if (style == STACK) {
                float from = 0.95f + Math.min(i, 5) * 0.008f;
                child.setScaleX(from);
                child.setScaleY(from);
            } else {
                child.setScaleX(1f);
                child.setScaleY(1f);
            }
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setStartDelay(i * STEP_MS)
                    .setDuration(ROW_MS)
                    .setInterpolator(style == SPRING
                            ? new OvershootInterpolator(0.5f)
                            : new AccelerateDecelerateInterpolator())
                    .withEndAction(settleRow(child))
                    .start();
        }
        group.postDelayed(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < group.getChildCount(); i++) {
                    View child = group.getChildAt(i);
                    if (child == null) {
                        continue;
                    }
                    child.animate().cancel();
                    child.setAlpha(1f);
                    child.setTranslationY(0f);
                    child.setScaleX(1f);
                    child.setScaleY(1f);
                }
            }
        }, rows * STEP_MS + ROW_MS + 80);
    }

    private static Runnable settleRow(final View row) {
        return new Runnable() {
            @Override
            public void run() {
                row.setAlpha(1f);
                row.setTranslationY(0f);
                row.setScaleX(1f);
                row.setScaleY(1f);
            }
        };
    }

    /** Put every visible row back to normal, so nothing can be left faded or shifted. */
    static void settle(AbsListView list) {
        if (list == null) {
            return;
        }
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (row == null) {
                continue;
            }
            row.animate().cancel();
            row.setAlpha(1f);
            row.setTranslationY(0f);
            row.setScaleX(1f);
            row.setScaleY(1f);
        }
    }

    /** The selection bar rising into place. */
    static void rise(View bar) {
        if (bar == null) {
            return;
        }
        bar.animate().cancel();
        int style = style(bar.getContext());
        if (style == OFF) {
            bar.setTranslationY(0f);
            bar.setAlpha(1f);
            return;
        }
        bar.setTranslationY(Palette.dp(bar.getContext(), 96));
        bar.setAlpha(0f);
        bar.animate().translationY(0f).alpha(1f)
                .setDuration(BAR_MS)
                .setInterpolator(style == SPRING
                        ? new OvershootInterpolator(1.1f) : new DecelerateInterpolator(1.6f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        bar.setAlpha(1f);
                        bar.setTranslationY(0f);
                    }
                })
                .start();
    }

    /** A tick appearing, used where a box goes from empty to ticked by a tap. */
    static void pop(View tick) {
        if (tick == null) {
            return;
        }
        tick.animate().cancel();
        int style = style(tick.getContext());
        if (style == OFF) {
            tick.setScaleX(1f);
            tick.setScaleY(1f);
            return;
        }
        tick.setScaleX(0.6f);
        tick.setScaleY(0.6f);
        tick.animate().scaleX(1f).scaleY(1f)
                .setDuration(170)
                .setInterpolator(new OvershootInterpolator(2.4f))
                .start();
    }
}
