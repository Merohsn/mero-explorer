package app.mero.explorer;

import java.util.Locale;

/** The standard Android folders get their own folder with a glyph; anything else stays plain. */
final class FolderKinds {

    private FolderKinds() {
    }

    /** 0 means the plain folder. */
    static int glyphFor(String folderName) {
        if (folderName == null) {
            return 0;
        }
        switch (folderName.toLowerCase(Locale.US)) {
            case "dcim":
            case "pictures":
            case "screenshots":
            case "camera":
            case "whatsapp images":
                return R.drawable.ic_camera;
            case "download":
            case "downloads":
                return R.drawable.ic_download;
            case "documents":
            case "document":
            case "docs":
                return R.drawable.ic_document;
            case "music":
            case "audio":
            case "podcasts":
                return R.drawable.ic_audio;
            case "movies":
            case "video":
            case "videos":
                return R.drawable.ic_video;
            case "android":
                return R.drawable.ic_apps;
            case "apk":
            case "apks":
                return R.drawable.ic_apk;
            case "archive":
            case "archives":
            case "backup":
            case "backups":
                return R.drawable.ic_zip;
            default:
                return 0;
        }
    }
}
