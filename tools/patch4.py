a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ApkIcon.java'
s = open(a, encoding='utf-8').read()
s = s.replace("import org.xmlpull.v1.XmlPullParser;\n", "")
s = s.replace("import android.content.res.Resources;",
              "import android.content.res.Resources;\nimport android.content.res.XmlResourceParser;")
s = s.replace("        XmlPullParser parser = null;", "        XmlResourceParser parser = null;")
s = s.replace("while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {",
              "while ((event = parser.next()) != XmlResourceParser.END_DOCUMENT) {")
s = s.replace("if (event != XmlPullParser.START_TAG) {", "if (event != XmlResourceParser.START_TAG) {")
open(a, 'w', encoding='utf-8').write(s)

p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Actions.java'
s = open(p, encoding='utf-8').read()
old = """            Apk apk = Apk.read(activity, file);"""
new = """            Apk apk = Apk.pending(file);
            apk.resolve(activity);"""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)
print('fixed')
