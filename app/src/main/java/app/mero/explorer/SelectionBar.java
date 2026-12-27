package app.mero.explorer;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The bar that appears while items are ticked. Every screen uses this one, so the browser and the
 * category screens carry the same actions in the same order and cannot drift apart.
 *
 * Open, Copy, Move, Delete, Share, All, Cancel. Open carries the item's own verb, so on the APK
 * screens it reads Install.
 */
final class SelectionBar {

    interface Listener {
        /** One ticked item: open it, or install it on the APK screens. */
        void onOpen();

        void onCopy();

        void onMove();

        void onDelete();

        void onShare();

        void onSelectAll();

        void onExit();
    }

    private static final int CELL_DP = 58;

    private SelectionBar() {
    }

    /** Adds the bar to a screen's content frame and returns it, hidden until something is ticked. */
    static View attach(final Activity activity, FrameLayout content, final Listener listener,
                       int openLabelRes) {
        LinearLayout cells = new LinearLayout(activity);
        cells.setOrientation(LinearLayout.HORIZONTAL);
        cells.setGravity(Gravity.CENTER_VERTICAL);

        cells.addView(cell(activity, R.drawable.ic_eye, openLabelRes, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onOpen();
            }
        }));
        cells.addView(cell(activity, R.drawable.ic_copy, R.string.action_copy,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        listener.onCopy();
                    }
                }));
        cells.addView(cell(activity, R.drawable.ic_move, R.string.action_move,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        listener.onMove();
                    }
                }));
        cells.addView(cell(activity, R.drawable.ic_delete, R.string.action_delete,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        listener.onDelete();
                    }
                }));
        cells.addView(cell(activity, R.drawable.ic_share, R.string.action_share,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        listener.onShare();
                    }
                }));
        cells.addView(cell(activity, R.drawable.ic_select_all, R.string.selection_bar_all,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        listener.onSelectAll();
                    }
                }));
        cells.addView(cell(activity, R.drawable.ic_close, R.string.action_cancel,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        listener.onExit();
                    }
                }));

        HorizontalScrollView bar = new HorizontalScrollView(activity);
        bar.setHorizontalScrollBarEnabled(false);
        bar.setVisibility(View.GONE);
        bar.setElevation(Palette.dp(activity, 8));
        bar.setBackground(Palette.rounded(activity, Palette.surfaceStrong(activity), 18f));
        int pad = Palette.dp(activity, 4);
        bar.setPadding(pad, pad, pad, pad);
        bar.addView(cells);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.BOTTOM;
        int margin = Palette.dp(activity, 10);
        params.setMargins(margin, margin, margin, margin);
        content.addView(bar, params);
        return bar;
    }

    static void setVisible(View bar, boolean visible) {
        if (bar != null) {
            bar.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private static View cell(Activity activity, int iconRes, int labelRes,
                             View.OnClickListener click) {
        LinearLayout cell = new LinearLayout(activity);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setLayoutParams(new LinearLayout.LayoutParams(Palette.dp(activity, CELL_DP),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.setPadding(0, Palette.dp(activity, 6), 0, Palette.dp(activity, 6));
        cell.setClickable(true);
        Ui.setSelectableBorderless(activity, cell);

        ImageView icon = new ImageView(activity);
        int size = Palette.dp(activity, 22);
        icon.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        icon.setImageResource(iconRes);
        icon.setColorFilter(Palette.accent(activity));
        cell.addView(icon);

        TextView label = new TextView(activity);
        label.setText(labelRes);
        label.setTextSize(11);
        label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
        label.setTextColor(Palette.text(activity));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setPadding(0, Palette.dp(activity, 3), 0, 0);
        cell.addView(label);

        cell.setOnClickListener(click);
        return cell;
    }
}
