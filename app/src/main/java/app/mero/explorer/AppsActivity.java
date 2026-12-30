package app.mero.explorer;

import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The apps he can actually launch, not a package dump. */
public class AppsActivity extends AppCompatActivity {

    private static final class AppRow {
        String label;
        String packageName;
        Drawable icon;
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<AppRow> apps = new ArrayList<>();
    /** Every app on the phone; what is shown is this, narrowed by the search bar. */
    private final List<AppRow> allApps = new ArrayList<>();
    private String query = "";
    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private TextView status;
    private ProgressBar progress;
    private AppsAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apps);
        Ui.systemBars(this);

        root = findViewById(R.id.appsRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        status = findViewById(R.id.appsStatus);
        progress = findViewById(R.id.appsProgress);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.category_apps);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        applyColours();

        SearchBar.wire(findViewById(R.id.searchBar), new SearchBar.OnQuery() {
            @Override
            public void onQuery(String text) {
                String next = text == null ? "" : text;
                if (next.equals(query)) {
                    return;
                }
                query = next;
                applyQuery();
            }
        });

        adapter = new AppsAdapter();
        ListView list = findViewById(R.id.appsList);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= apps.size()) {
                    return;
                }
                launch(apps.get(position).packageName);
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
        findViewById(R.id.appsList).setBackgroundColor(Palette.background(this));
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.category_scanning);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppRow> found = new ArrayList<>();
                try {
                    Intent main = new Intent(Intent.ACTION_MAIN);
                    main.addCategory(Intent.CATEGORY_LAUNCHER);
                    List<ResolveInfo> resolved = getPackageManager().queryIntentActivities(main, 0);
                    Set<String> seen = new HashSet<>();
                    for (ResolveInfo info : resolved) {
                        if (info.activityInfo == null || info.activityInfo.packageName == null) {
                            continue;
                        }
                        String pkg = info.activityInfo.packageName;
                        if (pkg.equals(getPackageName()) || !seen.add(pkg)) {
                            continue;
                        }
                        AppRow row = new AppRow();
                        row.packageName = pkg;
                        CharSequence label = info.loadLabel(getPackageManager());
                        row.label = label == null ? pkg : label.toString();
                        row.icon = info.loadIcon(getPackageManager());
                        found.add(row);
                    }
                    Collections.sort(found, new Comparator<AppRow>() {
                        @Override
                        public int compare(AppRow a, AppRow b) {
                            return a.label.compareToIgnoreCase(b.label);
                        }
                    });
                } catch (Throwable ignored) {
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        allApps.clear();
                        allApps.addAll(found);
                        applyQuery();
                    }
                });
            }
        }).start();
    }

    /** Typing narrows the list of apps; nothing leaves this screen. */
    private void applyQuery() {
        if (adapter == null) {
            return;
        }
        String needle = SearchBar.needle(query);
        apps.clear();
        for (AppRow row : allApps) {
            if (SearchBar.matches(row.label, needle)) {
                apps.add(row);
            }
        }
        adapter.notifyDataSetChanged();
        if (allApps.isEmpty()) {
            status.setText(R.string.category_empty);
        } else if (apps.isEmpty()) {
            status.setText(R.string.search_empty);
        } else if (!needle.isEmpty()) {
            status.setText(getString(R.string.search_count_inline, apps.size()));
        } else {
            status.setText(getString(R.string.items_count, apps.size()));
        }
    }

    private void launch(String packageName) {
        try {
            Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
            if (intent != null) {
                startActivity(intent);
            }
        } catch (Throwable t) {
            Ui.toast(this, getString(R.string.failed));
        }
    }

    private void showRowMenu(View anchor, final String packageName) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.action_open);
        menu.getMenu().add(0, 2, 1, R.string.app_info);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                if (item.getItemId() == 1) {
                    launch(packageName);
                    return true;
                }
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + packageName)));
                } catch (Throwable ignored) {
                }
                return true;
            }
        });
        menu.show();
    }

    private final class AppsAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return apps.size();
        }

        @Override
        public Object getItem(int position) {
            return apps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(AppsActivity.this).inflate(R.layout.row_apk, parent, false);
            }
            final AppRow row = apps.get(position);
            ImageView icon = view.findViewById(R.id.apkIcon);
            TextView badge = view.findViewById(R.id.apkBadge);
            TextView name = view.findViewById(R.id.apkName);
            TextView detail = view.findViewById(R.id.apkDetail);
            ImageButton menu = view.findViewById(R.id.apkMenu);

            icon.setImageDrawable(row.icon);
            icon.setColorFilter(null);
            badge.setText(R.string.apk_installed);
            badge.setBackground(Palette.rounded(AppsActivity.this, Apk.colourFor(Apk.INSTALLED), 6f));
            name.setText(row.label);
            name.setTextColor(Palette.text(AppsActivity.this));
            detail.setText(row.packageName);
            detail.setTextColor(Palette.textDim(AppsActivity.this));
            menu.setColorFilter(Palette.textDim(AppsActivity.this));
            menu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showRowMenu(v, row.packageName);
                }
            });
            return view;
        }
    }
}
