package app.mero.explorer;

import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.util.List;

public class HomeActivity extends AppCompatActivity {

    private LinearLayout root;
    private LinearLayout header;
    private LinearLayout categoryGrid;
    private LinearLayout bookmarkList;
    private LinearLayout recentList;
    private LinearLayout cardStorage;
    private LinearLayout cardMemory;
    private LinearLayout cardCategories;
    private LinearLayout cardBookmarks;
    private LinearLayout cardRecent;
    private TextView title;
    private TextView storageTitle;
    private TextView storagePercent;
    private TextView storageDetail;
    private TextView memoryTitle;
    private TextView memoryPercent;
    private TextView memoryDetail;
    private TextView bookmarksTitle;
    private TextView bookmarksEmpty;
    private TextView recentTitle;
    private TextView recentEmpty;
    private ProgressBar storageBar;
    private ProgressBar memoryBar;
    private ImageView storageIcon;
    private ImageView memoryIcon;
    private ImageButton searchButton;
    private ImageButton moreButton;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeHome;
    private View homeContent;
    /** The cards arrive once, when the screen opens; a return to it is not a second entrance. */
    private boolean entered;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        Ui.systemBars(this);

        root = findViewById(R.id.homeRoot);
        header = findViewById(R.id.homeHeader);
        swipeHome = findViewById(R.id.swipeHome);
        homeContent = findViewById(R.id.homeContent);
        title = findViewById(R.id.txtHomeTitle);
        searchButton = findViewById(R.id.btnHomeSearch);
        moreButton = findViewById(R.id.btnHomeMore);
        cardStorage = findViewById(R.id.cardStorage);
        cardMemory = findViewById(R.id.cardMemory);
        cardCategories = findViewById(R.id.cardCategories);
        cardBookmarks = findViewById(R.id.cardBookmarks);
        cardRecent = findViewById(R.id.cardRecent);
        categoryGrid = findViewById(R.id.categoryGrid);
        bookmarkList = findViewById(R.id.bookmarkList);
        recentList = findViewById(R.id.recentList);
        storageTitle = findViewById(R.id.txtStorageTitle);
        storagePercent = findViewById(R.id.txtStoragePct);
        storageDetail = findViewById(R.id.txtStorageDetail);
        memoryTitle = findViewById(R.id.txtMemoryTitle);
        memoryPercent = findViewById(R.id.txtMemoryPct);
        memoryDetail = findViewById(R.id.txtMemoryDetail);
        storageBar = findViewById(R.id.barStorage);
        memoryBar = findViewById(R.id.barMemory);
        storageIcon = findViewById(R.id.iconStorage);
        memoryIcon = findViewById(R.id.iconMemory);
        bookmarksTitle = findViewById(R.id.txtBookmarksTitle);
        bookmarksEmpty = findViewById(R.id.txtBookmarksEmpty);
        recentTitle = findViewById(R.id.txtRecentTitle);
        recentEmpty = findViewById(R.id.txtRecentEmpty);

        Ui.padRoot(this, root);
        buildCategories();

        searchButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, SearchActivity.class));
            }
        });
        moreButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });
        cardStorage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                File internal = Environment.getExternalStorageDirectory();
                if (internal != null) {
                    Ui.openFolder(HomeActivity.this, internal);
                }
            }
        });
        wirePullToRefresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /** Pull down on the home screen: the storage numbers, the bookmarks and the recent files again. */
    private void wirePullToRefresh() {
        if (swipeHome == null) {
            return;
        }
        swipeHome.setColorSchemeColors(Palette.accent(this));
        swipeHome.setProgressBackgroundColorSchemeColor(Palette.surfaceHigh(this));
        swipeHome.setOnRefreshListener(
                new androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener() {
                    @Override
                    public void onRefresh() {
                        refresh();
                        if (swipeHome != null) {
                            swipeHome.setRefreshing(false);
                        }
                    }
                });
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.menu_refresh);
        menu.getMenu().add(0, 2, 1, R.string.menu_settings);
        menu.getMenu().add(0, 3, 2, R.string.menu_about);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        refresh();
                        return true;
                    case 2:
                        startActivity(new Intent(HomeActivity.this, SettingsActivity.class));
                        return true;
                    case 3:
                        startActivity(new Intent(HomeActivity.this, AboutActivity.class));
                        return true;
                    default:
                        return false;
                }
            }
        });
        menu.show();
    }

    // ---------------------------------------------------------------- colours and numbers

    private void refresh() {
        int text = Palette.text(this);
        int dim = Palette.textDim(this);
        int accent = Palette.accent(this);

        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        title.setTextColor(text);
        searchButton.setColorFilter(text);
        moreButton.setColorFilter(text);

        for (LinearLayout card : new LinearLayout[]{cardStorage, cardMemory, cardCategories,
                cardBookmarks, cardRecent}) {
            card.setBackground(Palette.rounded(this, Palette.surfaceHigh(this), 18f));
        }

        storageTitle.setTextColor(text);
        storagePercent.setTextColor(accent);
        storageDetail.setTextColor(dim);
        storageIcon.setColorFilter(accent);
        memoryTitle.setTextColor(text);
        memoryPercent.setTextColor(accent);
        memoryDetail.setTextColor(dim);
        memoryIcon.setColorFilter(accent);
        bookmarksTitle.setTextColor(text);
        recentTitle.setTextColor(text);

        if (!entered && homeContent != null) {
            entered = true;
            Motion.enter(homeContent, true);
            homeContent.post(new Runnable() {
                @Override
                public void run() {
                    Motion.cascadeChildren((android.view.ViewGroup) homeContent, true);
                }
            });
        }

        // Once only: refresh() runs again on every resume, and the bar must not grow a
        // second menu and home each time.
        if (findViewById(R.id.homeHeader).getTag() == null) {
            // The same rounded bar as the browser: menu, home, the place, the magnifier, the dots.
            LinearLayout homeBar = findViewById(R.id.homeHeader);
            homeBar.setBackground(Palette.rounded(this, Palette.primaryContainer(this), 20f));
            LinearLayout.LayoutParams barParams = (LinearLayout.LayoutParams) homeBar.getLayoutParams();
            barParams.leftMargin = Palette.dp(this, 10);
            barParams.rightMargin = Palette.dp(this, 10);
            barParams.topMargin = Palette.dp(this, 6);
            homeBar.setLayoutParams(barParams);
            homeBar.setPadding(Palette.dp(this, 6), Palette.dp(this, 4),
                    Palette.dp(this, 6), Palette.dp(this, 4));

            ImageButton homeMenu = new ImageButton(this);
            int size = Palette.dp(this, 44);
            homeMenu.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            homeMenu.setBackground(null);
            homeMenu.setPadding(Palette.dp(this, 11), Palette.dp(this, 11),
                    Palette.dp(this, 11), Palette.dp(this, 11));
            homeMenu.setScaleType(ImageView.ScaleType.FIT_CENTER);
            homeMenu.setImageResource(R.drawable.ic_menu);
            homeMenu.setColorFilter(text);
            final ImageButton dots = findViewById(R.id.btnHomeMore);
            homeMenu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dots.performClick();
                }
            });
            homeBar.addView(homeMenu, 0);

            ImageButton homeMark = new ImageButton(this);
            homeMark.setLayoutParams(new LinearLayout.LayoutParams(Palette.dp(this, 40),
                    Palette.dp(this, 40)));
            homeMark.setBackground(null);
            homeMark.setPadding(Palette.dp(this, 10), Palette.dp(this, 10),
                    Palette.dp(this, 10), Palette.dp(this, 10));
            homeMark.setScaleType(ImageView.ScaleType.FIT_CENTER);
            homeMark.setImageResource(R.drawable.ic_home);
            homeMark.setColorFilter(Palette.accent(this));
            homeBar.addView(homeMark, 1);

            View underline = new View(this);
            LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(Palette.dp(this, 64),
                    Palette.dp(this, 3));
            lineParams.leftMargin = Palette.dp(this, 62);
            underline.setLayoutParams(lineParams);
            underline.setBackground(Palette.rounded(this, Palette.accent(this), 2f));
            ViewGroup homeRoot = findViewById(R.id.homeRoot);
            homeRoot.addView(underline, homeRoot.indexOfChild(homeBar) + 1);
            findViewById(R.id.homeHeader).setTag("bar");
        }
        TextView recentArrow = findViewById(R.id.txtRecentArrow);
        recentArrow.setTextColor(Palette.accent(this));
        recentArrow.setClickable(true);
        recentArrow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(HomeActivity.this, CategoryActivity.class);
                intent.putExtra(CategoryActivity.EXTRA_KIND, Index.RECENT);
                startActivity(intent);
            }
        });
        bookmarksEmpty.setTextColor(dim);
        recentEmpty.setTextColor(dim);

        storageBar.setProgressTintList(ColorStateList.valueOf(accent));
        storageBar.setProgressBackgroundTintList(ColorStateList.valueOf(Palette.track(this)));
        memoryBar.setProgressTintList(ColorStateList.valueOf(accent));
        memoryBar.setProgressBackgroundTintList(ColorStateList.valueOf(Palette.track(this)));

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(!Palette.isDark(this));
        controller.setAppearanceLightNavigationBars(!Palette.isDark(this));

        updateStorage();
        updateMemory();
        updateBookmarks();
        updateRecent();
    }

    private void updateStorage() {
        try {
            File internal = Environment.getExternalStorageDirectory();
            StatFs stat = new StatFs(internal.getAbsolutePath());
            long total = stat.getTotalBytes();
            long free = stat.getAvailableBytes();
            long used = Math.max(0, total - free);
            int percent = total > 0 ? (int) (used * 100 / total) : 0;
            storagePercent.setText(getString(R.string.percent, percent));
            storageBar.setProgress(percent);
            storageDetail.setText(getString(R.string.storage_detail, Fs.formatSize(used), Fs.formatSize(total)));
        } catch (Throwable t) {
            storagePercent.setText("");
            storageDetail.setText("");
        }
    }

    private void updateMemory() {
        try {
            ActivityManager manager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            if (manager != null) {
                manager.getMemoryInfo(info);
                long total = info.totalMem;
                long free = info.availMem;
                long used = Math.max(0, total - free);
                int percent = total > 0 ? (int) (used * 100 / total) : 0;
                memoryPercent.setText(getString(R.string.percent, percent));
                memoryBar.setProgress(percent);
                memoryDetail.setText(getString(R.string.memory_detail, Fs.formatSize(free), Fs.formatSize(total)));
            }
        } catch (Throwable t) {
            memoryPercent.setText("");
            memoryDetail.setText("");
        }
    }

    private void updateBookmarks() {
        bookmarkList.removeAllViews();
        List<String> paths = Prefs.bookmarks(this);
        if (paths.isEmpty()) {
            bookmarksEmpty.setVisibility(View.VISIBLE);
            return;
        }
        bookmarksEmpty.setVisibility(View.GONE);
        int shown = 0;
        for (final String path : paths) {
            File folder = new File(path);
            if (!folder.exists() || !folder.isDirectory()) {
                continue;
            }
            bookmarkList.addView(row(R.drawable.ic_folder, folder.getName(), path, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.openFolder(HomeActivity.this, new File(path));
                }
            }));
            shown++;
            if (shown >= 6) {
                break;
            }
        }
        if (shown == 0) {
            bookmarksEmpty.setVisibility(View.VISIBLE);
        }
    }

    private void updateRecent() {
        recentList.removeAllViews();
        List<String> paths = Prefs.recentPaths(this);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(0, Palette.dp(this, 8), Palette.dp(this, 4), 0);
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(strip);
        int shown = 0;
        for (String path : paths) {
            File file = new File(path);
            if (!file.exists()) {
                continue;
            }
            strip.addView(card(file));
            shown++;
            if (shown >= 12) {
                break;
            }
        }
        if (shown > 0) {
            recentList.addView(scroll);
        }
        recentEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    /** One recent file as the card he showed: picture, duration on a video, name, folder mark. */
    private View card(final File file) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                Palette.dp(this, 150), ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = Palette.dp(this, 10);
        box.setLayoutParams(params);
        box.setClickable(true);
        Ui.setSelectableBorderless(this, box);
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                OpenWithSheet.show(HomeActivity.this, file, false);
            }
        });

        FrameLayout thumb = new FrameLayout(this);
        thumb.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Palette.dp(this, 100)));
        thumb.setBackground(Palette.rounded(this, Palette.surfaceHigh(this), 14f));
        thumb.setClipToOutline(true);
        box.addView(thumb);

        String name = file.getName();
        ImageView image = new ImageView(this);
        image.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (Prefs.thumbnails(this) && (Thumbnails.isImage(name) || Thumbnails.isVideo(name))) {
            Thumbnails.load(this, file, Palette.dp(this, 320), image);
        } else {
            String label = DocIcon.labelFor(name);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = Palette.dp(this, 18);
            image.setPadding(pad, pad, pad, pad);
            if (label != null) {
                image.setImageBitmap(DocIcon.card(label, Palette.dp(this, 100)));
            } else {
                image.setColorFilter(Palette.textDim(this));
                image.setImageResource(Thumbnails.isVideo(name) ? R.drawable.ic_video
                        : Thumbnails.isImage(name) ? R.drawable.ic_image : R.drawable.ic_file);
            }
        }
        thumb.addView(image);

        if (Thumbnails.isVideo(name)) {
            TextView duration = new TextView(this);
            FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.END);
            badgeParams.setMargins(0, 0, Palette.dp(this, 6), Palette.dp(this, 6));
            duration.setLayoutParams(badgeParams);
            duration.setTextSize(11);
            duration.setTypeface(duration.getTypeface(), Typeface.BOLD);
            duration.setTextColor(0xFFFFFFFF);
            duration.setBackground(Palette.rounded(this, 0xB3000000, 6f));
            duration.setPadding(Palette.dp(this, 6), Palette.dp(this, 1),
                    Palette.dp(this, 6), Palette.dp(this, 1));
            thumb.addView(duration);
            fillDuration(file, duration);
        }

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.TOP);
        nameRow.setPadding(0, Palette.dp(this, 6), 0, 0);

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(12);
        label.setTypeface(label.getTypeface(), Typeface.BOLD);
        label.setTextColor(Palette.text(this));
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nameRow.addView(label);

        ImageView mark = new ImageView(this);
        int markSize = Palette.dp(this, 15);
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(markSize, markSize);
        markParams.leftMargin = Palette.dp(this, 4);
        mark.setLayoutParams(markParams);
        mark.setImageResource(R.drawable.ic_folder);
        mark.setColorFilter(Palette.textDim(this));
        nameRow.addView(mark);
        box.addView(nameRow);
        return box;
    }

    private void fillDuration(final File file, final TextView badge) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                android.media.MediaMetadataRetriever reader = new android.media.MediaMetadataRetriever();
                try {
                    reader.setDataSource(file.getAbsolutePath());
                    String raw = reader.extractMetadata(
                            android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                    if (raw == null) {
                        return;
                    }
                    final long millis = Long.parseLong(raw);
                    final String text = String.format(java.util.Locale.US, "%02d:%02d",
                            millis / 60000, (millis / 1000) % 60);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            badge.setText(text);
                        }
                    });
                } catch (Throwable ignored) {
                } finally {
                    try {
                        reader.release();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }).start();
    }

    private View row(int iconRes, String name, String detail, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        int pad = Palette.dp(this, 8);
        box.setPadding(0, pad, 0, pad);
        box.setClickable(true);
        Ui.setSelectableBorderless(this, box);
        box.setOnClickListener(click);

        ImageView icon = new ImageView(this);
        int iconSize = Palette.dp(this, 24);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        icon.setImageResource(iconRes);
        icon.setColorFilter(Palette.accent(this));
        box.addView(icon);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textParams.leftMargin = Palette.dp(this, 12);
        texts.setLayoutParams(textParams);

        TextView nameView = new TextView(this);
        nameView.setText(name);
        nameView.setTextSize(15);
        nameView.setTypeface(nameView.getTypeface(), Typeface.BOLD);
        nameView.setTextColor(Palette.text(this));
        nameView.setMaxLines(1);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(nameView);

        TextView detailView = new TextView(this);
        detailView.setText(detail);
        detailView.setTextSize(11);
        detailView.setTextColor(Palette.textDim(this));
        detailView.setMaxLines(1);
        detailView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(detailView);

        box.addView(texts);
        return box;
    }

    // ---------------------------------------------------------------- category tiles

    private void buildCategories() {
        categoryGrid.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < 10; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                categoryGrid.addView(row);
            }
            row.addView(tile(i));
        }
    }

    private View tile(final int index) {
        int labelRes;
        int iconRes;
        switch (index) {
            case 0:
                labelRes = R.string.category_images;
                iconRes = R.drawable.ic_image;
                break;
            case 1:
                labelRes = R.string.category_videos;
                iconRes = R.drawable.ic_video;
                break;
            case 2:
                labelRes = R.string.category_audio;
                iconRes = R.drawable.ic_audio;
                break;
            case 3:
                labelRes = R.string.category_archives;
                iconRes = R.drawable.ic_zip;
                break;
            case 4:
                labelRes = R.string.category_documents;
                iconRes = R.drawable.ic_document;
                break;
            case 5:
                labelRes = R.string.category_apps;
                iconRes = R.drawable.ic_apps;
                break;
            case 6:
                labelRes = R.string.category_apks;
                iconRes = R.drawable.ic_apk;
                break;
            case 7:
                labelRes = R.string.category_recent;
                iconRes = R.drawable.ic_recent;
                break;
            case 8:
                labelRes = R.string.category_clean;
                iconRes = R.drawable.ic_clean;
                break;
            default:
                labelRes = R.string.category_bin;
                iconRes = R.drawable.ic_bin;
                break;
        }
        int colour = Palette.CATEGORY[index];

        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cellParams.bottomMargin = Palette.dp(this, 14);
        cell.setLayoutParams(cellParams);
        cell.setClickable(true);
        Ui.setSelectableBorderless(this, cell);

        FrameLayout circle = new FrameLayout(this);
        int size = Palette.dp(this, 56);
        circle.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        View disc = new View(this);
        disc.setLayoutParams(new FrameLayout.LayoutParams(size, size));
        disc.setBackground(Palette.circle(this, colour));
        circle.addView(disc);
        ImageView icon = new ImageView(this);
        int iconSize = Palette.dp(this, 27);
        icon.setLayoutParams(new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        icon.setImageResource(iconRes);
        icon.setColorFilter(0xFFFFFFFF);
        circle.addView(icon);
        cell.addView(circle);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(12);
        label.setTypeface(label.getTypeface(), Typeface.BOLD);
        label.setTextColor(Palette.text(this));
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        label.setMaxLines(2);
        label.setPadding(0, Palette.dp(this, 6), 0, 0);
        cell.addView(label);

        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openCategory(index);
            }
        });
        return cell;
    }

    private void openCategory(int index) {
        switch (index) {
            case 5:
                startActivity(new Intent(this, AppsActivity.class));
                return;
            case 9:
                startActivity(new Intent(this, RecycleBinActivity.class));
                return;
            case 0:
                startCategory(Index.IMAGES);
                return;
            case 1:
                startCategory(Index.VIDEOS);
                return;
            case 2:
                startCategory(Index.AUDIO);
                return;
            case 3:
                startCategory(Index.ARCHIVES);
                return;
            case 4:
                startCategory(Index.DOCUMENTS);
                return;
            case 6:
                startActivity(new Intent(this, ApkListActivity.class));
                return;
            case 7:
                startCategory(Index.RECENT);
                return;
            default:
                startCategory(Index.CLEAN);
        }
    }

    private void startCategory(int kind) {
        Intent intent = new Intent(this, CategoryActivity.class);
        intent.putExtra(CategoryActivity.EXTRA_KIND, kind);
        startActivity(intent);
    }
}
