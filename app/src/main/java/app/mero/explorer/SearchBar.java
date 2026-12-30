package app.mero.explorer;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;

/**
 * The search bar the category screens share. Typing narrows what that screen already holds, so it
 * is instant and it never leaves the view he is in; the magnifier on the home screen is still the
 * search that walks the whole phone.
 */
final class SearchBar {

    interface OnQuery {
        void onQuery(String query);
    }

    private SearchBar() {
    }

    /** Wire a bar, and colour it the way the rest of the app is coloured. */
    static void wire(View screen, final OnQuery listener) {
        if (screen == null) {
            return;
        }
        View bar = screen.findViewById(R.id.searchBar);
        final EditText field = screen.findViewById(R.id.searchField);
        final View clear = screen.findViewById(R.id.searchClear);
        if (bar != null) {
            bar.setBackground(Palette.rounded(screen.getContext(),
                    Palette.surfaceHigh(screen.getContext()), 24f));
        }
        if (field == null) {
            return;
        }
        field.setTextColor(Palette.text(screen.getContext()));
        field.setHintTextColor(Palette.textDim(screen.getContext()));
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (clear != null) {
                    clear.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                }
                if (listener != null) {
                    listener.onQuery(s.toString().trim());
                }
            }
        });
        if (clear != null) {
            clear.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    field.setText("");
                }
            });
        }
    }

    /** The needle, lower case, ready to compare against a lower-cased name. */
    static String needle(String query) {
        return query == null ? "" : query.toLowerCase(java.util.Locale.US);
    }

    static boolean matches(String name, String needle) {
        return needle.isEmpty() || (name != null && name.toLowerCase(java.util.Locale.US).contains(needle));
    }
}
