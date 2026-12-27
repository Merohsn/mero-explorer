package app.mero.explorer;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Open with card: every app on the phone that can take the file, ours first and preselected,
 * each with its own icon, its name and the app it belongs to, a radio on the right, and Always and
 * Once at the bottom. Rounded corners throughout, in the app's own accent.
 */
final class OpenWithSheet {

    private static final class Choice {
        String label;
        String subtitle;
        String packageName;
        Drawable icon;
        boolean note;
    }

    private OpenWithSheet() {
    }

    static void show(final Activity activity, final File file, boolean force) {
        if (file == null || !file.exists()) {
            Ui.toast(activity, activity.getString(R.string.nothing_to_open));
            return;
        }
        Prefs.addRecent(activity, file.getAbsolutePath());
        final String extension = extensionOf(file.getName());
        final List<Choice> choices = new ArrayList<>();

        boolean ours = Prefs.inAppViewers(activity) && Ui.canView(file);
        boolean apk = extension.equals("apk");
        if (apk) {
            Choice install = new Choice();
            install.label = activity.getString(R.string.action_install);
            install.subtitle = activity.getString(R.string.app_name);
            install.packageName = "";
            install.icon = activity.getDrawable(R.drawable.ic_apk);
            choices.add(install);
        }
        if (ours) {
            Choice mine = new Choice();
            mine.label = activity.getString(R.string.app_name);
            mine.subtitle = activity.getString(R.string.open_in_mero);
            mine.packageName = null;
            mine.icon = activity.getDrawable(R.drawable.ic_file);
            choices.add(mine);
        }

        for (Choice found : findApps(activity, file)) {
            choices.add(found);
        }
        if (choices.size() <= (ours ? 1 : 0) + (apk ? 1 : 0)) {
            Choice none = new Choice();
            none.label = activity.getString(R.string.no_other_app);
            none.subtitle = null;
            none.packageName = null;
            none.icon = null;
            none.note = true;
            choices.add(none);
        }

        if (choices.isEmpty()) {
            Ui.toast(activity, activity.getString(R.string.nothing_to_open));
            return;
        }

        if (!force) {
            String remembered = Prefs.opener(activity, extension);
            if (remembered != null) {
                for (Choice choice : choices) {
                    if (remembered.equals(String.valueOf(choice.packageName))) {
                        open(activity, file, choice);
                        return;
                    }
                }
            }
        }

        int pad = Palette.dp(activity, 20);
        final int accent = Palette.accent(activity);
        final int text = Palette.text(activity);
        final int dim = Palette.textDim(activity);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Palette.surface(activity));
        background.setCornerRadius(Palette.dp(activity, 24));
        card.setBackground(background);
        card.setPadding(pad, pad, pad, Palette.dp(activity, 8));

        TextView title = new TextView(activity);
        title.setText(R.string.open_with_sheet);
        title.setTextSize(21);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(text);
        title.setPadding(Palette.dp(activity, 4), 0, 0, Palette.dp(activity, 12));
        card.addView(title);

        final int[] selected = {0};
        final LinearLayout rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        final List<RadioButton> radios = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++) {
            final int index = i;
            final Choice choice = choices.get(i);
            if (choice.note) {
                TextView note = new TextView(activity);
                note.setText(choice.label);
                note.setTextSize(13);
                note.setTextColor(dim);
                note.setPadding(Palette.dp(activity, 14), Palette.dp(activity, 6),
                        Palette.dp(activity, 14), Palette.dp(activity, 10));
                rows.addView(note);
                continue;
            }

            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable rowBackground = new GradientDrawable();
            rowBackground.setColor(index == 0 ? Palette.selection(activity) : Color.TRANSPARENT);
            rowBackground.setCornerRadius(Palette.dp(activity, 16));
            row.setBackground(rowBackground);
            int rowPad = Palette.dp(activity, 12);
            row.setPadding(rowPad, rowPad, rowPad, rowPad);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = Palette.dp(activity, 6);
            row.setLayoutParams(rowParams);

            ImageView icon = new ImageView(activity);
            int iconSize = Palette.dp(activity, 44);
            icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (choice.icon != null) {
                icon.setImageDrawable(choice.icon);
            } else {
                icon.setImageResource(R.drawable.ic_file);
                icon.setColorFilter(dim);
            }
            row.addView(icon);

            LinearLayout texts = new LinearLayout(activity);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textParams.leftMargin = Palette.dp(activity, 14);
            texts.setLayoutParams(textParams);

            TextView name = new TextView(activity);
            name.setText(choice.label);
            name.setTextSize(17);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setTextColor(text);
            name.setMaxLines(2);
            texts.addView(name);

            if (choice.subtitle != null && !choice.subtitle.isEmpty()) {
                TextView sub = new TextView(activity);
                sub.setText(choice.subtitle);
                sub.setTextSize(13);
                sub.setTextColor(dim);
                sub.setMaxLines(1);
                texts.addView(sub);
            }
            row.addView(texts);

            final RadioButton radio = new RadioButton(activity);
            radio.setClickable(false);
            radio.setFocusable(false);
            radio.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));
            radio.setChecked(index == 0);
            radios.add(radio);
            row.addView(radio);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selected[0] = index;
                    for (int r = 0; r < radios.size(); r++) {
                        radios.get(r).setChecked(r == index);
                        GradientDrawable bg = new GradientDrawable();
                        bg.setColor(r == index ? Palette.selection(activity) : Color.TRANSPARENT);
                        bg.setCornerRadius(Palette.dp(activity, 16));
                        radios.get(r).getParent();
                        ((View) radios.get(r).getParent()).setBackground(bg);
                    }
                }
            });
            rows.addView(row);
        }

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.addView(rows);
        int rowHeight = Palette.dp(activity, 76);
        int maxHeight = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.58f);
        int wanted = Math.min(maxHeight, Math.max(rowHeight, choices.size() * rowHeight));
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, wanted));

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        buttons.setPadding(0, Palette.dp(activity, 6), 0, 0);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        TextView always = new TextView(activity);
        always.setText(R.string.btn_always);
        always.setTextSize(15);
        always.setTypeface(always.getTypeface(), android.graphics.Typeface.BOLD);
        always.setTextColor(accent);
        always.setPadding(Palette.dp(activity, 16), Palette.dp(activity, 12),
                Palette.dp(activity, 16), Palette.dp(activity, 12));
        always.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Choice choice = choices.get(selected[0]);
                Prefs.setOpener(activity, extension, String.valueOf(choice.packageName));
                dialog.dismiss();
                open(activity, file, choice);
            }
        });
        buttons.addView(always);

        TextView once = new TextView(activity);
        once.setText(R.string.btn_once);
        once.setTextSize(15);
        once.setTypeface(once.getTypeface(), android.graphics.Typeface.BOLD);
        once.setTextColor(accent);
        once.setPadding(Palette.dp(activity, 16), Palette.dp(activity, 12),
                Palette.dp(activity, 16), Palette.dp(activity, 12));
        once.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Choice choice = choices.get(selected[0]);
                dialog.dismiss();
                open(activity, file, choice);
            }
        });
        buttons.addView(once);
        card.addView(buttons);

        dialog.setContentView(card);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();
        if (window != null) {
            int width = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.94f);
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /**
     * Every app that can take this file. The type is asked for three ways (its own type, its
     * family and anything at all) and the file is offered two ways (our content URI and a plain
     * file path), because apps differ in what their filters declare. Nothing is limited to default
     * handlers, and one row per app.
     */
    private static List<Choice> findApps(Activity activity, File file) {
        List<Choice> out = new ArrayList<>();
        java.util.LinkedHashMap<String, Choice> seen = new java.util.LinkedHashMap<>();
        String mime = Fs.mimeOf(file);
        String family = mime.contains("/")
                ? mime.substring(0, mime.indexOf('/')) + "/*" : "*/*";
        String[] types = {mime, family, "*/*"};
        android.net.Uri[] uris = {ExplorerProvider.uriFor(file), android.net.Uri.fromFile(file)};
        android.content.pm.PackageManager manager = activity.getPackageManager();
        for (android.net.Uri uri : uris) {
            for (String type : types) {
                Intent probe = new Intent(Intent.ACTION_VIEW);
                probe.setDataAndType(uri, type);
                probe.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                List<ResolveInfo> found;
                try {
                    found = manager.queryIntentActivities(probe, 0);
                } catch (Throwable broken) {
                    continue;
                }
                for (ResolveInfo info : found) {
                    if (info.activityInfo == null) {
                        continue;
                    }
                    String key = info.activityInfo.packageName;
                    if (seen.containsKey(key)) {
                        continue;
                    }
                    Choice choice = new Choice();
                    CharSequence label = info.loadLabel(manager);
                    choice.label = label == null ? key : label.toString();
                    CharSequence owner = null;
                    try {
                        owner = manager.getApplicationLabel(
                                manager.getApplicationInfo(key, 0));
                    } catch (Throwable ignored) {
                    }
                    choice.subtitle = owner == null ? key : owner.toString();
                    choice.packageName = key;
                    try {
                        choice.icon = info.loadIcon(manager);
                    } catch (Throwable ignored) {
                        choice.icon = null;
                    }
                    seen.put(key, choice);
                    out.add(choice);
                }
            }
        }
        java.util.Collections.sort(out, new java.util.Comparator<Choice>() {
            @Override
            public int compare(Choice a, Choice b) {
                return String.CASE_INSENSITIVE_ORDER.compare(a.label, b.label);
            }
        });
        return out;
    }

    private static void open(Activity activity, File file, Choice choice) {
        if (choice.packageName == null) {
            Intent intent = new Intent(activity, ViewerActivity.class);
            intent.putExtra(ViewerActivity.EXTRA_PATH, file.getAbsolutePath());
            try {
                activity.startActivity(intent);
            } catch (Exception e) {
                Ui.toast(activity, activity.getString(R.string.nothing_to_open));
            }
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        String type = choice.packageName.isEmpty()
                ? "application/vnd.android.package-archive" : Fs.mimeOf(file);
        intent.setDataAndType(ExplorerProvider.uriFor(file), type);
        if (!choice.packageName.isEmpty()) {
            intent.setPackage(choice.packageName);
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(intent);
        } catch (Exception e) {
            Ui.toast(activity, activity.getString(R.string.nothing_to_open));
        }
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.US);
    }
}
