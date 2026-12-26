package app.mero.explorer;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

public class SettingsActivity extends AppCompatActivity {

    private LinearLayout root;
    private LinearLayout header;
    private LinearLayout swatchContainer;
    private RadioGroup themeGroup;
    private RadioButton themeSystem;
    private RadioButton themeLight;
    private RadioButton themeDark;
    private TextView labelTheme;
    private TextView labelColour;
    private TextView rowCrashes;
    private TextView rowAbout;
    private TextView version;
    private TextView headerTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        root = findViewById(R.id.settingsRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        swatchContainer = findViewById(R.id.swatchContainer);
        themeGroup = findViewById(R.id.themeGroup);
        themeSystem = findViewById(R.id.themeSystem);
        themeLight = findViewById(R.id.themeLight);
        themeDark = findViewById(R.id.themeDark);
        labelTheme = findViewById(R.id.lblTheme);
        labelColour = findViewById(R.id.lblColour);
        rowCrashes = findViewById(R.id.rowCrashes);
        rowAbout = findViewById(R.id.rowAbout);
        version = findViewById(R.id.txtVersion);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.settings_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        applyColours();
        buildSwatches();

        int mode = Prefs.nightMode(this);
        if (mode == AppCompatDelegate.MODE_NIGHT_YES) {
            themeGroup.check(R.id.themeDark);
        } else if (mode == AppCompatDelegate.MODE_NIGHT_NO) {
            themeGroup.check(R.id.themeLight);
        } else {
            themeGroup.check(R.id.themeSystem);
        }
        themeGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                int newMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
                if (checkedId == R.id.themeLight) {
                    newMode = AppCompatDelegate.MODE_NIGHT_NO;
                } else if (checkedId == R.id.themeDark) {
                    newMode = AppCompatDelegate.MODE_NIGHT_YES;
                }
                Prefs.setNightMode(SettingsActivity.this, newMode);
                AppCompatDelegate.setDefaultNightMode(newMode);
            }
        });

        rowCrashes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, CrashesActivity.class));
            }
        });
        rowAbout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, AboutActivity.class));
            }
        });

        version.setText(getString(R.string.settings_version, versionName()));
    }

    private String versionName() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "?" : info.versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    private void applyColours() {
        int textColour = Palette.text(this);
        int accent = Palette.accent(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.surface(this));
        headerTitle.setTextColor(textColour);
        findViewById(R.id.btnSimpleBack).setBackgroundColor(Color.TRANSPARENT);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(textColour);

        labelTheme.setTextColor(textColour);
        labelColour.setTextColor(textColour);
        rowCrashes.setTextColor(textColour);
        rowAbout.setTextColor(textColour);
        version.setTextColor(Palette.textDim(this));
        ColorStateList tint = ColorStateList.valueOf(accent);
        themeSystem.setTextColor(textColour);
        themeLight.setTextColor(textColour);
        themeDark.setTextColor(textColour);
        themeSystem.setButtonTintList(tint);
        themeLight.setButtonTintList(tint);
        themeDark.setButtonTintList(tint);
    }

    private void buildSwatches() {
        swatchContainer.removeAllViews();
        LinearLayout row = null;
        int perRow = 4;
        for (int i = 0; i < Palette.ACCENTS.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                swatchContainer.addView(row);
            }
            row.addView(swatch(i));
        }
    }

    private View swatch(final int index) {
        FrameLayout holder = new FrameLayout(this);
        LinearLayout.LayoutParams holderParams = new LinearLayout.LayoutParams(0,
                Palette.dp(this, 56), 1f);
        holder.setLayoutParams(holderParams);
        Ui.setSelectableBorderless(this, holder);
        holder.setClickable(true);

        View circle = new View(this);
        int size = Palette.dp(this, 44);
        FrameLayout.LayoutParams circleParams = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
        circle.setLayoutParams(circleParams);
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
                recreate();
            }
        });
        return holder;
    }
}
