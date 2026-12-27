L = "/workspace/mero-explorer/app/src/main/res/layout/activity_main.xml"
M = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java"
D = "/workspace/mero-explorer/app/src/main/res/drawable/"

open(D + "ic_menu.xml", "w", encoding="utf-8").write('''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M3,6h18v2.4H3zM3,10.8h18v2.4H3zM3,15.6h18V18H3z" />
</vector>
''')

open(D + "ic_home.xml", "w", encoding="utf-8").write('''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M12,3L2,12h3v9h6v-6h2v6h6v-9h3z" />
</vector>
''')

open(D + "ic_close.xml", "w", encoding="utf-8").write('''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M18.3,5.7l-1.4,-1.4L12,9.2 7.1,4.3 5.7,5.7 10.6,10.6 5.7,15.5l1.4,1.4L12,12l4.9,4.9 1.4,-1.4L13.4,10.6z" />
</vector>
''')

x = open(L, encoding="utf-8").read()
start = x.index("    <LinearLayout\n        android:id=\"@+id/header\"")
end = x.index("    <EditText\n        android:id=\"@+id/searchBar\"")
header = '''    <LinearLayout
        android:id="@+id/header"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginStart="10dp"
        android:layout_marginEnd="10dp"
        android:layout_marginTop="6dp"
        android:orientation="vertical"
        android:paddingStart="2dp"
        android:paddingEnd="2dp"
        android:paddingTop="4dp">

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:gravity="center_vertical"
            android:orientation="horizontal">

            <ImageButton
                android:id="@+id/btnBack"
                android:layout_width="44dp"
                android:layout_height="44dp"
                android:background="?android:attr/selectableItemBackgroundBorderless"
                android:contentDescription="@string/menu_settings"
                android:padding="11dp"
                android:scaleType="fitCenter"
                android:src="@drawable/ic_menu" />

            <ImageButton
                android:id="@+id/btnHome"
                android:layout_width="40dp"
                android:layout_height="40dp"
                android:background="?android:attr/selectableItemBackgroundBorderless"
                android:contentDescription="@string/roots_title"
                android:padding="10dp"
                android:scaleType="fitCenter"
                android:src="@drawable/ic_home" />

            <LinearLayout
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:gravity="center_vertical"
                android:orientation="horizontal"
                android:paddingStart="4dp"
                android:paddingEnd="2dp">

                <ImageView
                    android:id="@+id/chipIcon"
                    android:layout_width="20dp"
                    android:layout_height="20dp"
                    android:scaleType="fitCenter"
                    android:src="@drawable/ic_folder" />

                <LinearLayout
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_weight="1"
                    android:orientation="vertical"
                    android:paddingStart="8dp">

                    <TextView
                        android:id="@+id/txtTitle"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:ellipsize="end"
                        android:maxLines="1"
                        android:textSize="17sp"
                        android:textStyle="bold" />

                    <TextView
                        android:id="@+id/txtSub"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:ellipsize="middle"
                        android:maxLines="1"
                        android:textSize="11sp" />
                </LinearLayout>

                <ImageButton
                    android:id="@+id/btnUp"
                    android:layout_width="30dp"
                    android:layout_height="30dp"
                    android:background="?android:attr/selectableItemBackgroundBorderless"
                    android:contentDescription="@string/action_back"
                    android:padding="7dp"
                    android:scaleType="fitCenter"
                    android:src="@drawable/ic_close" />
            </LinearLayout>

            <ImageButton
                android:id="@+id/btnSearchGo"
                android:layout_width="42dp"
                android:layout_height="42dp"
                android:background="?android:attr/selectableItemBackgroundBorderless"
                android:contentDescription="@string/action_search"
                android:padding="10dp"
                android:scaleType="fitCenter"
                android:src="@drawable/ic_search" />

            <ImageButton
                android:id="@+id/btnMore"
                android:layout_width="42dp"
                android:layout_height="42dp"
                android:background="?android:attr/selectableItemBackgroundBorderless"
                android:contentDescription="@string/menu_settings"
                android:padding="10dp"
                android:scaleType="fitCenter"
                android:src="@drawable/ic_more" />
        </LinearLayout>

        <View
            android:id="@+id/tabUnderline"
            android:layout_width="64dp"
            android:layout_height="3dp"
            android:layout_marginStart="84dp"
            android:layout_marginTop="2dp" />
    </LinearLayout>

'''
x = x[:start] + header + x[end:]
open(L, "w", encoding="utf-8").write(x)
print("header layout")

m = open(M, encoding="utf-8").read()

m = m.replace("""        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goUp();
            }
        });""",
"""        // The bar follows his MiXplorer screenshot: menu, home, the place he is in with an X,
        // the magnifier and the three dots.
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });
        ImageButton btnHome = findViewById(R.id.btnHome);
        btnHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent home = new Intent(MainActivity.this, HomeActivity.class);
                home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(home);
            }
        });
        findViewById(R.id.btnUp).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goUp();
            }
        });
        findViewById(R.id.btnSearchGo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchBar.setVisibility(View.VISIBLE);
                searchBar.requestFocus();
                showKeyboard();
            }
        });""")

m = m.replace("""        header.setBackgroundColor(Palette.primaryContainer(this));""",
"""        header.setBackground(Palette.rounded(this, Palette.primaryContainer(this), 20f));
        ImageView chipIcon = findViewById(R.id.chipIcon);
        chipIcon.setColorFilter(accent);
        View underline = findViewById(R.id.tabUnderline);
        underline.setBackground(Palette.rounded(this, accent, 2f));
        ((ImageButton) findViewById(R.id.btnHome)).setColorFilter(textColour);
        ((ImageButton) findViewById(R.id.btnSearchGo)).setColorFilter(textColour);
        ((ImageButton) findViewById(R.id.btnUp)).setColorFilter(Palette.textDim(this));""")
open(M, "w", encoding="utf-8").write(m)
print("main bar wired")
