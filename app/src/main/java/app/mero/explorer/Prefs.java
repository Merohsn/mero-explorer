package app.mero.explorer;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public final class Prefs {

    private static final String FILE = "mero_explorer";
    private static SharedPreferences prefs;

    private Prefs() {
    }

    static void init(Context context) {
        if (prefs == null) {
            prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
        }
    }

    private static SharedPreferences p(Context context) {
        if (prefs == null) {
            init(context);
        }
        return prefs;
    }

    public static int accentIndex(Context context) {
        int i = p(context).getInt("accent", 0);
        if (i < 0 || i >= Palette.ACCENTS.length) {
            i = 0;
        }
        return i;
    }

    public static void setAccentIndex(Context context, int index) {
        p(context).edit().putInt("accent", index).apply();
    }

    public static int nightMode(Context context) {
        return p(context).getInt("night", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void setNightMode(Context context, int mode) {
        p(context).edit().putInt("night", mode).apply();
    }

    public static boolean showHidden(Context context) {
        return p(context).getBoolean("hidden", false);
    }

    public static void setShowHidden(Context context, boolean show) {
        p(context).edit().putBoolean("hidden", show).apply();
    }
}
