package app.mero.explorer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.graphics.pdf.PdfRenderer;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Image thumbnails and video frames, kept in memory and on disk so a list does not decode the same
 * file twice while scrolling.
 */
final class Thumbnails {

    private static final int MEMORY_BYTES = 24 * 1024 * 1024;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static LruCache<String, Bitmap> memory;

    private Thumbnails() {
    }

    private static LruCache<String, Bitmap> cache() {
        if (memory == null) {
            memory = new LruCache<String, Bitmap>(MEMORY_BYTES) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
        }
        return memory;
    }

    static boolean isImage(String name) {
        String lower = name.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
                || lower.endsWith(".webp") || lower.endsWith(".bmp") || lower.endsWith(".gif");
    }

    static boolean isVideo(String name) {
        String lower = name.toLowerCase();
        return lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".avi")
                || lower.endsWith(".mov") || lower.endsWith(".3gp") || lower.endsWith(".webm");
    }

    /**
     * Loads a thumbnail into the target. The target's tag is used to drop a result that arrived
     * after the row was reused.
     */
    static boolean isPdf(String name) {
        return name.toLowerCase().endsWith(".pdf");
    }

    static void load(final Context context, final File file, final int sizePx, final ImageView target) {
        load(context, file, sizePx, target, null);
    }

    /**
     * Loads a thumbnail into the target. A badge (a document extension) frames the picture with
     * its coloured band, and a file that will not render falls back to that drawn tile instead of
     * an empty box.
     */
    static void load(final Context context, final File file, final int sizePx, final ImageView target,
                     final String badge) {
        final String key = file.getAbsolutePath() + "@" + sizePx + (badge == null ? "" : "#" + badge);
        target.setTag(key);

        Bitmap cached = cache().get(key);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            return;
        }
        Bitmap disk = readDisk(context, key);
        if (disk != null) {
            cache().put(key, disk);
            target.setImageBitmap(disk);
            return;
        }

        POOL.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = decode(file, sizePx, badge);
                if (bitmap != null) {
                    cache().put(key, bitmap);
                    writeDisk(context, key, bitmap);
                }
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!key.equals(target.getTag())) {
                            return;
                        }
                        if (bitmap != null && !bitmap.isRecycled()) {
                            target.setImageBitmap(bitmap);
                        } else if (badge != null) {
                            target.setImageBitmap(DocIcon.card(badge, sizePx));
                        }
                    }
                });
            }
        });
    }

    private static Bitmap decode(File file, int sizePx, String badge) {
        Bitmap page = decodePage(file, sizePx);
        if (page == null) {
            return null;
        }
        if (badge == null) {
            return page;
        }
        Bitmap framed = DocIcon.compose(badge, page, sizePx);
        if (framed != page) {
            page.recycle();
        }
        return framed;
    }

    private static Bitmap decodePage(File file, int sizePx) {
        try {
            if (isImage(file.getName())) {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
                int longest = Math.max(bounds.outWidth, bounds.outHeight);
                int sample = 1;
                while (longest / sample > sizePx * 2) {
                    sample *= 2;
                }
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                return scale(bitmap, sizePx);
            }
            if (isPdf(file.getName())) {
                return pdfPage(file, sizePx);
            }
            if (isVideo(file.getName())) {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                try {
                    retriever.setDataSource(file.getAbsolutePath());
                    Bitmap frame = retriever.getFrameAtTime(1_000_000,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    return scale(frame, sizePx);
                } finally {
                    try {
                        retriever.release();
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Page one of a PDF, drawn white first so a transparent page does not come out black. */
    private static Bitmap pdfPage(File file, int sizePx) {
        ParcelFileDescriptor descriptor = null;
        PdfRenderer renderer = null;
        try {
            descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new PdfRenderer(descriptor);
            if (renderer.getPageCount() < 1) {
                return null;
            }
            PdfRenderer.Page page = renderer.openPage(0);
            try {
                int target = Math.max(96, Math.min(sizePx * 2, 720));
                int pageWidth = Math.max(1, page.getWidth());
                int pageHeight = Math.max(1, page.getHeight());
                int width;
                int height;
                if (pageWidth >= pageHeight) {
                    width = target;
                    height = Math.max(1, Math.round(target * (float) pageHeight / pageWidth));
                } else {
                    height = target;
                    width = Math.max(1, Math.round(target * (float) pageWidth / pageHeight));
                }
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                new Canvas(bitmap).drawColor(0xFFFFFFFF);
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                return bitmap;
            } finally {
                try {
                    page.close();
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable broken) {
            // A damaged or locked PDF has no page to show; the caller draws the type tile instead.
            return null;
        } finally {
            if (renderer != null) {
                try {
                    renderer.close();
                } catch (Throwable ignored) {
                }
            }
            if (descriptor != null) {
                try {
                    descriptor.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static Bitmap scale(Bitmap source, int sizePx) {
        if (source == null) {
            return null;
        }
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= sizePx) {
            return source;
        }
        float ratio = (float) sizePx / longest;
        Bitmap scaled = Bitmap.createScaledBitmap(source,
                Math.max(1, Math.round(width * ratio)), Math.max(1, Math.round(height * ratio)), true);
        if (scaled != source) {
            source.recycle();
        }
        return scaled;
    }

    // ---------------------------------------------------------------- disk cache

    private static File diskFile(Context context, String key) {
        try {
            File dir = new File(context.getCacheDir(), "thumbs");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(key.getBytes("UTF-8"));
            StringBuilder name = new StringBuilder();
            for (int i = 0; i < 12; i++) {
                name.append(String.format("%02x", hash[i]));
            }
            return new File(dir, name + ".jpg");
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap readDisk(Context context, String key) {
        try {
            File cached = diskFile(context, key);
            if (cached != null && cached.exists()) {
                return BitmapFactory.decodeFile(cached.getAbsolutePath());
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void writeDisk(Context context, String key, Bitmap bitmap) {
        File target = diskFile(context, key);
        if (target == null) {
            return;
        }
        OutputStream out = null;
        try {
            out = new FileOutputStream(target);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out);
            out.flush();
        } catch (Throwable ignored) {
        } finally {
            Fs.closeQuietly(out);
        }
    }

    static void clearDisk(Context context) {
        try {
            File dir = new File(context.getCacheDir(), "thumbs");
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    file.delete();
                }
            }
            cache().evictAll();
        } catch (Throwable ignored) {
        }
    }
}
