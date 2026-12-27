a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkListActivity.java'
s = open(a, encoding='utf-8').read()

# 1. The walk only runs when it is worth running: no cache yet, or the last walk is old.
old = """                // 2. The disk walk, filling in behind the list.
                List<File> found = new ArrayList<>();
                try {"""
new = """                // 2. The disk walk, filling in behind the list. It is skipped while the list
                // already knows what the last walk found, so a second open costs nothing.
                List<File> found = new ArrayList<>();
                boolean fresh = !all.isEmpty()
                        && System.currentTimeMillis() - Prefs.apkWalkAt(ApkListActivity.this)
                        < WALK_FRESH_MS;
                if (fresh) {
                    walkAt = indexAt;
                }
                try {
                    if (fresh) {
                        throw new Fs.Cancelled();
                    }"""
assert s.count(old) == 1
s = s.replace(old, new)

old2 = """                walkAt = SystemClock.elapsedRealtime() - started;
                addFiles(found);"""
new2 = """                if (!fresh) {
                    walkAt = SystemClock.elapsedRealtime() - started;
                    Prefs.setApkWalkAt(ApkListActivity.this, System.currentTimeMillis());
                }
                addFiles(found);"""
assert s.count(old2) == 1
s = s.replace(old2, new2)

s = s.replace("""    private final Map<String, Apk> index = new HashMap<>();""",
"""    /** How long a disk walk's result is trusted before the list walks again. */
    private static final long WALK_FRESH_MS = 10 * 60 * 1000L;
    private final Map<String, Apk> index = new HashMap<>();""")

# 2. A worker pool that has been shut down must not throw on the UI thread.
old3 = """        final Apk target = next;
        target.reading = true;
        workers.execute(new Runnable() {"""
new3 = """        final Apk target = next;
        target.reading = true;
        try {
            workers.execute(new Runnable() {"""
assert s.count(old3) == 1
s = s.replace(old3, new3)

old4 = """                        pump();
                    }
                });
            }
        });
    }"""
new4 = """                        pump();
                    }
                });
                }
            });
        } catch (Throwable stopping) {
            target.reading = false;
        }
    }"""
assert s.count(old4) == 1
s = s.replace(old4, new4)
open(a, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Prefs.java'
s = open(p, encoding='utf-8').read()
anchor = """    /** The timings of the last APK list open, shown in Settings so the numbers are his own. */"""
add = """    /** When the APK list last walked the disk, so a second open can skip the walk. */
    public static void setApkWalkAt(Context context, long value) {
        p(context).edit().putLong("apkWalkAt", value).apply();
    }

    public static long apkWalkAt(Context context) {
        return p(context).getLong("apkWalkAt", 0L);
    }

""" + anchor
assert s.count(anchor) == 1
s = s.replace(anchor, add)
open(p, 'w', encoding='utf-8').write(s)

g = '/workspace/mero-explorer/app/build.gradle'
s = open(g, encoding='utf-8').read()
s = s.replace('versionCode 19', 'versionCode 20').replace('versionName "1.3.15"', 'versionName "1.3.16"')
open(g, 'w', encoding='utf-8').write(s)
print('patched')
