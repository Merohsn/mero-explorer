package app.mero.explorer;

import android.app.Activity;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * What the selection bar does on any screen: delete, move to a folder, copy to a folder, and the
 * progress dialog every one of them runs behind. Kept in one place so the browser and the
 * category screens act the same way on the same ticked items.
 */
final class SelectionActions {

    interface Op {
        void run(Fs.Progress progress) throws Exception;
    }

    private interface FolderPicked {
        void onPicked(File folder);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private SelectionActions() {
    }

    /** Deletes the ticked items, to the bin, after one confirmation. */
    static void delete(final Activity activity, final List<File> files, final Runnable after) {
        if (files == null || files.isEmpty()) {
            Ui.toast(activity, activity.getString(R.string.nothing_selected));
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(activity.getString(R.string.confirm_delete_body, files.size()))
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        runOp(activity, R.string.op_delete_title, new Op() {
                            @Override
                            public void run(Fs.Progress progress) {
                                for (File file : files) {
                                    if (progress.cancelled()) {
                                        throw new Fs.Cancelled();
                                    }
                                    if (!Trash.moveToBin(activity, file)) {
                                        throw new RuntimeException(file.getName());
                                    }
                                }
                            }
                        }, new Runnable() {
                            @Override
                            public void run() {
                                if (after != null) {
                                    after.run();
                                }
                                Ui.toast(activity, activity.getString(R.string.moved_to_bin));
                            }
                        });
                    }
                })
                .show();
    }

    /** Moves the ticked items into a folder he picks. */
    static void moveTo(final Activity activity, final List<File> files, File start,
                       final Runnable after) {
        pickFolder(activity, files, start, R.string.dialog_move_to, R.string.btn_move_here,
                R.string.op_move_title, true, after);
    }

    /** Copies the ticked items into a folder he picks. */
    static void copyTo(final Activity activity, final List<File> files, File start,
                       final Runnable after) {
        pickFolder(activity, files, start, R.string.dialog_copy_to, R.string.btn_copy_here,
                R.string.op_copy_title, false, after);
    }

    private static void pickFolder(final Activity activity, final List<File> files, File start,
                                   int titleRes, int positiveRes, final int opTitleRes,
                                   final boolean move, final Runnable after) {
        if (files == null || files.isEmpty()) {
            Ui.toast(activity, activity.getString(R.string.nothing_selected));
            return;
        }
        if (start == null) {
            start = android.os.Environment.getExternalStorageDirectory();
        }
        if (start == null) {
            return;
        }

        final File[] here = {start};
        final List<File> shown = new ArrayList<File>();
        final ArrayAdapter<String> rows = new ArrayAdapter<String>(activity,
                android.R.layout.simple_list_item_1);
        final TextView crumb = new TextView(activity);
        final ListView picker = new ListView(activity);
        final Runnable[] fill = new Runnable[1];
        fill[0] = new Runnable() {
            @Override
            public void run() {
                File dir = here[0];
                crumb.setText(dir.getAbsolutePath());
                shown.clear();
                rows.clear();
                File parent = dir.getParentFile();
                if (parent != null) {
                    shown.add(parent);
                    rows.add("..  " + (parent.getName() == null ? "/" : parent.getName()));
                }
                List<File> dirs = new ArrayList<File>();
                File[] children = dir.listFiles();
                if (children != null) {
                    for (File child : children) {
                        if (child.isDirectory() && (Prefs.showHidden(activity)
                                || !child.getName().startsWith("."))) {
                            dirs.add(child);
                        }
                    }
                }
                Collections.sort(dirs, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                for (File child : dirs) {
                    shown.add(child);
                    rows.add(child.getName());
                }
                rows.notifyDataSetChanged();
            }
        };
        picker.setAdapter(rows);
        picker.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shown.size()) {
                    here[0] = shown.get(position);
                    fill[0].run();
                }
            }
        });

        int pad = Palette.dp(activity, 14);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, 0);
        crumb.setTextSize(12);
        crumb.setTextColor(Palette.textDim(activity));
        crumb.setSingleLine(true);
        crumb.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        box.addView(crumb);
        box.addView(picker, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Palette.dp(activity, 260)));
        fill[0].run();

        new AlertDialog.Builder(activity)
                .setTitle(titleRes)
                .setView(box)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(positiveRes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final File target = here[0];
                        runOp(activity, opTitleRes, new Op() {
                            @Override
                            public void run(Fs.Progress progress) throws Exception {
                                for (File file : files) {
                                    if (progress.cancelled()) {
                                        throw new Fs.Cancelled();
                                    }
                                    File parent = file.getParentFile();
                                    if (parent != null && parent.getAbsolutePath()
                                            .equals(target.getAbsolutePath())) {
                                        continue;
                                    }
                                    String into = target.getAbsolutePath();
                                    if (into.equals(file.getAbsolutePath())
                                            || into.startsWith(file.getAbsolutePath() + "/")) {
                                        continue;
                                    }
                                    File destination = Fs.uniqueTarget(target, file.getName());
                                    if (move) {
                                        Fs.moveRecursive(file, destination, progress);
                                    } else {
                                        Fs.copyRecursive(file, destination, progress);
                                    }
                                }
                            }
                        }, after);
                    }
                })
                .show();
    }

    /** Runs one file operation behind a progress dialog that can be cancelled. */
    static void runOp(final Activity activity, int titleRes, final Op op, final Runnable after) {
        final View content = activity.getLayoutInflater().inflate(R.layout.dialog_progress, null);
        final TextView text = content.findViewById(R.id.progressText);
        final ProgressBar progressBar = content.findViewById(R.id.progressBar);
        progressBar.setMax(100);
        text.setText(R.string.working);

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(titleRes)
                .setView(content)
                .setCancelable(true)
                .create();
        final boolean[] cancelFlag = {false};
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface d) {
                cancelFlag[0] = true;
            }
        });
        dialog.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                String failure = null;
                boolean cancelled = false;
                try {
                    op.run(new Fs.Progress() {
                        @Override
                        public void step(final String name, final long done, final long total) {
                            MAIN.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (total > 0) {
                                        int percent = (int) Math.min(100, done * 100 / total);
                                        progressBar.setProgress(percent);
                                        text.setText(activity.getString(R.string.progress_line,
                                                name, percent));
                                    } else {
                                        text.setText(name);
                                    }
                                }
                            });
                        }

                        @Override
                        public boolean cancelled() {
                            return cancelFlag[0];
                        }
                    });
                } catch (Fs.Cancelled c) {
                    cancelled = true;
                } catch (Throwable t) {
                    failure = t.getMessage() == null ? t.toString() : t.getMessage();
                }
                final String error = failure;
                final boolean wasCancelled = cancelled;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            dialog.dismiss();
                        } catch (Throwable ignored) {
                        }
                        if (after != null) {
                            after.run();
                        }
                        if (error != null) {
                            Ui.toast(activity, activity.getString(R.string.failed) + ": " + error);
                        } else if (wasCancelled) {
                            Ui.toast(activity, activity.getString(R.string.cancelled));
                        }
                    }
                });
            }
        }).start();
    }
}
