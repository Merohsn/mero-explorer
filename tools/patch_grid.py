C = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java"
s = open(C, encoding="utf-8").read()

old5 = "    private final class FolderAdapter extends android.widget.BaseAdapter {"
new5 = '''    /** The first of these the phone can really open, so a cover is never blank or a glyph. */
    private static File firstDecodable(List<File> candidates) {
        File fallback = null;
        for (File file : candidates) {
            String name = file.getName().toLowerCase(java.util.Locale.US);
            boolean picture = Thumbnails.isImage(name) || Thumbnails.isVideo(name);
            if (!picture) {
                continue;
            }
            if (fallback == null) {
                fallback = file;
            }
            if (Thumbnails.isVideo(name)) {
                return file;
            }
            android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try {
                android.graphics.BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            } catch (Throwable ignored) {
            }
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                return file;
            }
        }
        return fallback;
    }

    /** The same folder rows as tiles, for grid view. */
    private final class FolderGridAdapter extends android.widget.BaseAdapter {

        @Override
        public int getCount() {
            return folders.size();
        }

        @Override
        public Object getItem(int position) {
            return folders.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout tile = convertView instanceof LinearLayout ? (LinearLayout) convertView
                    : new LinearLayout(CategoryActivity.this);
            tile.removeAllViews();
            tile.setOrientation(LinearLayout.VERTICAL);
            int pad = Palette.dp(CategoryActivity.this, 4);
            tile.setPadding(pad, pad, pad, pad);
            tile.setClickable(true);

            final FolderRow folder = folders.get(position);

            FrameLayout frame = new FrameLayout(CategoryActivity.this);
            frame.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Palette.dp(CategoryActivity.this, 104)));
            frame.setBackground(Palette.rounded(CategoryActivity.this,
                    Palette.surfaceHigh(CategoryActivity.this), 12f));
            frame.setClipToOutline(true);
            ImageView image = new ImageView(CategoryActivity.this);
            image.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (folder.sample != null) {
                Thumbnails.load(CategoryActivity.this, folder.sample,
                        Palette.dp(CategoryActivity.this, 220), image);
            }
            frame.addView(image);
            tile.addView(frame);

            TextView name = new TextView(CategoryActivity.this);
            name.setText(folder.dir.getName());
            name.setTextSize(13);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            name.setTextColor(Palette.text(CategoryActivity.this));
            name.setMaxLines(2);
            name.setPadding(0, Palette.dp(CategoryActivity.this, 4), 0, 0);
            tile.addView(name);

            TextView detail = new TextView(CategoryActivity.this);
            detail.setText(getString(R.string.items_count, folder.count));
            detail.setTextSize(11);
            detail.setTextColor(Palette.textDim(CategoryActivity.this));
            tile.addView(detail);

            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }
            });
            return tile;
        }
    }

    private final class FolderAdapter extends android.widget.BaseAdapter {'''

assert s.count(old5) == 1
s = s.replace(old5, new5)

s = s.replace("""            image.setImageDrawable(null);
            image.setColorFilter(null);
            Thumbnails.load(CategoryActivity.this, folder.sample, size, image);""",
"""            image.setImageDrawable(null);
            image.setColorFilter(null);
            if (folder.sample != null) {
                Thumbnails.load(CategoryActivity.this, folder.sample, size, image);
            }""")

open(C, "w", encoding="utf-8").write(s)
print("grid adapter added")
