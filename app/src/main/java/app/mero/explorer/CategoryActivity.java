package app.mero.explorer;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** One home-screen category, filled from the phone's own index or a bounded scan. */
public class CategoryActivity extends AppCompatActivity {

    public static final String EXTRA_KIND = "kind";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    private int kind = Index.IMAGES;
    private FileListAdapter adapter;
    private FileGridAdapter gridAdapter;
    private GridView grid;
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
        Ui.systemBars(this);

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
        adapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        adapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                openItem(item);
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                openItem(item);
            }
        });
        final ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);

        grid = findViewById(R.id.categoryGrid);
        gridAdapter = new FileGridAdapter(this, items, new LinkedHashSet<String>());
        gridAdapter.setRowMenuListener(new FileListAdapter.RowMenuListener() {
            @Override
            public void onRowMenu(Item item, View anchor) {
                showRowMenu(item, anchor);
            }
        });
        gridAdapter.setRowClickListener(new FileListAdapter.RowClickListener() {
            @Override
            public void onRowClick(Item item) {
                openItem(item);
            }

            @Override
            public void onRowLongClick(Item item, View anchor) {
                openItem(item);
            }
        });
        grid.setAdapter(gridAdapter);

        AdapterView.OnItemClickListener click = new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return;
                }
                File file = items.get(position).file;
                if (file.isDirectory()) {
                    Ui.openFolder(CategoryActivity.this, file);
                } else {
                    Ui.openSheet(CategoryActivity.this, file);
                }
            }
        };
        list.setOnItemClickListener(click);
        grid.setOnItemClickListener(click);

        ImageButton more = findViewById(R.id.btnSimpleMore);
        more.setVisibility(View.VISIBLE);
        more.setColorFilter(Palette.text(this));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });
        applyViewMode();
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
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        status.setTextColor(Palette.textDim(this));
        findViewById(R.id.categoryList).setBackgroundColor(Palette.background(this));
    }

    private void openItem(Item item) {
        if (item.file.isDirectory()) {
            Ui.openFolder(this, item.file);
        } else {
            Ui.openFile(this, item.file);
        }
    }

    private void applyViewMode() {
        boolean gridMode = Prefs.viewMode(this) == 1;
        grid.setVisibility(gridMode ? View.VISIBLE : View.GONE);
        findViewById(R.id.categoryList).setVisibility(gridMode ? View.GONE : View.VISIBLE);
    }

    private void notifyBoth() {
        adapter.notifyDataSetChanged();
        if (gridAdapter != null) {
            gridAdapter.notifyDataSetChanged();
        }
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, Prefs.viewMode(this) == 1 ? R.string.menu_list : R.string.menu_grid);
        menu.getMenu().add(0, 2, 1, R.string.menu_sort);
        menu.getMenu().add(0, 3, 2, R.string.menu_settings);
        menu.getMenu().add(0, 4, 3, R.string.menu_about);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        Prefs.setViewMode(CategoryActivity.this,
                                Prefs.viewMode(CategoryActivity.this) == 1 ? 0 : 1);
                        applyViewMode();
                        return true;
                    case 2:
                        Actions.sortDialog(CategoryActivity.this, new Runnable() {
                            @Override
                            public void run() {
                                load();
                            }
                        });
                        return true;
                    case 3:
                        startActivity(new Intent(CategoryActivity.this, SettingsActivity.class));
                        return true;
                    case 4:
                        startActivity(new Intent(CategoryActivity.this, AboutActivity.class));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void showRowMenu(final Item item, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (item.file.isDirectory()) {
            menu.getMenu().add(0, 1, 0, R.string.action_jump_to);
            menu.getMenu().add(0, 2, 1, R.string.action_info);
            menu.getMenu().add(0, 3, 2, R.string.action_share);
        } else {
            menu.getMenu().add(0, 4, 0, R.string.action_open_as);
            menu.getMenu().add(0, 5, 1, R.string.action_open_with);
            menu.getMenu().add(0, 2, 2, R.string.action_info);
            menu.getMenu().add(0, 3, 3, R.string.action_share);
            menu.getMenu().add(0, 6, 4, R.string.action_rename);
        }
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem choice) {
                switch (choice.getItemId()) {
                    case 1:
                        Ui.openFolder(CategoryActivity.this, item.file);
                        return true;
                    case 2:
                        Actions.info(CategoryActivity.this, item.file);
                        return true;
                    case 3:
                        Actions.share(CategoryActivity.this, item.file);
                        return true;
                    case 4:
                        Actions.openAs(CategoryActivity.this, item.file);
                        return true;
                    case 5:
                        Ui.openWith(CategoryActivity.this, item.file);
                        return true;
                    case 6:
                        startActivity(new Intent(CategoryActivity.this, MainActivity.class)
                                .putExtra("dir", item.file.getParent()));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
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
                        Collections.sort(items, Sorter.comparator(Prefs.sortKey(CategoryActivity.this),
                                Prefs.sortAscending(CategoryActivity.this)));
                        notifyBoth();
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
