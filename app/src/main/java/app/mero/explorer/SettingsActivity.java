package app.mero.explorer;

import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

/** Theme, then General, grouped the way the reference he sent is grouped. */
public class SettingsActivity extends AppCompatActivity {

    private LinearLayout root;
    private LinearLayout header;
    private LinearLayout content;
    private TextView headerTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        Ui.systemBars(this);

        root = findViewById(R.id.settingsRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        content = findViewById(R.id.settingsContent);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.settings_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        build();
    }

    private void build() {
        content.removeAllViews();

        int text = Palette.text(this);
        int dim = Palette.textDim(this);
        int accent = Palette.accent(this);

        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);

        // ---- Theme
        section(R.string.settings_theme_group);

        RadioGroup modes = new RadioGroup(this);
        modes.setOrientation(RadioGroup.VERTICAL);
        modes.setPadding(0, Palette.dp(this, 2), 0, Palette.dp(this, 8));
        int mode = Prefs.nightMode(this);
        boolean amoled = Prefs.amoled(this) && Palette.isDark(this);
        RadioButton system = modeButton(R.string.theme_system,
                !amoled && mode == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        RadioButton light = modeButton(R.string.theme_light,
                !amoled && mode == AppCompatDelegate.MODE_NIGHT_NO);
        RadioButton dark = modeButton(R.string.theme_dark,
                !amoled && mode == AppCompatDelegate.MODE_NIGHT_YES);
        RadioButton black = modeButton(R.string.theme_amoled, amoled);
        system.setId(View.generateViewId());
        light.setId(View.generateViewId());
        dark.setId(View.generateViewId());
        black.setId(View.generateViewId());
        modes.addView(system);
        modes.addView(light);
        modes.addView(dark);
        modes.addView(black);
        content.addView(row(R.drawable.ic_settings, getString(R.string.settings_dark_mode),
                getString(R.string.settings_dark_summary), null, null));
        content.addView(modes);
        final int systemId = system.getId();
        final int lightId = light.getId();
        final int darkId = dark.getId();
        final int blackId = black.getId();
        modes.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                int newMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
                boolean wantBlack = false;
                if (checkedId == lightId) {
                    newMode = AppCompatDelegate.MODE_NIGHT_NO;
                } else if (checkedId == darkId) {
                    newMode = AppCompatDelegate.MODE_NIGHT_YES;
                } else if (checkedId == blackId) {
                    newMode = AppCompatDelegate.MODE_NIGHT_YES;
                    wantBlack = true;
                } else if (checkedId != systemId) {
                    return;
                }
                boolean wasBlack = Prefs.amoled(SettingsActivity.this);
                Prefs.setAmoled(SettingsActivity.this, wantBlack);
                Prefs.setNightMode(SettingsActivity.this, newMode);
                AppCompatDelegate.setDefaultNightMode(newMode);
                if (wasBlack != wantBlack) {
                    // A night mode change rebuilds the screen by itself; going black-on-black
                    // does not change it, so that one has to ask.
                    recreate();
                }
            }
        });

        content.addView(row(R.drawable.ic_image, getString(R.string.settings_colour),
                getString(R.string.settings_colours_count, Palette.ACCENTS.length), null, null));
        content.addView(swatches());

        // ---- Motion
        section(R.string.settings_motion_group);

        content.addView(row(R.drawable.ic_recent, getString(R.string.settings_motion),
                getString(R.string.settings_motion_summary), null, null));

        RadioGroup motion = new RadioGroup(this);
        motion.setOrientation(RadioGroup.VERTICAL);
        motion.setPadding(0, Palette.dp(this, 2), 0, Palette.dp(this, 8));
        int motionNow = Prefs.motionStyle(this);
        RadioButton off = modeButton(R.string.motion_off, motionNow == Motion.OFF);
        RadioButton spring = modeButton(R.string.motion_spring, motionNow == Motion.SPRING);
        RadioButton stack = modeButton(R.string.motion_stack, motionNow == Motion.STACK);
        off.setId(View.generateViewId());
        spring.setId(View.generateViewId());
        stack.setId(View.generateViewId());
        motion.addView(off);
        motion.addView(spring);
        motion.addView(stack);
        content.addView(motion);
        final int offId = off.getId();
        final int springId = spring.getId();
        final int stackId = stack.getId();
        motion.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                int style = checkedId == offId ? Motion.OFF
                        : checkedId == stackId ? Motion.STACK : Motion.SPRING;
                Prefs.setMotionStyle(SettingsActivity.this, style);
                // Show what he picked, on the picker itself, rather than asking him to go and look.
                group.setAlpha(0.4f);
                group.animate().alpha(1f).setDuration(220)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                        .start();
            }
        });

        // ---- General
        section(R.string.settings_general_group);

        content.addView(switchRow(R.drawable.ic_eye, R.string.settings_hidden,
                R.string.settings_hidden_summary, Prefs.showHidden(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton button, boolean checked) {
                        Prefs.setShowHidden(SettingsActivity.this, checked);
                    }
                }));

        content.addView(switchRow(R.drawable.ic_image, R.string.settings_thumbnails,
                R.string.settings_thumbnails_summary, Prefs.thumbnails(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton button, boolean checked) {
                        Prefs.setThumbnails(SettingsActivity.this, checked);
                    }
                }));

        content.addView(switchRow(R.drawable.ic_file, R.string.settings_viewers,
                R.string.settings_viewers_summary, Prefs.inAppViewers(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton button, boolean checked) {
                        Prefs.setInAppViewers(SettingsActivity.this, checked);
                    }
                }));

        content.addView(row(R.drawable.ic_clean, getString(R.string.settings_clear_thumbs), null, null,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Thumbnails.clearDisk(SettingsActivity.this);
                        Ui.toast(SettingsActivity.this, getString(R.string.settings_cleared));
                    }
                }));

        content.addView(row(R.drawable.ic_recent, getString(R.string.settings_gestures),
                getString(R.string.settings_gestures_summary), null, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showGestures();
                    }
                }));

        content.addView(row(R.drawable.ic_crash, getString(R.string.settings_crashes),
                getString(R.string.settings_crashes_summary), null, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, CrashesActivity.class));
                    }
                }));

        content.addView(row(R.drawable.ic_info, getString(R.string.settings_about), null, null,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, AboutActivity.class));
                    }
                }));

        TextView version = new TextView(this);
        version.setText(getString(R.string.settings_version, versionName()));
        version.setTextSize(12);
        version.setTextColor(dim);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, Palette.dp(this, 24), 0, 0);
        content.addView(version);

        // The last gesture, on the screen itself: one screenshot answers the question.
        String last = Diag.lastGestureLine();
        if (last != null && last.trim().length() > 0) {
            TextView gesture = new TextView(this);
            gesture.setText((Diag.build().length() == 0 ? "" : "v" + Diag.build() + "  ")
                    + last.trim());
            gesture.setTextSize(11);
            gesture.setTextColor(dim);
            gesture.setGravity(Gravity.CENTER);
            gesture.setPadding(Palette.dp(this, 12), Palette.dp(this, 10),
                    Palette.dp(this, 12), 0);
            content.addView(gesture);
        }

        String timing = Prefs.apkTiming(this);
        if (timing != null && timing.length() > 0) {
            TextView measured = new TextView(this);
            measured.setText(getString(R.string.settings_apk_timing, timing));
            measured.setTextSize(11);
            measured.setTextColor(dim);
            measured.setGravity(Gravity.CENTER);
            measured.setPadding(Palette.dp(this, 12), Palette.dp(this, 6),
                    Palette.dp(this, 12), 0);
            content.addView(measured);
        }
    }

    private void section(int titleRes) {
        TextView view = new TextView(this);
        view.setText(titleRes);
        view.setTextSize(14);
        view.setTypeface(view.getTypeface(), Typeface.BOLD);
        view.setTextColor(Palette.accent(this));
        view.setPadding(Palette.dp(this, 4), Palette.dp(this, 22), 0, Palette.dp(this, 6));
        content.addView(view);
    }

    private RadioButton modeButton(int labelRes, boolean checked) {
        RadioButton button = new RadioButton(this);
        button.setText(labelRes);
        button.setTextSize(14);
        button.setTypeface(button.getTypeface(), Typeface.BOLD);
        button.setTextColor(Palette.text(this));
        button.setButtonTintList(ColorStateList.valueOf(Palette.accent(this)));
        button.setChecked(checked);
        button.setPadding(0, Palette.dp(this, 8), 0, Palette.dp(this, 8));
        button.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return button;
    }

    /**
     * What the app last received and what it did with it. This is how a "nothing happened" report
     * gets answered by looking: the line either shows the hold arriving, or shows what arrived
     * instead, and either way nobody has to guess.
     */
    private void showGestures() {
        String text = Diag.dump();
        final TextView body = new TextView(this);
        body.setText(text);
        body.setTextSize(12);
        body.setTextIsSelectable(true);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setTextColor(Palette.text(this));
        int pad = Palette.dp(this, 14);
        body.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_gestures)
                .setView(new android.widget.ScrollView(this) {{
                    addView(body);
                }})
                .setNegativeButton(R.string.btn_cancel, null)
                .setNeutralButton(R.string.crash_copy, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        android.content.ClipboardManager clipboard =
                                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(
                                    getString(R.string.settings_gestures), Diag.dump()));
                            Ui.toast(SettingsActivity.this, getString(R.string.crash_copied));
                        }
                    }
                })
                .show();
    }

    private View row(int iconRes, String title, String subtitle, View accessory,
                     View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.setBackground(Palette.rounded(this, Palette.surfaceHigh(this), 16f));
        int pad = Palette.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxParams.bottomMargin = Palette.dp(this, 6);
        box.setLayoutParams(boxParams);

        if (iconRes != 0) {
            ImageView icon = new ImageView(this);
            int size = Palette.dp(this, 24);
            icon.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            icon.setImageResource(iconRes);
            icon.setColorFilter(Palette.accent(this));
            box.addView(icon);
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textParams.leftMargin = iconRes != 0 ? Palette.dp(this, 14) : 0;
        texts.setLayoutParams(textParams);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(16);
        titleView.setTypeface(titleView.getTypeface(), Typeface.BOLD);
        titleView.setTextColor(Palette.text(this));
        texts.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subtitleView = new TextView(this);
            subtitleView.setText(subtitle);
            subtitleView.setTextSize(13);
            subtitleView.setTextColor(Palette.textDim(this));
            subtitleView.setPadding(0, Palette.dp(this, 2), 0, 0);
            texts.addView(subtitleView);
        }
        box.addView(texts);

        if (accessory != null) {
            box.addView(accessory);
        }
        if (click != null) {
            box.setClickable(true);
            Ui.setSelectableBackground(this, box);
            box.setOnClickListener(click);
        }
        return box;
    }

    private View switchRow(int iconRes, int titleRes, int subtitleRes, boolean checked,
                           CompoundButton.OnCheckedChangeListener listener) {
        Switch toggle = new Switch(this);
        toggle.setChecked(checked);
        toggle.setButtonTintList(ColorStateList.valueOf(Palette.accent(this)));
        toggle.setThumbTintList(ColorStateList.valueOf(Palette.accent(this)));
        toggle.setTrackTintList(ColorStateList.valueOf(Palette.track(this)));
        toggle.setOnCheckedChangeListener(listener);
        return row(iconRes, getString(titleRes), getString(subtitleRes), toggle, null);
    }

    private View swatches() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        grid.setPadding(0, Palette.dp(this, 6), 0, Palette.dp(this, 6));

        LinearLayout line = null;
        int perRow = 6;
        for (int i = 0; i < Palette.ACCENTS.length; i++) {
            if (i % perRow == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                grid.addView(line);
            }
            line.addView(swatch(i));
        }
        return grid;
    }

    private View swatch(final int index) {
        FrameLayout holder = new FrameLayout(this);
        holder.setLayoutParams(new LinearLayout.LayoutParams(0, Palette.dp(this, 54), 1f));
        Ui.setSelectableBorderless(this, holder);
        holder.setClickable(true);

        View circle = new View(this);
        int size = Palette.dp(this, 42);
        circle.setLayoutParams(new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        circle.setBackground(Palette.circle(this, Palette.ACCENTS[index]));
        holder.addView(circle);

        if (index == Prefs.accentIndex(this)) {
            ImageView check = new ImageView(this);
            int checkSize = Palette.dp(this, 22);
            check.setLayoutParams(new FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER));
            check.setImageResource(R.drawable.ic_check);
            check.setColorFilter(Palette.luminance(Palette.ACCENTS[index]) > 0.6f
                    ? 0xFF101014 : 0xFFFFFFFF);
            holder.addView(check);
        }

        holder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setAccentIndex(SettingsActivity.this, index);
                build();
                recreate();
            }
        });
        return holder;
    }

    private String versionName() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "?" : info.versionName;
        } catch (Throwable t) {
            return "?";
        }
    }
}
