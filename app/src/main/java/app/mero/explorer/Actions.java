package app.mero.explorer;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Handler;
import android.net.Uri;
import android.os.Looper;
import android.text.format.DateUtils;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The row-menu actions that more than one screen needs: Open As, Info, Share. */
final class Actions {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Actions() {
    }

    /** Open As: the same file handed over as a different type. */
    static void openAs(final Activity activity, final File file) {
        final String[] labels = {"Text", "Image", "Audio", "Video", "PDF", "Archive", "Install package", "Any"};
        final String[] types = {"text/plain", "image/*", "audio/*", "video/*", "application/pdf",
                "application/zip", "application/vnd.android.package-archive", "*/*"};
        new AlertDialog.Builder(activity)
                .setTitle(R.string.action_open_as)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        intent.setDataAndType(ExplorerProvider.uriFor(file), types[which]);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        try {
                            activity.startActivity(intent);
                        } catch (Exception e) {
                            Ui.toast(activity, activity.getString(R.string.nothing_to_open));
                        }
                    }
                })
                .show();
    }

    /** Info: the real facts, with a folder's size and item count worked out off the main thread. */
    static void info(final Activity activity, final File file) {
        final TextView body = new TextView(activity);
        body.setTextSize(13);
        body.setTextColor(Palette.text(activity));
        int pad = Palette.dp(activity, 18);
        body.setPadding(pad, pad / 2, pad, 0);
        body.setText(buildInfo(activity, file, null, null));

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(file.getName())
                .setView(body)
                .setPositiveButton(R.string.btn_ok, null)
                .create();
        dialog.show();

        if (file.isDirectory()) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final long size = Fs.size(file);
                    final int count = countChildren(file);
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            body.setText(buildInfo(activity, file, size, count));
                        }
                    });
                }
            }).start();
        }
    }

    private static int countChildren(File dir) {
        File[] children = dir.listFiles();
        return children == null ? 0 : children.length;
    }

    private static String buildInfo(Activity activity, File file, Long folderSize, Integer folderCount) {
        StringBuilder builder = new StringBuilder();
        builder.append(activity.getString(R.string.info_path)).append(": ")
                .append(file.getAbsolutePath()).append('\n');
        builder.append(activity.getString(R.string.info_type)).append(": ")
                .append(file.isDirectory() ? activity.getString(R.string.folder_label)
                        : Fs.mimeOf(file)).append('\n');

        if (file.isDirectory()) {
            builder.append(activity.getString(R.string.info_items)).append(": ")
                    .append(folderCount == null ? "…" : String.valueOf(folderCount)).append('\n');
            builder.append(activity.getString(R.string.info_size)).append(": ")
                    .append(folderSize == null ? "…" : Fs.formatSize(folderSize)).append('\n');
        } else {
            builder.append(activity.getString(R.string.info_size)).append(": ")
                    .append(Fs.formatSize(file.length())).append('\n');
        }

        builder.append(activity.getString(R.string.info_modified)).append(": ")
                .append(DateUtils.formatDateTime(activity, file.lastModified(),
                        DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME
                                | DateUtils.FORMAT_ABBREV_MONTH)).append('\n');
        if (!file.isDirectory()) {
            builder.append(activity.getString(R.string.info_permissions)).append(": ")
                    .append(file.canRead() ? "r" : "-").append(file.canWrite() ? "w" : "-")
                    .append('\n');
        }

        String lower = file.getName().toLowerCase(Locale.US);
        if (!file.isDirectory() && lower.endsWith(".apk")) {
            Apk apk = Apk.pending(file);
            apk.resolve(activity);
            builder.append('\n');
            builder.append(activity.getString(R.string.info_package)).append(": ")
                    .append(apk.packageName == null ? "?" : apk.packageName).append('\n');
            builder.append(activity.getString(R.string.info_version)).append(": ")
                    .append(apk.versionCode).append('\n');
            builder.append(activity.getString(R.string.info_installed)).append(": ")
                    .append(activity.getString(Apk.labelFor(
                            Apk.stateFor(activity, apk.packageName, apk.versionCode))));
        }
        return builder.toString();
    }

    /** Sort by: one tap sets both the field and the direction. */
    static void sortDialog(final Activity activity, final Runnable after) {
        final String[] sortLabels = {
                activity.getString(R.string.sort_name_asc), activity.getString(R.string.sort_name_desc),
                activity.getString(R.string.sort_size_asc), activity.getString(R.string.sort_size_desc),
                activity.getString(R.string.sort_date_asc), activity.getString(R.string.sort_date_desc),
                activity.getString(R.string.sort_type_asc), activity.getString(R.string.sort_type_desc)
        };
        final int current = Prefs.sortKey(activity) * 2 + (Prefs.sortAscending(activity) ? 0 : 1);
        String[] labels = new String[sortLabels.length + 1];
        for (int i = 0; i < sortLabels.length; i++) {
            labels[i] = (i == current ? "\u2713  " : "") + sortLabels[i];
        }
        // The view switch lives here too, so grid view is one tap from Sort.
        labels[sortLabels.length] = Prefs.viewMode(activity) == 1
                ? activity.getString(R.string.menu_list) : activity.getString(R.string.menu_grid);
        new AlertDialog.Builder(activity)
                .setTitle(R.string.menu_sort)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which < sortLabels.length) {
                            Prefs.setSortKey(activity, which / 2);
                            Prefs.setSortAscending(activity, which % 2 == 0);
                        } else {
                            Prefs.setViewMode(activity,
                                    Prefs.viewMode(activity) == 1 ? 0 : 1);
                        }
                        dialog.dismiss();
                        if (after != null) {
                            after.run();
                        }
                    }
                })
                .show();
    }

    /** A folder cannot be handed to another app, so it is zipped into the cache first. */
    static void shareFolder(final Activity activity, final File folder) {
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
                final File zip = new File(cache, folder.getName() + ".zip");
                boolean ok = true;
                try {
                    java.util.List<File> items = new java.util.ArrayList<>();
                    items.add(folder);
                    Fs.zip(items, zip, null);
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

    /**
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

    /** Share: the system share sheet, with a read grant for that one file. */
    static void share(Activity activity, File file) {
        if (file.isDirectory()) {
            shareFolder(activity, file);
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(file.isDirectory() ? "application/zip" : Fs.mimeOf(file));
        intent.putExtra(Intent.EXTRA_STREAM, ExplorerProvider.uriFor(file));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(Intent.createChooser(intent,
                    activity.getString(R.string.action_share)));
        } catch (Exception e) {
            Ui.toast(activity, activity.getString(R.string.failed));
        }
    }
}
