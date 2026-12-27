package app.mero.explorer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.Locale;

/** Small, honest viewers: text, images, audio, video and PDF pages, without leaving the app. */
public class ViewerActivity extends AppCompatActivity {

    public static final String EXTRA_PATH = "path";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private LinearLayout header;
    private TextView headerTitle;
    private FrameLayout content;
    private File file;
    private MediaPlayer player;
    private boolean playing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_viewer);

        root = findViewById(R.id.viewerRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        content = findViewById(R.id.viewerContent);

        String path = getIntent().getStringExtra(EXTRA_PATH);
        file = path == null ? null : new File(path);
        Ui.padRoot(this, root);
        findViewById(R.id.btnSimpleBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        applyColours();

        if (file == null || !file.exists()) {
            finish();
            return;
        }
        headerTitle.setText(file.getName());

        String name = file.getName().toLowerCase(Locale.US);
        if (name.endsWith(".pdf")) {
            showPdf();
        } else if (Thumbnails.isImage(name)) {
            showImage();
        } else if (Thumbnails.isVideo(name)) {
            showVideo();
        } else if (name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".wav")
                || name.endsWith(".ogg") || name.endsWith(".flac") || name.endsWith(".aac")) {
            showAudio();
        } else {
            showText();
        }
    }

    private void applyColours() {
        int text = Palette.text(this);
        root.setBackgroundColor(Palette.background(this));
        header.setBackgroundColor(Palette.primaryContainer(this));
        headerTitle.setTextColor(text);
        ((ImageView) findViewById(R.id.btnSimpleBack)).setColorFilter(text);
    }

    private TextView message(int stringRes) {
        TextView view = new TextView(this);
        view.setText(stringRes);
        view.setTextSize(14);
        view.setTextColor(Palette.textDim(this));
        view.setGravity(Gravity.CENTER);
        view.setPadding(Palette.dp(this, 24), Palette.dp(this, 24), Palette.dp(this, 24),
                Palette.dp(this, 24));
        return view;
    }

    // ---------------------------------------------------------------- text

    private void showText() {
        TextView view = new TextView(this);
        view.setTextSize(15);
        view.setTextColor(Palette.text(this));
        view.setTextIsSelectable(true);
        view.setMovementMethod(new ScrollingMovementMethod());
        int pad = Palette.dp(this, 16);
        view.setPadding(pad, pad, pad, pad);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(view);
        content.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            StringBuilder builder = new StringBuilder();
            char[] buffer = new char[8192];
            int read;
            while ((read = reader.read(buffer)) > 0 && builder.length() < 2_000_000) {
                builder.append(buffer, 0, read);
            }
            view.setText(builder.length() == 0 ? getString(R.string.viewer_empty) : builder.toString());
        } catch (Throwable t) {
            view.setText(getString(R.string.failed) + ": " + t.getMessage());
        } finally {
            Fs.closeQuietly(reader);
        }
    }

    // ---------------------------------------------------------------- image

    private void showImage() {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setBackgroundColor(Palette.isDark(this) ? Color.BLACK : 0xFF101014);
        content.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int longest = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            int target = 2048;
            while (longest / sample > target) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (bitmap == null) {
                content.removeAllViews();
                content.addView(message(R.string.viewer_failed));
            } else {
                view.setImageBitmap(bitmap);
            }
        } catch (Throwable t) {
            content.removeAllViews();
            content.addView(message(R.string.viewer_failed));
        }
    }

    // ---------------------------------------------------------------- audio

    private void showAudio() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Palette.dp(this, 24);
        box.setPadding(pad, pad, pad, pad);

        TextView name = new TextView(this);
        name.setText(file.getName());
        name.setTextSize(16);
        name.setTextColor(Palette.text(this));
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        name.setMaxLines(2);
        box.addView(name);

        final SeekBar seek = new SeekBar(this);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(Palette.accent(this)));
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seekParams.topMargin = pad;
        box.addView(seek, seekParams);

        final TextView times = new TextView(this);
        times.setTextColor(Palette.textDim(this));
        times.setTextSize(12);
        times.setText("00:00 / 00:00");
        box.addView(times);

        final ImageButton play = new ImageButton(this);
        play.setImageResource(android.R.drawable.ic_media_play);
        play.setColorFilter(Palette.onAccent(this));
        play.setBackground(Palette.circle(this, Palette.accent(this)));
        LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(Palette.dp(this, 64),
                Palette.dp(this, 64));
        playParams.topMargin = pad;
        box.addView(play, playParams);

        content.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        try {
            player = new MediaPlayer();
            player.setDataSource(file.getAbsolutePath());
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    seek.setMax(mp.getDuration());
                    times.setText(format(0) + " / " + format(mp.getDuration()));
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    playing = false;
                    play.setImageResource(android.R.drawable.ic_media_play);
                }
            });
            player.prepareAsync();
        } catch (Throwable t) {
            content.removeAllViews();
            content.addView(message(R.string.viewer_failed));
            return;
        }

        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (player == null) {
                    return;
                }
                if (playing) {
                    player.pause();
                    playing = false;
                    play.setImageResource(android.R.drawable.ic_media_play);
                } else {
                    player.start();
                    playing = true;
                    play.setImageResource(android.R.drawable.ic_media_pause);
                    tick(seek, times);
                }
            }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    player.seekTo(progress);
                    times.setText(format(progress) + " / " + format(player.getDuration()));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private void tick(final SeekBar seek, final TextView times) {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (player != null && playing) {
                    try {
                        int position = player.getCurrentPosition();
                        seek.setProgress(position);
                        times.setText(format(position) + " / " + format(player.getDuration()));
                    } catch (Throwable ignored) {
                    }
                    ui.postDelayed(this, 500);
                }
            }
        }, 500);
    }

    private static String format(int millis) {
        int total = Math.max(0, millis) / 1000;
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60);
    }

    // ---------------------------------------------------------------- video

    private void showVideo() {
        VideoView view = new VideoView(this);
        view.setBackgroundColor(Color.BLACK);
        MediaController controller = new MediaController(this);
        controller.setAnchorView(view);
        view.setMediaController(controller);
        content.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        try {
            view.setVideoURI(Uri.fromFile(file));
            view.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    mp.setLooping(false);
                }
            });
            view.start();
        } catch (Throwable t) {
            content.removeAllViews();
            content.addView(message(R.string.viewer_failed));
        }
    }

    // ---------------------------------------------------------------- pdf

    private void showPdf() {
        final LinearLayout pages = new LinearLayout(this);
        pages.setOrientation(LinearLayout.VERTICAL);
        int pad = Palette.dp(this, 8);
        pages.setPadding(pad, pad, pad, pad);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(pages);
        content.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView status = message(R.string.viewer_rendering);
        content.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        final int width = getResources().getDisplayMetrics().widthPixels - pad * 2;
        new Thread(new Runnable() {
            @Override
            public void run() {
                PdfRenderer renderer = null;
                ParcelFileDescriptor descriptor = null;
                try {
                    descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                    renderer = new PdfRenderer(descriptor);
                    final int count = renderer.getPageCount();
                    for (int i = 0; i < count; i++) {
                        PdfRenderer.Page page = renderer.openPage(i);
                        int height = (int) ((float) page.getHeight() / page.getWidth() * width);
                        final Bitmap bitmap = Bitmap.createBitmap(width, Math.max(1, height),
                                Bitmap.Config.ARGB_8888);
                        bitmap.eraseColor(Color.WHITE);
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        page.close();
                        final int index = i;
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                ImageView view = new ImageView(ViewerActivity.this);
                                view.setImageBitmap(bitmap);
                                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT);
                                params.bottomMargin = Palette.dp(ViewerActivity.this, 8);
                                view.setLayoutParams(params);
                                view.setContentDescription("page " + (index + 1));
                                pages.addView(view);
                            }
                        });
                    }
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            status.setVisibility(View.GONE);
                            headerTitle.setText(file.getName() + "  ·  " + count);
                        }
                    });
                } catch (Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            status.setText(R.string.viewer_failed);
                        }
                    });
                } finally {
                    try {
                        if (renderer != null) {
                            renderer.close();
                        }
                    } catch (Throwable ignored) {
                    }
                    Fs.closeQuietly(descriptor);
                }
            }
        }).start();
    }

    @Override
    protected void onDestroy() {
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        super.onDestroy();
    }
}
