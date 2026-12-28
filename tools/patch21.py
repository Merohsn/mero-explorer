import io

# ---------- 1. one radius for every dialog, applied through the theme
p = '/workspace/mero-explorer/app/src/main/res/values/styles.xml'
s = open(p, encoding='utf-8').read()
s = s.replace("""        <item name="android:statusBarColor">@android:color/transparent</item>
    </style>""",
"""        <item name="android:statusBarColor">@android:color/transparent</item>
        <!-- Every dialog in the app, including the confirmations, the pickers and the progress
             windows, takes its shape from here, so they all share one curve. -->
        <item name="alertDialogTheme">@style/MeroDialog</item>
        <item name="materialAlertDialogTheme">@style/MeroDialog</item>
    </style>

    <style name="MeroDialog" parent="ThemeOverlay.Material3.MaterialAlertDialog">
        <item name="android:windowBackground">@drawable/bg_dialog</item>
        <item name="android:background">@drawable/bg_dialog</item>
        <item name="shapeAppearanceOverlay">@style/MeroShape</item>
        <item name="colorSurface">@color/dialog_bg</item>
    </style>

    <!-- The same 20dp the app's own cards use, so there is one curve and not two. -->
    <style name="MeroShape" parent="">
        <item name="cornerFamily">rounded</item>
        <item name="cornerSize">20dp</item>
    </style>""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- 2. the dialog surface colour, light and night
open('/workspace/mero-explorer/app/src/main/res/drawable/bg_dialog.xml', 'w', encoding='utf-8').write(
'''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android"
    android:shape="rectangle">
    <solid android:color="@color/dialog_bg" />
    <corners android:radius="20dp" />
</shape>
''')

p = '/workspace/mero-explorer/app/src/main/res/values/colors.xml'
s = open(p, encoding='utf-8').read()
s = s.replace("""    <color name="ic_launcher_background">#FFFFFF</color>""",
"""    <color name="ic_launcher_background">#FFFFFF</color>
    <color name="dialog_bg">#FFFFFF</color>""")
open(p, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/res/values-night/colors.xml'
s = open(p, encoding='utf-8').read()
s = s.replace("""    <color name="text_secondary">#B4B4C2</color>""",
"""    <color name="text_secondary">#B4B4C2</color>
    <color name="dialog_bg">#1C1C24</color>""")
open(p, 'w', encoding='utf-8').write(s)

# ---------- 3. the motion setting
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Prefs.java'
s = open(p, encoding='utf-8').read()
anchor = """    /** 0 = list, 1 = grid. */"""
add = """    /** How things move: 0 = off, 1 = spring, 2 = stack. */
    public static int motionStyle(Context context) {
        return p(context).getInt("motion", 1);
    }

    public static void setMotionStyle(Context context, int style) {
        p(context).edit().putInt("motion", style).apply();
    }

""" + anchor
assert s.count(anchor) == 1
s = s.replace(anchor, add)
open(p, 'w', encoding='utf-8').write(s)
print('theme, colours and pref done')
