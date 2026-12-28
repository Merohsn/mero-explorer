package app.mero.explorer;

import android.content.Context;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.AbsListView;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * The app's motion, in one place and always short.
 *
 * Spring: the content arrives with a little bounce, overshooting its place and settling.
 * Stack: the content arrives slightly smaller and slides into place, the way a folder's contents
 * stack in behind the one before.
 * Off: nothing moves, everything is simply there.
 *
 * Nothing here ever delays data: it is called after the rows are already in the adapter, and it
 * animates one container, not a list of rows, so a recycled row can never be left faded out.
 */
final class Motion {

    static final int OFF = 0;
    static final int SPRING = 1;
    static final int STACK = 2;

    private static final long ENTER_MS = 240;
    private static final long BAR_MS = 260;
    /** The stagger never touches more than this many rows, and never runs past about 190ms. */
    private static final int ROWS_MAX = 10;
    private static final long STEP_MS = 8;

    private Motion() {
    }

    static int style(Context context) {
        return Prefs.motionStyle(context);
    }

    /** A folder's contents arriving: forward into a folder, or back out of one. */
    static void enter(View content, boolean forward) {
        if (content == null) {
            return;
        }
        int style = style(content.getContext());
        if (style == OFF) {
            content.setAlpha(1f);
            content.setTranslationY(0f);
            content.setScaleX(1f);
            content.setScaleY(1f);
            return;
        }
        Context context = content.getContext();
        if (style == SPRING) {
            float from = Palette.dp(context, forward ? 20 : -20);
            content.setAlpha(0f);
            content.setTranslationY(from);
            content.setScaleX(1f);
            content.setScaleY(1f);
            content.animate().alpha(1f).translationY(0f)
                    .setDuration(ENTER_MS)
                    .setInterpolator(new OvershootInterpolator(0.85f))
                    .start();
            return;
        }
        float from = Palette.dp(context, forward ? 26 : -26);
        content.setAlpha(0f);
        content.setTranslationY(from);
        content.setScaleX(forward ? 0.97f : 1.02f);
        content.setScaleY(forward ? 0.97f : 1.02f);
        content.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(ENTER_MS + 40)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
    }

    /**
     * The rows settling in, one after another, the way a folder fills in file by file. Only the
     * rows on screen take part, the whole thing is done inside about a fifth of a second, and the
     * list itself is already there: this only changes how the rows settle, never when they exist.
     */
    static void stagger(final AbsListView list) {
        if (list == null) {
            return;
        }
        final int style = style(list.getContext());
        final int rows = Math.min(list.getChildCount(), ROWS_MAX);
        if (style == OFF || rows <= 1) {
            return;
        }
        for (int i = 0; i < rows; i++) {
            final View row = list.getChildAt(i);
            if (row == null) {
                continue;
            }
            row.animate().cancel();
            row.setAlpha(0f);
            row.setTranslationY(Palette.dp(list.getContext(), style == SPRING ? 8 : 12));
            row.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * STEP_MS)
                    .setDuration(style == SPRING ? 110 : 120)
                    .setInterpolator(style == SPRING
                            ? new OvershootInterpolator(0.7f)
                            : new AccelerateDecelerateInterpolator())
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            row.setAlpha(1f);
                            row.setTranslationY(0f);
                        }
                    })
                    .start();
        }
    }

    /** The selection bar rising into place. */
    static void rise(View bar) {
        if (bar == null) {
            return;
        }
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
                .start();
    }

    /** A tick appearing, used where a box goes from empty to ticked by a tap. */
    static void pop(View tick) {
        if (tick == null) {
            return;
        }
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
