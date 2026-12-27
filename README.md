# Mero Explorer

Amr Hassan's own Android file manager, written from scratch. Package `app.mero.explorer`.

This is the first milestone: a working file browser, not a feature list.

## What it does

- Home screen: internal storage and memory meters with their real numbers, ten working category
  tiles, bookmarks, and recently opened files
- Storage roots (internal storage, SD card) and browsing of any folder
- Opens files with whichever app handles the type, through its own read-only content provider
- Copy, cut, move, delete (into a real recycle bin), rename, new folder
- Row menu on every file and folder: Open, Copy, Cut, Move, Rename, Delete, Zip, Unzip, Bookmark,
  Open with, and Install for an APK
- Picture thumbnails and video frames in the lists, cached in memory and on disk
- Small viewers inside the app: text (selectable), pictures, audio with play and seek, video with the
  system player, and PDF pages rendered by PdfRenderer
- APK list: each file's own icon, its state against the installed app (Installed, Not installed, Old
  version, New version) with filter chips, and Install handed to the system installer
- Search by name from the current folder down
- Zip a selection, unzip an archive (with a guard against entries that would escape the folder)
- Categories: Images, Videos, Audio, Archives, Documents, User Apps, APKs, Recent, Clean (empty
  folders), Recycle Bin. The seven tiles that need a server or a cloud account are not shipped.

## Standing requirements of the app's owner, built in

- Arabic and English only. The resource filter keeps AndroidX from adding other languages.
- The chosen accent colours the bars and the tinted surfaces; twelve accents in Settings.
- Bold, heavy text and icons; labels wrap instead of being cut off.
- Settings holds the theme, the accent, the crash reports and the About screen.
- About shows Amr Hassan, amrhassan23@yahoo.com and @AmrHassanESL.
- A crash handler is installed in `attachBaseContext`, before anything else can fail, and writes a
  readable, copyable report into the app's files directory. Settings shows the reports.

## Build

GitHub Actions builds and signs every push to `main`: `.github/workflows/mero-explorer.yml`.
The signing key is the app's own; its four secrets are `MERO_KEYSTORE_B64`, `MERO_STORE_PASSWORD`,
`MERO_KEY_ALIAS`, `MERO_KEY_PASSWORD`. The key itself is kept in the private repository
`Merohsn/mero-explorer-signing` so a build can always be reproduced.

Locally: `gradle assembleRelease` with `ANDROID_HOME` set, `signing.properties` present, and JDK 17.

## Not in this build, on purpose

Favourites and bookmarks, sorting and view options, two-pane landscape, rar/7z/tar and passwords,
an APK and archive signer, an HTTP file server, SMB and FTP, root operations, a text editor.
Each is added only after the one before it works on the owner's phone.
