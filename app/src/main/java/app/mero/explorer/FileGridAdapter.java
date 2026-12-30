package app.mero.explorer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Grid tiles: a real thumbnail where there is one, the icon where there is not. */
class FileGridAdapter extends BaseAdapter {

    private final Context context;
    private final List<Item> items;
    private final Set<String> selected;
    private final Map<String, Integer> counts = new HashMap<>();
    private final int accent;
    private final int dim;
    private boolean selectionMode;
    private boolean showPaths;
    private FileListAdapter.RowMenuListener menuListener;
    private FileListAdapter.RowClickListener clickListener;

    FileGridAdapter(Context context, List<Item> items, Set<String> selected) {
        this.context = context;
        this.items = items;
        this.selected = selected;
        this.accent = Palette.accent(context);
        this.dim = Palette.textDim(context);
    }

    void setSelectionMode(boolean mode) {
        selectionMode = mode;
        notifyDataSetChanged();
    }

    void setShowPaths(boolean show) {
        showPaths = show;
        notifyDataSetChanged();
    }

    void setRowMenuListener(FileListAdapter.RowMenuListener listener) {
        menuListener = listener;
    }

    void setRowClickListener(FileListAdapter.RowClickListener listener) {
        clickListener = listener;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(context).inflate(R.layout.item_grid, parent, false);
        }
        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
        final Item item = items.get(position);
        ImageView image = view.findViewById(R.id.gridImage);
        CheckBox check = view.findViewById(R.id.gridCheck);
        ImageView glyph = view.findViewById(R.id.gridGlyph);
        TextView name = view.findViewById(R.id.gridName);
        TextView detail = view.findViewById(R.id.gridDetail);
        ImageButton menu = view.findViewById(R.id.gridMenu);

        if (item.file.isDirectory()) {
            int glyphRes = item.root ? 0 : FolderKinds.glyphFor(item.file.getName());
            if (glyphRes != 0) {
                glyph.setVisibility(View.VISIBLE);
                glyph.setImageResource(glyphRes);
                glyph.setColorFilter(0xFFFFFFFF);
            } else {
                glyph.setVisibility(View.GONE);
            }
        } else {
            glyph.setVisibility(View.GONE);
        }

        String fileName = item.file.getName();
        String docLabel = item.file.isDirectory() ? null : DocIcon.labelFor(fileName);
        boolean pdf = docLabel != null && Thumbnails.isPdf(fileName);
        boolean thumbnail = !item.file.isDirectory() && Prefs.thumbnails(context)
                && (Thumbnails.isImage(fileName) || Thumbnails.isVideo(fileName) || pdf);

        image.setBackground(Palette.rounded(context, Palette.surfaceHigh(context), 12f));
        image.setClipToOutline(true);
        if (thumbnail) {
            image.setPadding(0, 0, 0, 0);
            image.setScaleType(pdf ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            image.setColorFilter(null);
            image.setImageResource(pdf ? R.drawable.ic_file
                    : Thumbnails.isVideo(fileName) ? R.drawable.ic_video : R.drawable.ic_image);
            Thumbnails.load(context, item.file, pdf ? Palette.dp(context, 150) : Palette.dp(context, 220),
                    image, pdf ? docLabel : null);
        } else if (docLabel != null) {
            int pad = Palette.dp(context, 12);
            image.setPadding(pad, pad, pad, pad);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setColorFilter(null);
            // Drop the key a pending thumbnail is waiting on, or it lands on the recycled tile.
            image.setTag(null);
            image.setImageBitmap(DocIcon.card(docLabel, Palette.dp(context, 150)));
        } else {
            int pad = Palette.dp(context, 26);
            image.setPadding(pad, pad, pad, pad);
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            image.setTag(null);
            image.setImageResource(iconFor(item));
            image.setColorFilter(item.file.isDirectory()
                    ? Palette.folderColour(context, item.path()) : dim);
        }

        name.setText(item.name());
        name.setTextColor(Palette.text(context));
        detail.setTextColor(dim);

        if (showPaths) {
            File parentFile = item.file.getParentFile();
            detail.setText(parentFile == null ? "" : parentFile.getAbsolutePath());
        } else if (item.file.isDirectory()) {
            detail.setText(context.getString(R.string.items_count, countOf(item.file)));
        } else {
            detail.setText(Fs.formatSize(item.file.length()));
        }

        boolean isSelected = selected.contains(item.path());
        if (selectionMode) {
            check.setVisibility(View.VISIBLE);
            check.setChecked(isSelected);
            check.setButtonTintList(ColorStateList.valueOf(accent));
        } else {
            check.setVisibility(View.GONE);
        }
        view.setBackgroundColor(isSelected ? Palette.selection(context) : Color.TRANSPARENT);

        if (clickListener != null) {
            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    clickListener.onRowClick(item);
                }
            });
            view.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    clickListener.onRowLongClick(item, v);
                    return true;
                }
            });
        }

        if (menuListener == null) {
            menu.setVisibility(View.GONE);
        } else {
            menu.setVisibility(View.VISIBLE);
            menu.setColorFilter(dim);
            menu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    menuListener.onRowMenu(item, v);
                }
            });
        }
        return view;
    }

    private int countOf(File dir) {
        String key = dir.getAbsolutePath();
        Integer cached = counts.get(key);
        if (cached != null) {
            return cached;
        }
        File[] children = dir.listFiles();
        int count = children == null ? 0 : children.length;
        counts.put(key, count);
        return count;
    }

    private int iconFor(Item item) {
        if (item.root) {
            return R.drawable.ic_storage;
        }
        if (item.file.isDirectory()) {
            return R.drawable.ic_folder;
        }
        String name = item.file.getName().toLowerCase();
        if (name.endsWith(".apk")) {
            return R.drawable.ic_apk;
        }
        if (name.endsWith(".zip") || name.endsWith(".rar") || name.endsWith(".7z")
                || name.endsWith(".tar") || name.endsWith(".gz")) {
            return R.drawable.ic_zip;
        }
        if (Thumbnails.isImage(name)) {
            return R.drawable.ic_image;
        }
        if (Thumbnails.isVideo(name)) {
            return R.drawable.ic_video;
        }
        if (name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".wav")
                || name.endsWith(".ogg") || name.endsWith(".flac") || name.endsWith(".aac")) {
            return R.drawable.ic_audio;
        }
        return R.drawable.ic_file;
    }
}
