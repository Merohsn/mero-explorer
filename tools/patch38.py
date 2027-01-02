p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/MainActivity.java'
s = open(p, encoding='utf-8').read()
old = """        Diag.note("selection on, 1 ticked, bar " + (selectionBar == null ? "missing"
                : selectionBar.getVisibility() == View.VISIBLE ? "visible" : "hidden"));
    }"""
new = """        Diag.note("selection on, 1 ticked, bar " + (selectionBar == null ? "missing"
                : selectionBar.getVisibility() == View.VISIBLE ? "visible" : "hidden"));
        // A moment later, say what the selection actually is: this is what shows anything that
        // clears it straight after it is made.
        final String ticked = item.file.getName();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                Diag.note("a moment later: selection " + (selectionMode ? "on" : "off")
                        + ", ticks " + selectedPaths.size() + ", was " + ticked);
            }
        }, 350);
    }"""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)

# the same after-the-fact check on the category screens
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/CategoryActivity.java'
s = open(p, encoding='utf-8').read()
old = """    private void applySelection() {"""
new = """    private void noteSelectionLater() {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                Diag.note("a moment later: selecting " + (selecting ? "on" : "off")
                        + ", ticks " + picked.size());
            }
        }, 350);
    }

    private void applySelection() {"""
assert s.count(old) == 1
s = s.replace(old, new)
s = s.replace("""        selecting = true;
        applySelection();
    }

    /** Inside the mode a single tap ticks and unticks. */""",
"""        selecting = true;
        applySelection();
        noteSelectionLater();
    }

    /** Inside the mode a single tap ticks and unticks. */""")
open(p, 'w', encoding='utf-8').write(s)
print('after-hold check added')
