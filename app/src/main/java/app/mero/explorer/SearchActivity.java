package app.mero.explorer;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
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
import java.util.Locale;
import java.util.Set;

/**
 * Search across the whole phone. The walk runs off the main thread, results arrive while it runs,
 * and they come back grouped the way the file manager he showed does it: Folders, Images, Videos,
 * Audio, Documents, Archives, APKs, Other, each with its count and each collapsible.
 */
public class SearchActivity extends AppCompatActivity {

    private static final int GROUPS = 8;
    private static final int FOLDERS = 0;
    private static final int IMAGES = 1;
    private static final int VIDEOS = 2;
    private static final int AUDIO = 3;
    private static final int DOCUMENTS = 4;
    private static final int ARCHIVES = 5;
    private static final int APKS = 6;
    private static final int OTHER = 7;
    private static final int LIMIT = 2000;
    private static final int REQ_ALL_FILES = 31;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<File> found = new ArrayList<>();
    private final Set<Integer> collapsed = new LinkedHashSet<>();
    private final List<Row> rows = new ArrayList<>();

    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private EditText input;
    private TextView status;
    private TextView stop;
    private Button grant;
    private ListView list;
    private SearchAdapter adapter;
    private volatile boolean running;
    private volatile boolean scanned;
    private long lastPost;

    private static final class Row {
        int group = -1;
        int count;
        File file;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);
        Ui.systemBars(this);

        root = findViewById(R.id.searchRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        input = findViewById(R.id.searchInput);
        status = findViewById(R.id.searchStatus);
        stop = findViewById(R.id.searchStop);
        list = findViewById(R.id.searchList);

        Ui.padRoot(this, root);
        headerTitle.setText(R.string.search_title);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                running = false;
                finish();
            }
        });

        grant = new Button(this);
        grant.setText(R.string.perm_button);
        grant.setVisibility(View.GONE);
        grant.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestAccess();
            }
        });
        LinearLayout.LayoutParams grantParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int pad = Palette.dp(this, 16);
        grantParams.leftMargin = pad;
        grantParams.rightMargin = pad;
        root.addView(grant, root.indexOfChild(list), grantParams);

        applyColours();

        adapter = new SearchAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= rows.size()) {
                    return;
                }
                Row row = rows.get(position);
                if (row.group >= 0) {
                    if (!collapsed.remove(row.group)) {
                        collapsed.add(row.group);
                    }
                    rebuild();
                } else if (row.file != null) {
                    open(row.file);
                }
            }
        });

        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                running = false;
                status.setText(R.string.search_stopped);
                stop.setVisibility(View.GONE);
            }
        });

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
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Typing filters what has already been found; the search key starts a new walk.
                if (scanned && !found.isEmpty()) {
                    rebuild();
                }
            }
        });

        if (hasAccess()) {
            status.setText(getString(R.string.search_all));
            start();
        } else {
            showNeedAccess();
        }
        input.requestFocus();
    }

    private void applyColours() {
        int textColour = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(textColour);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(textColour);
        input.setTextColor(textColour);
        input.setHintTextColor(Palette.textDim(this));
        status.setTextColor(Palette.textDim(this));
        stop.setTextColor(Palette.accent(this));
        grant.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Palette.accent(this)));
        grant.setTextColor(Palette.onAccent(this));
        list.setBackgroundColor(Palette.background(this));
    }

    // ---------------------------------------------------------------- access

    private boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void showNeedAccess() {
        status.setText(R.string.search_needs_access);
        grant.setVisibility(View.VISIBLE);
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())), REQ_ALL_FILES);
                return;
            } catch (Exception ignored) {
            }
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                        REQ_ALL_FILES);
                return;
            } catch (Exception ignored) {
            }
        }
        requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_ALL_FILES);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ALL_FILES) {
            if (hasAccess()) {
                grant.setVisibility(View.GONE);
                status.setText(R.string.search_all);
                start();
            } else {
                showNeedAccess();
            }
        }
    }

    // ---------------------------------------------------------------- the walk

    private List<File> roots() {
        List<File> out = new ArrayList<>();
        File primary = Environment.getExternalStorageDirectory();
        if (primary != null) {
            out.add(primary);
        }
        try {
            File[] dirs = getExternalFilesDirs(null);
            for (int i = 1; i < dirs.length; i++) {
                if (dirs[i] == null) {
                    continue;
                }
                String path = dirs[i].getAbsolutePath();
                int cut = path.indexOf("/Android/");
                if (cut > 0) {
                    path = path.substring(0, cut);
                }
                File candidate = new File(path);
                if (candidate.exists() && !out.contains(candidate)) {
                    out.add(candidate);
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private void start() {
        final String query = input.getText().toString().trim();
        if (query.isEmpty()) {
            return;
        }
        if (!hasAccess()) {
            showNeedAccess();
            return;
        }
        running = true;
        scanned = false;
        found.clear();
        rows.clear();
        adapter.notifyDataSetChanged();
        status.setText(R.string.search_scanning);
        stop.setVisibility(View.VISIBLE);
        final boolean includeHidden = Prefs.showHidden(this);
        final List<File> roots = roots();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Fs.searchAll(roots, query, includeHidden, LIMIT, new Fs.Progress() {
                        @Override
                        public void step(final String name, long done, long total) {
                            postThrottled();
                        }

                        @Override
                        public boolean cancelled() {
                            return !running;
                        }
                    }, new Fs.Hit() {
                        @Override
                        public void onHit(File file) {
                            synchronized (found) {
                                found.add(file);
                            }
                            postThrottled();
                        }
                    });
                } catch (Fs.Cancelled ignored) {
                } catch (Throwable ignored) {
                }
                final boolean stopped = !running;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        scanned = true;
                        stop.setVisibility(View.GONE);
                        rebuild();
                        if (found.isEmpty()) {
                            status.setText(stopped ? R.string.search_stopped : R.string.search_empty);
                        }
                    }
                });
            }
        }).start();
    }

    /** Results are put on screen a few times a second while the walk is still running. */
    private void postThrottled() {
        long now = System.currentTimeMillis();
        if (now - lastPost < 200) {
            return;
        }
        lastPost = now;
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!isFinishing()) {
                    rebuild();
                }
            }
        });
    }

    // ---------------------------------------------------------------- groups

    private static int kindOf(File file) {
        if (file.isDirectory()) {
            return FOLDERS;
        }
        String name = file.getName().toLowerCase(Locale.US);
        if (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png")
                || name.endsWith(".gif") || name.endsWith(".webp") || name.endsWith(".bmp")
                || name.endsWith(".heic") || name.endsWith(".heif")) {
            return IMAGES;
        }
        if (Thumbnails.isVideo(name)) {
            return VIDEOS;
        }
        if (name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".wav")
                || name.endsWith(".ogg") || name.endsWith(".flac") || name.endsWith(".aac")
                || name.endsWith(".opus")) {
            return AUDIO;
        }
        if (name.endsWith(".pdf") || name.endsWith(".doc") || name.endsWith(".docx")
                || name.endsWith(".xls") || name.endsWith(".xlsx") || name.endsWith(".ppt")
                || name.endsWith(".pptx") || name.endsWith(".txt") || name.endsWith(".csv")
                || name.endsWith(".md") || name.endsWith(".json") || name.endsWith(".xml")
                || name.endsWith(".html") || name.endsWith(".rtf") || name.endsWith(".odt")) {
            return DOCUMENTS;
        }
        if (Fs.isArchive(name)) {
            return ARCHIVES;
        }
        if (name.endsWith(".apk")) {
            return APKS;
        }
        return OTHER;
    }

    private static int groupTitle(int group) {
        switch (group) {
            case FOLDERS:
                return R.string.group_folders;
            case IMAGES:
                return R.string.group_images;
            case VIDEOS:
                return R.string.group_videos;
            case AUDIO:
                return R.string.group_audio;
            case DOCUMENTS:
                return R.string.group_documents;
            case ARCHIVES:
                return R.string.group_archives;
            case APKS:
                return R.string.group_apks;
            default:
                return R.string.group_other;
        }
    }

    private void rebuild() {
        String filter = input.getText().toString().trim().toLowerCase(Locale.US);
        List<File> snapshot;
        synchronized (found) {
            snapshot = new ArrayList<>(found);
        }
        rows.clear();
        int total = 0;
        for (int group = 0; group < GROUPS; group++) {
            List<File> inGroup = new ArrayList<>();
            for (File file : snapshot) {
                if (kindOf(file) != group) {
                    continue;
                }
                if (!filter.isEmpty() && !file.getName().toLowerCase(Locale.US).contains(filter)) {
                    continue;
                }
                inGroup.add(file);
            }
            if (inGroup.isEmpty()) {
                continue;
            }
            total += inGroup.size();
            Row header = new Row();
            header.group = group;
            header.count = inGroup.size();
            rows.add(header);
            if (!collapsed.contains(group)) {
                for (File file : inGroup) {
                    Row row = new Row();
                    row.file = file;
                    rows.add(row);
                }
            }
        }
        adapter.notifyDataSetChanged();
        if (total == 0) {
            status.setText(scanned ? R.string.search_empty : R.string.search_scanning);
        } else {
            status.setText(getString(R.string.search_count, total, rows.size() - countHeaders()));
        }
    }

    private int countHeaders() {
        int headers = 0;
        for (Row row : rows) {
            if (row.group >= 0) {
                headers++;
            }
        }
        return headers;
    }

    private void open(File file) {
        if (file.isDirectory()) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("dir", file.getAbsolutePath());
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            return;
        }
        OpenWithSheet.show(this, file, false);
    }

    @Override
    protected void onDestroy() {
        running = false;
        super.onDestroy();
    }

    // ---------------------------------------------------------------- the list

    private final class SearchAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position).group >= 0 ? 0 : 1;
        }

        @Override
        public boolean isEnabled(int position) {
            return true;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row row = rows.get(position);
            if (row.group >= 0) {
                return headerView(row, convertView);
            }
            return itemView(row.file, convertView);
        }

        private View headerView(Row row, View convertView) {
            LinearLayout box = convertView instanceof LinearLayout ? (LinearLayout) convertView
                    : new LinearLayout(SearchActivity.this);
            box.removeAllViews();
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            int pad = Palette.dp(SearchActivity.this, 14);
            box.setPadding(pad, Palette.dp(SearchActivity.this, 14), pad,
                    Palette.dp(SearchActivity.this, 6));

            TextView title = new TextView(SearchActivity.this);
            title.setText(getString(groupTitle(row.group)) + "  " + row.count);
            title.setTextSize(15);
            title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
            title.setTextColor(Palette.accent(SearchActivity.this));
            title.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            box.addView(title);

            TextView arrow = new TextView(SearchActivity.this);
            arrow.setText(collapsed.contains(row.group) ? "\u25B8" : "\u25BE");
            arrow.setTextSize(15);
            arrow.setTextColor(Palette.accent(SearchActivity.this));
            box.addView(arrow);
            return box;
        }

        private View itemView(File file, View convertView) {
            LinearLayout box = convertView instanceof LinearLayout ? (LinearLayout) convertView
                    : new LinearLayout(SearchActivity.this);
            box.removeAllViews();
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            int pad = Palette.dp(SearchActivity.this, 12);
            box.setPadding(pad, Palette.dp(SearchActivity.this, 8), pad,
                    Palette.dp(SearchActivity.this, 8));

            ImageView icon = new ImageView(SearchActivity.this);
            int size = Palette.dp(SearchActivity.this, 40);
            icon.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            fillIcon(icon, file);
            box.addView(icon);

            LinearLayout texts = new LinearLayout(SearchActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textParams.leftMargin = Palette.dp(SearchActivity.this, 12);
            texts.setLayoutParams(textParams);

            TextView name = new TextView(SearchActivity.this);
            name.setText(file.getName());
            name.setTextSize(15);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setTextColor(Palette.text(SearchActivity.this));
            name.setMaxLines(2);
            texts.addView(name);

            TextView where = new TextView(SearchActivity.this);
            File parent = file.getParentFile();
            where.setText(parent == null ? "" : parent.getAbsolutePath());
            where.setTextSize(12);
            where.setTextColor(Palette.textDim(SearchActivity.this));
            where.setSingleLine(true);
            where.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            texts.addView(where);
            box.addView(texts);
            return box;
        }

        private void fillIcon(ImageView icon, File file) {
            String name = file.getName();
            if (file.isDirectory()) {
                icon.setColorFilter(Palette.folderColour(SearchActivity.this, file.getAbsolutePath()));
                icon.setImageResource(R.drawable.ic_folder);
                return;
            }
            String label = DocIcon.labelFor(name);
            if (label != null) {
                icon.setColorFilter(null);
                icon.setImageBitmap(DocIcon.card(label, Palette.dp(SearchActivity.this, 40)));
                return;
            }
            if (Prefs.thumbnails(SearchActivity.this)
                    && (Thumbnails.isImage(name) || Thumbnails.isVideo(name))) {
                icon.setColorFilter(null);
                icon.setImageResource(Thumbnails.isVideo(name)
                        ? R.drawable.ic_video : R.drawable.ic_image);
                Thumbnails.load(SearchActivity.this, file, Palette.dp(SearchActivity.this, 40), icon);
                return;
            }
            icon.setColorFilter(Palette.textDim(SearchActivity.this));
            icon.setImageResource(iconFor(name));
        }

        private int iconFor(String name) {
            String lower = name.toLowerCase(Locale.US);
            if (lower.endsWith(".apk")) {
                return R.drawable.ic_apk;
            }
            if (Fs.isArchive(lower)) {
                return R.drawable.ic_zip;
            }
            if (Thumbnails.isImage(lower)) {
                return R.drawable.ic_image;
            }
            if (Thumbnails.isVideo(lower)) {
                return R.drawable.ic_video;
            }
            if (lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".wav")) {
                return R.drawable.ic_audio;
            }
            return R.drawable.ic_file;
        }
    }
}
