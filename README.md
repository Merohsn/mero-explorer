# Mero Explorer

Amr Hassan's own Android file manager, written from scratch. Package `app.mero.explorer`.

This is the first milestone: a working file browser, not a feature list.

## What it does

- Floating + button (New folder, New file, Paste here) and no bottom bar at all: every action lives
  in the long-press menu, the row menu and the header menu
- Standard folders get their own folder with a glyph: DCIM and Pictures, Download, Documents, Music,
  Movies, Android, APKs, archives; anything else is the plain folder
- Home screen: internal storage and memory meters with their real numbers, ten working category
  tiles, bookmarks, and recently opened files
- Storage roots (internal storage, SD card) and browsing of any folder
- Opens files with whichever app handles the type, through its own read-only content provider
- Copy, cut, move, delete (into a real recycle bin), rename, new folder
- Header menu: Grid view or List view, Sort by (name, size, date, type, either way), Select all,
  Refresh, hidden files, Bookmark this folder, Settings, About
- Long press or the row menu, on every file and folder: Open, Open As, Open With, Info, Rename,
  Copy, Cut, Move (pick a destination folder), Delete, Zip, Unzip, Share, Bookmark, Select. An APK
  also gets Install. Transfer and Auto backup are not built.
- A folder can be given its own colour from its menu, kept across restarts, resettable to the accent
- Grid view with thumbnails and, under each folder tile, its item count
- Info shows the real facts: path, type, size, dates, item count, and for an APK the package,
  version code and whether it is installed
- Share through the system sheet; a folder is zipped into the cache first
- Picture thumbnails and video frames in the lists, cached in memory and on disk
- Document tiles: page one of a PDF rendered as the thumbnail, and DOC, DOCX, XLS, XLSX, PPT, PPTX,
  TXT, CSV, MD, JSON, XML and HTML drawn as a sheet with the extension on a coloured band. A PDF
  that will not open falls back to the drawn tile, never an empty box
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
- The chosen accent colours the header, the tinted surfaces, the floating + and the selection, not
  only the buttons; 24 accents in Settings, with System, Light, Dark and AMOLED.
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
