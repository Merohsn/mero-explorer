package app.mero.explorer;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Nothing in here may throw: the crash handler is installed in attachBaseContext, and it cannot
 * report a failure that happens before it exists. Everything below is wrapped so a bad preference
 * can never stop the file browser from opening.
 */
public class MeroApp extends Application {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        try {
            CrashHandler.install(base);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate() {
        Diag.init(this);
        try {
            Diag.setBuild(getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (Throwable ignored) {
        }
        super.onCreate();
        try {
            Prefs.init(this);
            Listing.init(this);
            AppCompatDelegate.setDefaultNightMode(Prefs.nightMode(this));
        } catch (Throwable ignored) {
        }
    }
}
