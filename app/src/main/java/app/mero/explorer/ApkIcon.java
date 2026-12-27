package app.mero.explorer;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.widget.ImageView;


import java.io.File;
import java.io.FileOutputStream;
import java.util.Enumeration;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The icon an APK carries inside itself, read from the file's own resources.
 *
 * The package manager's own path to an archive's icon is not used as the answer here: for an
 * adaptive icon it can draw the background layer and nothing else, which is the flat grey square
 * that filled every row. Each layer is read and drawn by hand instead, and a result that comes
 * out as one flat colour is treated as a failure and replaced, so a row never carries a grey
 * square. When nothing in the file can be drawn, the row gets a letter tile in the app's accent
 * colour: the first letter of the app's name, white and bold, on a rounded tile.
 */
final class ApkIcon {

    /** Drawn at 144px, which covers a 48dp row on a 3x screen without being re-read on zoom. */
    static final int PX = 144;

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    private static final int CACHE_BYTES = 12 * 1024 * 1024;
    private static LruCache<String, Bitmap> memory;

    private ApkIcon() {
    }

    private static LruCache<String, Bitmap> cache() {
        if (memory == null) {
            memory = new LruCache<String, Bitmap>(CACHE_BYTES) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
        }
        return memory;
    }

    /** Changes whenever the file changes, so a rebuilt APK is not shown its old icon. */
    static String key(File file) {
        return file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
    }

    /** Puts the icon on the row at once: a remembered bitmap, else a drawn tile, never a blank. */
    static void bind(Context context, Apk apk, ImageView target) {
        String key = key(apk.file) + "@" + PX;
        target.setTag(key);
        Bitmap ready = apk.icon;
        if (ready == null) {
            ready = cache().get(key);
            if (ready == null) {
                ready = readDisk(context, key);
                if (ready != null) {
                    cache().put(key, ready);
                }
            }
            if (ready != null) {
                apk.icon = ready;
            }
        }
        if (ready != null && !ready.isRecycled()) {
            target.setImageBitmap(ready);
            return;
        }
        target.setImageBitmap(letterTile(context, apk.label, apk.file));
    }

    /** The icon inside the archive, or null when the file carries nothing that can be drawn. */
    static Bitmap fromArchive(Context context, File file, ApplicationInfo info) {
        try {
            Resources res = context.getPackageManager().getResourcesForApplication(info);
            if (res != null) {
                int iconId = info.icon;
                if (iconId == 0) {
                    iconId = namedId(res, info.packageName);
                }
                if (iconId == 0) {
                    iconId = namedId(res, null);
                }
                if (iconId != 0) {
                    // The layers of an adaptive icon are composed by hand first. Handing the
                    // resource to the framework is the path that answers with a grey square.
                    Bitmap adaptive = adaptiveBitmap(context, res, iconId);
                    if (adaptive != null) {
                        return adaptive;
                    }
                    Bitmap drawn = drawableBitmap(context, res, iconId);
                    if (drawn != null) {
                        return drawn;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return scannedBitmap(file);
    }

    /** A plain drawable (a bitmap, a vector, a layer list) drawn into a square. */
    private static Bitmap drawableBitmap(Context context, Resources res, int id) {
        Drawable drawable = drawableFor(context, res, id);
        if (drawable == null) {
            return null;
        }
        Bitmap out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        drawable.setBounds(0, 0, PX, PX);
        try {
            drawable.draw(canvas);
        } catch (Throwable ignored) {
            out.recycle();
            return null;
        }
        return usable(out) ? out : null;
    }

    /**
     * An adaptive icon, layer by layer: the background fills the tile, the foreground is drawn
     * over it at the 108-to-72 scale the platform's mask uses, both clipped to the rounded square.
     */
    private static Bitmap adaptiveBitmap(Context context, Resources res, int id) {
        int background = 0;
        int foreground = 0;
        XmlResourceParser parser = null;
        try {
            parser = res.getXml(id);
            int event;
            while ((event = parser.next()) != XmlResourceParser.END_DOCUMENT) {
                if (event != XmlResourceParser.START_TAG) {
                    continue;
                }
                String name = parser.getName();
                if ("background".equals(name)) {
                    background = parser.getAttributeResourceValue(ANDROID_NS, "drawable", 0);
                } else if ("foreground".equals(name)) {
                    foreground = parser.getAttributeResourceValue(ANDROID_NS, "drawable", 0);
                }
            }
        } catch (Throwable ignored) {
            return null;
        }
        if (background == 0 && foreground == 0) {
            return null;
        }

        Bitmap out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Path clip = new Path();
        RectF box = new RectF(0, 0, PX, PX);
        clip.addRoundRect(box, PX * 0.22f, PX * 0.22f, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        try {
            if (background != 0) {
                Drawable layer = drawableFor(context, res, background);
                if (layer != null) {
                    layer.setBounds(0, 0, PX, PX);
                    layer.draw(canvas);
                } else {
                    int colour = colourFor(context, res, background);
                    if (colour != 0) {
                        canvas.drawColor(colour);
                    }
                }
            }
            if (foreground != 0) {
                Drawable layer = drawableFor(context, res, foreground);
                if (layer != null) {
                    int over = Math.round(PX * 1.5f);
                    int offset = (over - PX) / 2;
                    layer.setBounds(-offset, -offset, over - offset, over - offset);
                    layer.draw(canvas);
                }
            }
        } catch (Throwable ignored) {
            canvas.restore();
            out.recycle();
            return null;
        }
        canvas.restore();
        return usable(out) ? out : null;
    }

    private static Drawable drawableFor(Context context, Resources res, int id) {
        try {
            Drawable drawable = res.getDrawable(id, context.getTheme());
            if (drawable != null) {
                return drawable;
            }
        } catch (Throwable ignored) {
        }
        try {
            return res.getDrawable(id);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int colourFor(Context context, Resources res, int id) {
        try {
            return res.getColor(id, context.getTheme());
        } catch (Throwable ignored) {
        }
        try {
            return res.getColor(id);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static int namedId(Resources res, String packageName) {
        String[] names = {"ic_launcher", "ic_launcher_round", "app_icon", "icon", "ic_app"};
        String[] types = {"mipmap", "drawable"};
        for (String name : names) {
            for (String type : types) {
                try {
                    int id = res.getIdentifier(name, type, packageName);
                    if (id != 0) {
                        return id;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return 0;
    }

    /**
     * The last look inside the file: the largest launcher-named picture in the archive. This is
     * what a build with an unreadable resource table can still be shown by.
     */
    private static Bitmap scannedBitmap(File file) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(file);
            ZipEntry strict = null;
            ZipEntry loose = null;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().toLowerCase(Locale.US);
                if (!name.startsWith("res/") || !(name.endsWith(".png") || name.endsWith(".webp"))) {
                    continue;
                }
                String base = name.substring(name.lastIndexOf('/') + 1);
                if (base.contains("ic_launcher") || base.contains("app_icon")) {
                    if (strict == null || entry.getSize() > strict.getSize()) {
                        strict = entry;
                    }
                } else if (base.contains("icon")) {
                    if (loose == null || entry.getSize() > loose.getSize()) {
                        loose = entry;
                    }
                }
            }
            ZipEntry best = strict != null ? strict : loose;
            if (best == null) {
                return null;
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            java.io.InputStream probe = zip.getInputStream(best);
            try {
                BitmapFactory.decodeStream(probe, null, bounds);
            } finally {
                probe.close();
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= PX && bounds.outHeight / (sample * 2) >= PX) {
                sample *= 2;
            }
            options.inSampleSize = sample;
            java.io.InputStream stream = zip.getInputStream(best);
            Bitmap decoded;
            try {
                decoded = BitmapFactory.decodeStream(stream, null, options);
            } finally {
                stream.close();
            }
            if (decoded == null) {
                return null;
            }
            Bitmap square = square(decoded);
            if (square != decoded) {
                decoded.recycle();
            }
            return square;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (zip != null) {
                try {
                    zip.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static Bitmap square(Bitmap source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int side = Math.min(width, height);
        Bitmap out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setFilterBitmap(true);
        int left = (width - side) / 2;
        int top = (height - side) / 2;
        canvas.drawBitmap(source, new android.graphics.Rect(left, top, left + side, top + side),
                new RectF(0, 0, PX, PX), paint);
        return out;
    }

    /**
     * A result that is one flat colour is a layer that failed to draw, not an icon. A real icon
     * has more than one colour in it.
     */
    private static boolean usable(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) {
            return false;
        }
        int first = 0;
        boolean started = false;
        for (int y = 0; y < bitmap.getHeight(); y += 4) {
            for (int x = 0; x < bitmap.getWidth(); x += 4) {
                int pixel = bitmap.getPixel(x, y);
                if (!started) {
                    first = pixel;
                    started = true;
                } else if (pixel != first) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The drawn fallback: the app's first letter, white and bold, on a tile in the accent. */
    static Bitmap letterTile(Context context, String label, File file) {
        String name = label == null || label.length() == 0 ? file.getName() : label;
        String letter = "?";
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                letter = String.valueOf(Character.toUpperCase(c));
                break;
            }
        }
        int accent = Palette.accent(context);
        String key = "letter:" + letter + ":" + accent + ":" + PX;
        Bitmap cached = cache().get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        Bitmap out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        float s = PX;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Palette.blend(accent, 0xFF000000, 0.22f));
        canvas.drawRoundRect(new RectF(0, 0, s, s), s * 0.22f, s * 0.22f, paint);
        paint.setColor(Palette.blend(accent, 0xFFFFFFFF, 0.18f));
        canvas.drawRoundRect(new RectF(s * 0.04f, s * 0.04f, s * 0.96f, s * 0.96f),
                s * 0.20f, s * 0.20f, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(s * 0.52f);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float baseline = s / 2f - (metrics.ascent + metrics.descent) / 2f;
        canvas.drawText(letter, s / 2f, baseline, paint);
        cache().put(key, out);
        return out;
    }

    /** Icons survive a restart: the second open draws them without opening a single archive. */
    private static File diskFile(Context context, String key) {
        File dir = new File(context.getCacheDir(), "apkicons");
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }
        return new File(dir, Integer.toHexString(key.hashCode()) + "-" + key.length() + ".png");
    }

    private static Bitmap readDisk(Context context, String key) {
        File file = diskFile(context, key);
        if (file == null || !file.isFile()) {
            return null;
        }
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (bitmap != null && bitmap.getWidth() >= 24) {
                return bitmap;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    static void writeDisk(Context context, String key, Bitmap bitmap) {
        File file = diskFile(context, key);
        if (file == null || bitmap == null || bitmap.isRecycled()) {
            return;
        }
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (Throwable ignored) {
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    static void clearDisk(Context context) {
        File dir = new File(context.getCacheDir(), "apkicons");
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (!file.delete()) {
                break;
            }
        }
    }

    static Bitmap readCached(Context context, String key) {
        return readDisk(context, key);
    }

    static void remember(String key, Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) {
            cache().put(key, bitmap);
        }
    }
}
