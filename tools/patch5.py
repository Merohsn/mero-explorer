a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkIcon.java'
s = open(a, encoding='utf-8').read()
old = """                if (iconId != 0) {
                    Bitmap drawn = drawableBitmap(context, res, iconId);
                    if (drawn != null) {
                        return drawn;
                    }
                    Bitmap adaptive = adaptiveBitmap(context, res, iconId);
                    if (adaptive != null) {
                        return adaptive;
                    }
                }"""
new = """                if (iconId != 0) {
                    // The layers of an adaptive icon are composed by hand first. Handing the
                    // resource to the framework is the path that answers with a grey square.
                    Bitmap adaptive = adaptiveBitmap(context, res, iconId);
                    if (adaptive != null) {
                        return adaptive;
                    }
                    Bitmap drawn = drawableBitmap(context, res, iconId);
                    if (drawn != null) {
                        return drawn;
                    }
                }"""
assert s.count(old) == 1
s = s.replace(old, new)

# The package manager's archive icon id can be missing altogether; look the launcher up by name.
old2 = """                int iconId = info.icon;
                if (iconId == 0) {
                    iconId = namedId(res, info.packageName);
                }"""
new2 = """                int iconId = info.icon;
                if (iconId == 0) {
                    iconId = namedId(res, info.packageName);
                }
                if (iconId == 0) {
                    iconId = namedId(res, null);
                }"""
assert s.count(old2) == 1
s = s.replace(old2, new2)

# namedId with a null package still has to work: getIdentifier accepts null for the package.
open(a, 'w', encoding='utf-8').write(s)
print('order fixed')
