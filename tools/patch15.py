p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()

# ---- grid folder tile: a tick badge and a tap that ticks
s = s.replace("""            frame.addView(image);
            tile.addView(frame);""",
"""            frame.addView(image);

            ImageView tick = new ImageView(CategoryActivity.this);
            int tickSize = Palette.dp(CategoryActivity.this, 26);
            FrameLayout.LayoutParams tickParams = new FrameLayout.LayoutParams(tickSize, tickSize);
            tickParams.gravity = Gravity.TOP | Gravity.END;
            tickParams.setMargins(0, Palette.dp(CategoryActivity.this, 6),
                    Palette.dp(CategoryActivity.this, 6), 0);
            tick.setLayoutParams(tickParams);
            tick.setImageResource(R.drawable.ic_check);
            tick.setColorFilter(0xFFFFFFFF);
            tick.setBackground(Palette.rounded(CategoryActivity.this,
                    Palette.accent(CategoryActivity.this), 13f));
            int tickPad = Palette.dp(CategoryActivity.this, 5);
            tick.setPadding(tickPad, tickPad, tickPad, tickPad);
            boolean ticked = picked.contains(folder.dir.getAbsolutePath());
            tick.setVisibility(selecting && ticked ? View.VISIBLE : View.GONE);
            frame.addView(tick);

            tile.addView(frame);""")

s = s.replace("""            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }
            });
            return tile;""",
"""            tile.setBackgroundColor(ticked ? Palette.selection(CategoryActivity.this)
                    : Color.TRANSPARENT);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                    return true;
                }
            });
            return tile;""")

# ---- list folder row: a tick box and a tap that ticks
s = s.replace("""            texts.addView(detail);
            row.addView(texts);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.openFolder(CategoryActivity.this, folder.dir);
                }
            });
            return row;""",
"""            texts.addView(detail);
            row.addView(texts);

            CheckBox check = new CheckBox(CategoryActivity.this);
            boolean ticked = picked.contains(folder.dir.getAbsolutePath());
            check.setChecked(ticked);
            check.setClickable(false);
            check.setFocusable(false);
            check.setButtonTintList(ColorStateList.valueOf(Palette.accent(CategoryActivity.this)));
            check.setVisibility(selecting ? View.VISIBLE : View.GONE);
            row.addView(check);
            row.setBackgroundColor(ticked ? Palette.selection(CategoryActivity.this)
                    : Color.TRANSPARENT);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    tapItem(folder.dir.getAbsolutePath());
                    return true;
                }
            });
            return row;""")

# ---- keep the ticks on screen when the list is rebuilt
s = s.replace("""            ((ListView) findViewById(R.id.categoryList)).setAdapter(adapter);
            adapter.notifyDataSetChanged();
            status.setText(getString(R.string.items_count, items.size()));
        }
        applyViewMode();
    }""",
"""            ((ListView) findViewById(R.id.categoryList)).setAdapter(adapter);
            adapter.notifyDataSetChanged();
            status.setText(getString(R.string.items_count, items.size()));
        }
        applyViewMode();
        applySelection();
    }""")
open(p, 'w', encoding='utf-8').write(s)
print('folder adapters patched')
