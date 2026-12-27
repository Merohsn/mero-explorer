p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SettingsActivity.java'
s = open(p, encoding='utf-8').read()
old = """        TextView version = new TextView(this);
        version.setText(getString(R.string.settings_version, versionName()));
        version.setTextSize(12);
        version.setTextColor(dim);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, Palette.dp(this, 24), 0, 0);
        content.addView(version);"""
new = """        TextView version = new TextView(this);
        version.setText(getString(R.string.settings_version, versionName()));
        version.setTextSize(12);
        version.setTextColor(dim);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, Palette.dp(this, 24), 0, 0);
        content.addView(version);

        String timing = Prefs.apkTiming(this);
        if (timing != null && timing.length() > 0) {
            TextView measured = new TextView(this);
            measured.setText(getString(R.string.settings_apk_timing, timing));
            measured.setTextSize(11);
            measured.setTextColor(dim);
            measured.setGravity(Gravity.CENTER);
            measured.setPadding(Palette.dp(this, 12), Palette.dp(this, 6),
                    Palette.dp(this, 12), 0);
            content.addView(measured);
        }"""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)

r = '/workspace/mero-explorer/app/src/main/res/values/strings.xml'
s = open(r, encoding='utf-8').read()
if 'settings_apk_timing' not in s:
    s = s.replace('</resources>', '''    <string name="settings_apk_timing">APK list last open: %1$s</string>
</resources>''')
    open(r, 'w', encoding='utf-8').write(s)
print('settings patched')
