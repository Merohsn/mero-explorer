package app.mero.explorer;

import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

public class CrashesActivity extends AppCompatActivity {

    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private TextView count;
    private TextView empty;
    private ListView list;
    private Button deleteAll;
    private File[] reports = new File[0];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crashes);
        Ui.systemBars(this);

        root = findViewById(R.id.crashesRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        count = findViewById(R.id.crashCount);
        empty = findViewById(R.id.crashEmpty);
        list = findViewById(R.id.crashList);
        deleteAll = findViewById(R.id.crashDeleteAll);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.crashes_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        applyColours();
        refresh();

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < reports.length) {
                    showReport(reports[position]);
                }
            }
        });

        deleteAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(CrashesActivity.this)
                        .setTitle(R.string.crash_delete_all)
                        .setMessage(R.string.confirm_delete_title)
                        .setNegativeButton(R.string.btn_cancel, null)
                        .setPositiveButton(R.string.btn_delete, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                for (File file : reports) {
                                    file.delete();
                                }
                                refresh();
                            }
                        })
                        .show();
            }
        });
    }

    private void applyColours() {
        int textColour = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.surface(this));
        headerTitle.setTextColor(textColour);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(textColour);
        count.setTextColor(Palette.textDim(this));
        empty.setTextColor(Palette.textDim(this));
        list.setBackgroundColor(Palette.background(this));
        deleteAll.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Palette.accent(this)));
        deleteAll.setTextColor(Palette.onAccent(this));
    }

    private void refresh() {
        reports = CrashHandler.list(this);
        String[] labels = new String[reports.length];
        for (int i = 0; i < reports.length; i++) {
            labels[i] = reports[i].getName().replace("crash-", "").replace(".txt", "")
                    .replace("-", "  ");
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1,
                labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convertView, parent);
                view.setTextColor(Palette.text(CrashesActivity.this));
                view.setTypeface(view.getTypeface(), Typeface.BOLD);
                view.setTextSize(16);
                view.setPadding(Palette.dp(CrashesActivity.this, 18),
                        Palette.dp(CrashesActivity.this, 14),
                        Palette.dp(CrashesActivity.this, 18),
                        Palette.dp(CrashesActivity.this, 14));
                return view;
            }
        };
        list.setAdapter(adapter);
        count.setText(getString(R.string.crash_count, reports.length));
        empty.setVisibility(reports.length == 0 ? View.VISIBLE : View.GONE);
        list.setVisibility(reports.length == 0 ? View.GONE : View.VISIBLE);
        deleteAll.setVisibility(reports.length == 0 ? View.GONE : View.VISIBLE);
    }

    private void showReport(File file) {
        final String text = read(file);
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(11);
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextIsSelectable(true);
        view.setTextColor(Palette.text(this));
        view.setPadding(Palette.dp(this, 16), Palette.dp(this, 8), Palette.dp(this, 16),
                Palette.dp(this, 8));
        view.setMovementMethod(new ScrollingMovementMethod());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setBackgroundColor(Palette.background(this));

        new AlertDialog.Builder(this)
                .setTitle(R.string.crash_details_title)
                .setView(scroll)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.crash_copy, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.copy(CrashesActivity.this, text);
                        Ui.toast(CrashesActivity.this, getString(R.string.crash_copied));
                    }
                })
                .show();
    }

    private String read(File file) {
        StringBuilder builder = new StringBuilder();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(file));
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
        } catch (Throwable t) {
            builder.append(getString(R.string.err_generic)).append('\n').append(t);
        } finally {
            Fs.closeQuietly(reader);
        }
        return builder.toString();
    }
}
