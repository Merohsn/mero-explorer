package app.mero.explorer;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** One home-screen category, filled from the phone's own index or a bounded scan. */
public class CategoryActivity extends AppCompatActivity {

    public static final String EXTRA_KIND = "kind";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    private int kind = Index.IMAGES;
    private FileListAdapter adapter;
    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private TextView status;
    private ProgressBar progress;
    private volatile boolean running = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category);

        root = findViewById(R.id.categoryRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        status = findViewById(R.id.categoryStatus);
        progress = findViewById(R.id.categoryProgress);

        kind = getIntent().getIntExtra(EXTRA_KIND, Index.IMAGES);

        Ui.padRoot(this, root);
        headerTitle.setText(titleFor(kind));
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        applyColours();

        adapter = new FileListAdapter(this, items, new LinkedHashSet<String>());
        ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return;
                }
                File file = items.get(position).file;
                if (file.isDirectory()) {
                    Ui.openFolder(CategoryActivity.this, file);
                } else {
                    Ui.openFile(CategoryActivity.this, file);
                }
            }
        });

        load();
    }

    private int titleFor(int kind) {
        switch (kind) {
            case Index.VIDEOS:
                return R.string.category_videos;
            case Index.AUDIO:
                return R.string.category_audio;
            case Index.ARCHIVES:
                return R.string.category_archives;
            case Index.DOCUMENTS:
                return R.string.category_documents;
            case Index.APKS:
                return R.string.category_apks;
            case Index.RECENT:
                return R.string.category_recent;
            case Index.CLEAN:
                return R.string.clean_title;
            default:
                return R.string.category_images;
        }
    }

    private void applyColours() {
        int text = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.surfaceLow(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        status.setTextColor(Palette.textDim(this));
        findViewById(R.id.categoryList).setBackgroundColor(Palette.background(this));
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.category_scanning);
        final int requested = kind;
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<File> found = new ArrayList<>();
                boolean cancelled = false;
                try {
                    found = Index.load(CategoryActivity.this, requested, new Fs.Progress() {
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
                } catch (Fs.Cancelled c) {
                    cancelled = true;
                } catch (Throwable ignored) {
                }
                final List<File> result = found;
                final boolean wasCancelled = cancelled;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        items.clear();
                        for (File file : result) {
                            items.add(new Item(file));
                        }
                        adapter.notifyDataSetChanged();
                        if (wasCancelled) {
                            status.setText(R.string.cancelled);
                        } else if (items.isEmpty()) {
                            status.setText(requested == Index.CLEAN ? R.string.clean_empty
                                    : R.string.category_empty);
                        } else {
                            status.setText(getString(R.string.items_count, items.size()));
                        }
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
