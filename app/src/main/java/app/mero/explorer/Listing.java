package app.mero.explorer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a folder looked like when it was last read, kept for the life of the app so coming back to
 * a folder is instant. It is dropped on a refresh and after anything that changes a folder.
 */
final class Listing {

    private static final int MAX_FOLDERS = 40;

    private static final LinkedHashMap<String, List<Item>> CACHE =
            new LinkedHashMap<String, List<Item>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Item>> eldest) {
                    return size() > MAX_FOLDERS;
                }
            };

    private Listing() {
    }

    static synchronized List<Item> get(String path) {
        return CACHE.get(path);
    }

    static synchronized void put(String path, List<Item> items) {
        CACHE.put(path, items);
    }

    static synchronized void forget(String path) {
        if (path == null) {
            return;
        }
        CACHE.remove(path);
    }

    static synchronized void clear() {
        CACHE.clear();
    }
}
