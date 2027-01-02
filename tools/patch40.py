p = '/workspace/mero-explorer/app/src/main/res/layout/activity_main.xml'
s = open(p, encoding='utf-8').read()
old = """            <ImageButton
                android:id="@+id/btnMore\""""
new = """            <ImageButton
                android:id="@+id/btnSelect"
                android:layout_width="42dp"
                android:layout_height="42dp"
                android:background="?android:attr/selectableItemBackgroundBorderless"
                android:contentDescription="@string/action_select"
                android:padding="10dp"
                android:scaleType="fitCenter"
                android:src="@drawable/ic_check" />

            <ImageButton
                android:id="@+id/btnMore\""""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        btnMore.setOnClickListener(new View.OnClickListener() {""",
"""        ImageButton select = findViewById(R.id.btnSelect);
        select.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectionMode) {
                    Diag.note("select button: leaving selection");
                    exitSelection();
                    return;
                }
                selectionMode = true;
                selectedPaths.clear();
                setSelectionMode(true);
                notifyBoth();
                updateHeader();
                Diag.note("select button: selection on, nothing ticked yet");
            }
        });

        btnMore.setOnClickListener(new View.OnClickListener() {""")
s = s.replace("""        btnMore.setColorFilter(textColour);""",
"""        btnMore.setColorFilter(textColour);
        ImageButton selectButton = findViewById(R.id.btnSelect);
        if (selectButton != null) {
            selectButton.setColorFilter(selectionMode ? accent : textColour);
        }""")
open(p, 'w', encoding='utf-8').write(s)
print('select button added')
