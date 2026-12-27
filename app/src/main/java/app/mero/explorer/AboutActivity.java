package app.mero.explorer;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class AboutActivity extends AppCompatActivity {

    private static final String EMAIL = "amrhassan23@yahoo.com";
    private static final String HANDLE = "@AmrHassanESL";
    private static final String NAME = "Amr Hassan";

    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private LinearLayout rows;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        Ui.systemBars(this);

        root = findViewById(R.id.aboutRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        rows = findViewById(R.id.aboutRows);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.about_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        applyColours();

        ImageView icon = findViewById(R.id.aboutIcon);
        icon.setImageResource(R.mipmap.ic_launcher);

        ((TextView) findViewById(R.id.aboutName)).setTextColor(Palette.text(this));
        TextView tagline = findViewById(R.id.aboutTagline);
        tagline.setTextColor(Palette.textDim(this));
        ((TextView) findViewById(R.id.aboutCredit)).setTextColor(Palette.textDim(this));

        addRow(getString(R.string.about_developer), NAME, null);
        addRow(getString(R.string.about_email), EMAIL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + EMAIL)));
                } catch (Exception ignored) {
                    Ui.toast(AboutActivity.this, EMAIL);
                }
            }
        });
        addRow(getString(R.string.about_handle), HANDLE, null);
        addRow(getString(R.string.about_version), versionName(), null);
    }

    private void applyColours() {
        int textColour = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.surface(this));
        headerTitle.setTextColor(textColour);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(textColour);
    }

    private void addRow(String label, String value, View.OnClickListener click) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Palette.dp(this, 14);
        block.setLayoutParams(params);
        block.setBackground(Palette.rounded(this, Palette.surface(this), 14f));
        int pad = Palette.dp(this, 16);
        block.setPadding(pad, pad, pad, pad);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(12);
        labelView.setTypeface(labelView.getTypeface(), Typeface.BOLD);
        labelView.setTextColor(Palette.textDim(this));
        block.addView(labelView);

        TextView valueView = new TextView(this);
        valueView.setText(value);
        valueView.setTextSize(17);
        valueView.setTypeface(valueView.getTypeface(), Typeface.BOLD);
        valueView.setTextColor(click == null ? Palette.text(this) : Palette.accent(this));
        valueView.setPadding(0, Palette.dp(this, 3), 0, 0);
        block.addView(valueView);

        if (click != null) {
            block.setClickable(true);
            Ui.setSelectableBackground(this, block);
            block.setOnClickListener(click);
        }
        rows.addView(block);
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
