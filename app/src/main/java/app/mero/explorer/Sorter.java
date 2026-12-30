package app.mero.explorer;

import java.util.Comparator;

/**
 * The Sort by menu: name, size, date or type, either way. Folders stay above files.
 *
 * Every comparison uses the numbers each row read once when the folder was read, so sorting a
 * folder of thousands does not touch the disk at all.
 */
final class Sorter {

    static final int NAME = 0;
    static final int SIZE = 1;
    static final int DATE = 2;
    static final int TYPE = 3;

    private Sorter() {
    }

    static Comparator<Item> comparator(final int key, final boolean ascending) {
        return new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }
                int result;
                switch (key) {
                    case SIZE:
                        result = Long.compare(a.size(), b.size());
                        break;
                    case DATE:
                        result = Long.compare(a.modified(), b.modified());
                        break;
                    case TYPE:
                        result = a.extension().compareTo(b.extension());
                        if (result == 0) {
                            result = a.name().compareToIgnoreCase(b.name());
                        }
                        break;
                    default:
                        result = a.name().compareToIgnoreCase(b.name());
                        break;
                }
                return ascending ? result : -result;
            }
        };
    }

    static String extension(java.io.File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
    }
}
