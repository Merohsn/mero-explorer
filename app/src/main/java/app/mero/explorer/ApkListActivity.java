package app.mero.explorer;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Every APK on the phone, with its own icon, its state against the installed app, and filters. */
public class ApkListActivity extends AppCompatActivity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Apk> all = new ArrayList<>();
    private final List<Apk> shown = new ArrayList<>();
    private final Set<Integer> filters = new LinkedHashSet<>();

    private LinearLayout root;
    private LinearLayout header;
    private LinearLayout chips;
    private TextView headerTitle;
    private TextView status;
    private ProgressBar progress;
    private ListView list;
    private ApkAdapter adapter;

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
        list = findViewById(R.id.categoryList);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.category_apks);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, 0, 0, Palette.dp(this, 10));
        scroller.addView(chips);
        root.addView(scroller, 1);
        buildChips();

        ImageButton more = findViewById(R.id.btnSimpleMore);
        more.setVisibility(View.VISIBLE);
        more.setColorFilter(Palette.text(this));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });

        applyColours();

        adapter = new ApkAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shown.size()) {
                    askInstall(shown.get(position).file);
                }
            }
        });

        load();
    }

    private void applyColours() {
        int text = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
        status.setTextColor(Palette.textDim(this));
        list.setBackgroundColor(Palette.background(this));
    }

    private void buildChips() {
        chips.removeAllViews();
        int[] labels = {R.string.filter_installed, R.string.filter_not_installed,
                R.string.filter_old, R.string.filter_new};
        int[] states = {Apk.INSTALLED, Apk.NOT_INSTALLED, Apk.OLDER, Apk.NEWER};
        for (int i = 0; i < labels.length; i++) {
            final int state = states[i];
            TextView chip = new TextView(this);
            chip.setText(labels[i]);
            chip.setTextSize(13);
            chip.setTypeface(chip.getTypeface(), Typeface.BOLD);
            chip.setPadding(Palette.dp(this, 14), Palette.dp(this, 8), Palette.dp(this, 14),
                    Palette.dp(this, 8));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.rightMargin = Palette.dp(this, 8);
            chip.setLayoutParams(params);
            boolean active = filters.contains(state);
            chip.setBackground(Palette.rounded(this, active ? Palette.accent(this)
                    : Palette.surfaceHigh(this), 18f));
            chip.setTextColor(active ? Palette.onAccent(this) : Palette.text(this));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!filters.remove(state)) {
                        filters.add(state);
                    }
                    buildChips();
                    applyFilters();
                }
            });
            chips.addView(chip);
        }
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.apk_reading);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> files = new ArrayList<>();
                try {
                    List<File> loaded = Index.load(ApkListActivity.this, Index.APKS, new Fs.Progress() {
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
                            return isFinishing();
                        }
                    });
                    files.addAll(loaded.subList(0, Math.min(loaded.size(), 400)));
                } catch (Throwable ignored) {
                }

                // The list goes up first, with the file names, and the packages are read behind it.
                final List<Apk> quick = new ArrayList<>();
                for (File file : files) {
                    quick.add(Apk.pending(file));
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        status.setText(R.string.apk_reading_packages);
                        all.clear();
                        all.addAll(quick);
                        applyFilters();
                    }
                });

                for (int i = 0; i < files.size(); i++) {
                    final Apk filled = Apk.read(ApkListActivity.this, files.get(i));
                    final int done = i + 1;
                    final boolean last = i == files.size() - 1;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            for (int r = 0; r < all.size(); r++) {
                                if (all.get(r).file.getAbsolutePath()
                                        .equals(filled.file.getAbsolutePath())) {
                                    all.set(r, filled);
                                    break;
                                }
                            }
                            if (done % 12 == 0 || last) {
                                sortAll();
                                applyFilters();
                            }
                            if (last) {
                                status.setText(getString(R.string.files_count, shown.size()));
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.menu_sort);
        menu.getMenu().add(0, 2, 1, R.string.menu_settings);
        menu.getMenu().add(0, 3, 2, R.string.menu_about);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        Actions.sortDialog(ApkListActivity.this, new Runnable() {
                            @Override
                            public void run() {
                                sortAll();
                                applyFilters();
                            }
                        });
                        return true;
                    case 2:
                        startActivity(new Intent(ApkListActivity.this, SettingsActivity.class));
                        return true;
                    case 3:
                        startActivity(new Intent(ApkListActivity.this, AboutActivity.class));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private void sortAll() {
        final int key = Prefs.sortKey(this);
        final boolean ascending = Prefs.sortAscending(this);
        java.util.Collections.sort(all, new java.util.Comparator<Apk>() {
            @Override
            public int compare(Apk a, Apk b) {
                int result;
                switch (key) {
                    case Sorter.SIZE:
                        result = Long.compare(a.file.length(), b.file.length());
                        break;
                    case Sorter.DATE:
                        result = Long.compare(a.file.lastModified(), b.file.lastModified());
                        break;
                    default:
                        result = a.file.getName().compareToIgnoreCase(b.file.getName());
                        break;
                }
                return ascending ? result : -result;
            }
        });
    }

    private void applyFilters() {
        shown.clear();
        for (Apk apk : all) {
            if (filters.isEmpty() || filters.contains(apk.state)) {
                shown.add(apk);
            }
        }
        adapter.notifyDataSetChanged();
        if (all.isEmpty()) {
            status.setText(R.string.apk_none);
        } else if (shown.isEmpty()) {
            status.setText(R.string.apk_no_match);
        } else {
            status.setText(getString(R.string.items_count, shown.size()));
        }
    }

    private void askInstall(final File file) {
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setMessage(getString(R.string.install_question, file.getName()))
                .setNeutralButton(R.string.btn_cancel, null)
                .setNegativeButton(R.string.action_open_with, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.openWith(ApkListActivity.this, file);
                    }
                })
                .setPositiveButton(R.string.action_install, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Ui.install(ApkListActivity.this, file);
                    }
                })
                .show();
    }

    private void showMenu(View anchor, final Apk apk) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.action_install);
        menu.getMenu().add(0, 4, 1, R.string.action_open_as);
        menu.getMenu().add(0, 2, 2, R.string.action_open_with);
        menu.getMenu().add(0, 5, 3, R.string.action_info);
        menu.getMenu().add(0, 3, 4, R.string.action_rename);
        menu.getMenu().add(0, 6, 5, R.string.action_share);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        Ui.install(ApkListActivity.this, apk.file);
                        return true;
                    case 2:
                        Ui.openWith(ApkListActivity.this, apk.file);
                        return true;
                    case 3:
                        startActivity(new Intent(ApkListActivity.this, MainActivity.class)
                                .putExtra("dir", apk.file.getParent()));
                        return true;
                    case 4:
                        Actions.openAs(ApkListActivity.this, apk.file);
                        return true;
                    case 5:
                        Actions.info(ApkListActivity.this, apk.file);
                        return true;
                    case 6:
                        Actions.share(ApkListActivity.this, apk.file);
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    private final class ApkAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(ApkListActivity.this).inflate(R.layout.row_apk, parent, false);
            }
            final Apk apk = shown.get(position);
            int state = Apk.stateFor(ApkListActivity.this, apk.packageName, apk.versionCode);

            ImageView icon = view.findViewById(R.id.apkIcon);
            TextView badge = view.findViewById(R.id.apkBadge);
            TextView name = view.findViewById(R.id.apkName);
            TextView detail = view.findViewById(R.id.apkDetail);
            ImageButton menu = view.findViewById(R.id.apkMenu);

            if (apk.icon != null) {
                icon.setImageDrawable(apk.icon);
            } else {
                icon.setImageResource(R.drawable.ic_apk);
                icon.setColorFilter(Palette.textDim(ApkListActivity.this));
            }
            badge.setText(Apk.labelFor(state));
            badge.setBackground(Palette.rounded(ApkListActivity.this, Apk.colourFor(state), 6f));

            name.setText(apk.file.getName());
            name.setTextColor(Palette.text(ApkListActivity.this));

            String size = Fs.formatSize(apk.file.length());
            String date = DateUtils.formatDateTime(ApkListActivity.this, apk.file.lastModified(),
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH
                            | DateUtils.FORMAT_SHOW_TIME);
            String label = apk.label == null || apk.label.equals(apk.file.getName())
                    ? "" : apk.label + "  ·  ";
            detail.setText(label + size + "  ·  " + date);
            detail.setTextColor(Palette.textDim(ApkListActivity.this));

            menu.setColorFilter(Palette.textDim(ApkListActivity.this));
            menu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showMenu(v, apk);
                }
            });
            return view;
        }
    }
}
