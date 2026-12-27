import sys

V = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/ViewerActivity.java"
U = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/Ui.java"
J = "/workspace/mero-explorer/app/src/main/java/app/mero/explorer/"

# ------------------------------------------------------------------ Ui.systemBars
u = open(U, encoding="utf-8").read()
anchor = "    /** For the plain screens: pad the whole root so nothing hides under the system bars. */"
assert u.count(anchor) == 1
helper = '''    /**
     * The clock and icons in the status and navigation bars must read against this app's own
     * background: dark symbols on a light screen, light symbols on a dark one.
     */
    public static void systemBars(final Activity activity) {
        try {
            WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                    activity.getWindow(), activity.getWindow().getDecorView());
            boolean lightSymbols = Palette.isDark(activity);
            controller.setAppearanceLightStatusBars(!lightSymbols);
            controller.setAppearanceLightNavigationBars(!lightSymbols);
        } catch (Throwable ignored) {
        }
    }

'''
u = u.replace(anchor, helper + anchor)
open(U, "w", encoding="utf-8").write(u)
print("ok Ui.systemBars")

for name in ["HomeActivity", "CategoryActivity", "ViewerActivity", "SearchActivity",
             "SettingsActivity", "AboutActivity", "CrashesActivity", "RecycleBinActivity",
             "ApkListActivity", "AppsActivity"]:
    path = J + name + ".java"
    s = open(path, encoding="utf-8").read()
    if "Ui.systemBars(this);" in s:
        print("skip", name)
        continue
    marker = "setContentView(R.layout."
    i = s.index(marker)
    j = s.index("\n", i) + 1
    s = s[:j] + "        Ui.systemBars(this);\n" + s[j:]
    open(path, "w", encoding="utf-8").write(s)
    print("ok bars", name)

# ------------------------------------------------------------------ video viewer
v = open(V, encoding="utf-8").read()
start = v.index("    private void showVideo() {")
end = v.index("    // ---------------------------------------------------------------- pdf")
new = '''    private void showVideo() {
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

'''
v = v[:start] + new + v[end:]

v = v.replace("""    private MediaPlayer player;
    private boolean playing;""",
"""    private MediaPlayer player;
    private boolean playing;
    private MediaPlayer videoPlayer;
    private Surface videoSurface;
    private TextureView videoTexture;
    private ImageButton videoPlay;
    private SeekBar videoSeek;
    private TextView videoTime;
    private boolean videoPlaying;""")

v = v.replace("""    protected void onDestroy() {
        closePdf();""",
"""    protected void onDestroy() {
        releaseVideo();
        closePdf();""")

v = v.replace("""import android.view.Gravity;""",
"""import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;""")
open(V, "w", encoding="utf-8").write(v)
print("ok video viewer")
