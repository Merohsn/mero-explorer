import io

# ---- the missing row title string
p = '/workspace/mero-explorer/app/src/main/res/values/strings.xml'
s = open(p, encoding='utf-8').read()
if '<string name="settings_motion">' not in s:
    s = s.replace('    <string name="settings_motion_group">Motion</string>',
                  '    <string name="settings_motion">Animation</string>\n'
                  '    <string name="settings_motion_group">Motion</string>')
    open(p, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml'
s = open(p, encoding='utf-8').read()
if '<string name="settings_motion">' not in s:
    s = s.replace('    <string name="settings_motion_group">الحركة</string>',
                  '    <string name="settings_motion">الحركة</string>\n'
                  '    <string name="settings_motion_group">الحركة</string>')
    open(p, 'w', encoding='utf-8').write(s)

# ---- the stagger: a few rows per frame, capped, over inside a fifth of a second
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Motion.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""import android.view.View;""",
"""import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.AbsListView;""")

s = s.replace("""    /** The selection bar rising into place. */""",
"""    /**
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

    /** The selection bar rising into place. */""")

s = s.replace("""    private static final long BAR_MS = 260;""",
"""    private static final long BAR_MS = 260;
    /** The stagger never touches more than this many rows, and never runs past about 190ms. */
    private static final int ROWS_MAX = 10;
    private static final long STEP_MS = 8;""")
open(p, 'w', encoding='utf-8').write(s)

# ---- a recycled row must never arrive faded: reset it as it is bound
for path in ('/workspace/mero-explorer/app/src/main/java/app/mero/explorer/FileListAdapter.java',
             '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/FileGridAdapter.java'):
    s = open(path, encoding='utf-8').read()
    s = s.replace("""        Item item = items.get(position);""",
"""        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationY(0f);
        Item item = items.get(position);""", 1)
    open(path, 'w', encoding='utf-8').write(s)
print('stagger added')
