package app.mero.explorer;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

import androidx.appcompat.app.AppCompatDelegate;

/** The chosen accent colours everything: the bars, the surfaces and the highlights. */
public final class Palette {

    public static final int[] ACCENTS = {
            0xFF7C4DFF, // violet
            0xFF3D5AFE, // indigo
            0xFF0288D1, // ocean
            0xFF00B8A9, // teal
            0xFF2E9E5B, // green
            0xFF8BC34A, // lime
            0xFFFFB300, // amber
            0xFFFF7043, // orange
            0xFFE53935, // red
            0xFFD81B60, // pink
            0xFF8E24AA, // purple
            0xFF546E7A, // slate
            0xFF651FFF, // deep violet
            0xFF2979FF, // bright blue
            0xFF0091EA, // sky
            0xFF00BFA5, // mint
            0xFF00C853, // emerald
            0xFF9E9D24, // olive
            0xFFFF8F00, // dark amber
            0xFFFF3D00, // deep orange
            0xFFC62828, // dark red
            0xFFF06292, // rose
            0xFF6A1B9A, // deep purple
            0xFF455A64  // blue grey
    };

    private Palette() {
    }

    public static int accent(Context c) {
        return ACCENTS[Prefs.accentIndex(c)];
    }

    public static boolean isDark(Context c) {
        int mode = Prefs.nightMode(c);
        if (mode == AppCompatDelegate.MODE_NIGHT_YES) {
            return true;
        }
        if (mode == AppCompatDelegate.MODE_NIGHT_NO) {
            return false;
        }
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int background(Context c) {
        if (isDark(c) && Prefs.amoled(c)) {
            return 0xFF000000;
        }
        return isDark(c) ? 0xFF0E0E12 : 0xFFFAFAFB;
    }

    /** The wash behind a selected row or tile, tinted from the accent. */
    public static int selection(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.42f : 0.26f);
    }

    /** Colours a folder can be given from its own menu. */
    public static final int[] FOLDER_COLOURS = {
            0xFFE53935, // red
            0xFFFF7043, // orange
            0xFFFFB300, // amber
            0xFF2E9E5B, // green
            0xFF00A3A3, // teal
            0xFF1E6FD9, // blue
            0xFF5E5CE6, // indigo
            0xFF8E24AA, // purple
            0xFFD81B60, // pink
            0xFF6D4C41, // brown
            0xFF546E7A, // slate
            0xFF455A64  // blue grey
    };

    /** The colour of one folder: his own pick for it, or the accent. */
    public static int folderColour(Context c, String path) {
        int stored = Prefs.folderColour(c, path);
        return stored == 0 ? accent(c) : stored;
    }

    public static int surface(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.20f : 0.12f);
    }

    public static int surfaceStrong(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.34f : 0.24f);
    }

    public static int text(Context c) {
        return isDark(c) ? 0xFFF2F2F6 : 0xFF14141A;
    }

    public static int textDim(Context c) {
        return isDark(c) ? 0xFFB4B4C2 : 0xFF5C5C68;
    }

    public static int onAccent(Context c) {
        return luminance(accent(c)) > 0.60f ? 0xFF101014 : 0xFFFFFFFF;
    }

    public static int blend(int fg, int bg, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        int r = (int) (Color.red(fg) * t + Color.red(bg) * (1 - t));
        int g = (int) (Color.green(fg) * t + Color.green(bg) * (1 - t));
        int b = (int) (Color.blue(fg) * t + Color.blue(bg) * (1 - t));
        return Color.rgb(r, g, b);
    }

    public static float luminance(int color) {
        return (0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)) / 255f;
    }

    // Material 3 roles, all derived from his chosen accent rather than from the wallpaper.
    public static int primary(Context c) {
        return accent(c);
    }

    public static int onPrimary(Context c) {
        return onAccent(c);
    }

    public static int primaryContainer(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.34f : 0.20f);
    }

    public static int onPrimaryContainer(Context c) {
        return text(c);
    }

    public static int surfaceLow(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.07f : 0.045f);
    }

    public static int surfaceHigh(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.15f : 0.09f);
    }

    public static int surfaceHighest(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.24f : 0.14f);
    }

    public static int outline(Context c) {
        return blend(accent(c), text(c), 0.42f);
    }

    public static int track(Context c) {
        return blend(accent(c), background(c), isDark(c) ? 0.26f : 0.15f);
    }

    /** One fixed colour per home-screen category, as in the screenshots he sent. */
    public static final int[] CATEGORY = {
            0xFF2E9E5B, // images, green
            0xFFE53935, // videos, red
            0xFF8E24AA, // audio, purple
            0xFF00A3A3, // archives, teal
            0xFF1E6FD9, // documents, blue
            0xFF5E5CE6, // user apps, indigo
            0xFF2E9E5B, // apks, green
            0xFF00897B, // recent, deep teal
            0xFF5E5CE6, // clean, indigo
            0xFFE64A19  // recycle bin, deep orange
    };

    public static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable circle(Context c, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static int dp(Context c, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                c.getResources().getDisplayMetrics()));
    }
}
