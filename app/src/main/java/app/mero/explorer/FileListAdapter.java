package app.mero.explorer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Set;

class FileListAdapter extends BaseAdapter {

    private final Context context;
    private final List<Item> items;
    private final Set<String> selected;
    private final int accent;
    private final int dim;
    private final int strongSurface;
    private boolean selectionMode;
    private boolean showPaths;
    private RowMenuListener menuListener;
    private RowClickListener clickListener;

    interface RowMenuListener {
        void onRowMenu(Item item, View anchor);
    }

    interface RowClickListener {
        void onRowClick(Item item);

        void onRowLongClick(Item item, View anchor);
    }

    void setRowMenuListener(RowMenuListener listener) {
        this.menuListener = listener;
    }

    void setRowClickListener(RowClickListener listener) {
        this.clickListener = listener;
    }

    FileListAdapter(Context context, List<Item> items, Set<String> selected) {
        this.context = context;
        this.items = items;
        this.selected = selected;
        this.accent = Palette.accent(context);
        this.dim = Palette.textDim(context);
        this.strongSurface = Palette.selection(context);
    }

    void setSelectionMode(boolean mode) {
        this.selectionMode = mode;
        notifyDataSetChanged();
    }

    /** Search results show where the file lives instead of its size. */
    void setShowPaths(boolean show) {
        this.showPaths = show;
        notifyDataSetChanged();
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
            view = LayoutInflater.from(context).inflate(R.layout.row_file, parent, false);
        }
        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
        Item item = items.get(position);
        View rowRoot = view.findViewById(R.id.rowRoot);
        ImageView icon = view.findViewById(R.id.rowIcon);
        TextView name = view.findViewById(R.id.rowName);
        TextView detail = view.findViewById(R.id.rowDetail);
        CheckBox check = view.findViewById(R.id.rowCheck);
        ImageButton menu = view.findViewById(R.id.rowMenu);
        ImageView glyph = view.findViewById(R.id.rowGlyph);

        name.setText(item.name());
        name.setTextColor(Palette.text(context));
        detail.setTextColor(dim);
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
        int tile = Palette.dp(context, 44);
        if (thumbnail) {
            icon.setColorFilter(null);
            icon.setClipToOutline(true);
            icon.setBackground(Palette.rounded(context, dim, 8f));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImageResource(pdf ? R.drawable.ic_file
                    : Thumbnails.isVideo(fileName) ? R.drawable.ic_video : R.drawable.ic_image);
            Thumbnails.load(context, item.file, tile, icon, pdf ? docLabel : null);
        } else if (docLabel != null) {
            icon.setColorFilter(null);
            icon.setClipToOutline(false);
            icon.setBackground(null);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // Drop the key a pending thumbnail is waiting on, or it lands on the recycled row.
            icon.setTag(null);
            icon.setImageBitmap(DocIcon.card(docLabel, tile));
        } else {
            icon.setClipToOutline(false);
            icon.setBackground(null);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setTag(null);
            icon.setImageResource(iconFor(item));
            icon.setColorFilter(item.file.isDirectory()
                    ? Palette.folderColour(context, item.path()) : dim);
        }

        if (showPaths) {
            File parentFile = item.file.getParentFile();
            detail.setText(parentFile == null ? item.path() : parentFile.getAbsolutePath());
        } else if (item.root) {
            detail.setText(item.path());
        } else if (item.file.isDirectory()) {
            detail.setText(DateUtils.formatDateTime(context, item.file.lastModified(),
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH
                            | DateUtils.FORMAT_SHOW_TIME));
        } else {
            detail.setText(Fs.formatSize(item.file.length()) + "  ·  "
                    + DateUtils.formatDateTime(context, item.file.lastModified(),
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH));
        }

        if (menuListener == null) {
            menu.setVisibility(View.GONE);
        } else {
            menu.setVisibility(View.VISIBLE);
            menu.setColorFilter(dim);
            final Item clicked = item;
            menu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    menuListener.onRowMenu(clicked, v);
                }
            });
        }

        boolean isSelected = selected.contains(item.path());
        if (selectionMode) {
            check.setVisibility(View.VISIBLE);
            check.setChecked(isSelected);
            check.setButtonTintList(ColorStateList.valueOf(accent));
        } else {
            check.setVisibility(View.GONE);
        }
        rowRoot.setBackgroundColor(isSelected ? strongSurface : Color.TRANSPARENT);
        if (clickListener != null) {
            final Item clickedRow = item;
            rowRoot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    clickListener.onRowClick(clickedRow);
                }
            });
            rowRoot.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    clickListener.onRowLongClick(clickedRow, v);
                    return true;
                }
            });
        }
        return view;
    }

    private int iconFor(Item item) {
        if (item.root) {
            return R.drawable.ic_storage;
        }
        File file = item.file;
        if (file.isDirectory()) {
            return R.drawable.ic_folder;
        }
        String name = file.getName().toLowerCase(Locale.US);
        if (name.endsWith(".apk")) {
            return R.drawable.ic_apk;
        }
        if (name.endsWith(".zip") || name.endsWith(".rar") || name.endsWith(".7z")
                || name.endsWith(".tar") || name.endsWith(".gz")) {
            return R.drawable.ic_zip;
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png")
                || name.endsWith(".gif") || name.endsWith(".webp") || name.endsWith(".bmp")) {
            return R.drawable.ic_image;
        }
        if (name.endsWith(".mp4") || name.endsWith(".mkv") || name.endsWith(".avi")
                || name.endsWith(".mov") || name.endsWith(".3gp")) {
            return R.drawable.ic_video;
        }
        if (name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".wav")
                || name.endsWith(".ogg") || name.endsWith(".flac") || name.endsWith(".aac")) {
            return R.drawable.ic_audio;
        }
        return R.drawable.ic_file;
    }
}
