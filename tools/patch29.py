import io, re

# ---------- 1. preferences for the gesture record
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Prefs.java'
s = open(p, encoding='utf-8').read()
anchor = """    /** The files waiting to be pasted, and whether the paste moves or copies them. */"""
add = """    /** The last gestures the app received, so a report of "nothing happened" can be checked. */
    public static void setGestureLog(Context context, String value) {
        p(context).edit().putString("gestureLog", value).apply();
    }

    public static String gestureLog(Context context) {
        return p(context).getString("gestureLog", "");
    }

""" + anchor
assert s.count(anchor) == 1
s = s.replace(anchor, add)
open(p, 'w', encoding='utf-8').write(s)

# ---------- 2. the two listings become the ones that answer a hold themselves
for path in ('/workspace/mero-explorer/app/src/main/res/layout/activity_main.xml',
             '/workspace/mero-explorer/app/src/main/res/layout/activity_category.xml'):
    s = open(path, encoding='utf-8').read()
    s = s.replace('<ListView\n                android:id="@+id/list"', '<app.mero.explorer.LongPressList\n                android:id="@+id/list"')
    s = s.replace('<GridView\n                android:id="@+id/grid"', '<app.mero.explorer.LongPressGrid\n                android:id="@+id/grid"')
    s = s.replace('<ListView\n                android:id="@+id/categoryList"', '<app.mero.explorer.LongPressList\n                android:id="@+id/categoryList"')
    s = s.replace('<GridView\n                android:id="@+id/categoryGrid"', '<app.mero.explorer.LongPressGrid\n                android:id="@+id/categoryGrid"')
    open(path, 'w', encoding='utf-8').write(s)

# ---------- 3. the app records from the first moment
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MeroApp.java'
s = open(p, encoding='utf-8').read()
if 'Diag.init' not in s:
    s = s.replace("""    public void onCreate() {""",
"""    public void onCreate() {
        Diag.init(this);""", 1)
    open(p, 'w', encoding='utf-8').write(s)
print('prefs, layouts and app init done')
