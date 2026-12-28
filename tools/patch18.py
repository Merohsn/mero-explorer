import io

# --- two icons for the view switch
grid = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M4,4h7v7h-7zM13,4h7v7h-7zM4,13h7v7h-7zM13,13h7v7h-7z" />
</vector>
'''
lines = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M4,6h3v3h-3zM9,6.5h11v2h-11zM4,11h3v3h-3zM9,11.5h11v2h-11zM4,16h3v3h-3zM9,16.5h11v2h-11z" />
</vector>
'''
open('/workspace/mero-explorer/app/src/main/res/drawable/ic_grid.xml', 'w', encoding='utf-8').write(grid)
open('/workspace/mero-explorer/app/src/main/res/drawable/ic_list.xml', 'w', encoding='utf-8').write(lines)

# --- a view switch in the simple header, hidden unless a screen asks for it
p = '/workspace/mero-explorer/app/src/main/res/layout/header_simple.xml'
s = open(p, encoding='utf-8').read()
old = """    <ImageButton
        android:id="@+id/btnSimpleMore\""""
new = """    <ImageButton
        android:id="@+id/btnSimpleView"
        android:layout_width="44dp"
        android:layout_height="44dp"
        android:background="?android:attr/selectableItemBackgroundBorderless"
        android:contentDescription="@string/menu_grid"
        android:padding="11dp"
        android:scaleType="fitCenter"
        android:src="@drawable/ic_grid"
        android:visibility="gone" />

    <ImageButton
        android:id="@+id/btnSimpleMore\""""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)

# --- preferences: a view mode per screen, falling back to the app-wide one
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Prefs.java'
s = open(p, encoding='utf-8').read()
anchor = """    public static void setViewMode(Context context, int mode) {
        p(context).edit().putInt("view", mode).apply();
    }"""
add = anchor + """

    /**
     * The view a single screen keeps for itself, so Images and Videos can each be a grid or a
     * list without moving the browser or each other. -1 means it has never been set.
     */
    public static int ownViewMode(Context context, String screen) {
        return p(context).getInt("view_" + screen, -1);
    }

    public static void setOwnViewMode(Context context, String screen, int mode) {
        p(context).edit().putInt("view_" + screen, mode).apply();
    }

    /** The view a screen should use: its own if he has ever switched it, else the app's. */
    public static int viewModeFor(Context context, String screen) {
        int own = ownViewMode(context, screen);
        return own >= 0 ? own : viewMode(context);
    }"""
assert s.count(anchor) == 1
s = s.replace(anchor, add)
open(p, 'w', encoding='utf-8').write(s)
print('prefs and icons done')
