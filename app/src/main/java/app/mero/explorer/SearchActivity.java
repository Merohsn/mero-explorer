package app.mero.explorer;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class SearchActivity extends AppCompatActivity {

    private static final int LIMIT = 500;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Item> results = new ArrayList<>();
    private File root;
    private FileListAdapter adapter;
    private EditText input;
    private TextView status;
    private LinearLayout header;
    private LinearLayout barRoot;
    private TextView headerTitle;
    private volatile boolean running;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        barRoot = findViewById(R.id.searchRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        input = findViewById(R.id.searchInput);
        status = findViewById(R.id.searchStatus);

        Ui.padRoot(this, barRoot);
        headerTitle.setText(R.string.search_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                running = false;
                finish();
            }
        });

        String path = getIntent().getStringExtra("root");
        root = path == null ? new File("/") : new File(path);

        applyColours();

        adapter = new FileListAdapter(this, results, new LinkedHashSet<String>());
        adapter.setShowPaths(true);
        ((ListView) findViewById(R.id.searchList)).setAdapter(adapter);
        ((ListView) findViewById(R.id.searchList)).setOnItemClickListener(
                new AdapterView.OnItemClickListener() {
                    @Override
                    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                        if (position < 0 || position >= results.size()) {
                            return;
                        }
                        open(results.get(position).file);
                    }
                });

        status.setText(getString(R.string.search_in, root.getAbsolutePath()));

        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    start();
                    return true;
                }
                return false;
            }
        });
        input.requestFocus();
    }

    private void applyColours() {
        int textColour = Palette.text(this);
        barRoot.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.surface(this));
        headerTitle.setTextColor(textColour);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(textColour);
        input.setTextColor(textColour);
        input.setHintTextColor(Palette.textDim(this));
        status.setTextColor(Palette.textDim(this));
        findViewById(R.id.searchList).setBackgroundColor(Palette.background(this));
    }

    private void start() {
        final String query = input.getText().toString().trim();
        if (query.isEmpty()) {
            return;
        }
        running = true;
        results.clear();
        adapter.notifyDataSetChanged();
        status.setText(R.string.search_scanning);
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<File> found = new ArrayList<>();
                try {
                    found = Fs.search(root, query, LIMIT, new Fs.Progress() {
                        @Override
                        public void step(final String name, long done, long total) {
                            ui.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!isFinishing()) {
                                        status.setText(name);
                                    }
                                }
                            });
                        }

                        @Override
                        public boolean cancelled() {
                            return !running;
                        }
                    });
                } catch (Fs.Cancelled ignored) {
                } catch (Throwable ignored) {
                }
                final List<File> foundFinal = found;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        results.clear();
                        for (File file : foundFinal) {
                            results.add(new Item(file));
                        }
                        adapter.notifyDataSetChanged();
                        if (results.isEmpty()) {
                            status.setText(R.string.search_empty);
                        } else {
                            status.setText(getString(R.string.files_count, results.size()));
                        }
                    }
                });
            }
        }).start();
    }

    private void open(File file) {
        if (file.isDirectory()) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("dir", file.getAbsolutePath());
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(ExplorerProvider.uriFor(file), Fs.mimeOf(file));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Ui.toast(this, getString(R.string.nothing_to_open));
        } catch (Exception e) {
            Ui.toast(this, getString(R.string.nothing_to_open));
        }
    }

    @Override
    protected void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
