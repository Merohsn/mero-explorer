package app.mero.explorer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.graphics.pdf.PdfRenderer;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
    private MediaPlayer videoPlayer;
    private Surface videoSurface;
    private TextureView videoTexture;
    private ImageButton videoPlay;
    private SeekBar videoSeek;
    private TextView videoTime;
    private boolean videoPlaying;

    private final Object pdfLock = new Object();
    private final java.util.HashSet<Integer> pdfPending = new java.util.HashSet<>();
    private volatile boolean pdfClosed;
    private volatile int wantedFrom;
    private volatile int wantedTo = 2;
    private int pdfWidth;
    private PdfRenderer pdfRenderer;
    private ParcelFileDescriptor pdfDescriptor;
    private ExecutorService pdfWorker;
    private PdfAdapter pdfAdapter;
    private android.util.LruCache<Integer, Bitmap> pdfCache;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_viewer);
        Ui.systemBars(this);

        root = findViewById(R.id.viewerRoot);
        header = findViewById(R.id.headerSimple);
        headerTitle = findViewById(R.id.txtSimpleTitle);
        content = findViewById(R.id.viewerContent);

        pdfCache = new android.util.LruCache<Integer, Bitmap>(24 * 1024 * 1024) {
            @Override
            protected int sizeOf(Integer key, Bitmap value) {
                return value.getByteCount();
            }
        };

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
        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        content.addView(stage, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // A TextureView, not a VideoView: the surface is handed to the player explicitly, so the
        // picture is attached before playback starts instead of relying on it turning up.
        final TextureView texture = new TextureView(this);
        stage.addView(texture, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        texture.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleVideo();
            }
        });

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Palette.dp(this, 12);
        controls.setPadding(pad, pad, pad, pad);
        controls.setBackgroundColor(0x66000000);

        videoPlay = new ImageButton(this);
        videoPlay.setImageResource(android.R.drawable.ic_media_play);
        videoPlay.setColorFilter(0xFFFFFFFF);
        videoPlay.setBackgroundColor(Color.TRANSPARENT);
        int button = Palette.dp(this, 40);
        videoPlay.setLayoutParams(new LinearLayout.LayoutParams(button, button));
        videoPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleVideo();
            }
        });
        controls.addView(videoPlay);

        videoSeek = new SeekBar(this);
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        seekParams.leftMargin = pad;
        seekParams.rightMargin = pad;
        videoSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(Palette.accent(this)));
        controls.addView(videoSeek, seekParams);

        videoTime = new TextView(this);
        videoTime.setTextColor(0xFFFFFFFF);
        videoTime.setTextSize(12);
        videoTime.setText("00:00");
        controls.addView(videoTime);

        stage.addView(controls, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        videoSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && videoPlayer != null) {
                    videoPlayer.seekTo(progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height) {
                videoSurface = new Surface(texture);
                startVideo();
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height) {
            }

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
                releaseVideo();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture texture) {
            }
        });
    }

    private void startVideo() {
        if (videoSurface == null || videoPlayer != null) {
            return;
        }
        try {
            videoPlayer = new MediaPlayer();
            videoPlayer.setSurface(videoSurface);
            videoPlayer.setDataSource(file.getAbsolutePath());
            videoPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    if (videoSeek != null) {
                        videoSeek.setMax(Math.max(1, mp.getDuration()));
                    }
                    mp.setLooping(false);
                    mp.start();
                    videoPlaying = true;
                    if (videoPlay != null) {
                        videoPlay.setImageResource(android.R.drawable.ic_media_pause);
                    }
                    tickVideo();
                }
            });
            videoPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    videoPlaying = false;
                    if (videoPlay != null) {
                        videoPlay.setImageResource(android.R.drawable.ic_media_play);
                    }
                }
            });
            videoPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    content.removeAllViews();
                    content.addView(message(R.string.viewer_failed));
                    return true;
                }
            });
            videoPlayer.prepareAsync();
        } catch (Throwable broken) {
            content.removeAllViews();
            content.addView(message(R.string.viewer_failed));
        }
    }

    private void toggleVideo() {
        if (videoPlayer == null) {
            return;
        }
        try {
            if (videoPlayer.isPlaying()) {
                videoPlayer.pause();
                videoPlaying = false;
                if (videoPlay != null) {
                    videoPlay.setImageResource(android.R.drawable.ic_media_play);
                }
            } else {
                videoPlayer.start();
                videoPlaying = true;
                if (videoPlay != null) {
                    videoPlay.setImageResource(android.R.drawable.ic_media_pause);
                }
                tickVideo();
            }
        } catch (Throwable ignored) {
        }
    }

    private void tickVideo() {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (videoPlayer == null || !videoPlaying) {
                    return;
                }
                try {
                    int position = videoPlayer.getCurrentPosition();
                    if (videoSeek != null) {
                        videoSeek.setProgress(position);
                    }
                    if (videoTime != null) {
                        videoTime.setText(format(position) + " / " + format(videoPlayer.getDuration()));
                    }
                } catch (Throwable ignored) {
                }
                ui.postDelayed(this, 500);
            }
        }, 500);
    }

    private void releaseVideo() {
        videoPlaying = false;
        if (videoPlayer != null) {
            try {
                videoPlayer.release();
            } catch (Throwable ignored) {
            }
            videoPlayer = null;
        }
        if (videoSurface != null) {
            try {
                videoSurface.release();
            } catch (Throwable ignored) {
            }
            videoSurface = null;
        }
    }

    // ---------------------------------------------------------------- pdf

    private void showPdf() {
        final ListView list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(Palette.dp(this, 8));
        int pad = Palette.dp(this, 8);
        list.setPadding(pad, pad, pad, pad);
        list.setClipToPadding(false);
        list.setBackgroundColor(Palette.background(this));
        content.addView(list, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView status = message(R.string.viewer_rendering);
        content.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        final int width = Math.max(240,
                getResources().getDisplayMetrics().widthPixels - pad * 2);
        pdfWidth = width;
        pdfWorker = Executors.newSingleThreadExecutor();

        final PdfAdapter adapter = new PdfAdapter();
        pdfAdapter = adapter;
        list.setAdapter(adapter);
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(android.widget.AbsListView view, int state) {
            }

            @Override
            public void onScroll(android.widget.AbsListView view, int first, int visible,
                                 int total) {
                // Only the pages on screen and their neighbours are worth rendering.
                wantedFrom = Math.max(0, first - 1);
                wantedTo = Math.min(adapter.getCount() - 1, first + visible);
                adapter.notifyDataSetChanged();
            }
        });

        pdfWorker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    pdfDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                    pdfRenderer = new PdfRenderer(pdfDescriptor);
                    final int count = pdfRenderer.getPageCount();
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (pdfClosed) {
                                return;
                            }
                            if (count < 1) {
                                status.setText(R.string.viewer_empty);
                                return;
                            }
                            adapter.count = count;
                            adapter.notifyDataSetChanged();
                            status.setVisibility(View.GONE);
                            headerTitle.setText(file.getName() + "  \u00b7  " + count);
                        }
                    });
                } catch (Throwable broken) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!pdfClosed) {
                                status.setText(R.string.viewer_failed);
                            }
                        }
                    });
                }
            }
        });
    }

    /** One page per row: drawn when it comes near the screen, kept only while it is worth keeping. */
    private final class PdfAdapter extends android.widget.BaseAdapter {

        private int count;

        @Override
        public int getCount() {
            return count;
        }

        @Override
        public Object getItem(int position) {
            return position;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ImageView view = convertView instanceof ImageView ? (ImageView) convertView
                    : new ImageView(ViewerActivity.this);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            view.setAdjustViewBounds(true);
            view.setBackgroundColor(Palette.isDark(ViewerActivity.this) ? Color.BLACK : 0xFFE9EBF0);
            view.setContentDescription(getString(R.string.page_label, position + 1));

            Bitmap cached = pdfCache.get(position);
            if (cached != null && !cached.isRecycled()) {
                view.setImageBitmap(cached);
            } else {
                view.setImageDrawable(null);
                requestPage(position);
            }
            return view;
        }
    }

    private void requestPage(final int index) {
        final ExecutorService worker = pdfWorker;
        if (worker == null || pdfClosed || pdfPending.contains(index)) {
            return;
        }
        pdfPending.add(index);
        worker.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap bitmap = null;
                synchronized (pdfLock) {
                    try {
                        if (!pdfClosed && pdfRenderer != null
                                && index >= wantedFrom && index <= wantedTo) {
                            PdfRenderer.Page page = pdfRenderer.openPage(index);
                            try {
                                int height = (int) ((float) page.getHeight() / page.getWidth() * pdfWidth);
                                bitmap = Bitmap.createBitmap(pdfWidth, Math.max(1, height),
                                        Bitmap.Config.ARGB_8888);
                                bitmap.eraseColor(Color.WHITE);
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                            } finally {
                                page.close();
                            }
                        }
                    } catch (Throwable broken) {
                        bitmap = null;
                    }
                }
                final Bitmap made = bitmap;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        pdfPending.remove(index);
                        if (pdfClosed || made == null) {
                            return;
                        }
                        pdfCache.put(index, made);
                        if (pdfAdapter != null) {
                            pdfAdapter.notifyDataSetChanged();
                        }
                    }
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        releaseVideo();
        closePdf();
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        super.onDestroy();
    }

    /** Everything the PDF viewer holds, let go in the right order: worker, renderer, file, pages. */
    private void closePdf() {
        pdfClosed = true;
        synchronized (pdfLock) {
            if (pdfWorker != null) {
                try {
                    pdfWorker.shutdownNow();
                } catch (Throwable ignored) {
                }
                pdfWorker = null;
            }
            if (pdfRenderer != null) {
                try {
                    pdfRenderer.close();
                } catch (Throwable ignored) {
                }
                pdfRenderer = null;
            }
            if (pdfDescriptor != null) {
                Fs.closeQuietly(pdfDescriptor);
                pdfDescriptor = null;
            }
        }
        if (pdfCache != null) {
            pdfCache.evictAll();
        }
    }
}
