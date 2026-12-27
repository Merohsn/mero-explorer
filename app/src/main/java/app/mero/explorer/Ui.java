package app.mero.explorer;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;

/** Small view helpers: the bottom bar chips, the tinted surfaces, the insets. */
public final class Ui {

    private Ui() {
    }

    public static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    /** True when the app has a small viewer of its own for this file. */
    public static boolean canView(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        String name = file.getName().toLowerCase();
        if (Thumbnails.isImage(name) || Thumbnails.isVideo(name)) {
            return true;
        }
        return name.endsWith(".pdf") || name.endsWith(".txt") || name.endsWith(".log")
                || name.endsWith(".md") || name.endsWith(".json") || name.endsWith(".xml")
                || name.endsWith(".csv") || name.endsWith(".ini") || name.endsWith(".conf")
                || name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".wav")
                || name.endsWith(".ogg") || name.endsWith(".flac") || name.endsWith(".aac");
    }

    /** Opens in the app's own viewer when it has one, otherwise hands the file to another app. */
    public static void openFile(android.app.Activity activity, File file) {
        if (file == null || !file.exists()) {
            toast(activity, activity.getString(R.string.nothing_to_open));
            return;
        }
        Prefs.addRecent(activity, file.getAbsolutePath());
        if (Prefs.inAppViewers(activity) && canView(file)) {
            Intent intent = new Intent(activity, ViewerActivity.class);
            intent.putExtra(ViewerActivity.EXTRA_PATH, file.getAbsolutePath());
            try {
                activity.startActivity(intent);
                return;
            } catch (Exception ignored) {
            }
        }
        openWith(activity, file);
    }

    /**
     * A tap on a file asks who opens it: this app's viewer, any app on the phone that takes the
     * type, or Open As. Nothing is guessed on the user's behalf.
     */
    public static void openSheet(final android.app.Activity activity, final File file) {
        if (file == null || !file.exists()) {
            toast(activity, activity.getString(R.string.nothing_to_open));
            return;
        }
        Prefs.addRecent(activity, file.getAbsolutePath());
        final java.util.List<String> labels = new java.util.ArrayList<>();
        final java.util.List<Runnable> actions = new java.util.ArrayList<>();

        if (file.getName().toLowerCase(java.util.Locale.US).endsWith(".apk")) {
            labels.add(activity.getString(R.string.action_install));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    install(activity, file);
                }
            });
        }
        if (Prefs.inAppViewers(activity) && canView(file)) {
            labels.add(activity.getString(R.string.open_in_mero));
            actions.add(new Runnable() {
                @Override
                public void run() {
                    Intent intent = new Intent(activity, ViewerActivity.class);
                    intent.putExtra(ViewerActivity.EXTRA_PATH, file.getAbsolutePath());
                    try {
                        activity.startActivity(intent);
                    } catch (Exception e) {
                        toast(activity, activity.getString(R.string.nothing_to_open));
                    }
                }
            });
        }

        Intent probe = new Intent(Intent.ACTION_VIEW);
        probe.setDataAndType(ExplorerProvider.uriFor(file), Fs.mimeOf(file));
        probe.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        java.util.List<android.content.pm.ResolveInfo> found;
        try {
            found = activity.getPackageManager().queryIntentActivities(probe, 0);
        } catch (Throwable broken) {
            found = new java.util.ArrayList<>();
        }
        int shown = 0;
        for (final android.content.pm.ResolveInfo info : found) {
            if (shown >= 6 || info.activityInfo == null) {
                break;
            }
            CharSequence label = info.loadLabel(activity.getPackageManager());
            labels.add(label == null ? info.activityInfo.packageName : label.toString());
            actions.add(new Runnable() {
                @Override
                public void run() {
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(ExplorerProvider.uriFor(file), Fs.mimeOf(file));
                    intent.setPackage(info.activityInfo.packageName);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        activity.startActivity(intent);
                    } catch (Exception e) {
                        toast(activity, activity.getString(R.string.nothing_to_open));
                    }
                }
            });
            shown++;
        }

        labels.add(activity.getString(R.string.action_open_as));
        actions.add(new Runnable() {
            @Override
            public void run() {
                Actions.openAs(activity, file);
            }
        });

        new androidx.appcompat.app.AlertDialog.Builder(activity)
                .setTitle(file.getName())
                .setItems(labels.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        if (which >= 0 && which < actions.size()) {
                            actions.get(which).run();
                        }
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    /** The system route: whichever app on the phone handles this type. */
    public static void openWith(android.app.Activity activity, File file) {
        if (file == null || !file.exists()) {
            toast(activity, activity.getString(R.string.nothing_to_open));
            return;
        }
        Prefs.addRecent(activity, file.getAbsolutePath());
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(ExplorerProvider.uriFor(file), Fs.mimeOf(file));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast(activity, activity.getString(R.string.nothing_to_open));
        } catch (Exception e) {
            toast(activity, activity.getString(R.string.nothing_to_open));
        }
    }

    /** Hands an APK to the system installer with a read grant for just that file. */
    public static void install(android.app.Activity activity, File file) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(ExplorerProvider.uriFor(file),
                "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (Exception e) {
            toast(activity, activity.getString(R.string.failed));
        }
    }

    public static void openFolder(android.app.Activity activity, File dir) {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.putExtra("dir", dir.getAbsolutePath());
        activity.startActivity(intent);
    }

    public static void copy(Context context, String text) {
        ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("Mero Explorer", text));
        }
    }

    public static int dp(Context context, float value) {
        return Palette.dp(context, value);
    }

    public static void setSelectableBackground(Context context, View view) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true)) {
            view.setBackgroundResource(value.resourceId);
        }
    }

    public static void setSelectableBorderless(Context context, View view) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, value, true)) {
            view.setBackgroundResource(value.resourceId);
        }
    }

    /** One action in the bottom bar: a heavy icon with a bold label under it, both on the accent. */
    public static View chip(Context context, int iconRes, String label, int colour, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        box.setLayoutParams(params);
        int padH = dp(context, 1);
        box.setPadding(padH, dp(context, 4), padH, dp(context, 4));
        box.setClickable(true);
        box.setFocusable(true);
        setSelectableBorderless(context, box);

        ImageView icon = new ImageView(context);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(context, 23), dp(context, 23));
        icon.setLayoutParams(iconParams);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colour);
        box.addView(icon);

        TextView text = new TextView(context);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        text.setLayoutParams(textParams);
        text.setText(label);
        text.setTextColor(colour);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        text.setTypeface(text.getTypeface(), android.graphics.Typeface.BOLD);
        text.setGravity(Gravity.CENTER_HORIZONTAL);
        text.setMaxLines(2);
        text.setPadding(0, dp(context, 3), 0, 0);
        box.addView(text);

        if (click != null) {
            box.setOnClickListener(click);
        }
        return box;
    }

    public static View barItem(Context context, int iconRes, String label, int colour, View.OnClickListener click) {
        return chip(context, iconRes, label, colour, click);
    }

    /** Keeps the header under the status bar and the bottom bar above the navigation bar. */
    public static void applyBars(final Activity activity, final View header, final View bar) {
        applyBars(activity, header, bar, null);
    }

    /** As above, plus a view that keeps clear of the navigation bar when there is no bottom bar. */
    public static void applyBars(final Activity activity, final View header, final View bar,
                                 final View aboveNavigation) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        final int headerLeft = header.getPaddingLeft();
        final int headerTop = header.getPaddingTop();
        final int headerRight = header.getPaddingRight();
        final int headerBottom = header.getPaddingBottom();
        final int barLeft = bar == null ? 0 : bar.getPaddingLeft();
        final int barTop = bar == null ? 0 : bar.getPaddingTop();
        final int barRight = bar == null ? 0 : bar.getPaddingRight();
        final int barBottom = bar == null ? 0 : bar.getPaddingBottom();
        final int contentBottom = aboveNavigation == null ? 0 : aboveNavigation.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(activity.getWindow().getDecorView(),
                new androidx.core.view.OnApplyWindowInsetsListener() {
                    @Override
                    public WindowInsetsCompat onApplyWindowInsets(View view, WindowInsetsCompat insets) {
                        Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                                | WindowInsetsCompat.Type.displayCutout());
                        header.setPadding(headerLeft + bars.left, headerTop + bars.top,
                                headerRight + bars.right, headerBottom);
                        if (bar != null) {
                            bar.setPadding(barLeft + bars.left, barTop, barRight + bars.right,
                                    barBottom + bars.bottom);
                        }
                        if (aboveNavigation != null) {
                            aboveNavigation.setPadding(aboveNavigation.getPaddingLeft(),
                                    aboveNavigation.getPaddingTop(), aboveNavigation.getPaddingRight(),
                                    contentBottom + bars.bottom);
                        }
                        return insets;
                    }
                });
    }

    /** For the plain screens: pad the whole root so nothing hides under the system bars. */
    public static void padRoot(final Activity activity, final View root) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, new androidx.core.view.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View view, WindowInsetsCompat insets) {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.displayCutout());
                root.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom);
                return insets;
            }
        });
    }

    public static int dpColor(float luminance) {
        return luminance > 0.6f ? Color.BLACK : Color.WHITE;
    }
}
