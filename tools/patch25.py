p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/FileGridAdapter.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        final Item item = items.get(position);""",
"""        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationY(0f);
        final Item item = items.get(position);""", 1)
open(p, 'w', encoding='utf-8').write(s)

# ---- the browser staggers whichever view is on screen
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""    /** The contents arriving: after the rows are in the adapter, never before. */
    private void animateIn() {
        Motion.enter(contentView, movingForward);
    }""",
"""    /** The contents arriving: after the rows are in the adapter, never before. */
    private void animateIn() {
        Motion.enter(contentView, movingForward);
        final android.widget.AbsListView showing = Prefs.viewMode(this) == 1 ? grid : list;
        showing.post(new Runnable() {
            @Override
            public void run() {
                Motion.stagger(showing);
            }
        });
    }""")
open(p, 'w', encoding='utf-8').write(s)

# ---- the category screens stagger too
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""        Motion.enter(contentFrame, true);
    }""",
"""        Motion.enter(contentFrame, true);
        final android.widget.AbsListView showing = Prefs.viewModeFor(this, viewKey) == 1
                ? grid : (ListView) findViewById(R.id.categoryList);
        showing.post(new Runnable() {
            @Override
            public void run() {
                Motion.stagger(showing);
            }
        });
    }""", 1)
open(p, 'w', encoding='utf-8').write(s)

# ---- the APK screen staggers once, when its list first appears
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""                    if (!arrived) {
                        arrived = true;
                        Motion.enter(contentFrame, true);
                    }""",
"""                    if (!arrived) {
                        arrived = true;
                        Motion.enter(contentFrame, true);
                        list.post(new Runnable() {
                            @Override
                            public void run() {
                                Motion.stagger(list);
                            }
                        });
                    }""")
open(p, 'w', encoding='utf-8').write(s)
print('stagger hooked')
