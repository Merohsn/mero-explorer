import io

# ---------------- 1. the clipboard lives in preferences, so it survives leaving the folder
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Prefs.java'
s = open(p, encoding='utf-8').read()
anchor = """    /** How things move: 0 = off, 1 = spring, 2 = stack. */"""
add = """    /** The files waiting to be pasted, and whether the paste moves or copies them. */
    public static void setClipboard(Context context, java.util.List<String> paths, int mode) {
        StringBuilder text = new StringBuilder();
        for (String path : paths) {
            text.append(path).append('\\n');
        }
        p(context).edit().putString("clipboard", text.toString())
                .putInt("clipboardMode", mode).apply();
    }

    public static java.util.List<String> clipboard(Context context) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String text = p(context).getString("clipboard", "");
        if (text == null || text.length() == 0) {
            return out;
        }
        for (String line : text.split("\\n")) {
            if (line.length() > 0) {
                out.add(line);
            }
        }
        return out;
    }

    /** 0 = nothing waiting, 1 = copy, 2 = move. */
    public static int clipboardMode(Context context) {
        return p(context).getInt("clipboardMode", 0);
    }

    public static void clearClipboard(Context context) {
        p(context).edit().remove("clipboard").remove("clipboardMode").apply();
    }

""" + anchor
assert s.count(anchor) == 1
s = s.replace(anchor, add)
open(p, 'w', encoding='utf-8').write(s)

# ---------------- 2. a paste button in the header, shown only while something is waiting
p = '/workspace/mero-explorer/app/src/main/res/layout/header_simple.xml'
s = open(p, encoding='utf-8').read()
old = """    <ImageButton
        android:id="@+id/btnSimpleView\""""
new = """    <ImageButton
        android:id="@+id/btnSimplePaste"
        android:layout_width="44dp"
        android:layout_height="44dp"
        android:background="?android:attr/selectableItemBackgroundBorderless"
        android:contentDescription="@string/action_paste_here"
        android:padding="10dp"
        android:scaleType="fitCenter"
        android:src="@drawable/ic_paste"
        android:visibility="gone" />

    <ImageButton
        android:id="@+id/btnSimpleView\""""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)

# ---------------- 3. a clipboard glyph
open('/workspace/mero-explorer/app/src/main/res/drawable/ic_paste.xml', 'w', encoding='utf-8').write(
'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M16,4h-1.2c-0.4,-1.2 -1.5,-2 -2.8,-2s-2.4,0.8 -2.8,2H8C6.9,4 6,4.9 6,6v14c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM12,4c0.6,0 1,0.4 1,1s-0.4,1 -1,1 -1,-0.4 -1,-1 0.4,-1 1,-1zM16,20H8V6h1v3h6V6h1v14z" />
</vector>
''')
print('clipboard pref, header button and icon done')
