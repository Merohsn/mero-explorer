p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SettingsActivity.java'
s = open(p, encoding='utf-8').read()
old = """        content.addView(row(R.drawable.ic_crash, getString(R.string.settings_crashes),"""
new = """        content.addView(row(R.drawable.ic_recent, getString(R.string.settings_gestures),
                getString(R.string.settings_gestures_summary), null, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showGestures();
                    }
                }));

        content.addView(row(R.drawable.ic_crash, getString(R.string.settings_crashes),"""
assert s.count(old) == 1
s = s.replace(old, new)

s = s.replace("""    private View row(int iconRes, String title, String subtitle, View accessory,""",
"""    /**
     * What the app last received and what it did with it. This is how a "nothing happened" report
     * gets answered by looking: the line either shows the hold arriving, or shows what arrived
     * instead, and either way nobody has to guess.
     */
    private void showGestures() {
        String text = Diag.dump();
        final TextView body = new TextView(this);
        body.setText(text);
        body.setTextSize(12);
        body.setTextIsSelectable(true);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setTextColor(Palette.text(this));
        int pad = Palette.dp(this, 14);
        body.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_gestures)
                .setView(new android.widget.ScrollView(this) {{
                    addView(body);
                }})
                .setNegativeButton(R.string.btn_close, null)
                .setNeutralButton(R.string.crash_copy, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        android.content.ClipboardManager clipboard =
                                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(
                                    getString(R.string.settings_gestures), Diag.dump()));
                            Ui.toast(SettingsActivity.this, getString(R.string.crash_copied));
                        }
                    }
                })
                .show();
    }

    private View row(int iconRes, String title, String subtitle, View accessory,""")
open(p, 'w', encoding='utf-8').write(s)

strings = {
    'settings_gestures': ('Last gestures', 'آخر الإيماءات'),
    'settings_gestures_summary': ('What the app received and what it did', 'ما وصل التطبيق وما فعله'),
}
for path, index in (('/workspace/mero-explorer/app/src/main/res/values/strings.xml', 0),
                    ('/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml', 1)):
    s = open(path, encoding='utf-8').read()
    for key, values in strings.items():
        if key in s:
            continue
        s = s.replace('</resources>', '    <string name="%s">%s</string>\n</resources>'
                      % (key, values[index]))
    open(path, 'w', encoding='utf-8').write(s)
print('settings entry added')
