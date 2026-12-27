H = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/HomeActivity.java"
L = "/workspace/mero-explorer/app/src/main/res/layout/activity_home.xml"

s = open(H, encoding="utf-8").read()
start = s.index("    private void updateRecent() {")
end = s.index("    private View row(int iconRes, String name, String detail, View.OnClickListener click) {")

new = '''    private void updateRecent() {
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

'''

s = s[:start] + new + s[end:]

old3 = "        recentTitle.setTextColor(text);"
new3 = """        recentTitle.setTextColor(text);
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
        });"""
assert s.count(old3) == 1
s = s.replace(old3, new3)
open(H, "w", encoding="utf-8").write(s)

x = open(L, encoding="utf-8").read()
old2 = """                <TextView
                    android:id="@+id/txtRecentTitle"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="@string/recent_title"
                    android:textSize="16sp"
                    android:textStyle="bold" />"""
new2 = """                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="horizontal"
                    android:gravity="center_vertical">

                    <TextView
                        android:id="@+id/txtRecentTitle"
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_weight="1"
                        android:text="@string/recent_title"
                        android:textSize="16sp"
                        android:textStyle="bold" />

                    <TextView
                        android:id="@+id/txtRecentArrow"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:paddingStart="10dp"
                        android:paddingEnd="2dp"
                        android:text="\u2192"
                        android:textSize="20sp"
                        android:textStyle="bold" />
                </LinearLayout>"""
assert x.count(old2) == 1
open(L, "w", encoding="utf-8").write(x.replace(old2, new2))
print("home cards + arrow done")
