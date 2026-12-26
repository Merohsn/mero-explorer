package app.mero.explorer;

import java.io.File;

/** One row in the browser: a real file, or a storage root with a friendly label. */
final class Item {

    final File file;
    final String label;
    final boolean root;

    Item(File file, String label) {
        this.file = file;
        this.label = label;
        this.root = label != null;
    }

    Item(File file) {
        this(file, null);
    }

    String name() {
        if (label != null) {
            return label;
        }
        String n = file.getName();
        if (n == null || n.isEmpty()) {
            return file.getAbsolutePath();
        }
        return n;
    }

    String path() {
        return file.getAbsolutePath();
    }
}
