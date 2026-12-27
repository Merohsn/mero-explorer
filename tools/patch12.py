import io

en = '/workspace/mero-explorer/app/src/main/res/values/strings.xml'
ar = '/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml'

adds = {
    'dialog_copy_to': ('Copy to', 'النسخ إلى'),
    'btn_copy_here': ('Copy here', 'انسخ هنا'),
    'selection_bar_open': ('Open', 'فتح'),
}

for path, index in ((en, 0), (ar, 1)):
    s = open(path, encoding='utf-8').read()
    for key, values in adds.items():
        if key in s:
            continue
        s = s.replace('</resources>', '    <string name="%s">%s</string>\n</resources>'
                      % (key, values[index]))
    open(path, 'w', encoding='utf-8').write(s)
print('strings added')
