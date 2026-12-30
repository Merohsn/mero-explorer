package app.mero.explorer;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Context;

/**
 * What a folder looked like when it was last read, kept for the life of the app and written to
 * disk, so a folder he has opened before is on screen the moment the app reopens instead of being
 * read again. A refresh, or anything that changes a folder, drops it.
 */
final class Listing {

    private static final int MAX_FOLDERS = 40;
    private static final String FILE_NAME = "listings.bin";
    private static final ExecutorService SAVER = Executors.newSingleThreadExecutor();

    private static final LinkedHashMap<String, List<Item>> CACHE =
            new LinkedHashMap<String, List<Item>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Item>> eldest) {
                    return size() > MAX_FOLDERS;
                }
            };

    private static Context appContext;
    private static boolean loaded;
    private static volatile boolean saving;

    private Listing() {
    }

    static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    private static void loadFromDisk() {
        if (loaded || appContext == null) {
            return;
        }
        loaded = true;
        File file = new File(appContext.getCacheDir(), FILE_NAME);
        if (!file.exists()) {
            return;
        }
        DataInputStream in = null;
        try {
            in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)));
            int folders = in.readInt();
            for (int f = 0; f < folders && f < MAX_FOLDERS; f++) {
                String path = in.readUTF();
                int count = in.readInt();
                List<Item> items = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    String name = in.readUTF();
                    long size = in.readLong();
                    long modified = in.readLong();
                    boolean directory = in.readBoolean();
                    items.add(new Item(new File(path, name), size, modified, directory));
                }
                CACHE.put(path, items);
            }
        } catch (Throwable ignored) {
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void saveToDisk() {
        if (appContext == null || saving) {
            return;
        }
        saving = true;
        final List<Map.Entry<String, List<Item>>> snapshot = new ArrayList<>(CACHE.entrySet());
        SAVER.execute(new Runnable() {
            @Override
            public void run() {
                File file = new File(appContext.getCacheDir(), FILE_NAME);
                File temp = new File(appContext.getCacheDir(), FILE_NAME + ".tmp");
                DataOutputStream out = null;
                try {
                    out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)));
                    out.writeInt(snapshot.size());
                    for (Map.Entry<String, List<Item>> entry : snapshot) {
                        out.writeUTF(entry.getKey());
                        List<Item> items = entry.getValue();
                        out.writeInt(items.size());
                        for (Item item : items) {
                            out.writeUTF(item.file.getName());
                            out.writeLong(item.file.length());
                            out.writeLong(item.file.lastModified());
                            out.writeBoolean(item.file.isDirectory());
                        }
                    }
                    out.flush();
                } catch (Throwable ignored) {
                } finally {
                    if (out != null) {
                        try {
                            out.close();
                        } catch (Throwable ignored) {
                        }
                    }
                }
                if (temp.exists()) {
                    if (file.exists()) {
                        file.delete();
                    }
                    temp.renameTo(file);
                }
                saving = false;
            }
        });
    }

    static synchronized List<Item> get(String path) {
        loadFromDisk();
        return CACHE.get(path);
    }

    static synchronized void put(String path, List<Item> items) {
        loadFromDisk();
        CACHE.put(path, items);
        saveToDisk();
    }

    static synchronized void forget(String path) {
        if (path == null) {
            return;
        }
        CACHE.remove(path);
        saveToDisk();
    }

    static synchronized void clear() {
        CACHE.clear();
        saveToDisk();
    }
}
