import re

# --- 1. the category layout gets an id for its content frame, and room under the list for the bar
p = '/workspace/mero-explorer/app/src/main/res/layout/activity_category.xml'
s = open(p, encoding='utf-8').read()
s = s.replace("""    <FrameLayout
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1">""",
"""    <FrameLayout
        android:id="@+id/categoryContent"
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1">""")
s = s.replace("""        <ListView
            android:id="@+id/categoryList"
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:divider="@null"
            android:dividerHeight="0dp" />""",
"""        <ListView
            android:id="@+id/categoryList"
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:divider="@null"
            android:dividerHeight="0dp"
            android:paddingBottom="96dp"
            android:clipToPadding="false" />""")
s = s.replace("""            android:padding="8dp"
            android:clipToPadding="false"
            android:visibility="gone" />""",
"""            android:padding="8dp"
            android:paddingBottom="96dp"
            android:clipToPadding="false"
            android:visibility="gone" />""")
open(p, 'w', encoding='utf-8').write(s)

# --- 2. the APK row gets a tick box
p = '/workspace/mero-explorer/app/src/main/res/layout/row_apk.xml'
s = open(p, encoding='utf-8').read()
s = s.replace("""    <FrameLayout
        android:layout_width="52dp"
        android:layout_height="56dp">""",
"""    <CheckBox
        android:id="@+id/apkCheck"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:clickable="false"
        android:focusable="false"
        android:visibility="gone" />

    <FrameLayout
        android:layout_width="52dp"
        android:layout_height="56dp">""")
open(p, 'w', encoding='utf-8').write(s)
print('layouts patched')
