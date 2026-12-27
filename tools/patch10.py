a = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Actions.java'
s = open(a, encoding='utf-8').read()

s = s.replace("""import java.io.File;
import java.util.Locale;""",
"""import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;""")

s = s.replace("""import android.os.Looper;
import android.text.format.DateUtils;""",
"""import android.net.Uri;
import android.os.Looper;
import android.text.format.DateUtils;""")

old = """    /** Share: the system share sheet, with a read grant for that one file. */"""
new = """    /**
     * Share: the whole selection at once. Plain files travel as themselves; a selection with a
     * folder in it travels as one zip, because another app cannot take a folder as it stands.
     */
    static void shareSelection(final Activity activity, final List<File> files) {
        if (files == null || files.isEmpty()) {
            Ui.toast(activity, activity.getString(R.string.nothing_selected));
            return;
        }
        if (files.size() == 1) {
            share(activity, files.get(0));
            return;
        }
        boolean folder = false;
        for (File file : files) {
            if (file.isDirectory()) {
                folder = true;
                break;
            }
        }
        if (!folder) {
            Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
            intent.setType("*/*");
            ArrayList<Uri> uris = new ArrayList<>();
            for (File file : files) {
                uris.add(ExplorerProvider.uriFor(file));
            }
            intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {
                activity.startActivity(Intent.createChooser(intent,
                        activity.getString(R.string.action_share)));
            } catch (Exception e) {
                Ui.toast(activity, activity.getString(R.string.failed));
            }
            return;
        }

        final AlertDialog progress = new AlertDialog.Builder(activity)
                .setMessage(R.string.preparing_share)
                .setCancelable(false)
                .create();
        progress.show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                File cache = new File(activity.getCacheDir(), "share");
                if (!cache.exists()) {
                    cache.mkdirs();
                }
                final File zip = new File(cache, "selection-"
                        + System.currentTimeMillis() + ".zip");
                boolean ok = true;
                try {
                    Fs.zip(files, zip, null);
                } catch (Throwable t) {
                    ok = false;
                }
                final boolean success = ok;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            progress.dismiss();
                        } catch (Throwable ignored) {
                        }
                        if (!success) {
                            Ui.toast(activity, activity.getString(R.string.failed));
                            return;
                        }
                        Intent intent = new Intent(Intent.ACTION_SEND);
                        intent.setType("application/zip");
                        intent.putExtra(Intent.EXTRA_STREAM, ExplorerProvider.uriFor(zip));
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        try {
                            activity.startActivity(Intent.createChooser(intent,
                                    activity.getString(R.string.action_share)));
                        } catch (Exception e) {
                            Ui.toast(activity, activity.getString(R.string.failed));
                        }
                    }
                });
            }
        }).start();
    }

    /** Share: the system share sheet, with a read grant for that one file. */"""
assert s.count(old) == 1
s = s.replace(old, new)
open(a, 'w', encoding='utf-8').write(s)
print('share added')
