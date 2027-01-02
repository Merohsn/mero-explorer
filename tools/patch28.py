import io

# ---- category screens: the list itself answers a long press too
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        final ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);""",
"""        final ListView list = findViewById(R.id.categoryList);
        list.setAdapter(adapter);
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (grouped || position < 0 || position >= items.size()) {
                    return false;
                }
                holdPath(items.get(position).path());
                return true;
            }
        });""")
s = s.replace("""        grid.setAdapter(gridAdapter);""",
"""        grid.setAdapter(gridAdapter);
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (grouped || position < 0 || position >= items.size()) {
                    return false;
                }
                holdPath(items.get(position).path());
                return true;
            }
        });""")
open(p, 'w', encoding='utf-8').write(s)

# ---- the APK screen: same fallback
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {""",
"""        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view,
                                           int position, long id) {
                if (position < 0 || position >= shown.size()) {
                    return false;
                }
                holdApk(shown.get(position));
                return true;
            }
        });
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {""")
open(p, 'w', encoding='utf-8').write(s)

# ---- the bar can never be left invisible by a cancelled animation
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Motion.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        bar.setTranslationY(Palette.dp(bar.getContext(), 96));
        bar.setAlpha(0f);
        bar.animate().translationY(0f).alpha(1f)
                .setDuration(BAR_MS)
                .setInterpolator(style == SPRING
                        ? new OvershootInterpolator(1.1f) : new DecelerateInterpolator(1.6f))
                .start();""",
"""        bar.setTranslationY(Palette.dp(bar.getContext(), 96));
        bar.setAlpha(0f);
        bar.animate().translationY(0f).alpha(1f)
                .setDuration(BAR_MS)
                .setInterpolator(style == SPRING
                        ? new OvershootInterpolator(1.1f) : new DecelerateInterpolator(1.6f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        bar.setAlpha(1f);
                        bar.setTranslationY(0f);
                    }
                })
                .start();""")
open(p, 'w', encoding='utf-8').write(s)

# ---- the hint now points at the button he can see
for path, copied, cut in (
        ('/workspace/mero-explorer/app/src/main/res/values/strings.xml',
         'Copied. Open the folder you want, then tap the paste button at the top.',
         'Cut. Open the folder you want, then tap the paste button at the top.'),
        ('/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml',
         'تم النسخ. افتح المجلد المطلوب ثم اضغط زر اللصق بالأعلى.',
         'تم القص. افتح المجلد المطلوب ثم اضغط زر اللصق بالأعلى.')):
    s = open(path, encoding='utf-8').read()
    s = s.replace('<string name="hint_copied">Copied. Open the folder you want, tap +, then Paste here.</string>',
                  '<string name="hint_copied">%s</string>' % copied)
    s = s.replace('<string name="hint_cut">Cut. Open the folder you want, tap +, then Paste here.</string>',
                  '<string name="hint_cut">%s</string>' % cut)
    if 'tap the paste button' in s or 'زر اللصق' in s:
        pass
    else:
        # the Arabic file uses its own wording; replace by name
        import re
        s = re.sub(r'<string name="hint_copied">[^<]*</string>',
                   '<string name="hint_copied">%s</string>' % copied, s)
        s = re.sub(r'<string name="hint_cut">[^<]*</string>',
                   '<string name="hint_cut">%s</string>' % cut, s)
    open(path, 'w', encoding='utf-8').write(s)
print('category, apk, motion and hints done')
