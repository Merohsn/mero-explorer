p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SettingsActivity.java'
s = open(p, encoding='utf-8').read()
old = """        String timing = Prefs.apkTiming(this);"""
new = """        // The last gesture, on the screen itself: one screenshot answers the question.
        String last = Diag.tail(1);
        if (last != null && last.trim().length() > 0) {
            TextView gesture = new TextView(this);
            gesture.setText(last.trim());
            gesture.setTextSize(11);
            gesture.setTextColor(dim);
            gesture.setGravity(Gravity.CENTER);
            gesture.setPadding(Palette.dp(this, 12), Palette.dp(this, 10),
                    Palette.dp(this, 12), 0);
            content.addView(gesture);
        }

        String timing = Prefs.apkTiming(this);"""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)
print('last gesture on settings')
