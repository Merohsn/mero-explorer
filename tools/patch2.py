a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Apk.java'
s = open(a, encoding='utf-8').read()
old = """    void resolve(Context context) {
        synchronized (this) {
            if (resolved || reading) {
                return;
            }
            reading = true;
        }
        try {"""
new = """    void resolve(Context context) {
        if (resolved) {
            return;
        }
        try {"""
assert s.count(old) == 1
s = s.replace(old, new)
old2 = """            state = stateFor(context, packageName, versionCode);
            resolved = true;
        } finally {
            synchronized (this) {
                reading = false;
            }
        }
    }"""
new2 = """            state = stateFor(context, packageName, versionCode);
            resolved = true;
        } finally {
            reading = false;
        }
    }"""
assert s.count(old2) == 1
s = s.replace(old2, new2)
open(a, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Prefs.java'
s = open(p, encoding='utf-8').read()
anchor = """    /** 0 = list, 1 = grid. */"""
add = """    /** The timings of the last APK list open, shown in Settings so the numbers are his own. */
    public static void setApkTiming(Context context, String value) {
        p(context).edit().putString("apkTiming", value).apply();
    }

    public static String apkTiming(Context context) {
        return p(context).getString("apkTiming", "");
    }

    /** 0 = list, 1 = grid. */"""
assert s.count(anchor) == 1
s = s.replace(anchor, add)
open(p, 'w', encoding='utf-8').write(s)
print('ok')
