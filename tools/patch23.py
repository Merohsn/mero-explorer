p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/SettingsActivity.java'
s = open(p, encoding='utf-8').read()
old = """        // ---- General
        section(R.string.settings_general_group);"""
new = """        // ---- Motion
        section(R.string.settings_motion_group);

        content.addView(row(R.drawable.ic_recent, getString(R.string.settings_motion),
                getString(R.string.settings_motion_summary), null, null));

        RadioGroup motion = new RadioGroup(this);
        motion.setOrientation(RadioGroup.VERTICAL);
        motion.setPadding(0, Palette.dp(this, 2), 0, Palette.dp(this, 8));
        int motionNow = Prefs.motionStyle(this);
        RadioButton off = modeButton(R.string.motion_off, motionNow == Motion.OFF);
        RadioButton spring = modeButton(R.string.motion_spring, motionNow == Motion.SPRING);
        RadioButton stack = modeButton(R.string.motion_stack, motionNow == Motion.STACK);
        off.setId(View.generateViewId());
        spring.setId(View.generateViewId());
        stack.setId(View.generateViewId());
        motion.addView(off);
        motion.addView(spring);
        motion.addView(stack);
        content.addView(motion);
        final int offId = off.getId();
        final int springId = spring.getId();
        final int stackId = stack.getId();
        motion.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                int style = checkedId == offId ? Motion.OFF
                        : checkedId == stackId ? Motion.STACK : Motion.SPRING;
                Prefs.setMotionStyle(SettingsActivity.this, style);
                // Show what he picked, on the picker itself, rather than asking him to go and look.
                group.setAlpha(0.4f);
                group.animate().alpha(1f).setDuration(220)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                        .start();
            }
        });

        // ---- General
        section(R.string.settings_general_group);"""
assert s.count(old) == 1
s = s.replace(old, new)
open(p, 'w', encoding='utf-8').write(s)

strings = {
    'settings_motion_group': ('Motion', 'الحركة'),
    'settings_motion': ('Animation', 'الحركة'),
    'settings_motion_summary': ('How folders and the selection bar arrive', 'كيف تظهر المجلدات وشريط التحديد'),
    'motion_off': ('Off', 'بلا حركة'),
    'motion_spring': ('Spring, arrives with a little bounce', 'نابضة، تصل بارتداد خفيف'),
    'motion_stack': ('Stack, contents slide in as a stack', 'متراكمة، المحتويات تنزلق ككومة'),
}
for path, index in (('/workspace/mero-explorer/app/src/main/res/values/strings.xml', 0),
                    ('/workspace/mero-explorer/app/src/main/res/values-ar/strings.xml', 1)):
    s = open(path, encoding='utf-8').read()
    for key, values in strings.items():
        if key in s:
            continue
        s = s.replace('</resources>', '    <string name="%s">%s</string>\n</resources>'
                      % (key, values[index]))
    open(path, 'w', encoding='utf-8').write(s)
print('settings motion added')
